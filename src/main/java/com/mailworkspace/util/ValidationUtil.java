package com.mailworkspace.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class ValidationUtil {
    public static final int MIN_PASSWORD_LENGTH = 8;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern EMAIL_LIST_DELIMITER = Pattern.compile("[,;\\s]+");
    public static final DateTimeFormatter DISPLAY_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ValidationUtil() {
    }

    public static String normalizeEmail(String email) {
        if (email == null) {
            return "";
        }
        return email.trim().toLowerCase();
    }

    public static boolean isValidEmailSyntax(String email) {
        if (email == null) {
            return false;
        }
        return EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static List<String> parseEmailList(String raw) {
        List<String> result = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return result;
        }
        Set<String> uniqueEmails = new LinkedHashSet<>();
        String[] tokens = EMAIL_LIST_DELIMITER.split(raw.trim());
        for (String token : tokens) {
            String normalized = normalizeEmail(token);
            if (!normalized.isEmpty()) {
                uniqueEmails.add(normalized);
            }
        }
        result.addAll(uniqueEmails);
        return result;
    }

    public static boolean isValidNewPassword(String password) {
        return password != null && password.trim().length() >= MIN_PASSWORD_LENGTH;
    }

    public static String extractDomain(String email) {
        if (email != null && email.contains("@")) {
            return email.substring(email.indexOf('@') + 1).trim();
        }
        return "localhost";
    }

    public static String formatTime(LocalDateTime time) {
        if (time == null) {
            return "";
        }
        return time.format(DISPLAY_TIME_FORMATTER);
    }

    public static String encodeSingleLine(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n");
    }

    public static String decodeSingleLine(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                char next = text.charAt(i + 1);
                if (next == 'n') {
                    out.append('\n');
                    i++;
                    continue;
                } else if (next == '\\') {
                    out.append('\\');
                    i++;
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }
}
