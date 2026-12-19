package com.mailworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mailworkspace.config.DatabaseConfig;
import com.mailworkspace.model.ChatGroup;
import com.mailworkspace.model.ChatMessage;
import com.mailworkspace.util.ValidationUtil;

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

    public List<ChatMessage> saveBroadcastMessages(String senderEmail, List<String> receivers, String messageText) throws SQLException {
        String sender = ValidationUtil.normalizeEmail(senderEmail);
        if (!ValidationUtil.isValidEmailSyntax(sender)) {
            throw new IllegalArgumentException("Địa chỉ người gửi không hợp lệ");
        }
        String text = messageText == null ? "" : messageText;
        if (text.isBlank()) {
            throw new IllegalArgumentException("Nội dung tin nhắn không được để trống");
        }
        Set<String> uniqueReceivers = new LinkedHashSet<>();
        if (receivers != null) {
            for (String raw : receivers) {
                String normalized = ValidationUtil.normalizeEmail(raw);
                if (ValidationUtil.isValidEmailSyntax(normalized) && !normalized.equals(sender)) {
                    uniqueReceivers.add(normalized);
                }
            }
        }
        if (uniqueReceivers.isEmpty()) {
            throw new IllegalArgumentException("Danh sách người nhận hợp lệ đang trống");
        }

        String sql = """
                INSERT INTO chat_messages (sender_email, receiver_email, message_text, is_read)
                VALUES (?, ?, ?, FALSE)
                RETURNING message_id, sent_at
                """;
        List<ChatMessage> savedList = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (String receiver : uniqueReceivers) {
                    ps.setString(1, sender);
                    ps.setString(2, receiver);
                    ps.setString(3, text);
                    try (ResultSet rs = ps.executeQuery()) {
                        ChatMessage msg = new ChatMessage(sender, receiver, text);
                        if (rs.next()) {
                            msg.setMessageId(rs.getInt("message_id"));
                            Timestamp ts = rs.getTimestamp("sent_at");
                            if (ts != null) {
                                msg.setSentAt(ts.toLocalDateTime());
                            }
                        }
                        savedList.add(msg);
                    }
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        }
        return savedList;
    }

    public ChatGroup createGroup(String groupName, String createdBy, List<String> memberEmails) throws SQLException {
        String safeName = groupName == null ? "" : groupName.trim();
        if (safeName.isEmpty()) {
            throw new IllegalArgumentException("Tên nhóm không được để trống");
        }
        if (safeName.length() > 120) {
            throw new IllegalArgumentException("Tên nhóm tối đa 120 ký tự");
        }
        String creator = ValidationUtil.normalizeEmail(createdBy);
        if (!ValidationUtil.isValidEmailSyntax(creator)) {
            throw new IllegalArgumentException("Địa chỉ người tạo nhóm không hợp lệ");
        }

        Set<String> memberSet = new LinkedHashSet<>();
        memberSet.add(creator);
        if (memberEmails != null) {
            for (String raw : memberEmails) {
                String normalized = ValidationUtil.normalizeEmail(raw);
                if (ValidationUtil.isValidEmailSyntax(normalized)) {
                    memberSet.add(normalized);
                }
            }
        }

        String insertGroupSql = """
                INSERT INTO chat_groups (group_name, created_by)
                VALUES (?, ?)
                RETURNING group_id, created_at
                """;
        String insertMemberSql = """
                INSERT INTO chat_group_members (group_id, member_email)
                VALUES (?, ?)
                ON CONFLICT (group_id, member_email) DO NOTHING
                """;

        try (Connection conn = DatabaseConfig.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                ChatGroup group = new ChatGroup();
                group.setGroupName(safeName);
                group.setCreatedBy(creator);
                group.setMembers(new ArrayList<>(memberSet));

                try (PreparedStatement psGroup = conn.prepareStatement(insertGroupSql)) {
                    psGroup.setString(1, safeName);
                    psGroup.setString(2, creator);
                    try (ResultSet rs = psGroup.executeQuery()) {
                        if (rs.next()) {
                            group.setGroupId(rs.getInt("group_id"));
                            Timestamp ts = rs.getTimestamp("created_at");
                            if (ts != null) {
                                group.setCreatedAt(ts.toLocalDateTime());
                            }
                        }
                    }
                }
                if (group.getGroupId() <= 0) {
                    throw new SQLException("Không tạo được nhóm chat mới");
                }

                try (PreparedStatement psMember = conn.prepareStatement(insertMemberSql)) {
                    for (String member : memberSet) {
                        psMember.setInt(1, group.getGroupId());
                        psMember.setString(2, member);
                        psMember.addBatch();
                    }
                    psMember.executeBatch();
                }

                conn.commit();
                return group;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        }
    }

    public List<ChatGroup> findGroupsByUser(String userEmail) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(userEmail);
        if (!ValidationUtil.isValidEmailSyntax(normalized)) {
            return new ArrayList<>();
        }
        String groupSql = """
                SELECT g.group_id, g.group_name, g.created_by, g.created_at
                FROM chat_groups g
                INNER JOIN chat_group_members m ON g.group_id = m.group_id
                WHERE m.member_email = ?
                ORDER BY g.group_id DESC
                """;
        Map<Integer, ChatGroup> groupsById = new LinkedHashMap<>();
        try (Connection conn = DatabaseConfig.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(groupSql)) {
                ps.setString(1, normalized);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ChatGroup g = new ChatGroup();
                        g.setGroupId(rs.getInt("group_id"));
                        g.setGroupName(rs.getString("group_name"));
                        g.setCreatedBy(rs.getString("created_by"));
                        Timestamp ts = rs.getTimestamp("created_at");
                        if (ts != null) {
                            g.setCreatedAt(ts.toLocalDateTime());
                        }
                        groupsById.put(g.getGroupId(), g);
                    }
                }
            }

            if (!groupsById.isEmpty()) {
                StringBuilder placeholders = new StringBuilder();
                int count = 0;
                for (int i = 0; i < groupsById.size(); i++) {
                    if (count > 0) {
                        placeholders.append(',');
                    }
                    placeholders.append('?');
                    count++;
                }
                String memberSql = "SELECT group_id, member_email FROM chat_group_members WHERE group_id IN ("
                        + placeholders + ") ORDER BY group_id ASC, member_email ASC";
                try (PreparedStatement psMembers = conn.prepareStatement(memberSql)) {
                    int idx = 1;
                    for (Integer groupId : groupsById.keySet()) {
                        psMembers.setInt(idx++, groupId);
                    }
                    try (ResultSet rs = psMembers.executeQuery()) {
                        while (rs.next()) {
                            ChatGroup g = groupsById.get(rs.getInt("group_id"));
                            String memberEmail = rs.getString("member_email");
                            if (g != null && memberEmail != null && !memberEmail.isBlank()) {
                                g.getMembers().add(memberEmail);
                            }
                        }
                    }
                }
            }
        }
        return new ArrayList<>(groupsById.values());
    }

    public boolean isGroupMember(int groupId, String userEmail) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(userEmail);
        if (groupId <= 0 || normalized.isEmpty()) {
            return false;
        }
        try (Connection conn = DatabaseConfig.getConnection()) {
            return isGroupMember(conn, groupId, normalized);
        }
    }

    private boolean isGroupMember(Connection conn, int groupId, String normalizedEmail) throws SQLException {
        String sql = "SELECT 1 FROM chat_group_members WHERE group_id = ? AND member_email = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.setString(2, normalizedEmail);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public ChatMessage saveGroupMessage(int groupId, String senderEmail, String messageText) throws SQLException {
        if (groupId <= 0) {
            throw new IllegalArgumentException("Mã nhóm không hợp lệ");
        }
        String sender = ValidationUtil.normalizeEmail(senderEmail);
        if (!ValidationUtil.isValidEmailSyntax(sender)) {
            throw new IllegalArgumentException("Địa chỉ người gửi không hợp lệ");
        }
        String text = messageText == null ? "" : messageText;
        if (text.isBlank()) {
            throw new IllegalArgumentException("Nội dung tin nhắn không được để trống");
        }

        String sql = """
                INSERT INTO chat_group_messages (group_id, sender_email, message_text)
                VALUES (?, ?, ?)
                RETURNING message_id, sent_at
                """;
        try (Connection conn = DatabaseConfig.getConnection()) {
            if (!isGroupMember(conn, groupId, sender)) {
                throw new SecurityException("Bạn không phải thành viên của nhóm chat này");
            }
            ChatMessage msg = new ChatMessage(groupId, sender, text);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, groupId);
                ps.setString(2, sender);
                ps.setString(3, text);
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
            return msg;
        }
    }

    public List<ChatMessage> findGroupMessages(int groupId) throws SQLException {
        return findGroupMessages(groupId, 0);
    }

    public List<ChatMessage> findGroupMessages(int groupId, int afterMessageId) throws SQLException {
        List<ChatMessage> messages = new ArrayList<>();
        if (groupId <= 0) {
            return messages;
        }
        int safeAfter = Math.max(0, afterMessageId);
        String sql = """
                SELECT message_id, group_id, sender_email, message_text, sent_at
                FROM chat_group_messages
                WHERE group_id = ? AND message_id > ?
                ORDER BY sent_at ASC, message_id ASC
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.setInt(2, safeAfter);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ChatMessage m = new ChatMessage();
                    m.setMessageId(rs.getInt("message_id"));
                    m.setGroupId(rs.getInt("group_id"));
                    m.setSenderEmail(rs.getString("sender_email"));
                    m.setReceiverEmail("");
                    m.setMessageText(rs.getString("message_text"));
                    Timestamp ts = rs.getTimestamp("sent_at");
                    if (ts != null) {
                        m.setSentAt(ts.toLocalDateTime());
                    }
                    messages.add(m);
                }
            }
        }
        return messages;
    }
}
