package com.mailworkspace.repository;

import com.mailworkspace.config.DatabaseConfig;
import com.mailworkspace.model.EmailAttachment;
import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.util.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class EmailRepository {
    private final AttachmentRepository attachmentRepo;

    public EmailRepository() {
        this.attachmentRepo = new AttachmentRepository();
    }

    public EmailRepository(AttachmentRepository attachmentRepo) {
        this.attachmentRepo = attachmentRepo;
    }

    public int saveEmail(EmailMessage email) throws SQLException {
        String sender = ValidationUtil.normalizeEmail(email.getSenderEmail());
        String recipient = ValidationUtil.normalizeEmail(email.getRecipientEmail());
        List<EmailAttachment> atts = email.getAttachments();
        boolean hasAtt = atts != null && !atts.isEmpty();
        String summary = email.getAttachmentSummary();
        if (hasAtt && (summary == null || summary.isBlank())) {
            summary = atts.stream()
                    .map(EmailAttachment::getFileName)
                    .filter(n -> n != null && !n.isBlank())
                    .collect(Collectors.joining(", "));
        }
        if (summary == null) {
            summary = "";
        }

        String sql = """
                INSERT INTO emails (
                    sender_email, recipient_email, subject, body, send_method,
                    is_read, is_starred, is_deleted_by_sender, is_deleted_by_recipient,
                    has_attachment, attachment_summary
                ) VALUES (?, ?, ?, ?, ?, FALSE, FALSE, FALSE, FALSE, ?, ?)
                """;

        try (Connection conn = DatabaseConfig.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, sender);
                ps.setString(2, recipient);
                ps.setString(3, email.getSubject().isBlank() ? "(Không có chủ đề)" : email.getSubject());
                ps.setString(4, email.getBody());
                ps.setString(5, email.getSendMethod());
                ps.setBoolean(6, hasAtt || !summary.isBlank());
                ps.setString(7, summary);
                ps.executeUpdate();

                int generatedId = -1;
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        generatedId = keys.getInt(1);
                    }
                }
                if (generatedId <= 0) {
                    throw new SQLException("Không lấy được email_id sau khi INSERT.");
                }

                if (hasAtt) {
                    attachmentRepo.saveAttachments(conn, generatedId, atts);
                }

                conn.commit();
                email.setEmailId(generatedId);
                return generatedId;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        }
    }

    public List<EmailMessage> findInboxByEmail(String email, String keyword) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        String kw = (keyword == null) ? "" : keyword.trim();
        String pattern = "%" + kw + "%";

        String sql = """
                SELECT * FROM emails
                WHERE recipient_email = ?
                  AND is_deleted_by_recipient = FALSE
                  AND (? = '' OR sender_email ILIKE ? OR subject ILIKE ? OR body ILIKE ?)
                ORDER BY sent_at DESC, email_id DESC
                """;
        List<EmailMessage> results = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            ps.setString(2, kw);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            ps.setString(5, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }

    public List<EmailMessage> findSentByEmail(String email, String keyword) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        String kw = (keyword == null) ? "" : keyword.trim();
        String pattern = "%" + kw + "%";

        String sql = """
                SELECT * FROM emails
                WHERE sender_email = ?
                  AND is_deleted_by_sender = FALSE
                  AND (? = '' OR recipient_email ILIKE ? OR subject ILIKE ? OR body ILIKE ?)
                ORDER BY sent_at DESC, email_id DESC
                """;
        List<EmailMessage> results = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            ps.setString(2, kw);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            ps.setString(5, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }

    public Optional<EmailMessage> findByIdWithAttachments(int emailId) throws SQLException {
        String sql = "SELECT * FROM emails WHERE email_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, emailId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    EmailMessage msg = mapRow(rs);
                    msg.setAttachments(attachmentRepo.findMetadataByEmailId(emailId));
                    return Optional.of(msg);
                }
            }
        }
        return Optional.empty();
    }

    public Optional<EmailMessage> findByIdWithFullAttachments(int emailId) throws SQLException {
        String sql = "SELECT * FROM emails WHERE email_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, emailId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    EmailMessage msg = mapRow(rs);
                    msg.setAttachments(attachmentRepo.findByEmailIdWithData(emailId));
                    return Optional.of(msg);
                }
            }
        }
        return Optional.empty();
    }

    public boolean markAsRead(int emailId) throws SQLException {
        String sql = "UPDATE emails SET is_read = TRUE WHERE email_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, emailId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean markDeleted(int emailId, String actorEmail) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(actorEmail);
        String sql = """
                UPDATE emails
                SET is_deleted_by_sender = CASE WHEN sender_email = ? THEN TRUE ELSE is_deleted_by_sender END,
                    is_deleted_by_recipient = CASE WHEN recipient_email = ? THEN TRUE ELSE is_deleted_by_recipient END
                WHERE email_id = ?
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            ps.setString(2, normalized);
            ps.setInt(3, emailId);
            return ps.executeUpdate() > 0;
        }
    }

    private EmailMessage mapRow(ResultSet rs) throws SQLException {
        EmailMessage m = new EmailMessage();
        m.setEmailId(rs.getInt("email_id"));
        m.setSenderEmail(rs.getString("sender_email"));
        m.setRecipientEmail(rs.getString("recipient_email"));
        m.setSubject(rs.getString("subject"));
        m.setBody(rs.getString("body"));
        m.setSendMethod(rs.getString("send_method"));
        m.setRead(rs.getBoolean("is_read"));
        m.setStarred(rs.getBoolean("is_starred"));
        m.setDeletedBySender(rs.getBoolean("is_deleted_by_sender"));
        m.setDeletedByRecipient(rs.getBoolean("is_deleted_by_recipient"));
        m.setHasAttachment(rs.getBoolean("has_attachment"));
        m.setAttachmentSummary(rs.getString("attachment_summary"));
        Timestamp ts = rs.getTimestamp("sent_at");
        if (ts != null) {
            m.setSentAt(ts.toLocalDateTime());
        }
        return m;
    }
}
