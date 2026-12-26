package com.edushare.app.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 读取 B 端运行时环境变量：优先进程 env，其次读取 EDUSHARE_B_ENV_FILE
 * （默认 /opt/edushare/b-server.env）挂载文件。
 * 使 Docker/1panel 中通过 --env-file 注入的 DEEPSEEK_API_KEY 对管理端状态查询与预审核生效。
 */
public final class RuntimeEnv {
    private RuntimeEnv() {}

    public static String get(String key) {
        String v = System.getenv(key);
        if (v != null && !v.trim().isEmpty()) return v.trim();
        Path path = envPath();
        if (!Files.isRegularFile(path)) return null;
        return readEnvFile(path).get(key);
    }

    public static Path envPath() {
        String configured = System.getenv("EDUSHARE_B_ENV_FILE");
        if (configured == null || configured.isBlank()) {
            configured = System.getProperty("EDUSHARE_B_ENV_FILE", "/opt/edushare/b-server.env");
        }
        return Paths.get(configured).toAbsolutePath().normalize();
    }

    private static Map<String, String> readEnvFile(Path path) {
        Map<String, String> vars = new LinkedHashMap<>();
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
        } catch (IOException ignored) {
            // 文件不可读时视为未配置，由调用方回退到 application.yml
        }
        return vars;
    }
}
