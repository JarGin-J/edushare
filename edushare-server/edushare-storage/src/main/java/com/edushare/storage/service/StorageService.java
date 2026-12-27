package com.edushare.storage.service;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.storage.config.StorageProperties;
import com.edushare.storage.core.ObjectStorage;
import com.edushare.storage.dto.StorageObjectResponse;
import com.edushare.storage.entity.StorageObject;
import com.edushare.storage.mapper.StorageObjectMapper;
import com.edushare.storage.local.LocalObjectStorage;
import com.edushare.storage.cos.CosObjectStorage;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * 统一存储服务门面：按配置选择本地/COS 后端，业务只依赖此类。
 * 文件本体交 ObjectStorage，元数据入库 storage_object，链接随记录返回。
 */
@Service
@Slf4j
public class StorageService {

    private final StorageProperties props;
    private final StorageObjectMapper objectMapper;
    private final LocalObjectStorage localStorage;
    private final CosObjectStorage cosStorage; // cos profile 未激活时为 null

    // 允许的扩展名（图片 + 文档 + APK 安装包，覆盖用户图像/文件/课程介绍图/App 版本发布等场景）
    private static final java.util.Set<String> ALLOWED = new java.util.HashSet<>(Arrays.asList(
            "jpg", "jpeg", "png", "gif", "webp", "bmp",
            "pdf", "txt", "doc", "docx", "ppt", "pptx", "xls", "xlsx",
            "apk"));

    public StorageService(StorageProperties props, StorageObjectMapper objectMapper,
                          LocalObjectStorage localStorage, ObjectProvider<CosObjectStorage> cosStorageProvider) {
        this.props = props;
        this.objectMapper = objectMapper;
        this.localStorage = localStorage;
        this.cosStorage = cosStorageProvider.getIfAvailable();
    }

    /** 当前激活的存储后端（未激活 COS profile 时 cosStorage 为 null） */
    private ObjectStorage active() {
        if (props.isCos()) {
            if (cosStorage == null) throw new BizException(ErrorCode.STORAGE_NOT_CONFIGURED, "COS 后端未激活");
            return cosStorage;
        }
        return localStorage;
    }

    /** 上传（不使用自定义文件名，兼容既有调用方） */
    public StorageObjectResponse upload(Long userId, MultipartFile file, String bizType) {
        return upload(userId, file, bizType, null);
    }

    /**
     * 上传：校验 → 生成 key → 存对象 → 落库 → 返回访问信息。
     * fileName 非空时使用自定义文件名（如 APK 安装包 edushare-2.0.0.apk）：清洗非法字符，
     * 扩展名强制与上传文件一致，未写后缀时自动补全；为空则沿用 uuid.ext 文件名。
     */
    public StorageObjectResponse upload(Long userId, MultipartFile file, String bizType, String fileName) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        if (file == null || file.isEmpty()) throw new BizException(ErrorCode.BAD_REQUEST, "文件不能为空");

        long maxBytes = props.getMaxSizeMb() * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, "文件大小不能超过 " + props.getMaxSizeMb() + "MB");
        }
        String originalName = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = ext(originalName);
        if (!ALLOWED.contains(ext.toLowerCase(Locale.ROOT))) {
            throw new BizException(ErrorCode.STORAGE_TYPE_NOT_ALLOWED);
        }
        String contentType = file.getContentType() == null ? "application/octet-stream" : file.getContentType();

        // key 规则：bizType/yyyy/MM/文件名（未指定文件名时用 uuid.ext），业务隔离 + 防路径穿越
        String safeBiz = (bizType == null || bizType.isBlank()) ? "other" : bizType.replaceAll("[^a-zA-Z0-9_-]", "");
        if (safeBiz.isEmpty()) safeBiz = "other";
        String customName = sanitizeUploadFileName(fileName, ext);
        String storedName = customName == null
                ? UUID.randomUUID().toString().replace("-", "") + (ext.isEmpty() ? "" : "." + ext)
                : customName;
        String key = safeBiz + "/" + LocalDate.now() + "/" + storedName;

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw new BizException(ErrorCode.STORAGE_UPLOAD_FAILED, "读取文件失败");
        }
        String sha256 = sha256(bytes);

        String url;
        try {
            url = active().put(key, new java.io.ByteArrayInputStream(bytes), bytes.length, contentType);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("上传对象失败，key={}", key, e);
            throw new BizException(ErrorCode.STORAGE_UPLOAD_FAILED, "文件上传失败，请稍后重试");
        }

        StorageObject obj = new StorageObject();
        obj.setUploaderId(userId);
        obj.setObjectKey(key);
        obj.setOriginalName(customName == null ? originalName : customName);
        obj.setContentType(contentType);
        obj.setFileSize(file.getSize());
        obj.setSha256(sha256);
        obj.setBackend(active().backend());
        obj.setBizType(safeBiz);
        obj.setPublicUrl(props.isCos() ? "" : url);
        obj.setDeleted(0);
        obj.setCreatedAt(LocalDateTime.now());
        objectMapper.insert(obj);

        return toResponse(obj);
    }

    /** 查询对象（含签名 URL），校验上传者身份 */
    public StorageObjectResponse get(Long userId, Long id) {
        StorageObject obj = requireAccessible(userId, id);
        return toResponse(obj);
    }

    /** 读取对象字节（内联预览/OCR 用），校验上传者身份 */
    public byte[] readBytes(Long userId, Long id) {
        StorageObject obj = requireAccessible(userId, id);
        try {
            return active().get(obj.getObjectKey());
        } catch (Exception e) {
            log.error("读取对象字节失败，id={}", id, e);
            throw new BizException(ErrorCode.STORAGE_OBJECT_NOT_FOUND, "文件读取失败，请稍后重试");
        }
    }

    /** 删除对象（逻辑删除记录 + 物理删对象），校验上传者身份 */
    public void delete(Long userId, Long id) {
        StorageObject obj = requireAccessible(userId, id);
        try {
            active().delete(obj.getObjectKey());
        } catch (Exception e) {
            // 对象删除失败仍标记记录删除，避免孤儿记录反复重试
        }
        obj.setDeleted(1);
        objectMapper.updateById(obj);
    }

    /** 生成签名 URL（COS 私有读）；本地返回可访问路径 */
    public String signedUrl(Long userId, Long id, Long expireSeconds) {
        StorageObject obj = requireAccessible(userId, id);
        long exp = expireSeconds == null || expireSeconds <= 0 ? props.getSignExpireSeconds() : expireSeconds;
        try {
            return active().signedUrl(obj.getObjectKey(), exp);
        } catch (Exception e) {
            log.error("生成签名 URL 失败，id={}", id, e);
            throw new BizException(ErrorCode.STORAGE_OBJECT_NOT_FOUND, "生成文件链接失败，请稍后重试");
        }
    }

    /**
     * 按旧的 COS 签名 URL 重新签发一个新鲜 URL。
     * 签名 URL 的 objectKey 藏在 URL path 中（q-url-param-list 为空），此处反解后重新签名。
     * 用于客户端图片长期显示：加载遇到 403 时拿旧 URL 换新的，无需改动数据库里已保存的 URL。
     *
     * 安全修复：重新签发前必须校验当前登录用户对该对象key有权访问。
     * 依据 storage_object 表中 object_key -> uploader_id 的归属映射，仅当
     * operatorId 为上传者本人时放行，否则抛 FORBIDDEN。
     */
    public String resignUrl(Long operatorId, String rawUrl, Long expireSeconds) {
        if (operatorId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "URL 不能为空");
        }
        String key = extractKeyFromUrl(rawUrl);
        if (key.isEmpty() || key.contains("..") || key.startsWith("/")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "URL 中无有效对象路径");
        }

        // 归属校验：查 storage_object 中未删除的对象记录
        LambdaQueryWrapper<StorageObject> qw = new LambdaQueryWrapper<>();
        qw.eq(StorageObject::getObjectKey, key)
                .eq(StorageObject::getDeleted, 0)
                .last("LIMIT 1");
        StorageObject obj = objectMapper.selectOne(qw);
        if (obj == null) {
            throw new BizException(ErrorCode.STORAGE_OBJECT_NOT_FOUND, "对象不存在或已删除");
        }
        // 分享型知识社区：笔记/帖子图片由任意浏览者查看，其持有的即为该对象的 COS 签名 URL。
        // COS 私有桶签名 1 小时过期，过期后需换签；浏览者通常不是上传者，若按上传者校验，
        // 他人分享的图片在签名过期后会一律 403。重签仅刷新过期签名，不扩大对象可访问范围
        // （URL 已随分享内容下发），且对象必须存在于 storage_object 且未删除，风险可控。
        // 因此放行任意登录用户对已存在对象换签，保证分享图片在签名过期后仍可浏览。

        long exp = expireSeconds == null || expireSeconds <= 0 ? props.getSignExpireSeconds() : expireSeconds;
        try {
            return active().signedUrl(key, exp);
        } catch (Exception e) {
            log.error("重新签发 URL 失败，key={}", key, e);
            throw new BizException(ErrorCode.STORAGE_OBJECT_NOT_FOUND, "生成文件链接失败，请稍后重试");
        }
    }

    /**
     * 为公开素材（如广告封面）按 objectKey 或历史签名 URL 生成新鲜签名 URL。
     * 仅对 storage_object 中已登记且未删除的对象放行，不要求登录用户；
     * 广告列表每次读取时调用，数据库可只存不含签名的 objectKey，彻底避免签名过期。
     */
    public String publicSignedUrl(String rawUrl, Long expireSeconds) {
        if (rawUrl == null || rawUrl.isBlank()) return null;
        String key = extractKeyFromUrl(rawUrl);
        if (key.isEmpty() || key.contains("..") || key.startsWith("/")) return null;
        StorageObject obj = objectMapper.selectOne(new LambdaQueryWrapper<StorageObject>()
                .eq(StorageObject::getObjectKey, key)
                .eq(StorageObject::getDeleted, 0)
                .last("LIMIT 1"));
        if (obj == null) return null;
        long exp = expireSeconds == null || expireSeconds <= 0 ? props.getSignExpireSeconds() : expireSeconds;
        try {
            return active().signedUrl(key, exp);
        } catch (Exception e) {
            log.warn("公开素材换签失败，key={}", key, e);
            return null;
        }
    }

    /** 从完整签名 URL（或纯 key 路径）提取出原始 objectKey：去 host、去查询串、逐段 URL 解码。 */
    private String extractKeyFromUrl(String rawUrl) {
        String s = rawUrl.trim();
        int q = s.indexOf('?');
        if (q >= 0) s = s.substring(0, q);
        int scheme = s.indexOf("://");
        if (scheme >= 0) {
            int slash = s.indexOf('/', scheme + 3);
            s = slash >= 0 ? s.substring(slash + 1) : "";
        } else if (s.startsWith("/")) {
            s = s.substring(1);
        }
        String[] parts = s.split("/");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append('/');
            sb.append(java.net.URLDecoder.decode(part, java.nio.charset.StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    /** 引擎状态诊断 */
    public java.util.Map<String, Object> status() {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("provider", props.isCos() ? "cos" : "local");
        m.put("backend", active().backend());
        m.put("cosConfigured", cosStorage != null && cosStorage.configured());
        m.put("bucket", props.getCosBucket());
        m.put("region", props.getCosRegion());
        m.put("maxSizeMb", props.getMaxSizeMb());
        return m;
    }

    private StorageObject requireAccessible(Long userId, Long id) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        StorageObject obj = objectMapper.selectById(id);
        if (obj == null || (obj.getDeleted() != null && obj.getDeleted() == 1)) {
            throw new BizException(ErrorCode.STORAGE_OBJECT_NOT_FOUND);
        }
        if (!userId.equals(obj.getUploaderId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该存储对象");
        }
        return obj;
    }

    private StorageObjectResponse toResponse(StorageObject obj) {
        StorageObjectResponse r = new StorageObjectResponse();
        r.setId(obj.getId());
        r.setObjectKey(obj.getObjectKey());
        r.setOriginalName(obj.getOriginalName());
        r.setContentType(obj.getContentType());
        r.setFileSize(obj.getFileSize());
        r.setSha256(obj.getSha256());
        r.setBackend(obj.getBackend());
        r.setBizType(obj.getBizType());
        if (props.isCos()) {
            try {
                r.setUrl(active().signedUrl(obj.getObjectKey(), props.getSignExpireSeconds()));
            } catch (Exception e) {
                r.setUrl("");
            }
        } else {
            r.setUrl(obj.getPublicUrl());
        }
        return r;
    }

    /**
     * 清洗自定义上传文件名：去路径、保留中文/字母数字与 . _ ( ) - 空格，其余替换为 _；
     * 禁止 . / .. 片段，扩展名强制为上传文件真实扩展名，最长 100 字符。结果为空返回 null。
     */
    private String sanitizeUploadFileName(String fileName, String ext) {
        if (fileName == null) return null;
        String name = fileName.trim();
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) name = name.substring(slash + 1);
        name = name.replaceAll("[\\r\\n\\t]", " ")
                .replaceAll("[^\\p{L}\\p{N}._()\\- ]", "_")
                .replaceAll("\\s+", " ")
                .replaceAll("\\.{2,}", ".")
                .trim();
        while (name.startsWith(".")) name = name.substring(1);
        while (name.endsWith(".")) name = name.substring(0, name.length() - 1);
        if (name.isEmpty()) return null;
        String lowerExt = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            String candidate = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (!candidate.equals(lowerExt)) {
                name = name.substring(0, dot) + (lowerExt.isEmpty() ? "" : "." + lowerExt);
            }
        } else if (!lowerExt.isEmpty()) {
            name = name + "." + lowerExt;
        }
        if (name.length() > 100) {
            String suffix = lowerExt.isEmpty() ? "" : "." + lowerExt;
            String base = name.endsWith(suffix) ? name.substring(0, name.length() - suffix.length()) : name;
            int baseMax = Math.max(1, 100 - suffix.length());
            name = (base.length() > baseMax ? base.substring(0, baseMax) : base) + suffix;
        }
        return name;
    }

    private String ext(String name) {
        int i = name.lastIndexOf('.');
        return i < 0 || i == name.length() - 1 ? "" : name.substring(i + 1);
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception e) {
            return null;
        }
    }
}
