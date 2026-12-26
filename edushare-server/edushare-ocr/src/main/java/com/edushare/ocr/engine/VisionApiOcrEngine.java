package com.edushare.ocr.engine;

import com.edushare.ocr.config.OcrProperties;
import com.edushare.ocr.dto.OcrResult;
import com.edushare.ocr.preprocess.ImagePreprocessor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Base64;
import java.util.List;

/**
 * 大模型视觉 API OCR 引擎（辅助通道）：把图片以 base64 data URL 发给支持视觉的模型，
 * 用精心设计的 Prompt 让它只返回图片中的文字（不解释、不翻译）。
 *
 * 与本地引擎实现同一 OcrEngine 接口，由 OcrService 按策略切换/降级。
 * 密钥只在服务端；未配置 api-key 时 available()=false，不阻断启动。
 * 兼容 OpenAI /chat/completions 协议（DeepSeek、OpenAI、通义等多数视觉模型均可对接）。
 */
@Component
public class VisionApiOcrEngine implements OcrEngine {

    private static final Logger log = LoggerFactory.getLogger(VisionApiOcrEngine.class);

    private final OcrProperties props;
    private final ObjectMapper objectMapper;
    private final WebClient webClient;

    public VisionApiOcrEngine(OcrProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
        this.webClient = WebClient.builder().build();
    }

    @Override
    public String name() { return "api"; }

    @Override
    public boolean available() {
        return props.isApiEnabled()
                && props.getApiKey() != null && !props.getApiKey().isBlank()
                && props.getApiBaseUrl() != null && !props.getApiBaseUrl().isBlank();
    }

    @Override
    public OcrResult recognize(byte[] imageBytes, Boolean preprocessOverride, Integer psmOverride) throws Exception {
        if (!available()) {
            throw new IllegalStateException("大模型 OCR 未配置（需启用 edushare.ocr.api.enabled 并配置 api-key）");
        }
        long start = System.currentTimeMillis();
        String mime = detectMime(imageBytes);
        String dataUrl = "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(imageBytes);

        String body = buildRequestBody(dataUrl);
        String response = webClient.post()
                .uri(trimBase(props.getApiBaseUrl()) + "/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(props.getApiTimeoutSeconds()))
                .block();

        String text = parseText(response);
        OcrResult r = new OcrResult();
        r.setEngine("api");
        r.setModel(props.getApiModel());
        r.setText(text == null ? "" : text.trim());
        r.setLines(new ImagePreprocessor().splitLines(text));
        r.setConfidence(-1); // 视觉模型通常不返回置信度
        r.setElapsedMs(System.currentTimeMillis() - start);
        return r;
    }

    /** 构造 OpenAI 兼容的 vision chat/completions 请求体 */
    private String buildRequestBody(String dataUrl) throws Exception {
        // 用 ObjectMapper 构造，避免手写 JSON 转义出错
        var root = objectMapper.createObjectNode();
        root.put("model", props.getApiModel());
        root.put("stream", false);
        var messages = root.putArray("messages");

        var sys = messages.addObject();
        sys.put("role", "system");
        sys.put("content", "你是 OCR 文字识别助手。只输出图片中出现的文字，保持原始换行和顺序；"
                + "不要解释、不要翻译、不要添加任何前后缀或 Markdown。若图片没有文字，输出空字符串。");

        var user = messages.addObject();
        user.put("role", "user");
        var content = user.putArray("content");
        var textPart = content.addObject();
        textPart.put("type", "text");
        textPart.put("text", "请识别下面图片中的全部文字，原样输出：");
        var imgPart = content.addObject();
        imgPart.put("type", "image_url");
        var imageUrl = imgPart.putObject("image_url");
        imageUrl.put("url", dataUrl);

        return objectMapper.writeValueAsString(root);
    }

    /** 解析 choices[0].message.content */
    private String parseText(String response) {
        if (response == null || response.isBlank()) return "";
        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.isNull()) return "";
            if (content.isTextual()) return content.asText();
            // 部分模型 content 是数组
            if (content.isArray()) {
                StringBuilder sb = new StringBuilder();
                for (JsonNode part : content) {
                    if (part.path("type").asText().equals("text")) sb.append(part.path("text").asText());
                }
                return sb.toString();
            }
            return content.toString();
        } catch (Exception e) {
            log.warn("解析大模型 OCR 响应失败：{}", e.getMessage());
            return "";
        }
    }

    /** 从图片魔数判断 MIME，默认 png */
    private String detectMime(byte[] bytes) {
        if (bytes != null && bytes.length >= 3) {
            int b0 = bytes[0] & 0xFF, b1 = bytes[1] & 0xFF, b2 = bytes[2] & 0xFF;
            if (b0 == 0xFF && b1 == 0xD8) return "image/jpeg";
            if (b0 == 0x89 && b1 == 'P' && b2 == 'N') return "image/png";
            if (b0 == 'G' && b1 == 'I' && b2 == 'F') return "image/gif";
            if (b0 == 'B' && b1 == 'M') return "image/bmp";
        }
        return "image/png";
    }

    private String trimBase(String base) {
        String b = base == null ? "" : base.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        return b;
    }
}
