package com.mailworkspace.server.handler;

import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.model.UserAccount;
import com.mailworkspace.repository.EmailRepository;
import com.mailworkspace.repository.UserRepository;
import com.mailworkspace.server.ServerMonitorService;
import com.mailworkspace.util.JsonUtil;
import com.mailworkspace.util.ValidationUtil;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Xử lý phiên kết nối POP3 chuẩn trên cổng 1110.
 * Hỗ trợ: USER, PASS, STAT, LIST, RETR <email_id>, DELE <email_id>, NOOP, QUIT.
 */
public class Pop3SessionHandler implements Runnable {
    private final Socket clientSocket;
    private final UserRepository userRepo;
    private final EmailRepository emailRepo;
    private final String remoteIp;

    private String pendingUserEmail = "";
    private String authenticatedEmail = null;

    public Pop3SessionHandler(Socket clientSocket, UserRepository userRepo, EmailRepository emailRepo) {
        this.clientSocket = clientSocket;
        this.userRepo = userRepo;
        this.emailRepo = emailRepo;
        this.remoteIp = (clientSocket != null && clientSocket.getInetAddress() != null)
                ? clientSocket.getInetAddress().getHostAddress() : "-";
    }

    @Override
    public void run() {
        try (Socket socket = this.clientSocket;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

            sendLine(out, "+OK Mail Workspace POP3 Server Ready");

            String line;
            while ((line = in.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String upper = trimmed.toUpperCase(Locale.ROOT);

                if (upper.startsWith("USER ")) {
                    pendingUserEmail = ValidationUtil.normalizeEmail(trimmed.substring(5));
                    sendLine(out, "+OK User accepted (" + pendingUserEmail + ")");
                } else if (upper.startsWith("PASS ")) {
                    String pass = trimmed.substring(5).trim();
                    Optional<UserAccount> acc = userRepo.authenticate(pendingUserEmail, pass);
                    if (acc.isPresent()) {
                        authenticatedEmail = acc.get().getEmail();
                        ServerMonitorService.getInstance().recordActivity(authenticatedEmail, "POP3", remoteIp);
                        sendLine(out, "+OK Logged in");
                    } else {
                        ServerMonitorService.getInstance().logWarn("POP3", pendingUserEmail, "Xác thực POP3 thất bại từ " + remoteIp);
                        sendLine(out, "-ERR Authentication failed");
                    }
                } else if (upper.equals("STAT")) {
                    if (requireAuth(out)) {
                        handleStat(out);
                    }
                } else if (upper.equals("LIST")) {
                    if (requireAuth(out)) {
                        handleList(out);
                    }
                } else if (upper.startsWith("RETR ")) {
                    if (requireAuth(out)) {
                        int emailId = Integer.parseInt(trimmed.substring(5).trim());
                        handleRetr(emailId, out);
                    }
                } else if (upper.startsWith("DELE ")) {
                    if (requireAuth(out)) {
                        int emailId = Integer.parseInt(trimmed.substring(5).trim());
                        handleDele(emailId, out);
                    }
                } else if (upper.equals("NOOP")) {
                    sendLine(out, "+OK");
                } else if (upper.equals("QUIT")) {
                    sendLine(out, "+OK Bye");
                    break;
                } else {
                    sendLine(out, "-ERR Unknown POP3 command");
                }
            }
        } catch (Exception e) {
            ServerMonitorService.getInstance().logError("POP3",
                    authenticatedEmail != null ? authenticatedEmail : remoteIp,
                    "Lỗi phiên kết nối: " + e.getMessage());
        }
    }

    private boolean requireAuth(PrintWriter out) {
        if (authenticatedEmail == null) {
            sendLine(out, "-ERR Please authenticate with USER and PASS first");
            return false;
        }
        return true;
    }

    private void handleStat(PrintWriter out) throws Exception {
        List<EmailMessage> inbox = emailRepo.findInboxByEmail(authenticatedEmail, "");
        long totalBytes = 0;
        for (EmailMessage m : inbox) {
            totalBytes += estimateBytes(m);
        }
        sendLine(out, "+OK " + inbox.size() + " " + totalBytes);
    }

    private void handleList(PrintWriter out) throws Exception {
        List<EmailMessage> inbox = emailRepo.findInboxByEmail(authenticatedEmail, "");
        sendLine(out, "+OK " + inbox.size() + " messages");
        for (EmailMessage m : inbox) {
            sendLine(out, m.getEmailId() + " " + estimateBytes(m));
        }
        sendLine(out, ".");
    }

    private void handleRetr(int emailId, PrintWriter out) throws Exception {
        Optional<EmailMessage> opt = emailRepo.findByIdWithAttachments(emailId);
        if (opt.isEmpty()) {
            sendLine(out, "-ERR No such message");
            return;
        }
        EmailMessage msg = opt.get();
        if (!authenticatedEmail.equalsIgnoreCase(msg.getRecipientEmail())
                && !authenticatedEmail.equalsIgnoreCase(msg.getSenderEmail())) {
            sendLine(out, "-ERR Access denied");
            return;
        }
        sendLine(out, "+OK|" + JsonUtil.toJson(msg));
    }

    private void handleDele(int emailId, PrintWriter out) throws Exception {
        boolean ok = emailRepo.markDeleted(emailId, authenticatedEmail);
        if (ok) {
            ServerMonitorService.getInstance().recordActivity(authenticatedEmail, "POP3", remoteIp);
            ServerMonitorService.getInstance().logInfo("POP3", authenticatedEmail, "Xóa mềm thư #" + emailId + " qua POP3 DELE");
        }
        sendLine(out, ok ? "+OK Deleted" : "-ERR Message not found");
    }

    private long estimateBytes(EmailMessage m) {
        return (long) m.getSubject().getBytes(StandardCharsets.UTF_8).length
                + m.getBody().getBytes(StandardCharsets.UTF_8).length
                + m.getSenderEmail().length()
                + m.getRecipientEmail().length();
    }

    private void sendLine(PrintWriter out, String msg) {
        out.print(msg + "\r\n");
        out.flush();
    }
}