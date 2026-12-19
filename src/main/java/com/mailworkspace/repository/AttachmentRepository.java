package com.mailworkspace.repository;

import com.mailworkspace.config.DatabaseConfig;
import com.mailworkspace.model.EmailAttachment;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AttachmentRepository {

    public void saveAttachments(Connection conn, int emailId, List<EmailAttachment> attachments) throws SQLException {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO attachments (email_id, file_name, file_type, file_size, base64_data)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (EmailAttachment att : attachments) {
                ps.setInt(1, emailId);
                ps.setString(2, att.getFileName());
                ps.setString(3, att.getFileType());
                ps.setLong(4, att.getFileSize());
                ps.setString(5, att.getBase64Data() == null ? "" : att.getBase64Data());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public List<EmailAttachment> findMetadataByEmailId(int emailId) throws SQLException {
        String sql = """
                SELECT attachment_id, email_id, file_name, file_type, file_size, uploaded_at
                FROM attachments
                WHERE email_id = ?
                ORDER BY attachment_id ASC
                """;
        List<EmailAttachment> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, emailId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    EmailAttachment att = new EmailAttachment();
                    att.setAttachmentId(rs.getInt("attachment_id"));
                    att.setEmailId(rs.getInt("email_id"));
                    att.setFileName(rs.getString("file_name"));
                    att.setFileType(rs.getString("file_type"));
                    att.setFileSize(rs.getLong("file_size"));
                    Timestamp ts = rs.getTimestamp("uploaded_at");
                    if (ts != null) {
                        att.setUploadedAt(ts.toLocalDateTime());
                    }
                    list.add(att);
                }
            }
        }
        return list;
    }

    public List<EmailAttachment> findByEmailIdWithData(int emailId) throws SQLException {
        String sql = """
                SELECT attachment_id, email_id, file_name, file_type, file_size, base64_data, uploaded_at
                FROM attachments
                WHERE email_id = ?
                ORDER BY attachment_id ASC
                """;
        List<EmailAttachment> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, emailId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    EmailAttachment att = new EmailAttachment();
                    att.setAttachmentId(rs.getInt("attachment_id"));
                    att.setEmailId(rs.getInt("email_id"));
                    att.setFileName(rs.getString("file_name"));
                    att.setFileType(rs.getString("file_type"));
                    att.setFileSize(rs.getLong("file_size"));
                    att.setBase64Data(rs.getString("base64_data"));
                    Timestamp ts = rs.getTimestamp("uploaded_at");
                    if (ts != null) {
                        att.setUploadedAt(ts.toLocalDateTime());
                    }
                    list.add(att);
                }
            }
        }
        return list;
    }

    public Optional<EmailAttachment> findByIdWithData(int attachmentId) throws SQLException {
        String sql = """
                SELECT attachment_id, email_id, file_name, file_type, file_size, base64_data, uploaded_at
                FROM attachments
                WHERE attachment_id = ?
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, attachmentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    EmailAttachment att = new EmailAttachment();
                    att.setAttachmentId(rs.getInt("attachment_id"));
                    att.setEmailId(rs.getInt("email_id"));
                    att.setFileName(rs.getString("file_name"));
                    att.setFileType(rs.getString("file_type"));
                    att.setFileSize(rs.getLong("file_size"));
                    att.setBase64Data(rs.getString("base64_data"));
                    Timestamp ts = rs.getTimestamp("uploaded_at");
                    if (ts != null) {
                        att.setUploadedAt(ts.toLocalDateTime());
                    }
                    return Optional.of(att);
                }
            }
        }
        return Optional.empty();
    }
}
