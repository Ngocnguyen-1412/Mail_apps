package com.mailworkspace.client.network;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.model.UserAccount;
import com.mailworkspace.util.ValidationUtil;

public class GmailSmtpRelayService {
    private final String smtpHost;
    private final int tlsPort;
    private String lastStatusMessage = "";

    public GmailSmtpRelayService() {
        this(ServerProperties.GMAIL_SMTP_HOST, ServerProperties.GMAIL_SMTP_TLS_PORT);
    }

    public GmailSmtpRelayService(String smtpHost, int tlsPort) {
        this.smtpHost = smtpHost;
        this.tlsPort = tlsPort;
    }

    public String getLastStatusMessage() {
        return lastStatusMessage;
    }

    public boolean verifyGmailAppPassword(String gmailAddress, String appPassword) {
        String gmailUser = ValidationUtil.normalizeEmail(gmailAddress);
        String cleanPass = appPassword == null ? "" : appPassword.replace(" ", "").trim();

        if (!ValidationUtil.isValidEmailSyntax(gmailUser) || cleanPass.length() < 8) {
            lastStatusMessage = "Địa chỉ Gmail hoặc App Password không hợp lệ!";
            return false;
        }

        try (Socket rawSocket = new Socket()) {
            rawSocket.connect(new InetSocketAddress(smtpHost, tlsPort), ServerProperties.SOCKET_CONNECT_TIMEOUT_MS);
            rawSocket.setSoTimeout(12000);

            BufferedReader r = new BufferedReader(new InputStreamReader(rawSocket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter w = new PrintWriter(new OutputStreamWriter(rawSocket.getOutputStream(), StandardCharsets.UTF_8), true);

            readSmtpBlock(r);
            sendCmd(w, r, "EHLO localhost");

            String tlsResp = sendCmd(w, r, "STARTTLS");
            if (tlsResp == null || !tlsResp.startsWith("220")) {
                lastStatusMessage = "Không khởi tạo được STARTTLS: " + tlsResp;
                return false;
            }

            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            try (SSLSocket ssl = (SSLSocket) factory.createSocket(rawSocket, smtpHost, tlsPort, true)) {
                ssl.setSoTimeout(12000);
                ssl.startHandshake();

                r = new BufferedReader(new InputStreamReader(ssl.getInputStream(), StandardCharsets.UTF_8));
                w = new PrintWriter(new OutputStreamWriter(ssl.getOutputStream(), StandardCharsets.UTF_8), true);

                sendCmd(w, r, "EHLO localhost");
                sendCmd(w, r, "AUTH LOGIN");
                sendCmd(w, r, Base64.getEncoder().encodeToString(gmailUser.getBytes(StandardCharsets.UTF_8)));
                String authResp = sendCmd(w, r, Base64.getEncoder().encodeToString(cleanPass.getBytes(StandardCharsets.UTF_8)));

                w.print("QUIT\r\n");
                w.flush();

                if (authResp != null && (authResp.startsWith("235") || authResp.startsWith("250"))) {
                    lastStatusMessage = "Xác thực thành công với máy chủ Gmail (" + gmailUser + ")!";
                    return true;
                }
                lastStatusMessage = "Máy chủ Gmail từ chối mật khẩu: " + authResp;
                return false;
            }
        } catch (Exception ex) {
            lastStatusMessage = "Không thể kết nối tới " + smtpHost + ":" + tlsPort + " (" + ex.getMessage() + ")";
            return false;
        }
    }

    public boolean sendRealGmail(UserAccount user, EmailMessage msg, File attachmentFile) {
        List<File> files = (attachmentFile == null) ? Collections.emptyList() : Collections.singletonList(attachmentFile);
        return sendRealGmail(user, msg, files);
    }

    public boolean sendRealGmail(UserAccount user, EmailMessage msg, List<File> attachmentFiles) {
        if (user == null || msg == null) {
            lastStatusMessage = "Thiếu thông tin tài khoản hoặc nội dung thư!";
            return false;
        }
        String gmailUser = ValidationUtil.normalizeEmail(user.getRealGmailAddress());
        String appPass = user.getGmailAppPassword().replace(" ", "").trim();
        String senderDisplay = ValidationUtil.normalizeEmail(msg.getSenderEmail().isBlank() ? user.getEmail() : msg.getSenderEmail());
        String recipient = ValidationUtil.normalizeEmail(msg.getRecipientEmail());

        if (!ValidationUtil.isValidEmailSyntax(gmailUser) || appPass.isEmpty()) {
            lastStatusMessage = "Tài khoản chưa liên kết Gmail thật hoặc thiếu App Password 16 ký tự!";
            return false;
        }
        if (!ValidationUtil.isValidEmailSyntax(recipient)) {
            lastStatusMessage = "Địa chỉ Email người nhận '" + msg.getRecipientEmail() + "' không đúng cú pháp!";
            return false;
        }

        List<File> validFiles = new ArrayList<>();
        if (attachmentFiles != null) {
            for (File f : attachmentFiles) {
                if (f != null && f.exists() && f.isFile()) {
                    validFiles.add(f);
                }
            }
        }

        Socket rawSocket = null;
        SSLSocket sslSocket = null;
        try {
            rawSocket = new Socket();
            rawSocket.connect(new InetSocketAddress(smtpHost, tlsPort), ServerProperties.SOCKET_CONNECT_TIMEOUT_MS);
            rawSocket.setSoTimeout(ServerProperties.SOCKET_READ_TIMEOUT_MS);

            BufferedReader reader = new BufferedReader(new InputStreamReader(rawSocket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter writer = new PrintWriter(new OutputStreamWriter(rawSocket.getOutputStream(), StandardCharsets.UTF_8), true);

            String greeting = readSmtpBlock(reader);
            if (greeting == null || !greeting.startsWith("220")) {
                throw new Exception("Gmail Server không phản hồi 220: " + greeting);
            }

            sendCmd(writer, reader, "EHLO " + ValidationUtil.extractDomain(gmailUser));
            String tlsResp = sendCmd(writer, reader, "STARTTLS");
            if (tlsResp == null || !tlsResp.startsWith("220")) {
                throw new Exception("Gmail từ chối STARTTLS: " + tlsResp);
            }

            SSLSocketFactory sslFactory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            sslSocket = (SSLSocket) sslFactory.createSocket(rawSocket, smtpHost, tlsPort, true);
            sslSocket.setSoTimeout(ServerProperties.SOCKET_READ_TIMEOUT_MS);
            sslSocket.startHandshake();

            reader = new BufferedReader(new InputStreamReader(sslSocket.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(new OutputStreamWriter(sslSocket.getOutputStream(), StandardCharsets.UTF_8), true);

            sendCmd(writer, reader, "EHLO " + ValidationUtil.extractDomain(gmailUser));
            sendCmd(writer, reader, "AUTH LOGIN");
            sendCmd(writer, reader, Base64.getEncoder().encodeToString(gmailUser.getBytes(StandardCharsets.UTF_8)));
            String authResp = sendCmd(writer, reader, Base64.getEncoder().encodeToString(appPass.getBytes(StandardCharsets.UTF_8)));
            if (authResp == null || (!authResp.startsWith("235") && !authResp.startsWith("250"))) {
                throw new Exception("Xác thực Gmail (AUTH LOGIN) thất bại: " + authResp);
            }

            String mailFromResp = sendCmd(writer, reader, "MAIL FROM:<" + gmailUser + ">");
            if (mailFromResp == null || !mailFromResp.startsWith("250")) {
                throw new Exception("Lệnh MAIL FROM bị từ chối: " + mailFromResp);
            }

            String rcptResp = sendCmd(writer, reader, "RCPT TO:<" + recipient + ">");
            if (rcptResp == null || (!rcptResp.startsWith("250") && !rcptResp.startsWith("251"))) {
                throw new Exception("Lệnh RCPT TO bị từ chối: " + rcptResp);
            }

            String dataCmdResp = sendCmd(writer, reader, "DATA");
            if (dataCmdResp == null || !dataCmdResp.startsWith("354")) {
                throw new Exception("Lệnh DATA bị từ chối: " + dataCmdResp);
            }

            String subject = msg.getSubject().isBlank() ? "(Không có chủ đề)" : msg.getSubject();
            String encodedSubject = "=?UTF-8?B?"
                    + Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8)) + "?=";
            String safeBody = normalizeSmtpBody(msg.getBody());

            writer.print("From: \"" + sanitizeHeaderValue(senderDisplay) + "\" <" + gmailUser + ">\r\n");
            writer.print("Reply-To: " + sanitizeHeaderValue(senderDisplay) + "\r\n");
            writer.print("To: " + recipient + "\r\n");
            writer.print("Subject: " + encodedSubject + "\r\n");
            writer.print("MIME-Version: 1.0\r\n");

            if (validFiles.isEmpty()) {
                writer.print("Content-Type: text/plain; charset=UTF-8\r\n");
                writer.print("Content-Transfer-Encoding: 8bit\r\n\r\n");
                writer.print(safeBody + "\r\n");
            } else {
                String boundary = "====VKU_MAIL_BOUNDARY_" + System.currentTimeMillis() + "====";

                writer.print("Content-Type: multipart/mixed; boundary=\"" + boundary + "\"\r\n\r\n");
                writer.print("--" + boundary + "\r\n");
                writer.print("Content-Type: text/plain; charset=UTF-8\r\n");
                writer.print("Content-Transfer-Encoding: 8bit\r\n\r\n");
                writer.print(safeBody + "\r\n\r\n");

                for (File attachmentFile : validFiles) {
                    byte[] fileBytes = Files.readAllBytes(attachmentFile.toPath());
                    String attachName = encodeMimeFileName(attachmentFile.getName());
                    String mimeType = Files.probeContentType(attachmentFile.toPath());
                    if (mimeType == null || mimeType.isBlank()) {
                        mimeType = "application/octet-stream";
                    }
                    String mimeWrappedBase64 = Base64.getMimeEncoder(76, new byte[]{'\r', '\n'}).encodeToString(fileBytes);

                    writer.print("--" + boundary + "\r\n");
                    writer.print("Content-Type: " + sanitizeHeaderValue(mimeType) + "; name=\"" + attachName + "\"\r\n");
                    writer.print("Content-Disposition: attachment; filename=\"" + attachName + "\"\r\n");
                    writer.print("Content-Transfer-Encoding: base64\r\n\r\n");
                    writer.print(mimeWrappedBase64 + "\r\n\r\n");
                }
                writer.print("--" + boundary + "--\r\n");
            }

            writer.print(".\r\n");
            writer.flush();

            String dataResp = readSmtpBlock(reader);
            if (dataResp == null || !dataResp.startsWith("250")) {
                throw new Exception("Gmail không chấp nhận nội dung DATA: " + dataResp);
            }

            sendCmd(writer, reader, "QUIT");
            lastStatusMessage = "Đã gửi Gmail thật qua " + smtpHost + ":" + tlsPort + " tới '" + recipient + "' thành công!";
            return true;
        } catch (Exception ex) {
            lastStatusMessage = "Gửi Gmail thật thất bại -> " + ex.getMessage();
            return false;
        } finally {
            try {
                if (sslSocket != null && !sslSocket.isClosed()) sslSocket.close();
            } catch (Exception ignored) {
            }
            try {
                if (rawSocket != null && !rawSocket.isClosed()) rawSocket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private String normalizeSmtpBody(String rawBody) {
        String normalized = (rawBody == null ? "" : rawBody)
                .replace("\r\n", "\n")
                .replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                sb.append("\r\n");
            }
            String line = lines[i];
            if (line.startsWith(".")) {
                sb.append('.');
            }
            sb.append(line);
        }
        return sb.toString();
    }

    private String sanitizeHeaderValue(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\r", "").replace("\n", "").replace("\"", "'").trim();
    }

    private String encodeMimeFileName(String rawName) {
        String clean = sanitizeHeaderValue(rawName == null ? "attachment" : rawName);
        boolean pureAscii = true;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (c < 32 || c > 126) {
                pureAscii = false;
                break;
            }
        }
        if (pureAscii) {
            return clean;
        }
        return "=?UTF-8?B?" + Base64.getEncoder().encodeToString(clean.getBytes(StandardCharsets.UTF_8)) + "?=";
    }

    private String sendCmd(PrintWriter writer, BufferedReader reader, String cmd) throws Exception {
        writer.print(cmd + "\r\n");
        writer.flush();
        return readSmtpBlock(reader);
    }

    private String readSmtpBlock(BufferedReader reader) throws Exception {
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            if (!sb.isEmpty()) {
                sb.append("\n");
            }
            sb.append(line);
            if (line.length() < 4 || line.charAt(3) != '-') {
                break;
            }
        }
        return sb.toString();
    }
}
