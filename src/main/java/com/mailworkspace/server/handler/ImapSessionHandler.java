package com.mailworkspace.server.handler;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import com.mailworkspace.model.ChatMessage;
import com.mailworkspace.model.EmailAttachment;
import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.model.UserAccount;
import com.mailworkspace.repository.AttachmentRepository;
import com.mailworkspace.repository.ChatRepository;
import com.mailworkspace.repository.EmailRepository;
import com.mailworkspace.repository.UserRepository;
import com.mailworkspace.server.ServerMonitorService;
import com.mailworkspace.util.JsonUtil;
import com.mailworkspace.util.ValidationUtil;

/**
 * Xử lý phiên kết nối IMAP & Workspace trên cổng 1143.
 * Hỗ trợ đầy đủ các lệnh: AUTH_REGISTER, AUTH_LOGIN, AUTH_LOGOUT, AUTH_PASSWD, CFG_GMAIL, CFG_PROTOCOL,
 * IMAP_INBOX, IMAP_SENT, RETR, MAIL_READ, MAIL_DEL, ATTACH_GET, CHAT_CONTACTS, CHAT_SEND, CHAT_HISTORY, QUIT.
 */
public class ImapSessionHandler implements Runnable {
    private final Socket clientSocket;
    private final UserRepository userRepo;
    private final EmailRepository emailRepo;
    private final AttachmentRepository attachmentRepo;
    private final ChatRepository chatRepo;
    private final String remoteIp;

    public ImapSessionHandler(Socket clientSocket,
                              UserRepository userRepo,
                              EmailRepository emailRepo,
                              AttachmentRepository attachmentRepo,
                              ChatRepository chatRepo) {
        this.clientSocket = clientSocket;
        this.userRepo = userRepo;
        this.emailRepo = emailRepo;
        this.attachmentRepo = attachmentRepo;
        this.chatRepo = chatRepo;
        this.remoteIp = (clientSocket != null && clientSocket.getInetAddress() != null)
                ? clientSocket.getInetAddress().getHostAddress() : "-";
    }

    @Override
    public void run() {
        try (Socket socket = this.clientSocket;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

            String line;
            while ((line = in.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if ("QUIT".equalsIgnoreCase(trimmed)) {
                    sendLine(out, "+OK Bye");
                    break;
                }
                handleCommandLine(trimmed, out);
            }
        } catch (Exception e) {
            ServerMonitorService.getInstance().logError("IMAP", remoteIp, "Lỗi phiên kết nối: " + e.getMessage());
        }
    }

    public void handleCommandLine(String line, PrintWriter out) {
        try {
            if (line.startsWith("RETR ")) {
                int emailId = Integer.parseInt(line.substring(5).trim());
                handleRetr(emailId, out);
                return;
            }

            String[] parts = line.split("\\|", -1);
            String cmd = parts[0].trim().toUpperCase();

            switch (cmd) {
                case "AUTH_REGISTER" -> handleRegister(parts, out);
                case "AUTH_LOGIN" -> handleLogin(parts, out);
                case "AUTH_LOGOUT" -> handleLogout(parts, out);
                case "AUTH_PASSWD" -> handleChangePassword(parts, out);
                case "CFG_GMAIL" -> handleConfigGmail(parts, out);
                case "CFG_PROTOCOL" -> handleConfigProtocol(parts, out);
                case "IMAP_INBOX" -> handleImapInbox(parts, out);
                case "IMAP_SENT" -> handleImapSent(parts, out);
                case "RETR" -> {
                    if (parts.length < 2) {
                        sendLine(out, "-ERR|Thiếu email_id");
                    } else {
                        handleRetr(Integer.parseInt(parts[1].trim()), out);
                    }
                }
                case "MAIL_READ" -> handleMarkRead(parts, out);
                case "MAIL_DEL" -> handleDeleteMail(parts, out);
                case "ATTACH_GET" -> handleGetAttachment(parts, out);
                case "CHAT_CONTACTS" -> handleChatContacts(parts, out);
                case "CHAT_SEND" -> handleChatSend(line, out);
                case "CHAT_HISTORY" -> handleChatHistory(parts, out);
                default -> sendLine(out, "-ERR|Lệnh không được hỗ trợ: " + cmd);
            }
        } catch (Exception ex) {
            ServerMonitorService.getInstance().logError("IMAP", remoteIp, "Lỗi xử lý lệnh: " + ex.getMessage());
            sendLine(out, "-ERR|" + ex.getMessage());
        }
    }

    private void handleRegister(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 3) {
            sendLine(out, "REG_ERR|Thiếu tham số email hoặc mật khẩu");
            return;
        }
        String email = ValidationUtil.normalizeEmail(parts[1]);
        String pass = parts[2].trim();
        if (!ValidationUtil.isValidEmailSyntax(email)) {
            sendLine(out, "REG_ERR|Địa chỉ Email không đúng cú pháp!");
            return;
        }
        if (!ValidationUtil.isValidNewPassword(pass)) {
            sendLine(out, "REG_ERR|Mật khẩu phải có ít nhất 8 ký tự!");
            return;
        }
        if (userRepo.existsByEmail(email)) {
            sendLine(out, "REG_ERR|Tài khoản Email này đã tồn tại!");
            return;
        }
        boolean created = userRepo.registerUser(email, pass);
        if (!created) {
            sendLine(out, "REG_ERR|Không thể tạo tài khoản mới!");
            return;
        }
        Optional<UserAccount> acc = userRepo.findByEmail(email);
        if (acc.isPresent()) {
            ServerMonitorService.getInstance().recordActivity(email, "IMAP", remoteIp);
            ServerMonitorService.getInstance().logInfo("IMAP", email, "Đăng ký tài khoản mới thành công (" + remoteIp + ")");
            sendLine(out, "REG_OK|" + JsonUtil.toJson(acc.get()));
        } else {
            sendLine(out, "REG_ERR|Không tải được thông tin tài khoản sau khi đăng ký!");
        }
    }

    private void handleLogin(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 3) {
            sendLine(out, "LOGIN_ERR|Thiếu email hoặc mật khẩu");
            return;
        }
        String email = ValidationUtil.normalizeEmail(parts[1]);
        String pass = parts[2].trim();
        Optional<UserAccount> acc = userRepo.authenticate(email, pass);
        if (acc.isPresent()) {
            ServerMonitorService.getInstance().recordActivity(email, "IMAP", remoteIp);
            ServerMonitorService.getInstance().logInfo("IMAP", email, "Đăng nhập thành công (" + remoteIp + ")");
            sendLine(out, "LOGIN_OK|" + JsonUtil.toJson(acc.get()));
        } else {
            ServerMonitorService.getInstance().logWarn("IMAP", email, "Đăng nhập thất bại từ " + remoteIp);
            sendLine(out, "LOGIN_ERR|Sai địa chỉ Email hoặc Mật khẩu!");
        }
    }

    private void handleLogout(String[] parts, PrintWriter out) {
        if (parts.length >= 2) {
            String email = ValidationUtil.normalizeEmail(parts[1]);
            ServerMonitorService.getInstance().markOffline(email);
            ServerMonitorService.getInstance().logInfo("IMAP", email, "Đăng xuất phiên làm việc (" + remoteIp + ")");
        }
        sendLine(out, "LOGOUT_OK");
    }

    private void handleChangePassword(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 3) {
            sendLine(out, "PASSWD_ERR|Thiếu tham số đổi mật khẩu");
            return;
        }
        String email = ValidationUtil.normalizeEmail(parts[1]);
        String newPass = parts[2].trim();
        if (!ValidationUtil.isValidNewPassword(newPass)) {
            sendLine(out, "PASSWD_ERR|Mật khẩu mới phải có ít nhất 8 ký tự!");
            return;
        }
        boolean ok = userRepo.updatePassword(email, newPass);
        if (ok) {
            ServerMonitorService.getInstance().recordActivity(email, "IMAP", remoteIp);
            ServerMonitorService.getInstance().logInfo("IMAP", email, "Đổi mật khẩu tài khoản thành công");
        }
        sendLine(out, ok ? "PASSWD_OK" : "PASSWD_ERR|Không tìm thấy tài khoản!");
    }

    private void handleConfigGmail(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 5) {
            sendLine(out, "CFG_ERR|Thiếu tham số cấu hình Gmail");
            return;
        }
        String email = ValidationUtil.normalizeEmail(parts[1]);
        String gmail = parts[2].trim();
        String appPass = parts[3].trim();
        boolean verified = Boolean.parseBoolean(parts[4].trim());

        boolean ok;
        if (gmail.isEmpty() && appPass.isEmpty()) {
            ok = userRepo.removeGmailBinding(email);
        } else {
            ok = userRepo.updateGmailBinding(email, gmail, appPass, verified);
        }
        if (ok) {
            ServerMonitorService.getInstance().recordActivity(email, "IMAP", remoteIp);
            ServerMonitorService.getInstance().logInfo("IMAP", email,
                    gmail.isEmpty() ? "Đã xóa liên kết Gmail thật" : "Cập nhật liên kết Gmail thật (" + gmail + ", verified=" + verified + ")");
        }
        sendLine(out, ok ? "CFG_OK" : "CFG_ERR|Không cập nhật được cấu hình Gmail");
    }

    private void handleConfigProtocol(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 5) {
            sendLine(out, "CFG_ERR|Thiếu tham số cấu hình giao thức TCP/IP");
            return;
        }
        String email = ValidationUtil.normalizeEmail(parts[1]);
        String proto = parts[2].trim();
        String host = parts[3].trim();
        int port = Integer.parseInt(parts[4].trim());

        boolean ok = userRepo.updateTcpSettings(email, proto, host, port);
        if (ok) {
            ServerMonitorService.getInstance().recordActivity(email, proto, remoteIp);
            ServerMonitorService.getInstance().logInfo("IMAP", email, "Cập nhật cấu hình giao thức: " + proto + " (" + host + ":" + port + ")");
        }
        sendLine(out, ok ? "CFG_OK" : "CFG_ERR|Không cập nhật được cấu hình TCP/IP");
    }

    private void handleImapInbox(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 2) {
            sendLine(out, "-ERR|Thiếu địa chỉ email");
            return;
        }
        String email = ValidationUtil.normalizeEmail(parts[1]);
        String keyword = parts.length >= 3 ? parts[2] : "";
        ServerMonitorService.getInstance().recordActivity(email, "IMAP", remoteIp);
        List<EmailMessage> list = emailRepo.findInboxByEmail(email, keyword);
        sendLine(out, "RES_INBOX|" + JsonUtil.toJson(list));
    }

    private void handleImapSent(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 2) {
            sendLine(out, "-ERR|Thiếu địa chỉ email");
            return;
        }
        String email = ValidationUtil.normalizeEmail(parts[1]);
        String keyword = parts.length >= 3 ? parts[2] : "";
        ServerMonitorService.getInstance().recordActivity(email, "IMAP", remoteIp);
        List<EmailMessage> list = emailRepo.findSentByEmail(email, keyword);
        sendLine(out, "RES_SENT|" + JsonUtil.toJson(list));
    }

    private void handleRetr(int emailId, PrintWriter out) throws Exception {
        Optional<EmailMessage> opt = emailRepo.findByIdWithAttachments(emailId);
        if (opt.isPresent()) {
            sendLine(out, "+OK|" + JsonUtil.toJson(opt.get()));
        } else {
            sendLine(out, "-ERR|Không tìm thấy thư #" + emailId);
        }
    }

    private void handleMarkRead(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 2) {
            sendLine(out, "READ_ERR|Thiếu email_id");
            return;
        }
        int emailId = Integer.parseInt(parts[1].trim());
        boolean ok = emailRepo.markAsRead(emailId);
        sendLine(out, ok ? "READ_OK" : "READ_ERR|Không cập nhật được trạng thái đã đọc");
    }

    private void handleDeleteMail(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 3) {
            sendLine(out, "DEL_ERR|Thiếu email_id hoặc actor_email");
            return;
        }
        int emailId = Integer.parseInt(parts[1].trim());
        String actorEmail = ValidationUtil.normalizeEmail(parts[2]);
        boolean ok = emailRepo.markDeleted(emailId, actorEmail);
        if (ok) {
            ServerMonitorService.getInstance().recordActivity(actorEmail, "IMAP", remoteIp);
            ServerMonitorService.getInstance().logInfo("IMAP", actorEmail, "Xóa mềm thư #" + emailId);
        }
        sendLine(out, ok ? "DEL_OK" : "DEL_ERR|Không xóa được thư #" + emailId);
    }

    private void handleGetAttachment(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 2) {
            sendLine(out, "ATTACH_ERR|Thiếu attachment_id");
            return;
        }
        int attachId = Integer.parseInt(parts[1].trim());
        Optional<EmailAttachment> opt = attachmentRepo.findByIdWithData(attachId);
        if (opt.isPresent()) {
            sendLine(out, "RES_ATTACH|" + JsonUtil.toJson(opt.get()));
        } else {
            sendLine(out, "ATTACH_ERR|Không tìm thấy tệp đính kèm #" + attachId);
        }
    }

    private void handleChatContacts(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 2) {
            sendLine(out, "-ERR|Thiếu email người dùng");
            return;
        }
        String email = ValidationUtil.normalizeEmail(parts[1]);
        ServerMonitorService.getInstance().recordActivity(email, "IMAP", remoteIp);
        List<String> contacts = chatRepo.findContactedEmails(email);
        sendLine(out, "RES_CONTACTS|" + JsonUtil.toJson(contacts));
    }

    private void handleChatSend(String rawLine, PrintWriter out) throws Exception {
        String[] parts = rawLine.split("\\|", 4);
        if (parts.length < 4) {
            sendLine(out, "CHAT_ERR|Thiếu tham số tin nhắn chat");
            return;
        }
        String sender = ValidationUtil.normalizeEmail(parts[1]);
        String receiver = ValidationUtil.normalizeEmail(parts[2]);
        String text = ValidationUtil.decodeSingleLine(parts[3]);

        if (!ValidationUtil.isValidEmailSyntax(sender) || !ValidationUtil.isValidEmailSyntax(receiver)) {
            sendLine(out, "CHAT_ERR|Địa chỉ email không hợp lệ");
            return;
        }
        ChatMessage saved = chatRepo.saveChatMessage(new ChatMessage(sender, receiver, text));
        ServerMonitorService.getInstance().recordActivity(sender, "IMAP", remoteIp);
        ServerMonitorService.getInstance().logInfo("IMAP", sender, "Gửi tin nhắn Chat tới " + receiver);
        sendLine(out, "CHAT_OK|" + JsonUtil.toJson(saved));
    }

    private void handleChatHistory(String[] parts, PrintWriter out) throws Exception {
        if (parts.length < 3) {
            sendLine(out, "-ERR|Thiếu tham số lấy lịch sử trò chuyện");
            return;
        }
        String email1 = ValidationUtil.normalizeEmail(parts[1]);
        String email2 = ValidationUtil.normalizeEmail(parts[2]);
        ServerMonitorService.getInstance().recordActivity(email1, "IMAP", remoteIp);
        List<ChatMessage> history = chatRepo.findConversation(email1, email2);
        sendLine(out, "RES_CHAT_HIST|" + JsonUtil.toJson(history));
    }

    private void sendLine(PrintWriter out, String msg) {
        out.print(msg + "\r\n");
        out.flush();
    }
}