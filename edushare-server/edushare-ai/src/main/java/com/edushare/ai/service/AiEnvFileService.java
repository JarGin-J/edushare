package com.edushare.ai.service;

import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * C 端 AI 环境变量文件管理（仅管理员）。
 *
 * 通过 EDUSHARE_C_ENV_FILE 指定容器/宿主机挂载的 env 文件路径；
 * 未配置时默认 /opt/edushare/c-server.env（Docker/1panel 应把宿主机 env 文件挂载到该路径）。
 * 写入采用原子替换（临时文件 + MOVE_REPLACE_EXISTING），仅更新白名单变量，不回显明文。
 * 注意：Java 进程无法修改自身 env；保存后需由部署平台重启 C 端容器使新 env 生效。
 */
@Service
public class AiEnvFileService {

    private static final String ENV_FILE_PROPERTY = "EDUSHARE_C_ENV_FILE";
    private static final String DEFAULT_ENV_FILE = "/opt/edushare/c-server.env";

    private static final String KEY_API = "DEEPSEEK_API_KEY";
    private static final String KEY_BASE = "DEEPSEEK_BASE_URL";
    private static final String KEY_MODEL = "AI_MODEL_NAME";
    private static final String KEY_PROVIDER = "AI_PROVIDER";

    public static class EnvStatus {
        private String envFile;
        private boolean fileExists;
        private boolean envConfigured;
        private String apiKeyMasked;
        private String baseUrl;
        private String modelName;
        private String provider;
        private boolean restartRequired;
        private String restartMessage;
        public boolean isRestartRequired() { return restartRequired; }
        public void setRestartRequired(boolean restartRequired) { this.restartRequired = restartRequired; }
        public String getRestartMessage() { return restartMessage; }
        public void setRestartMessage(String restartMessage) { this.restartMessage = restartMessage; }
        public String getEnvFile() { return envFile; }
        public void setEnvFile(String envFile) { this.envFile = envFile; }
        public boolean isFileExists() { return fileExists; }
        public void setFileExists(boolean fileExists) { this.fileExists = fileExists; }
        public boolean isEnvConfigured() { return envConfigured; }
        public void setEnvConfigured(boolean envConfigured) { this.envConfigured = envConfigured; }
        public String getApiKeyMasked() { return apiKeyMasked; }
        public void setApiKeyMasked(String apiKeyMasked) { this.apiKeyMasked = apiKeyMasked; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public String getModelName() { return modelName; }
        public void setModelName(String modelName) { this.modelName = modelName; }
        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
    }

    public static class EnvUpdateRequest {
        private String apiKey;
        private String baseUrl;
        private String modelName;
        private String provider;
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public String getModelName() { return modelName; }
        public void setModelName(String modelName) { this.modelName = modelName; }
        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
    }

    public Path envPath() {
        String configured = System.getenv(ENV_FILE_PROPERTY);
        if (configured == null || configured.isBlank()) {
            configured = System.getProperty(ENV_FILE_PROPERTY, DEFAULT_ENV_FILE);
        }
        return Paths.get(configured).toAbsolutePath().normalize();
    }

    public EnvStatus status() {
        Path path = envPath();
        Map<String, String> fileVars = readEnvFile(path);
        String apiKey = firstNonBlank(fileVars.get(KEY_API), System.getenv(KEY_API));
        EnvStatus st = new EnvStatus();
        st.setEnvFile(path.toString());
        st.setFileExists(Files.isRegularFile(path));
        st.setEnvConfigured(apiKey != null && !apiKey.isBlank());
        st.setApiKeyMasked(mask(apiKey));
        st.setBaseUrl(firstNonBlank(fileVars.get(KEY_BASE), System.getenv(KEY_BASE), "https://api.deepseek.com"));
        st.setModelName(firstNonBlank(fileVars.get(KEY_MODEL), System.getenv(KEY_MODEL), "deepseek-flash"));
        st.setProvider(firstNonBlank(fileVars.get(KEY_PROVIDER), System.getenv(KEY_PROVIDER), "deepseek"));
        return st;
    }

    /** 仅更新非空字段；apiKey 留空表示保持原值。返回脱敏状态，绝不返回明文。 */
    public EnvStatus update(EnvUpdateRequest req) {
        if (req == null) throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        if (req.getProvider() != null && !req.getProvider().isBlank()
                && !"deepseek".equalsIgnoreCase(req.getProvider().trim())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅支持 deepseek 服务商");
        }
        Path path = envPath();
        Map<String, String> vars = readEnvFile(path);
        if (hasText(req.getApiKey())) vars.put(KEY_API, safeValue(req.getApiKey(), KEY_API));
        if (hasText(req.getBaseUrl())) vars.put(KEY_BASE, safeValue(req.getBaseUrl(), KEY_BASE));
        if (hasText(req.getModelName())) vars.put(KEY_MODEL, safeValue(req.getModelName(), KEY_MODEL));
        if (hasText(req.getProvider())) vars.put(KEY_PROVIDER, safeValue(req.getProvider(), KEY_PROVIDER));
        if (!vars.containsKey(KEY_API) || !hasText(vars.get(KEY_API))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "DEEPSEEK_API_KEY 不能为空");
        }
        // 保留其它原有环境变量行，仅覆盖白名单键
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> e : vars.entrySet()) {
            out.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        }
        writeAtomic(path, out.toString());
        EnvStatus st = status();
        st.setRestartRequired(true);
        String hook = System.getenv("EDUSHARE_C_RESTART_COMMAND");
        if (hook != null && !hook.trim().isEmpty()) {
            try {
                // 由部署方配置延迟重启命令（如 1panel/docker compose 重建容器）；不记录命令输出中的任何密钥
                new ProcessBuilder("bash", "-lc", hook)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .start();
                st.setRestartMessage("已触发部署重启钩子，请稍候确认 C 端服务恢复");
            } catch (Exception e) {
                st.setRestartMessage("重启钩子启动失败，请手动在 1panel 重启 C 端容器：" + e.getClass().getSimpleName());
            }
        } else {
            st.setRestartMessage("已写入 env 文件；请在 1panel 重新创建/重启 C 端容器使新 env 生效（Java 进程无法自行更换环境变量）");
        }
        return st;
    }

    private Map<String, String> readEnvFile(Path path) {
        Map<String, String> vars = new LinkedHashMap<>();
        if (!Files.isRegularFile(path)) return vars;
        try {
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                int idx = s.indexOf('=');
                if (idx <= 0) continue;
                String k = s.substring(0, idx).trim();
                String v = s.substring(idx + 1).trim();
                if ((v.startsWith("\"") && v.endsWith("\"")) || (v.startsWith("'") && v.endsWith("'"))) {
                    v = v.substring(1, v.length() - 1);
                }
                vars.put(k, v);
            }
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "读取 env 文件失败：" + e.getMessage());
        }
        return vars;
    }

    private void writeAtomic(Path path, String content) {
        try {
            Path parent = path.getParent();
            if (parent != null) Files.createDirectories(parent);
            Path tmp = Files.createTempFile(parent == null ? Paths.get(".") : parent, "edushare-env-", ".tmp");
            Files.write(tmp, content.getBytes(StandardCharsets.UTF_8), StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            try {
                Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "写入 env 文件失败：" + e.getMessage());
        }
    }

    private static String safeValue(String raw, String key) {
        if (raw == null) return null;
        String v = raw.trim();
        if (v.contains("\r") || v.contains("\n") || v.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, key + " 不能包含换行且不能为空");
        }
        return v;
    }

    private static boolean hasText(String s) { return s != null && !s.trim().isEmpty(); }

    private static String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String v : values) if (hasText(v)) return v.trim();
        return null;
    }

    private static String mask(String key) {
        if (!hasText(key)) return "";
        String k = key.trim();
        return k.length() <= 10 ? "****" : k.substring(0, 6) + "****" + k.substring(k.length() - 4);
    }
}
