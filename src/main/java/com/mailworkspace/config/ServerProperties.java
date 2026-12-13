package com.mailworkspace.config;

/**
 * Cấu hình địa chỉ IP, các cổng TCP/IP và tham số vận hành đọc từ biến môi trường (.env).
 */
public final class ServerProperties {
    public static final String DEFAULT_SERVER_HOST = EnvConfig.get("SERVER_HOST", "127.0.0.1");
    public static final int SMTP_PORT = EnvConfig.getInt("SMTP_PORT", 2525);
    public static final int IMAP_WORKSPACE_PORT = EnvConfig.getInt("IMAP_PORT", 1143);
    public static final int POP3_PORT = EnvConfig.getInt("POP3_PORT", 1110);

    public static final String GMAIL_SMTP_HOST = EnvConfig.get("GMAIL_SMTP_HOST", "smtp.gmail.com");
    public static final int GMAIL_SMTP_TLS_PORT = EnvConfig.getInt("GMAIL_SMTP_TLS_PORT", 587);

    public static final int SOCKET_CONNECT_TIMEOUT_MS = EnvConfig.getInt("SOCKET_CONNECT_TIMEOUT_MS", 8000);
    public static final int SOCKET_READ_TIMEOUT_MS = EnvConfig.getInt("SOCKET_READ_TIMEOUT_MS", 30000);
    public static final int SERVER_THREAD_POOL_SIZE = EnvConfig.getInt("SERVER_THREAD_POOL_SIZE", 32);

    public static final String SAMPLE_USER_PASSWORD = EnvConfig.get("SAMPLE_USER_PASSWORD", "12345678");

    private ServerProperties() {
    }
}