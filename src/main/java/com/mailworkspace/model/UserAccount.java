package com.mailworkspace.model;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mailworkspace.config.ServerProperties;

public class UserAccount {
    private int userId;
    private String email;
    @JsonIgnore
    private String passwordHash;
    private String displayName;

    private String realGmailAddress;
    private String gmailAppPassword;
    private boolean gmailLinked;

    private String receiveProtocol = "IMAP";
    private String tcpServerHost = ServerProperties.DEFAULT_SERVER_HOST;
    private int smtpServerPort = ServerProperties.SMTP_PORT;
    private String emailSignature = "";

    private LocalDateTime createdAt;
    private LocalDateTime lastLogin;

    public UserAccount() {
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getRealGmailAddress() {
        return realGmailAddress == null ? "" : realGmailAddress;
    }

    public void setRealGmailAddress(String realGmailAddress) {
        this.realGmailAddress = realGmailAddress;
    }

    public String getGmailAppPassword() {
        return gmailAppPassword == null ? "" : gmailAppPassword;
    }

    public void setGmailAppPassword(String gmailAppPassword) {
        this.gmailAppPassword = gmailAppPassword;
    }

    public boolean isGmailLinked() {
        return gmailLinked;
    }

    public void setGmailLinked(boolean gmailLinked) {
        this.gmailLinked = gmailLinked;
    }

    public String getReceiveProtocol() {
        return (receiveProtocol == null || receiveProtocol.isBlank()) ? "IMAP" : receiveProtocol;
    }

    public void setReceiveProtocol(String receiveProtocol) {
        this.receiveProtocol = receiveProtocol;
    }

    public String getTcpServerHost() {
        return (tcpServerHost == null || tcpServerHost.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : tcpServerHost;
    }

    public void setTcpServerHost(String tcpServerHost) {
        this.tcpServerHost = tcpServerHost;
    }

    public int getSmtpServerPort() {
        return smtpServerPort <= 0 ? ServerProperties.SMTP_PORT : smtpServerPort;
    }

    public void setSmtpServerPort(int smtpServerPort) {
        this.smtpServerPort = smtpServerPort;
    }

    public String getEmailSignature() {
        return emailSignature == null ? "" : emailSignature;
    }

    public void setEmailSignature(String emailSignature) {
        this.emailSignature = emailSignature;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getLastLogin() {
        return lastLogin;
    }

    public void setLastLogin(LocalDateTime lastLogin) {
        this.lastLogin = lastLogin;
    }

    @JsonIgnore
    public boolean hasValidGmailBinding() {
        return gmailLinked
                && realGmailAddress != null && !realGmailAddress.isBlank()
                && gmailAppPassword != null && !gmailAppPassword.isBlank();
    }
}
