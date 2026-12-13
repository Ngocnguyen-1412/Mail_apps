package com.mailworkspace.server.handler;

import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.repository.EmailRepository;
import com.mailworkspace.server.ServerMonitorService;
import com.mailworkspace.util.JsonUtil;
import com.mailworkspace.util.ValidationUtil;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;

/**
 * Xử lý phiên kết nối SMTP nội bộ trên cổng 2525.
 * Hỗ trợ: HELO/EHLO, AUTH LOGIN, MAIL FROM, RCPT TO, DATA (JSON EmailMessage + Base64), RSET, NOOP, QUIT.
 */
public class SmtpSessionHandler implements Runnable {
    private final Socket clientSocket;
    private final EmailRepository emailRepo;
    private final String remoteIp;

    private String mailFrom = "";
    private String rcptTo = "";

    public SmtpSessionHandler(Socket clientSocket, EmailRepository emailRepo) {
        this.clientSocket = clientSocket;
        this.emailRepo = emailRepo;
        this.remoteIp = (clientSocket != null && clientSocket.getInetAddress() != null)
                ? clientSocket.getInetAddress().getHostAddress() : "-";
    }

    @Override
    public void run() {
        try (Socket socket = this.clientSocket;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

            sendLine(out, "220 Mail Workspace Local SMTP Server Ready");

            String line;
            while ((line = in.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String upper = trimmed.toUpperCase(Locale.ROOT);

                if (upper.startsWith("HELO") || upper.startsWith("EHLO")) {
                    sendLine(out, "250 Hello Local SMTP Server");
                } else if (upper.startsWith("AUTH LOGIN")) {
                    handleAuthLogin(in, out);
                } else if (upper.startsWith("MAIL FROM:")) {
                    handleMailFrom(trimmed, out);
                } else if (upper.startsWith("RCPT TO:")) {
                    handleRcptTo(trimmed, out);
                } else if (upper.equals("DATA")) {
                    handleData(in, out);
                } else if (upper.equals("RSET")) {
                    mailFrom = "";
                    rcptTo = "";
                    sendLine(out, "250 2.0.0 Reset OK");
                } else if (upper.equals("NOOP")) {
                    sendLine(out, "250 2.0.0 OK");
                } else if (upper.equals("QUIT")) {
                    sendLine(out, "221 2.0.0 Service closing transmission channel");
                    break;
                } else {
                    sendLine(out, "500 5.5.1 Unrecognized command");
                }
            }
        } catch (Exception e) {
            ServerMonitorService.getInstance().logError("SMTP",
                    !mailFrom.isEmpty() ? mailFrom : remoteIp,
                    "Lỗi phiên kết nối: " + e.getMessage());
        }
    }

    private void handleAuthLogin(BufferedReader in, PrintWriter out) throws Exception {
        sendLine(out, "334 " + Base64.getEncoder().encodeToString("Username:".getBytes(StandardCharsets.UTF_8)));
        String userB64 = in.readLine();
        if (userB64 == null) {
            return;
        }
        sendLine(out, "334 " + Base64.getEncoder().encodeToString("Password:".getBytes(StandardCharsets.UTF_8)));
        String passB64 = in.readLine();
        if (passB64 == null) {
            return;
        }
        sendLine(out, "235 2.7.0 Authentication successful");
    }

    private void handleMailFrom(String cmd, PrintWriter out) {
        String addr = extractBracketedEmail(cmd.substring("MAIL FROM:".length()));
        if (!ValidationUtil.isValidEmailSyntax(addr)) {
            sendLine(out, "501 5.1.7 Bad sender address syntax");
            return;
        }
        this.mailFrom = ValidationUtil.normalizeEmail(addr);
        sendLine(out, "250 2.1.0 Sender OK");
    }

    private void handleRcptTo(String cmd, PrintWriter out) {
        String addr = extractBracketedEmail(cmd.substring("RCPT TO:".length()));
        if (!ValidationUtil.isValidEmailSyntax(addr)) {
            sendLine(out, "501 5.1.3 Bad recipient address syntax");
            return;
        }
        this.rcptTo = ValidationUtil.normalizeEmail(addr);
        sendLine(out, "250 2.1.5 Recipient OK");
    }

    private void handleData(BufferedReader in, PrintWriter out) throws Exception {
        if (mailFrom.isEmpty() || rcptTo.isEmpty()) {
            sendLine(out, "503 5.5.1 Bad sequence of commands (MAIL FROM and RCPT TO required)");
            return;
        }
        sendLine(out, "354 End data with <CR><LF>.<CR><LF>");

        StringBuilder payload = new StringBuilder();
        String dataLine;
        while ((dataLine = in.readLine()) != null) {
            if (".".equals(dataLine)) {
                break;
            }
            if (dataLine.startsWith("..")) {
                dataLine = dataLine.substring(1);
            }
            if (!payload.isEmpty()) {
                payload.append("\n");
            }
            payload.append(dataLine);
        }

        String rawPayload = payload.toString().trim();
        try {
            EmailMessage email;
            if (rawPayload.startsWith("{")) {
                email = JsonUtil.fromJson(rawPayload, EmailMessage.class);
            } else {
                email = new EmailMessage();
                email.setSubject("(Không có chủ đề)");
                email.setBody(rawPayload);
            }

            if (email.getSenderEmail().isBlank()) {
                email.setSenderEmail(mailFrom);
            }
            if (email.getRecipientEmail().isBlank()) {
                email.setRecipientEmail(rcptTo);
            }
            if (email.getSendMethod().isBlank()) {
                email.setSendMethod("LOCAL_TCP");
            }

            int savedId = emailRepo.saveEmail(email);
            ServerMonitorService.getInstance().recordActivity(email.getSenderEmail(), "SMTP", remoteIp);
            ServerMonitorService.getInstance().logInfo("SMTP", email.getSenderEmail(),
                    "Đã lưu thư #" + savedId + " -> " + email.getRecipientEmail()
                            + " (kênh: " + email.getSendMethod()
                            + (email.isHasAttachment() ? ", đính kèm: " + email.getAttachmentSummary() : "") + ")");
            sendLine(out, "250 2.0.0 Saved (email_id=" + savedId + ")");
        } catch (Exception ex) {
            ServerMonitorService.getInstance().logError("SMTP",
                    !mailFrom.isEmpty() ? mailFrom : remoteIp,
                    "Lỗi lưu thư vào PostgreSQL: " + ex.getMessage());
            sendLine(out, "451 4.3.0 Requested action aborted: " + ex.getMessage());
        } finally {
            mailFrom = "";
            rcptTo = "";
        }
    }

    private String extractBracketedEmail(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();
        int start = s.indexOf('<');
        int end = s.indexOf('>');
        if (start >= 0 && end > start) {
            return s.substring(start + 1, end).trim();
        }
        return s;
    }

    private void sendLine(PrintWriter out, String msg) {
        out.print(msg + "\r\n");
        out.flush();
    }
}