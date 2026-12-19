package com.mailworkspace.config;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;

public final class DatabaseConfig {
    private static volatile HikariDataSource dataSource;

    private DatabaseConfig() {
    }

    public static synchronized void initialize() {
        if (dataSource != null && !dataSource.isClosed()) {
            return;
        }

        String dbHost = EnvConfig.get("DB_HOST", "127.0.0.1");
        int dbPort = EnvConfig.getInt("DB_PORT", 5432);
        String dbName = EnvConfig.get("DB_NAME", "mail_workspace_db");
        String defaultUrl = "jdbc:postgresql://" + dbHost + ":" + dbPort + "/" + dbName;

        String jdbcUrl = EnvConfig.get("DB_URL", defaultUrl);
        String username = EnvConfig.get("DB_USER", "postgres");
        String password = EnvConfig.get("DB_PASSWORD", "postgres");

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setDriverClassName("org.postgresql.Driver");
        config.setMaximumPoolSize(EnvConfig.getInt("DB_POOL_MAX_SIZE", 15));
        config.setMinimumIdle(EnvConfig.getInt("DB_POOL_MIN_IDLE", 3));
        config.setConnectionTimeout(10000);
        config.setIdleTimeout(300000);
        config.setMaxLifetime(1200000);
        config.setPoolName("MailWorkspace-HikariPool");

        dataSource = new HikariDataSource(config);
    }

    public static Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            initialize();
        }
        return dataSource.getConnection();
    }

    public static int[] getPoolStats() {
    HikariDataSource ds = dataSource;
    if (ds == null || ds.isClosed()) {
        return new int[]{0, 0, 0};
    }
    HikariPoolMXBean mx = ds.getHikariPoolMXBean();
    if (mx == null) {
        return new int[]{0, 0, 0};
    }
    return new int[]{mx.getActiveConnections(), mx.getIdleConnections(), mx.getTotalConnections()};
    }

    public static void initDatabaseSchema() throws SQLException {
        String safeDefaultHost = ServerProperties.DEFAULT_SERVER_HOST.replace("'", "''");
        int safeDefaultSmtpPort = ServerProperties.SMTP_PORT;

        String[] ddlStatements = new String[]{
                """
                CREATE TABLE IF NOT EXISTS users (
                    user_id SERIAL PRIMARY KEY,
                    email VARCHAR(150) UNIQUE NOT NULL,
                    password_hash VARCHAR(255) NOT NULL,
                    display_name VARCHAR(100),
                    real_gmail_address VARCHAR(150),
                    gmail_app_password VARCHAR(64),
                    is_gmail_linked BOOLEAN DEFAULT FALSE,
                    receive_protocol VARCHAR(10) DEFAULT 'IMAP',
                    tcp_server_host VARCHAR(100) DEFAULT '%s',
                    smtp_server_port INT DEFAULT %d,
                    email_signature TEXT DEFAULT '',
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    last_login TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """.formatted(safeDefaultHost, safeDefaultSmtpPort),
                "ALTER TABLE users ADD COLUMN IF NOT EXISTS email_signature TEXT DEFAULT ''",
                """
                CREATE TABLE IF NOT EXISTS emails (
                    email_id SERIAL PRIMARY KEY,
                    sender_email VARCHAR(150) NOT NULL,
                    recipient_email VARCHAR(150) NOT NULL,
                    subject VARCHAR(255) NOT NULL,
                    body TEXT NOT NULL,
                    send_method VARCHAR(30) DEFAULT 'LOCAL_TCP',
                    is_read BOOLEAN DEFAULT FALSE,
                    is_starred BOOLEAN DEFAULT FALSE,
                    is_deleted_by_sender BOOLEAN DEFAULT FALSE,
                    is_deleted_by_recipient BOOLEAN DEFAULT FALSE,
                    has_attachment BOOLEAN DEFAULT FALSE,
                    attachment_summary VARCHAR(255) DEFAULT '',
                    batch_id VARCHAR(64) DEFAULT '',
                    sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """,
                "ALTER TABLE emails ADD COLUMN IF NOT EXISTS batch_id VARCHAR(64) DEFAULT ''",
                """
                CREATE TABLE IF NOT EXISTS attachments (
                    attachment_id SERIAL PRIMARY KEY,
                    email_id INT NOT NULL REFERENCES emails(email_id) ON DELETE CASCADE,
                    file_name VARCHAR(255) NOT NULL,
                    file_type VARCHAR(100),
                    file_size BIGINT NOT NULL,
                    base64_data TEXT NOT NULL,
                    uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS chat_messages (
                    message_id SERIAL PRIMARY KEY,
                    sender_email VARCHAR(150) NOT NULL,
                    receiver_email VARCHAR(150) NOT NULL,
                    message_text TEXT NOT NULL,
                    is_read BOOLEAN DEFAULT FALSE,
                    sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS chat_groups (
                    group_id SERIAL PRIMARY KEY,
                    group_name VARCHAR(120) NOT NULL,
                    created_by VARCHAR(150) NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS chat_group_members (
                    group_id INT NOT NULL REFERENCES chat_groups(group_id) ON DELETE CASCADE,
                    member_email VARCHAR(150) NOT NULL,
                    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    PRIMARY KEY (group_id, member_email)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS chat_group_messages (
                    message_id SERIAL PRIMARY KEY,
                    group_id INT NOT NULL REFERENCES chat_groups(group_id) ON DELETE CASCADE,
                    sender_email VARCHAR(150) NOT NULL,
                    message_text TEXT NOT NULL,
                    sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_emails_recipient ON emails(recipient_email, is_deleted_by_recipient, sent_at DESC)",
                "CREATE INDEX IF NOT EXISTS idx_emails_sender ON emails(sender_email, is_deleted_by_sender, sent_at DESC)",
                "CREATE INDEX IF NOT EXISTS idx_emails_sender_batch ON emails(sender_email, batch_id)",
                "CREATE INDEX IF NOT EXISTS idx_attachments_email ON attachments(email_id)",
                "CREATE INDEX IF NOT EXISTS idx_chat_participants ON chat_messages(sender_email, receiver_email, sent_at ASC)",
                "CREATE INDEX IF NOT EXISTS idx_chat_groups_creator ON chat_groups(created_by)",
                "CREATE INDEX IF NOT EXISTS idx_chat_group_members_email ON chat_group_members(member_email, group_id)",
                "CREATE INDEX IF NOT EXISTS idx_chat_group_messages_group ON chat_group_messages(group_id, sent_at ASC, message_id ASC)"
        };

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            for (String ddl : ddlStatements) {
                stmt.execute(ddl);
            }
        }
    }

    public static synchronized void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}