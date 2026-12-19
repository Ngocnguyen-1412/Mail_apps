package com.mailworkspace.client.network;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.core.type.TypeReference;
import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.model.EmailAttachment;
import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.model.UserAccount;
import com.mailworkspace.util.JsonUtil;
import com.mailworkspace.util.ValidationUtil;

public class MailSyncClientService {
    private String serverHost;
    private int imapPort;
    private int pop3Port;
    private String lastErrorMessage = "";

    public MailSyncClientService() {
        this(ServerProperties.DEFAULT_SERVER_HOST, ServerProperties.IMAP_WORKSPACE_PORT, ServerProperties.POP3_PORT);
    }

    public MailSyncClientService(String serverHost, int imapPort, int pop3Port) {
        this.serverHost = (serverHost == null || serverHost.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : serverHost.trim();
        this.imapPort = imapPort > 0 ? imapPort : ServerProperties.IMAP_WORKSPACE_PORT;
        this.pop3Port = pop3Port > 0 ? pop3Port : ServerProperties.POP3_PORT;
    }

    public void setServerHost(String serverHost) {
        if (serverHost != null && !serverHost.isBlank()) {
            this.serverHost = serverHost.trim();
        }
    }

    public String getServerHost() {
        return serverHost;
    }

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }

    private String sendImapCmd(String command) throws IOException {
        TcpSocketClient client = new TcpSocketClient(serverHost, imapPort);
        return client.sendSingleCommand(command);
    }

    public UserAccount loginOrRegister(String cmd, String email, String password) {
        lastErrorMessage = "";
        try {
            String resp = sendImapCmd(cmd + "|" + ValidationUtil.normalizeEmail(email) + "|" + password.trim());
            if (resp == null) {
                lastErrorMessage = "Không nhận được phản hồi từ Mail Server (" + serverHost + ":" + imapPort + ").";
                return null;
            }
            if (resp.startsWith("LOGIN_OK|") || resp.startsWith("REG_OK|")) {
                String json = resp.substring(resp.indexOf('|') + 1);
                return JsonUtil.fromJson(json, UserAccount.class);
            }
            lastErrorMessage = resp.contains("|") ? resp.substring(resp.indexOf('|') + 1) : resp;
            return null;
        } catch (Exception ex) {
            lastErrorMessage = "Không kết nối được Mail Server (" + serverHost + ":" + imapPort + "): " + ex.getMessage();
            return null;
        }
    }

    public void logout(String email) {
        try {
            if (email != null && !email.isBlank()) {
                sendImapCmd("AUTH_LOGOUT|" + ValidationUtil.normalizeEmail(email));
            }
        } catch (Exception ignored) {
        }
    }

    public boolean changePassword(String email, String newPassword) {
        lastErrorMessage = "";
        try {
            String resp = sendImapCmd("AUTH_PASSWD|" + ValidationUtil.normalizeEmail(email) + "|" + newPassword.trim());
            if ("PASSWD_OK".equals(resp)) {
                return true;
            }
            lastErrorMessage = (resp != null && resp.contains("|")) ? resp.substring(resp.indexOf('|') + 1) : String.valueOf(resp);
            return false;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
            return false;
        }
    }

    public boolean updateGmailSettings(String email, String realGmail, String appPassword, boolean verified) {
        lastErrorMessage = "";
        try {
            String cmd = "CFG_GMAIL|" + ValidationUtil.normalizeEmail(email)
                    + "|" + (realGmail == null ? "" : realGmail.trim())
                    + "|" + (appPassword == null ? "" : appPassword.replace(" ", "").trim())
                    + "|" + verified;
            String resp = sendImapCmd(cmd);
            return "CFG_OK".equals(resp);
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
            return false;
        }
    }

    public boolean updateProtocolSettings(String email, String protocol, String tcpHost, int smtpPort) {
        lastErrorMessage = "";
        try {
            String cmd = "CFG_PROTOCOL|" + ValidationUtil.normalizeEmail(email)
                    + "|" + protocol
                    + "|" + tcpHost
                    + "|" + smtpPort;
            String resp = sendImapCmd(cmd);
            return "CFG_OK".equals(resp);
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
            return false;
        }
    }

    public boolean updateSignature(String email, String signature) {
        lastErrorMessage = "";
        try {
            String encoded = ValidationUtil.encodeSingleLine(signature);
            String cmd = "CFG_SIGNATURE|" + ValidationUtil.normalizeEmail(email) + "|" + encoded;
            String resp = sendImapCmd(cmd);
            if ("CFG_OK".equals(resp)) {
                return true;
            }
            lastErrorMessage = (resp != null && resp.contains("|")) ? resp.substring(resp.indexOf('|') + 1) : String.valueOf(resp);
            return false;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
            return false;
        }
    }

    public List<EmailMessage> fetchMailboxImap(String folder, String email, String keyword) {
        lastErrorMessage = "";
        try {
            String cmdPrefix = "SENT".equalsIgnoreCase(folder) ? "IMAP_SENT" : "IMAP_INBOX";
            String kw = keyword == null ? "" : keyword.replace("|", " ").trim();
            String resp = sendImapCmd(cmdPrefix + "|" + ValidationUtil.normalizeEmail(email) + "|" + kw);
            if (resp != null && (resp.startsWith("RES_INBOX|") || resp.startsWith("RES_SENT|"))) {
                String json = resp.substring(resp.indexOf('|') + 1);
                return JsonUtil.fromJson(json, new TypeReference<List<EmailMessage>>() {
                });
            }
            lastErrorMessage = resp == null ? "Mất kết nối Server" : resp;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return new ArrayList<>();
    }

    public List<EmailMessage> fetchInboxPop3(String email, String plainPassword) {
        lastErrorMessage = "";
        List<EmailMessage> results = new ArrayList<>();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(serverHost, pop3Port), ServerProperties.SOCKET_CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(ServerProperties.SOCKET_READ_TIMEOUT_MS);

            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            String greeting = in.readLine();
            if (greeting == null || !greeting.startsWith("+OK")) {
                throw new IOException("POP3 Server không sẵn sàng: " + greeting);
            }

            out.print("USER " + ValidationUtil.normalizeEmail(email) + "\r\n");
            out.flush();
            String userResp = in.readLine();
            if (userResp == null || !userResp.startsWith("+OK")) {
                throw new IOException("POP3 USER thất bại: " + userResp);
            }

            out.print("PASS " + (plainPassword == null ? "" : plainPassword) + "\r\n");
            out.flush();
            String passResp = in.readLine();
            if (passResp == null || !passResp.startsWith("+OK")) {
                throw new IOException("POP3 PASS thất bại: " + passResp);
            }

            out.print("STAT\r\n");
            out.flush();
            in.readLine();

            out.print("LIST\r\n");
            out.flush();
            String listHeader = in.readLine();
            List<Integer> emailIds = new ArrayList<>();
            if (listHeader != null && listHeader.startsWith("+OK")) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (".".equals(line.trim())) {
                        break;
                    }
                    String[] toks = line.trim().split("\\s+");
                    if (toks.length >= 1) {
                        try {
                            emailIds.add(Integer.parseInt(toks[0]));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }

            for (int id : emailIds) {
                out.print("RETR " + id + "\r\n");
                out.flush();
                String retrResp = in.readLine();
                if (retrResp != null && retrResp.startsWith("+OK|")) {
                    String json = retrResp.substring(4);
                    results.add(JsonUtil.fromJson(json, EmailMessage.class));
                }
            }

            out.print("QUIT\r\n");
            out.flush();
            in.readLine();
        } catch (Exception ex) {
            lastErrorMessage = "Lỗi đồng bộ POP3 (" + serverHost + ":" + pop3Port + "): " + ex.getMessage();
        }
        return results;
    }

    public EmailMessage fetchEmailDetails(int emailId) {
        try {
            String resp = sendImapCmd("RETR " + emailId);
            if (resp != null && resp.startsWith("+OK|")) {
                return JsonUtil.fromJson(resp.substring(4), EmailMessage.class);
            }
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return null;
    }

    public EmailMessage fetchEmailForForward(int emailId) {
        lastErrorMessage = "";
        if (emailId <= 0) {
            lastErrorMessage = "email_id không hợp lệ";
            return null;
        }
        try {
            String resp = sendImapCmd("MAIL_FWD_DATA|" + emailId);
            if (resp != null && resp.startsWith("RES_FWD|")) {
                return JsonUtil.fromJson(resp.substring("RES_FWD|".length()), EmailMessage.class);
            }
            lastErrorMessage = (resp != null && resp.contains("|")) ? resp.substring(resp.indexOf('|') + 1) : "Không tải được dữ liệu chuyển tiếp";
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return null;
    }

    public boolean markAsRead(int emailId) {
        try {
            String resp = sendImapCmd("MAIL_READ|" + emailId);
            return "READ_OK".equals(resp);
        } catch (Exception ex) {
            return false;
        }
    }

    public boolean deleteMail(int emailId, String actorEmail, String receiveProtocol, String plainPassword) {
        return deleteMail(emailId, actorEmail, receiveProtocol, plainPassword, "");
    }

    public boolean deleteMail(int emailId, String actorEmail, String receiveProtocol, String plainPassword, String folder) {
        lastErrorMessage = "";
        String safeFolder = folder == null ? "" : folder.trim().toUpperCase();
        try {
            if (!"SENT".equals(safeFolder)
                    && "POP3".equalsIgnoreCase(receiveProtocol)
                    && plainPassword != null && !plainPassword.isEmpty()) {
                try (Socket socket = new Socket()) {
                    socket.connect(new InetSocketAddress(serverHost, pop3Port), ServerProperties.SOCKET_CONNECT_TIMEOUT_MS);
                    socket.setSoTimeout(ServerProperties.SOCKET_READ_TIMEOUT_MS);
                    BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
                    in.readLine();
                    out.print("USER " + ValidationUtil.normalizeEmail(actorEmail) + "\r\n");
                    out.flush();
                    in.readLine();
                    out.print("PASS " + plainPassword + "\r\n");
                    out.flush();
                    String auth = in.readLine();
                    if (auth != null && auth.startsWith("+OK")) {
                        out.print("DELE " + emailId + "\r\n");
                        out.flush();
                        String delResp = in.readLine();
                        out.print("QUIT\r\n");
                        out.flush();
                        if (delResp != null && delResp.startsWith("+OK")) {
                            return true;
                        }
                    }
                }
            }
            String cmd = "MAIL_DEL|" + emailId + "|" + ValidationUtil.normalizeEmail(actorEmail);
            if (!safeFolder.isEmpty()) {
                cmd = cmd + "|" + safeFolder;
            }
            String resp = sendImapCmd(cmd);
            if ("DEL_OK".equals(resp)) {
                return true;
            }
            lastErrorMessage = (resp != null && resp.contains("|")) ? resp.substring(resp.indexOf('|') + 1) : String.valueOf(resp);
            return false;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
            return false;
        }
    }

    public EmailAttachment fetchAttachmentData(int attachmentId) {
        lastErrorMessage = "";
        try {
            String resp = sendImapCmd("ATTACH_GET|" + attachmentId);
            if (resp != null && resp.startsWith("RES_ATTACH|")) {
                return JsonUtil.fromJson(resp.substring("RES_ATTACH|".length()), EmailAttachment.class);
            }
            lastErrorMessage = resp == null ? "Không tải được tệp đính kèm" : resp;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return null;
    }

    public boolean downloadAttachment(int attachmentId, File destination) {
        EmailAttachment att = fetchAttachmentData(attachmentId);
        if (att == null) {
            return false;
        }
        try {
            att.saveToDisk(destination);
            return true;
        } catch (IOException ex) {
            lastErrorMessage = ex.getMessage();
            return false;
        }
    }
}
