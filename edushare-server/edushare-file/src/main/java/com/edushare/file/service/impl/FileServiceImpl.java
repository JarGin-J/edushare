package com.edushare.file.service.impl;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.file.dto.FileInfoResponse;
import com.edushare.file.entity.SysFile;
import com.edushare.file.mapper.SysFileMapper;
import com.edushare.file.service.FileService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * 文件业务实现（T04）。
 *
 * 安全设计（文档 9.2）：限制大小与类型、服务端生成存储名、防路径穿越、下载/删除校验上传者身份。
 * 文件本体落盘，sys_file 仅存元数据与相对存储键。
 */
@Service
public class FileServiceImpl implements FileService {

    private final SysFileMapper fileMapper;

    @Value("${edushare.file.storage-path:./data/files}")
    private String storagePath;

    @Value("${edushare.file.max-size-mb:20}")
    private long maxSizeMb;

    @Value("${edushare.file.allowed-types:txt,pdf,docx,jpg,jpeg,png}")
    private String allowedTypes;

    public FileServiceImpl(SysFileMapper fileMapper) {
        this.fileMapper = fileMapper;
    }

    @Override
    public FileInfoResponse upload(Long userId, MultipartFile file) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件不能为空");
        }

        long maxBytes = maxSizeMb * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, "文件大小不能超过 " + maxSizeMb + "MB");
        }

        String originalName = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String extension = extractExtension(originalName);
        if (!isAllowed(extension)) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "不允许的文件类型");
        }

        // 存储名完全由服务端生成，杜绝路径穿越与原始文件名注入
        String storageKey = LocalDate.now() + "/" + UUID.randomUUID().toString().replace("-", "")
                + (extension.isEmpty() ? "" : "." + extension);
        Path target = Paths.get(storagePath, storageKey).normalize();

        String sha256;
        try {
            sha256 = sha256(file.getBytes());
            Files.createDirectories(target.getParent());
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件保存失败");
        } catch (NoSuchAlgorithmException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "摘要计算失败");
        }

        SysFile record = new SysFile();
        record.setUploaderId(userId);
        record.setOriginalName(originalName);
        record.setStorageKey(storageKey.replace('\\', '/'));
        record.setContentType(file.getContentType());
        record.setFileSize(file.getSize());
        record.setSha256(sha256);
        record.setCreatedAt(java.time.LocalDateTime.now());
        fileMapper.insert(record);

        return toResponse(record);
    }

    @Override
    public FileInfoResponse getFile(Long userId, Long fileId) {
        return toResponse(requireAccessibleFile(userId, fileId));
    }

    @Override
    public String resolveDownloadPath(Long userId, Long fileId) {
        SysFile file = requireAccessibleFile(userId, fileId);
        Path path = Paths.get(storagePath, file.getStorageKey()).normalize();
        if (!Files.exists(path)) {
            throw new BizException(ErrorCode.NOT_FOUND, "文件不存在或已被清理");
        }
        return path.toString();
    }

    @Override
    public byte[] readForPreview(Long userId, Long fileId) {
        SysFile file = requireAccessibleFile(userId, fileId);
        Path path = Paths.get(storagePath, file.getStorageKey()).normalize();
        if (!Files.exists(path)) {
            throw new BizException(ErrorCode.NOT_FOUND, "文件不存在或已被清理");
        }
        try {
            return Files.readAllBytes(path);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "读取文件失败");
        }
    }

    @Override
    public void delete(Long userId, Long fileId) {
        SysFile file = requireAccessibleFile(userId, fileId);
        Path path = Paths.get(storagePath, file.getStorageKey()).normalize();
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件删除失败");
        }
        fileMapper.deleteById(fileId);
    }

    /** 权限校验：文件默认仅上传者可访问（对齐私有笔记默认私有）。 */
    private SysFile requireAccessibleFile(Long userId, Long fileId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        if (fileId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件 ID 不能为空");
        }
        SysFile file = fileMapper.selectById(fileId);
        if (file == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文件不存在");
        }
        if (!userId.equals(file.getUploaderId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该文件");
        }
        return file;
    }

    private FileInfoResponse toResponse(SysFile file) {
        FileInfoResponse response = new FileInfoResponse();
        response.setId(file.getId());
        response.setOriginalName(file.getOriginalName());
        response.setContentType(file.getContentType());
        response.setFileSize(file.getFileSize());
        response.setSha256(file.getSha256());
        return response;
    }

    private String extractExtension(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private boolean isAllowed(String extension) {
        if (extension.isEmpty()) {
            return false;
        }
        return Arrays.stream(allowedTypes.split(","))
                .map(String::trim)
                .map(t -> t.toLowerCase(Locale.ROOT))
                .anyMatch(t -> t.equals(extension));
    }

    private String sha256(byte[] bytes) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(bytes));
    }
}
