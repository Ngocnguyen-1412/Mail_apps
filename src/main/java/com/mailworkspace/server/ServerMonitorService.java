package com.mailworkspace.server;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import com.mailworkspace.util.ValidationUtil;

/**
 * Trung tâm giám sát thời gian thực cho Mail Server:
 * - Theo dõi phiên người dùng trực tuyến (Passive TTL 15s + AUTH_LOGOUT tức thì).
 * - Lưu trữ ring-buffer log có cấu trúc phục vụ bảng Log trên MailServerGUI.
 * - Hỗ trợ xuất log ra tệp CSV UTF-8 (có BOM cho Excel).
 */
public final class ServerMonitorService {
    public static final long ONLINE_TTL_MS = 15_000L;
    public static final int MAX_LOG_ENTRIES = 2000;
    private static final DateTimeFormatter LOG_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final ServerMonitorService INSTANCE = new ServerMonitorService();

    private final ConcurrentHashMap<String, OnlineSession> onlineSessions = new ConcurrentHashMap<>();
    private final List<ServerLogEntry> logBuffer = new ArrayList<>();
    private final AtomicLong logVersion = new AtomicLong(0);

    private ServerMonitorService() {
    }

    public static ServerMonitorService getInstance() {
        return INSTANCE;
    }

    // ==================== ONLINE SESSION TRACKING ====================

    public void recordActivity(String email, String protocol, String remoteIp) {
        String normalized = ValidationUtil.normalizeEmail(email);
        if (normalized.isEmpty()) {
            return;
        }
        String proto = (protocol == null || protocol.isBlank()) ? "IMAP" : protocol.toUpperCase(Locale.ROOT);
        String ip = (remoteIp == null || remoteIp.isBlank()) ? "-" : remoteIp;
        onlineSessions.put(normalized, new OnlineSession(normalized, proto, ip, System.currentTimeMillis()));
    }

    public void markOffline(String email) {
        String normalized = ValidationUtil.normalizeEmail(email);
        if (!normalized.isEmpty()) {
            onlineSessions.remove(normalized);
        }
    }

    public void clearOnlineSessions() {
        onlineSessions.clear();
    }

    public boolean isOnline(String email) {
        String normalized = ValidationUtil.normalizeEmail(email);
        if (normalized.isEmpty()) {
            return false;
        }
        OnlineSession session = onlineSessions.get(normalized);
        if (session == null) {
            return false;
        }
        if (System.currentTimeMillis() - session.lastSeenMillis > ONLINE_TTL_MS) {
            onlineSessions.remove(normalized, session);
            return false;
        }
        return true;
    }

    public OnlineSession getActiveSession(String email) {
        String normalized = ValidationUtil.normalizeEmail(email);
        OnlineSession session = onlineSessions.get(normalized);
        if (session == null) {
            return null;
        }
        if (System.currentTimeMillis() - session.lastSeenMillis > ONLINE_TTL_MS) {
            onlineSessions.remove(normalized, session);
            return null;
        }
        return session;
    }

    public int getOnlineCount() {
        long now = System.currentTimeMillis();
        onlineSessions.entrySet().removeIf(e -> now - e.getValue().lastSeenMillis > ONLINE_TTL_MS);
        return onlineSessions.size();
    }

    public Map<String, OnlineSession> getOnlineSessionsSnapshot() {
        long now = System.currentTimeMillis();
        onlineSessions.entrySet().removeIf(e -> now - e.getValue().lastSeenMillis > ONLINE_TTL_MS);
        return Collections.unmodifiableMap(new ConcurrentHashMap<>(onlineSessions));
    }

    // ==================== STRUCTURED LOG BUFFER ====================

    public void log(String level, String service, String actor, String message) {
        String safeLevel = (level == null || level.isBlank()) ? "INFO" : level.toUpperCase(Locale.ROOT);
        String safeService = (service == null || service.isBlank()) ? "SYSTEM" : service.toUpperCase(Locale.ROOT);
        String safeActor = (actor == null || actor.isBlank()) ? "-" : actor.trim();
        String safeMsg = (message == null) ? "" : message.trim();
        if (safeMsg.isEmpty()) {
            return;
        }

        ServerLogEntry entry = new ServerLogEntry(
                LocalDateTime.now().format(LOG_TIME_FMT),
                safeLevel,
                safeService,
                safeActor,
                safeMsg
        );

        synchronized (logBuffer) {
            if (logBuffer.size() >= MAX_LOG_ENTRIES) {
                logBuffer.remove(0);
            }
            logBuffer.add(entry);
        }
        logVersion.incrementAndGet();
    }

    public void logInfo(String service, String actor, String message) {
        log("INFO", service, actor, message);
    }

    public void logWarn(String service, String actor, String message) {
        log("WARN", service, actor, message);
    }

    public void logError(String service, String actor, String message) {
        log("ERROR", service, actor, message);
    }

    /**
     * Phân loại tự động dòng log đến từ System.out / System.err để không bỏ sót nhật ký hệ thống.
     */
    public void ingestConsoleLine(String rawLine, boolean isErr) {
        if (rawLine == null) {
            return;
        }
        String line = rawLine.trim();
        if (line.isEmpty()) {
            return;
        }
        String upper = line.toUpperCase(Locale.ROOT);
        String service = "SYSTEM";
        if (upper.contains("[SMTP")) {
            service = "SMTP";
        } else if (upper.contains("[IMAP")) {
            service = "IMAP";
        } else if (upper.contains("[POP3")) {
            service = "POP3";
        } else if (upper.contains("[POSTGRES") || upper.contains("HIKARI") || upper.contains("REPOSITORY")) {
            service = "DB";
        }

        String level = isErr ? "ERROR" : "INFO";
        if (!isErr && (upper.contains("CẢNH BÁO") || upper.contains("WARN"))) {
            level = "WARN";
        }
        log(level, service, "-", line);
    }

    public List<ServerLogEntry> getLogsSnapshot() {
        synchronized (logBuffer) {
            return new ArrayList<>(logBuffer);
        }
    }

    public long getLogVersion() {
        return logVersion.get();
    }

    public void clearLogs() {
        synchronized (logBuffer) {
            logBuffer.clear();
        }
        logVersion.incrementAndGet();
    }

    public void exportLogsToCsv(File destination, List<ServerLogEntry> entries) throws IOException {
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(destination), StandardCharsets.UTF_8))) {
            // UTF-8 BOM để Microsoft Excel hiển thị đúng tiếng Việt
            bw.write('\uFEFF');
            bw.write("Thoi_Gian,Muc_Do,Dich_Vu,Tai_Khoan_IP,Noi_Dung");
            bw.newLine();
            for (ServerLogEntry e : entries) {
                bw.write(csvEscape(e.timestamp));
                bw.write(',');
                bw.write(csvEscape(e.level));
                bw.write(',');
                bw.write(csvEscape(e.service));
                bw.write(',');
                bw.write(csvEscape(e.actor));
                bw.write(',');
                bw.write(csvEscape(e.message));
                bw.newLine();
            }
        }
    }

    private String csvEscape(String value) {
        if (value == null) {
            return "\"\"";
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    // ==================== DATA MODELS ====================

    public static final class OnlineSession {
        public final String email;
        public final String protocol;
        public final String remoteIp;
        public final long lastSeenMillis;

        public OnlineSession(String email, String protocol, String remoteIp, long lastSeenMillis) {
            this.email = email;
            this.protocol = protocol;
            this.remoteIp = remoteIp;
            this.lastSeenMillis = lastSeenMillis;
        }
    }

    public static final class ServerLogEntry {
        public final String timestamp;
        public final String level;
        public final String service;
        public final String actor;
        public final String message;

        public ServerLogEntry(String timestamp, String level, String service, String actor, String message) {
            this.timestamp = timestamp;
            this.level = level;
            this.service = service;
            this.actor = actor;
            this.message = message;
        }
    }
}