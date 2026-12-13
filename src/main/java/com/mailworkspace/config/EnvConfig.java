package com.mailworkspace.config;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class EnvConfig {
    private static final Map<String, String> DOT_ENV = new HashMap<>();

    static {
        File[] candidates = { new File(".env"), new File("mail-workspace/.env"), new File("../.env") };
        File found = null;
        for (File f : candidates) {
            if (f.exists() && f.isFile()) { found = f; break; }
        }
        if (found != null) {
            loadDotEnv(found);
            System.out.println("[EnvConfig] Đã nạp: " + found.getAbsolutePath());
        } else {
            System.err.println("[EnvConfig] KHÔNG tìm thấy tệp .env tại: " + new File(".").getAbsolutePath());
        }
    }

    private EnvConfig() {
    }

    private static void loadDotEnv(File envFile) {
        if (!envFile.exists() || !envFile.isFile()) {
            return;
        }
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(envFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int eqIdx = trimmed.indexOf('=');
                if (eqIdx <= 0) {
                    continue;
                }
                String key = trimmed.substring(0, eqIdx).trim();
                String val = trimmed.substring(eqIdx + 1).trim();
                if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                    val = val.substring(1, val.length() - 1);
                }
                DOT_ENV.put(key, val);
            }
        } catch (Exception e) {
            System.err.println("[EnvConfig] Cảnh báo đọc tệp .env: " + e.getMessage());
        }
    }

    public static String get(String key, String defaultValue) {
        String sysVal = System.getenv(key);
        if (sysVal != null && !sysVal.isBlank()) {
            return sysVal.trim();
        }
        String fileVal = DOT_ENV.get(key);
        if (fileVal != null && !fileVal.isBlank()) {
            return fileVal.trim();
        }
        return defaultValue;
    }

    public static int getInt(String key, int defaultValue) {
        String raw = get(key, "");
        if (raw.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}