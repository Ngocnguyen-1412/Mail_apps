package com.mailworkspace.client.network;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.model.EmailAttachment;
import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.util.JsonUtil;
import com.mailworkspace.util.ValidationUtil;

/**
 * Phương thức 1: Gửi thư nội bộ qua TCP Socket tới Local/LAN SMTP Server (mặc định 127.0.0.1:2525)
 * để Server lưu toàn vẹn thư + tệp đính kèm Base64 vào PostgreSQL.
 */
public class LocalSmtpClientService {
    private String serverHost;
    private int smtpPort;
    private String lastStatusMessage = "";

    public LocalSmtpClientService(String serverHost, int smtpPort) {
        this.serverHost = (serverHost == null || serverHost.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : serverHost.trim();
        this.smtpPort = smtpPort > 0 ? smtpPort : ServerProperties.SMTP_PORT;
    }

    public void updateEndpoint(String serverHost, int smtpPort) {
        this.serverHost = (serverHost == null || serverHost.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : serverHost.trim();
        this.smtpPort = smtpPort > 0 ? smtpPort : ServerProperties.SMTP_PORT;
    }

    public String getLastStatusMessage() {
        return lastStatusMessage;
    }

    public boolean sendMailViaLocalTcp(EmailMessage msg, File attachmentFile) {
        String sender = ValidationUtil.normalizeEmail(msg.getSenderEmail());
        String recipient = ValidationUtil.normalizeEmail(msg.getRecipientEmail());

        if (!ValidationUtil.isValidEmailSyntax(recipient)) {
            lastStatusMessage = "Địa chỉ Email người nhận '" + msg.getRecipientEmail() + "' không đúng cú pháp!";
            return false;
        }

        try {
            msg.setSenderEmail(sender);
            msg.setRecipientEmail(recipient);
            if (msg.getSendMethod().isBlank()) {
                msg.setSendMethod("LOCAL_TCP");
            }
            if (attachmentFile != null && attachmentFile.exists() && attachmentFile.isFile()) {
                EmailAttachment att = EmailAttachment.fromFile(attachmentFile);
                msg.setAttachments(Collections.singletonList(att));
                msg.setHasAttachment(true);
                msg.setAttachmentSummary(att.getFileName());
            }

            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(serverHost, smtpPort), ServerProperties.SOCKET_CONNECT_TIMEOUT_MS);
                socket.setSoTimeout(ServerProperties.SOCKET_READ_TIMEOUT_MS);

                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

                String greeting = in.readLine();
                if (greeting == null || !greeting.startsWith("220")) {
                    throw new Exception("SMTP Server không phản hồi 220: " + greeting);
                }

                expectCode(out, in, "HELO " + ValidationUtil.extractDomain(sender), "250");
                expectCode(out, in, "MAIL FROM:<" + sender + ">", "250");
                expectCode(out, in, "RCPT TO:<" + recipient + ">", "250");
                expectCode(out, in, "DATA", "354");

                String jsonPayload = JsonUtil.toJson(msg);
                if (jsonPayload.startsWith(".")) {
                    jsonPayload = "." + jsonPayload;
                }
                out.print(jsonPayload + "\r\n");
                out.print(".\r\n");
                out.flush();

                String dataResp = in.readLine();
                if (dataResp == null || !dataResp.startsWith("250")) {
                    throw new Exception("Server từ chối lưu dữ liệu thư: " + dataResp);
                }

                out.print("QUIT\r\n");
                out.flush();
                in.readLine();

                lastStatusMessage = "Đã gửi thư qua TCP/IP SMTP Server (" + serverHost + ":" + smtpPort + ") tới '"
                        + recipient + "' thành công!";
                return true;
            }
        } catch (Exception ex) {
            lastStatusMessage = "Không thể gửi thư qua " + serverHost + ":" + smtpPort + " -> " + ex.getMessage();
            return false;
        }
    }

    private void expectCode(PrintWriter out, BufferedReader in, String cmd, String expectedPrefix) throws Exception {
        out.print(cmd + "\r\n");
        out.flush();
        String resp = in.readLine();
        if (resp == null || !resp.startsWith(expectedPrefix)) {
            throw new Exception("Lệnh '" + cmd + "' thất bại: " + resp);
        }
    }
}
