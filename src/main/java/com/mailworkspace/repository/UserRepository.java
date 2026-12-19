package com.mailworkspace.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;

import org.mindrot.jbcrypt.BCrypt;

import com.mailworkspace.config.DatabaseConfig;
import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.model.UserAccount;
import com.mailworkspace.util.ValidationUtil;

public class UserRepository {

    public void ensureSampleAccounts() {
        try {
            if (!existsByEmail("alice@gmail.com")) {
                registerUser("alice@gmail.com", ServerProperties.SAMPLE_USER_PASSWORD);
            }
            if (!existsByEmail("bob@hotmail.com")) {
                registerUser("bob@hotmail.com", ServerProperties.SAMPLE_USER_PASSWORD);
            }
        } catch (SQLException e) {
            System.err.println("[UserRepository] Cảnh báo khởi tạo tài khoản mẫu: " + e.getMessage());
        }
    }

    public boolean existsByEmail(String email) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        String sql = "SELECT 1 FROM users WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Optional<UserAccount> findByEmail(String email) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        String sql = "SELECT * FROM users WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public boolean registerUser(String email, String rawPassword) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        if (!ValidationUtil.isValidEmailSyntax(normalized) || !ValidationUtil.isValidNewPassword(rawPassword)) {
            return false;
        }
        if (existsByEmail(normalized)) {
            return false;
        }

        String hash = BCrypt.hashpw(rawPassword.trim(), BCrypt.gensalt(10));
        String displayName = normalized.contains("@") ? normalized.substring(0, normalized.indexOf('@')) : normalized;

        String sql = """
                INSERT INTO users (email, password_hash, display_name)
                VALUES (?, ?, ?)
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            ps.setString(2, hash);
            ps.setString(3, displayName);
            return ps.executeUpdate() > 0;
        }
    }

    public Optional<UserAccount> authenticate(String email, String rawPassword) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        Optional<UserAccount> opt = findByEmail(normalized);
        if (opt.isEmpty() || rawPassword == null) {
            return Optional.empty();
        }
        UserAccount user = opt.get();
        if (user.getPasswordHash() != null && BCrypt.checkpw(rawPassword.trim(), user.getPasswordHash())) {
            updateLastLogin(normalized);
            return findByEmail(normalized);
        }
        return Optional.empty();
    }

    public boolean updatePassword(String email, String newRawPassword) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        if (!ValidationUtil.isValidNewPassword(newRawPassword)) {
            return false;
        }
        String newHash = BCrypt.hashpw(newRawPassword.trim(), BCrypt.gensalt(10));
        String sql = "UPDATE users SET password_hash = ? WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newHash);
            ps.setString(2, normalized);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateGmailBinding(String email, String realGmail, String appPass, boolean verified) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        String sql = """
                UPDATE users
                SET real_gmail_address = ?, gmail_app_password = ?, is_gmail_linked = ?
                WHERE email = ?
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, realGmail == null ? "" : realGmail.trim());
            ps.setString(2, appPass == null ? "" : appPass.replace(" ", "").trim());
            ps.setBoolean(3, verified);
            ps.setString(4, normalized);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean removeGmailBinding(String email) throws SQLException {
        return updateGmailBinding(email, "", "", false);
    }

    public boolean updateTcpSettings(String email, String receiveProtocol, String tcpHost, int smtpPort) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        String safeProto = "POP3".equalsIgnoreCase(receiveProtocol) ? "POP3" : "IMAP";
        String safeHost = (tcpHost == null || tcpHost.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : tcpHost.trim();
        int safePort = smtpPort > 0 ? smtpPort : ServerProperties.SMTP_PORT;

        String sql = """
                UPDATE users    
                SET receive_protocol = ?, tcp_server_host = ?, smtp_server_port = ?
                WHERE email = ?
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, safeProto);
            ps.setString(2, safeHost);
            ps.setInt(3, safePort);
            ps.setString(4, normalized);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateSignature(String email, String signature) throws SQLException {
        String normalized = ValidationUtil.normalizeEmail(email);
        if (!ValidationUtil.isValidEmailSyntax(normalized)) {
            return false;
        }
        String sql = "UPDATE users SET email_signature = ? WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, signature == null ? "" : signature);
            ps.setString(2, normalized);
            return ps.executeUpdate() > 0;
        }
    }

    private void updateLastLogin(String email) {
        String sql = "UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    private UserAccount mapRow(ResultSet rs) throws SQLException {
        UserAccount u = new UserAccount();
        u.setUserId(rs.getInt("user_id"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setDisplayName(rs.getString("display_name"));
        u.setRealGmailAddress(rs.getString("real_gmail_address"));
        u.setGmailAppPassword(rs.getString("gmail_app_password"));
        u.setGmailLinked(rs.getBoolean("is_gmail_linked"));
        u.setReceiveProtocol(rs.getString("receive_protocol"));
        u.setTcpServerHost(rs.getString("tcp_server_host"));
        u.setSmtpServerPort(rs.getInt("smtp_server_port"));
        u.setEmailSignature(rs.getString("email_signature"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            u.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp lastLogin = rs.getTimestamp("last_login");
        if (lastLogin != null) {
            u.setLastLogin(lastLogin.toLocalDateTime());
        }
        return u;
    }
}
