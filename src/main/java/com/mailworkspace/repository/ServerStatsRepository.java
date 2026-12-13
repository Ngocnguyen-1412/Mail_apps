package com.mailworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mailworkspace.config.DatabaseConfig;

/**
 * Tầng truy vấn tổng hợp thống kê cho Dashboard giám sát trên MailServerGUI.
 * Sử dụng hoàn toàn các bảng sẵn có (users, emails, attachments, chat_messages), không sửa schema DB.
 */
public class ServerStatsRepository {
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("dd/MM");

    public SystemOverviewStats fetchOverviewStats() throws SQLException {
        SystemOverviewStats stats = new SystemOverviewStats();
        try (Connection conn = DatabaseConfig.getConnection()) {
            // 1. Thống kê tài khoản
            String userSql = """
                    SELECT
                        COUNT(*) AS total_users,
                        COUNT(*) FILTER (WHERE is_gmail_linked = TRUE) AS gmail_linked_users
                    FROM users
                    """;
            try (PreparedStatement ps = conn.prepareStatement(userSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    stats.totalUsers = rs.getInt("total_users");
                    stats.gmailLinkedUsers = rs.getInt("gmail_linked_users");
                }
            }

            // 2. Thống kê Email
            String emailSql = """
                    SELECT
                        COUNT(*) AS total_emails,
                        COUNT(*) FILTER (WHERE sent_at::date = CURRENT_DATE) AS emails_today,
                        COUNT(*) FILTER (WHERE is_read = FALSE AND is_deleted_by_recipient = FALSE) AS unread_emails,
                        COUNT(*) FILTER (WHERE send_method = 'LOCAL_TCP') AS local_tcp_emails,
                        COUNT(*) FILTER (WHERE send_method = 'GMAIL_TLS_587') AS gmail_tls_emails,
                        COUNT(*) FILTER (WHERE has_attachment = TRUE) AS attachment_emails
                    FROM emails
                    """;
            try (PreparedStatement ps = conn.prepareStatement(emailSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    stats.totalEmails = rs.getInt("total_emails");
                    stats.emailsToday = rs.getInt("emails_today");
                    stats.unreadEmails = rs.getInt("unread_emails");
                    stats.localTcpEmails = rs.getInt("local_tcp_emails");
                    stats.gmailTlsEmails = rs.getInt("gmail_tls_emails");
                    stats.emailsWithAttachments = rs.getInt("attachment_emails");
                }
            }

            // 3. Dung lượng tệp đính kèm
            String attSql = "SELECT COALESCE(SUM(file_size), 0) AS total_bytes, COUNT(*) AS total_files FROM attachments";
            try (PreparedStatement ps = conn.prepareStatement(attSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    stats.totalAttachmentBytes = rs.getLong("total_bytes");
                    stats.totalAttachmentFiles = rs.getInt("total_files");
                }
            }

            // 4. Tổng số tin nhắn Chat
            String chatSql = "SELECT COUNT(*) AS total_chats FROM chat_messages";
            try (PreparedStatement ps = conn.prepareStatement(chatSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    stats.totalChatMessages = rs.getInt("total_chats");
                }
            }
        }
        return stats;
    }

    public List<UserMonitorRow> fetchAllUserRows() throws SQLException {
        String sql = """
                SELECT
                    u.email,
                    u.display_name,
                    u.receive_protocol,
                    u.is_gmail_linked,
                    u.last_login,
                    (SELECT COUNT(*) FROM emails e WHERE e.sender_email = u.email) AS sent_count,
                    (SELECT COUNT(*) FROM emails e WHERE e.recipient_email = u.email) AS received_count
                FROM users u
                ORDER BY u.last_login DESC NULLS LAST, u.email ASC
                """;
        List<UserMonitorRow> rows = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UserMonitorRow row = new UserMonitorRow();
                row.email = rs.getString("email");
                row.displayName = rs.getString("display_name");
                row.receiveProtocol = rs.getString("receive_protocol");
                row.gmailLinked = rs.getBoolean("is_gmail_linked");
                Timestamp ts = rs.getTimestamp("last_login");
                row.lastLogin = (ts != null) ? ts.toLocalDateTime() : null;
                row.sentCount = rs.getInt("sent_count");
                row.receivedCount = rs.getInt("received_count");
                rows.add(row);
            }
        }
        return rows;
    }

    public List<DailyEmailStat> fetchLast7DaysEmailStats() throws SQLException {
        Map<LocalDate, DailyEmailStat> map = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            map.put(d, new DailyEmailStat(d.format(DAY_FMT), 0, 0));
        }

        String sql = """
                SELECT
                    sent_at::date AS mail_day,
                    COUNT(*) FILTER (WHERE send_method = 'LOCAL_TCP') AS local_cnt,
                    COUNT(*) FILTER (WHERE send_method = 'GMAIL_TLS_587') AS gmail_cnt
                FROM emails
                WHERE sent_at >= CURRENT_DATE - INTERVAL '6 days'
                GROUP BY sent_at::date
                ORDER BY mail_day ASC
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                java.sql.Date sqlDate = rs.getDate("mail_day");
                if (sqlDate != null) {
                    LocalDate d = sqlDate.toLocalDate();
                    DailyEmailStat stat = map.get(d);
                    if (stat != null) {
                        stat.localCount = rs.getInt("local_cnt");
                        stat.gmailCount = rs.getInt("gmail_cnt");
                    }
                }
            }
        }
        return new ArrayList<>(map.values());
    }

    public List<TopUserStat> fetchTopActiveUsers(int limit) throws SQLException {
        String sql = """
                SELECT
                    u.email,
                    (SELECT COUNT(*) FROM emails e WHERE e.sender_email = u.email) AS sent_cnt,
                    (SELECT COUNT(*) FROM emails e WHERE e.recipient_email = u.email) AS recv_cnt
                FROM users u
                ORDER BY (
                    (SELECT COUNT(*) FROM emails e WHERE e.sender_email = u.email)
                    + (SELECT COUNT(*) FROM emails e WHERE e.recipient_email = u.email)
                ) DESC, u.email ASC
                LIMIT ?
                """;
        List<TopUserStat> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TopUserStat t = new TopUserStat();
                    t.email = rs.getString("email");
                    t.sentCount = rs.getInt("sent_cnt");
                    t.receivedCount = rs.getInt("recv_cnt");
                    t.totalCount = t.sentCount + t.receivedCount;
                    list.add(t);
                }
            }
        }
        return list;
    }

    // ==================== DTO MODELS ====================

    public static final class SystemOverviewStats {
        public int totalUsers;
        public int gmailLinkedUsers;
        public int totalEmails;
        public int emailsToday;
        public int unreadEmails;
        public int localTcpEmails;
        public int gmailTlsEmails;
        public int emailsWithAttachments;
        public int totalAttachmentFiles;
        public long totalAttachmentBytes;
        public int totalChatMessages;
    }

    public static final class UserMonitorRow {
        public String email;
        public String displayName;
        public String receiveProtocol;
        public boolean gmailLinked;
        public LocalDateTime lastLogin;
        public int sentCount;
        public int receivedCount;
    }

    public static final class DailyEmailStat {
        public final String dayLabel;
        public int localCount;
        public int gmailCount;

        public DailyEmailStat(String dayLabel, int localCount, int gmailCount) {
            this.dayLabel = dayLabel;
            this.localCount = localCount;
            this.gmailCount = gmailCount;
        }

        public int total() {
            return localCount + gmailCount;
        }
    }

    public static final class TopUserStat {
        public String email;
        public int sentCount;
        public int receivedCount;
        public int totalCount;
    }
}