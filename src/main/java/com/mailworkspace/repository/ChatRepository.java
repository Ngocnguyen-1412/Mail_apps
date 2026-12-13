package com.mailworkspace.repository;

import com.mailworkspace.config.DatabaseConfig;
import com.mailworkspace.model.ChatMessage;
import com.mailworkspace.util.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Tầng truy xuất CSDL cho bảng chat_messages và danh sách Email đã liên lạc (UNION).
 */
public class ChatRepository {

    public List<String> findContactedEmails(String userEmail) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(userEmail);
        String sql = """
                SELECT DISTINCT contact_email FROM (
                    SELECT recipient_email AS contact_email FROM emails WHERE sender_email = ? AND is_deleted_by_sender = FALSE
                    UNION
                    SELECT sender_email AS contact_email FROM emails WHERE recipient_email = ? AND is_deleted_by_recipient = FALSE
                    UNION
                    SELECT receiver_email AS contact_email FROM chat_messages WHERE sender_email = ?
                    UNION
                    SELECT sender_email AS contact_email FROM chat_messages WHERE receiver_email = ?
                ) AS contacted_list
                WHERE contact_email <> ?
                ORDER BY contact_email ASC
                """;
        List<String> contacts = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            ps.setString(2, normalized);
            ps.setString(3, normalized);
            ps.setString(4, normalized);
            ps.setString(5, normalized);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String c = rs.getString("contact_email");
                    if (c != null && !c.isBlank()) {
                        contacts.add(c);
                    }
                }
            }
        }
        return contacts;
    }

    public List<ChatMessage> findConversation(String user1, String user2) throws SQLException {
        String u1 = ValidationUtil.normalizeEmail(user1);
        String u2 = ValidationUtil.normalizeEmail(user2);
        String sql = """
                SELECT message_id, sender_email, receiver_email, message_text, is_read, sent_at
                FROM chat_messages
                WHERE (sender_email = ? AND receiver_email = ?)
                   OR (sender_email = ? AND receiver_email = ?)
                ORDER BY sent_at ASC, message_id ASC
                """;
        List<ChatMessage> history = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, u1);
            ps.setString(2, u2);
            ps.setString(3, u2);
            ps.setString(4, u1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ChatMessage m = new ChatMessage();
                    m.setMessageId(rs.getInt("message_id"));
                    m.setSenderEmail(rs.getString("sender_email"));
                    m.setReceiverEmail(rs.getString("receiver_email"));
                    m.setMessageText(rs.getString("message_text"));
                    m.setRead(rs.getBoolean("is_read"));
                    Timestamp ts = rs.getTimestamp("sent_at");
                    if (ts != null) {
                        m.setSentAt(ts.toLocalDateTime());
                    }
                    history.add(m);
                }
            }
        }
        return history;
    }

    public ChatMessage saveChatMessage(ChatMessage msg) throws SQLException {
        String sender = ValidationUtil.normalizeEmail(msg.getSenderEmail());
        String receiver = ValidationUtil.normalizeEmail(msg.getReceiverEmail());
        String sql = """
                INSERT INTO chat_messages (sender_email, receiver_email, message_text, is_read)
                VALUES (?, ?, ?, FALSE)
                RETURNING message_id, sent_at
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.NO_GENERATED_KEYS)) {
            ps.setString(1, sender);
            ps.setString(2, receiver);
            ps.setString(3, msg.getMessageText());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    msg.setMessageId(rs.getInt("message_id"));
                    Timestamp ts = rs.getTimestamp("sent_at");
                    if (ts != null) {
                        msg.setSentAt(ts.toLocalDateTime());
                    }
                }
            }
        }
        msg.setSenderEmail(sender);
        msg.setReceiverEmail(receiver);
        return msg;
    }
}
