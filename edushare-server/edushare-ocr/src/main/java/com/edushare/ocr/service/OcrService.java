package com.edushare.ocr.service;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.file.service.FileService;
import com.edushare.ocr.config.OcrProperties;
import com.edushare.ocr.dto.OcrRequest;
import com.edushare.ocr.dto.OcrResult;
import com.edushare.ocr.engine.LocalTesseractEngine;
import com.edushare.ocr.engine.VisionApiOcrEngine;
import com.edushare.ocr.preprocess.ImagePreprocessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OCR 服务门面：按策略路由到本地 / API 引擎，auto 策略下本地失败自动降级到 API。
 *
 * 图片来源：base64 直传 或 文件 ID（复用文件模块存储）。
 * 所有错误统一转 BizException，由 GlobalExceptionHandler 输出标准 Result。
 */
@Service
public class OcrService {

    private static final Logger log = LoggerFactory.getLogger(OcrService.class);

    private final OcrProperties props;
    private final LocalTesseractEngine localEngine;
    private final VisionApiOcrEngine apiEngine;
    private final ImagePreprocessor preprocessor;
    private final FileService fileService;

    public OcrService(OcrProperties props,
                      LocalTesseractEngine localEngine,
                      VisionApiOcrEngine apiEngine,
                      ImagePreprocessor preprocessor,
                      FileService fileService) {
        this.props = props;
        this.localEngine = localEngine;
        this.apiEngine = apiEngine;
        this.preprocessor = preprocessor;
        this.fileService = fileService;
    }

    /** 统一识别入口 */
    public OcrResult recognize(Long userId, OcrRequest request) {
        byte[] image = resolveImage(userId, request);
        if (image == null || image.length == 0) {
            throw new BizException(ErrorCode.OCR_IMAGE_INVALID);
        }
        int maxBytes = props.getMaxImageMb() * 1024 * 1024;
        if (image.length > maxBytes) {
            throw new BizException(ErrorCode.OCR_IMAGE_INVALID, "图片超过 " + props.getMaxImageMb() + "MB 限制");
        }
        // 校验能否解码
        try {
            preprocessor.decode(image);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.OCR_IMAGE_INVALID, "图片格式不正确，无法解码");
        }

        String strategy = request.getEngine() == null || request.getEngine().isBlank()
                ? props.normalizedEngine() : normalizeStrategy(request.getEngine());

        Integer psm = request.getPsm();
        try {
            switch (strategy) {
                case "api":
                    return requireApi(image, request.getPreprocess(), psm, false);
                case "auto":
                    return auto(image, request.getPreprocess(), psm);
                case "local":
                default:
                    return requireLocal(image, request.getPreprocess(), psm, false);
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("OCR 识别异常：{}", e.getMessage(), e);
            throw new BizException(ErrorCode.OCR_RECOGNITION_FAILED, "识别失败，请稍后重试");
        }
    }

    /** auto：本地优先，本地不可用或失败则降级到 API；两者都不可用则报错 */
    private OcrResult auto(byte[] image, Boolean preprocess, Integer psm) throws Exception {
        if (localEngine.available()) {
            try {
                return requireLocal(image, preprocess, psm, false);
            } catch (Exception e) {
                log.warn("本地 OCR 失败，尝试降级到 API：{}", e.getMessage());
                if (apiEngine.available()) {
                    OcrResult r = requireApi(image, preprocess, psm, true);
                    r.setWarning("本地识别失败，已降级到大模型");
                    return r;
                }
                throw e;
            }
        }
        if (apiEngine.available()) {
            OcrResult r = requireApi(image, preprocess, psm, true);
            r.setWarning("本地引擎不可用，已使用大模型");
            return r;
        }
        throw new BizException(ErrorCode.OCR_ENGINE_UNAVAILABLE,
                "本地模型未就绪且大模型未配置");
    }

    private OcrResult requireLocal(byte[] image, Boolean preprocess, Integer psm, boolean fallback) throws Exception {
        if (!localEngine.available()) {
            throw new BizException(ErrorCode.OCR_ENGINE_UNAVAILABLE, "本地引擎不可用");
        }
        OcrResult r = localEngine.recognize(image, preprocess, psm);
        r.setFallback(fallback);
        return r;
    }

    private OcrResult requireApi(byte[] image, Boolean preprocess, Integer psm, boolean fallback) throws Exception {
        if (!apiEngine.available()) {
            throw new BizException(ErrorCode.OCR_API_NOT_CONFIGURED);
        }
        OcrResult r = apiEngine.recognize(image, preprocess, psm);
        r.setFallback(fallback);
        return r;
    }

    /** 取图片字节：优先 base64，否则复用文件模块按 fileId 读取（含权限校验） */
    private byte[] resolveImage(Long userId, OcrRequest request) {
        if (request.getImageBase64() != null && !request.getImageBase64().isBlank()) {
            String b64 = request.getImageBase64();
            int comma = b64.indexOf(',');
            if (b64.startsWith("data:") && comma > 0) b64 = b64.substring(comma + 1);
            try {
                return Base64.getDecoder().decode(b64.trim());
            } catch (IllegalArgumentException e) {
                throw new BizException(ErrorCode.OCR_IMAGE_INVALID, "图片 base64 格式非法");
            }
        }
        if (request.getFileId() != null) {
            if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
            return fileService.readForPreview(userId, request.getFileId());
        }
        return null;
    }

    /** 引擎状态诊断（供状态接口展示） */
    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("strategy", props.normalizedEngine());
        m.put("localAvailable", localEngine.available());
        m.put("localDiagnostic", localEngine.diagnostic());
        m.put("apiAvailable", apiEngine.available());
        m.put("apiModel", props.getApiModel());
        m.put("language", props.getLanguage());
        return m;
    }

    private String normalizeStrategy(String s) {
        String v = s.trim().toLowerCase();
        return ("api".equals(v) || "auto".equals(v)) ? v : "local";
    }
}
