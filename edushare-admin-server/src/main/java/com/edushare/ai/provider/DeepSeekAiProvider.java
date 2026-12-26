package com.edushare.ai.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.edushare.ai.dto.NoteAnalysisResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 真实 DeepSeek 接入：设置 edushare.ai.provider=deepseek 且注入 DEEPSEEK_API_KEY 后启用。
 * 通过 WebClient 调用 /chat/completions，要求模型严格输出 JSON（response_format=json_object），
 * 经校验与规范化后映射为 NoteAnalysisResult。密钥只在服务端，不向模型提交用户隐私与其他学生私有数据。
 */
@Component
@ConditionalOnProperty(name = "edushare.ai.provider", havingValue = "deepseek")
public class DeepSeekAiProvider implements AiProvider {

    private final WebClient webClient;
    private final String apiKey;
    private final String modelName;
    private final String modelVersion;
    private final ObjectMapper objectMapper;
    private final int maxRetries;
    private final Duration requestTimeout;

    public DeepSeekAiProvider(
            @Value("${edushare.ai.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${edushare.ai.api-key:}") String apiKey,
            @Value("${edushare.ai.model-name:deepseek-chat}") String modelName,
            @Value("${edushare.ai.model-version:v1}") String modelVersion,
            @Value("${edushare.ai.timeout-seconds:60}") long timeoutSeconds,
            @Value("${edushare.ai.max-retries:2}") int maxRetries,
            ObjectMapper objectMapper) {
        // 运行时读取 env：容器/Docker compose 改 DEEPSEEK_API_KEY 等环境变量后无需重打包即可生效；
        // 未设置环境变量时回退到 Spring application.yml（含默认兜底值）。
        this.apiKey = firstNonBlank(com.edushare.app.util.RuntimeEnv.get("DEEPSEEK_API_KEY"), apiKey);
        this.modelName = firstNonBlank(com.edushare.app.util.RuntimeEnv.get("AI_MODEL_NAME"), modelName);
        this.modelVersion = firstNonBlank(com.edushare.app.util.RuntimeEnv.get("AI_MODEL_VERSION"), modelVersion);
        this.objectMapper = objectMapper;
        this.maxRetries = Math.max(0, Math.min(3, maxRetries));
        this.requestTimeout = Duration.ofSeconds(timeoutSeconds <= 0 ? 60 : timeoutSeconds);
        String effectiveBaseUrl = firstNonBlank(com.edushare.app.util.RuntimeEnv.get("DEEPSEEK_BASE_URL"), baseUrl);
        HttpClient httpClient = HttpClient.create().responseTimeout(this.requestTimeout);
        this.webClient = WebClient.builder()
                .baseUrl(effectiveBaseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .defaultHeader("Authorization", "Bearer " + this.apiKey)
                .codecs(c -> c.defaultCodecs().maxInMemorySize(4 * 1024 * 1024))
                .build();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return null;
    }

    @Override
    public NoteAnalysisResult analyze(String noteText, String courseName, String chapter) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("DEEPSEEK_API_KEY 未配置，无法使用真实 AI 分析");
        }
        if (noteText == null || noteText.isBlank()) {
            throw new IllegalArgumentException("笔记内容为空，无法分析");
        }

        String requestJson = buildRequest(noteText, courseName, chapter);
        String response = callWithRetry(requestJson);

        if (response == null || response.isBlank()) {
            throw new IllegalStateException("DeepSeek 返回空响应");
        }
        return parseResponse(response);
    }

    /** 学习问答：把上下文与历史消息拼成 messages 数组，调用同一 /chat/completions 端点。 */
    @Override
    public String chat(String contextText, List<String[]> history, String question) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("DEEPSEEK_API_KEY 未配置，无法使用 AI 问答");
        }
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("问题为空，无法回答");
        }
        String requestJson = buildChatRequest(contextText, history, question);
        String response = callWithRetry(requestJson);
        if (response == null || response.isBlank()) {
            throw new IllegalStateException("DeepSeek 返回空响应");
        }
        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull() || contentNode.asText().isBlank()) {
                throw new IllegalStateException("DeepSeek 问答响应缺少内容");
            }
            return contentNode.asText();
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("解析 DeepSeek 问答响应失败", e);
        }
    }

    /** 构造问答请求：system 给角色约束，可选上下文，历史消息，最后是当前问题。 */
    private String buildChatRequest(String contextText, List<String[]> history, String question) {
        try {
            var root = objectMapper.createObjectNode();
            root.put("model", modelName);
            root.put("stream", false);
            var messages = root.putArray("messages");
            var sys = messages.addObject();
            sys.put("role", "system");
            sys.put("content", "你是智学汇 App 的专属学习助手，能够看到并融合用户本人的资料、发布的笔记、点赞/收藏/浏览/掌握行为、评论、校园圈动态、课程与知识库内容。"
                    + "回答时优先引用上下文里给出的笔记标题与正文，直接围绕具体内容分析、总结、对比或追问，不要只回复“笔记#ID”等编号。"
                    + "可以结合用户的学校、认证信息、已加入课程、掌握状态与近期操作给出个性化建议；只在上下文明确提供时使用这些信息，绝不臆造。"
                    + "回答简洁、准确、有条理；不确定时明确说明，不要编造。"
                    + "分数与评价为辅助性质，不代表真实掌握程度或考试成绩。只回答学习相关问题。");
            if (contextText != null && !contextText.isBlank()) {
                var ctx = messages.addObject();
                ctx.put("role", "system");
                ctx.put("content", "【学习上下文】\n" + contextText);
            }
            if (history != null) {
                for (String[] turn : history) {
                    if (turn == null || turn.length < 2) continue;
                    var u = messages.addObject();
                    u.put("role", "user");
                    u.put("content", turn[0]);
                    var a = messages.addObject();
                    a.put("role", "assistant");
                    a.put("content", turn[1]);
                }
            }
            var usr = messages.addObject();
            usr.put("role", "user");
            usr.put("content", question);
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new IllegalStateException("构造 AI 问答请求失败", e);
        }
    }

    /** 有限退避重试：仅对网络/超时/5xx 等可恢复失败重试，业务错误（4xx/余额不足/参数错）不重试。 */
    private String callWithRetry(String requestJson) {
        RuntimeException last = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                return webClient.post()
                        .uri("/chat/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(requestJson)
                        .retrieve()
                        .onStatus(s -> s.value() == 429 || s.is5xxServerError(), resp ->
                                resp.bodyToMono(String.class).defaultIfEmpty("")
                                        .map(msg -> new IllegalStateException("DeepSeek 服务暂不可用: " + msg)))
                        .bodyToMono(String.class)
                        .block();
            } catch (RuntimeException e) {
                last = e;
                if (!isRetryable(e) || attempt == maxRetries) {
                    break;
                }
                try {
                    Thread.sleep(500L * (attempt + 1)); // 指数退避：0.5s / 1.0s
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        throw last != null ? last : new IllegalStateException("DeepSeek 调用失败");
    }

    /** 可重试判断：超时/连接/5xx/429；明确的用户错误与余额不足不重试。 */
    private boolean isRetryable(Throwable e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (msg.contains("Insufficient Balance") || msg.contains("余额不足")) {
            return false;
        }
        Throwable cur = e;
        while (cur != null) {
            String name = cur.getClass().getSimpleName();
            if (name.contains("Timeout") || name.contains("Connect") || name.contains("ResourceAccessException")) {
                return true;
            }
            cur = cur.getCause();
        }
        return msg.contains("服务暂不可用") || msg.contains("429")
                || msg.matches(".*\\b5\\d\\d\\b.*"); // 5xx 状态码
    }

    /** 构造 chat/completions 请求体：system 给契约与约束，user 给最小必要数据。 */
    private String buildRequest(String noteText, String courseName, String chapter) {
        StringBuilder user = new StringBuilder();
        user.append("【笔记文本】\n").append(noteText);
        if (courseName != null && !courseName.isBlank()) {
            user.append("\n【课程】").append(courseName);
        }
        if (chapter != null && !chapter.isBlank()) {
            user.append("\n【章节】").append(chapter);
        }

        String system = "你是课程笔记分析助手。请仅基于提供的笔记文本进行辅助分析。\n"
                + "要求：\n"
                + "1. 提取知识点，给出覆盖程度 coverage(0-100 的整数)、置信度 confidence(0-1 的小数)、原文证据。\n"
                + "2. 分析内容完整度 completeness/准确性 accuracy/逻辑结构 logic，各给出 0-100 的整数分数。\n"
                + "3. 识别疑似概念错误并给出原文证据与修改建议。\n"
                + "4. 输出严格 JSON，不要输出额外文字。\n"
                + "JSON 结构：{summary,completeness,accuracy,logic,"
                + "knowledgePoints:[{name,coverage,confidence,evidence}],"
                + "possibleErrors:[{content,reason,suggestion}],suggestions:[string]}。\n"
                + "严格类型约束：completeness/accuracy/logic/coverage 必须是 0-100 的整数数字（如 85），"
                + "不得输出中文描述或字符串；confidence 必须是 0-1 之间的小数（如 0.9）；"
                + "summary 为简短字符串。\n"
                + "约束：分数为辅助评价，不得表述为真实掌握程度或考试成绩；只分析笔记内容，不评价学生本人。";

        try {
            var root = objectMapper.createObjectNode();
            root.put("model", modelName);
            root.put("stream", false);
            var fmt = objectMapper.createObjectNode();
            fmt.put("type", "json_object");
            root.set("response_format", fmt);
            var messages = root.putArray("messages");
            var sys = messages.addObject();
            sys.put("role", "system");
            sys.put("content", system);
            var usr = messages.addObject();
            usr.put("role", "user");
            usr.put("content", user.toString());
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new IllegalStateException("构造 AI 请求失败", e);
        }
    }

    /** 解析 DeepSeek 响应：取 choices[0].message.content，按 JSON 契约校验与规范化。 */
    private NoteAnalysisResult parseResponse(String response) {
        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull()) {
                throw new IllegalStateException("DeepSeek 响应缺少 choices[0].message.content");
            }
            String content = contentNode.asText();
            if (content == null || content.isBlank()) {
                throw new IllegalStateException("DeepSeek 响应 content 为空");
            }
            JsonNode data = objectMapper.readTree(stripCodeFence(content));
            if (data == null || !data.isObject() || data.isEmpty()) {
                throw new IllegalStateException("DeepSeek 响应不是有效的 JSON 对象");
            }
            // 至少要有 summary 或某个评分字段，防止字段名不符时把全空报告当成功
            if (data.get("summary") == null && data.get("completeness") == null
                    && data.get("accuracy") == null && data.get("logic") == null
                    && data.get("knowledgePoints") == null) {
                throw new IllegalStateException("DeepSeek 响应缺少分析结果字段");
            }
            // 解析一次，供结果与用量统计共用
            NoteAnalysisResult result = toResult(data);
            // Token 用量：来自响应根节点的 usage，随 result_json 留痕（不改表）
            JsonNode usage = root.path("usage");
            if (usage.isObject()) {
                JsonNode pt = usage.get("prompt_tokens");
                JsonNode ct = usage.get("completion_tokens");
                JsonNode tt = usage.get("total_tokens");
                if (pt != null && pt.isNumber()) result.setPromptTokens(pt.asInt());
                if (ct != null && ct.isNumber()) result.setCompletionTokens(ct.asInt());
                if (tt != null && tt.isNumber()) result.setTotalTokens(tt.asInt());
            }
            return result;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("解析 DeepSeek 分析结果失败", e);
        }
    }

    /** 兼容模型偶尔把 JSON 包在 ```json ... ``` 代码块里的情况。 */
    private String stripCodeFence(String content) {
        String s = content.trim();
        if (s.startsWith("```")) {
            int first = s.indexOf('\n');
            if (first >= 0 && s.endsWith("```")) {
                s = s.substring(first + 1, s.length() - 3).trim();
            }
        }
        return s;
    }

    /** 映射到 DTO：分数裁剪到 0-100，列表判空，缺失字段给安全默认值。 */
    private NoteAnalysisResult toResult(JsonNode data) {
        NoteAnalysisResult r = new NoteAnalysisResult();
        r.setSummary(text(data, "summary"));
        r.setCompleteness(score(data, "completeness"));
        r.setAccuracy(score(data, "accuracy"));
        r.setLogic(score(data, "logic"));

        List<NoteAnalysisResult.KnowledgePointResult> kps = new ArrayList<>();
        JsonNode kpArr = data.path("knowledgePoints");
        if (kpArr.isArray()) {
            for (JsonNode n : kpArr) {
                NoteAnalysisResult.KnowledgePointResult kp = new NoteAnalysisResult.KnowledgePointResult();
                kp.setName(text(n, "name"));
                kp.setCoverage(score(n, "coverage"));
                kp.setConfidence(confidence(n, "confidence"));
                kp.setEvidence(text(n, "evidence"));
                kps.add(kp);
            }
        }
        r.setKnowledgePoints(kps);

        List<NoteAnalysisResult.PossibleError> errs = new ArrayList<>();
        JsonNode errArr = data.path("possibleErrors");
        if (errArr.isArray()) {
            for (JsonNode n : errArr) {
                NoteAnalysisResult.PossibleError e = new NoteAnalysisResult.PossibleError();
                e.setContent(text(n, "content"));
                e.setReason(text(n, "reason"));
                e.setSuggestion(text(n, "suggestion"));
                errs.add(e);
            }
        }
        r.setPossibleErrors(errs);

        List<String> suggestions = new ArrayList<>();
        JsonNode sugArr = data.path("suggestions");
        if (sugArr.isArray()) {
            for (JsonNode n : sugArr) {
                if (!n.isNull()) {
                    suggestions.add(n.asText());
                }
            }
        }
        r.setSuggestions(suggestions);

        r.setAnalyzedAt(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        r.setModelName(modelName);
        r.setModelVersion(modelVersion);
        return r;
    }

    private String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }

    private Integer score(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        int value;
        if (v.isNumber()) {
            value = v.asInt();
        } else if (v.isTextual()) {
            // 模型偶尔返回 "85" 这类字符串数字，容错解析
            try {
                value = (int) Math.round(Double.parseDouble(v.asText().trim()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        } else {
            return null;
        }
        return Math.max(0, Math.min(100, value));
    }

    /** 置信度：兼容 0-1 小数与 0-100 整数两种量级，统一收敛到 0-1。 */
    private Double confidence(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        double value;
        if (v.isNumber()) {
            value = v.asDouble();
        } else if (v.isTextual()) {
            try {
                value = Double.parseDouble(v.asText().trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        } else {
            return null;
        }
        if (value > 1.0) {
            value = value / 100.0; // 模型给了 0-100 量级
        }
        return clamp01(value);
    }

    private double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    @Override public String modelName() { return modelName; }
    @Override public String modelVersion() { return modelVersion; }
}
