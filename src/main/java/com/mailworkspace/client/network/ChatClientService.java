package com.mailworkspace.client.network;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.core.type.TypeReference;
import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.model.ChatGroup;
import com.mailworkspace.model.ChatMessage;
import com.mailworkspace.util.JsonUtil;
import com.mailworkspace.util.ValidationUtil;

public class ChatClientService {
    private String serverHost;
    private int serverPort;
    private String lastErrorMessage = "";

    public static final class BroadcastResult {
        public final boolean success;
        public final int sentCount;
        public final int failCount;
        public final List<ChatMessage> messages;
        public final String errorMessage;

        public BroadcastResult(boolean success, int sentCount, int failCount, List<ChatMessage> messages, String errorMessage) {
            this.success = success;
            this.sentCount = sentCount;
            this.failCount = failCount;
            this.messages = messages == null ? new ArrayList<>() : messages;
            this.errorMessage = errorMessage == null ? "" : errorMessage;
        }
    }

    public ChatClientService() {
        this(ServerProperties.DEFAULT_SERVER_HOST, ServerProperties.IMAP_WORKSPACE_PORT);
    }

    public ChatClientService(String serverHost, int serverPort) {
        this.serverHost = (serverHost == null || serverHost.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : serverHost.trim();
        this.serverPort = serverPort > 0 ? serverPort : ServerProperties.IMAP_WORKSPACE_PORT;
    }

    public void setServerHost(String serverHost) {
        if (serverHost != null && !serverHost.isBlank()) {
            this.serverHost = serverHost.trim();
        }
    }

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }

    public List<String> getContactedEmails(String myEmail) {
        lastErrorMessage = "";
        try {
            TcpSocketClient client = new TcpSocketClient(serverHost, serverPort);
            String resp = client.sendSingleCommand("CHAT_CONTACTS|" + ValidationUtil.normalizeEmail(myEmail));
            if (resp != null && resp.startsWith("RES_CONTACTS|")) {
                String json = resp.substring("RES_CONTACTS|".length());
                return JsonUtil.fromJson(json, new TypeReference<List<String>>() {
                });
            }
            lastErrorMessage = resp == null ? "Không nhận được danh sách liên hệ" : resp;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return new ArrayList<>();
    }

    public List<ChatMessage> getChatHistory(String myEmail, String partnerEmail) {
        lastErrorMessage = "";
        try {
            TcpSocketClient client = new TcpSocketClient(serverHost, serverPort);
            String cmd = "CHAT_HISTORY|" + ValidationUtil.normalizeEmail(myEmail)
                    + "|" + ValidationUtil.normalizeEmail(partnerEmail);
            String resp = client.sendSingleCommand(cmd);
            if (resp != null && resp.startsWith("RES_CHAT_HIST|")) {
                String json = resp.substring("RES_CHAT_HIST|".length());
                return JsonUtil.fromJson(json, new TypeReference<List<ChatMessage>>() {
                });
            }
            lastErrorMessage = resp == null ? "Không tải được lịch sử trò chuyện" : resp;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return new ArrayList<>();
    }

    public boolean sendChatMessage(String fromEmail, String toEmail, String messageText) {
        lastErrorMessage = "";
        try {
            TcpSocketClient client = new TcpSocketClient(serverHost, serverPort);
            String encodedMsg = ValidationUtil.encodeSingleLine(messageText);
            String cmd = "CHAT_SEND|" + ValidationUtil.normalizeEmail(fromEmail)
                    + "|" + ValidationUtil.normalizeEmail(toEmail)
                    + "|" + encodedMsg;
            String resp = client.sendSingleCommand(cmd);
            if (resp != null && resp.startsWith("CHAT_OK|")) {
                return true;
            }
            lastErrorMessage = extractMessage(resp);
            return false;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
            return false;
        }
    }

    public BroadcastResult sendBroadcastMessage(String fromEmail, List<String> toEmails, String messageText) {
        lastErrorMessage = "";
        try {
            List<String> cleaned = new ArrayList<>();
            if (toEmails != null) {
                for (String email : toEmails) {
                    String n = ValidationUtil.normalizeEmail(email);
                    if (!n.isEmpty()) {
                        cleaned.add(n);
                    }
                }
            }
            String csv = String.join(",", cleaned);
            String encodedMsg = ValidationUtil.encodeSingleLine(messageText);
            String cmd = "CHAT_MULTI_SEND|" + ValidationUtil.normalizeEmail(fromEmail)
                    + "|" + csv
                    + "|" + encodedMsg;
            TcpSocketClient client = new TcpSocketClient(serverHost, serverPort);
            String resp = client.sendSingleCommand(cmd);
            if (resp != null && resp.startsWith("CHAT_MULTI_OK|")) {
                String[] parts = resp.split("\\|", 4);
                int sent = parts.length >= 2 ? Integer.parseInt(parts[1].trim()) : 0;
                int failed = parts.length >= 3 ? Integer.parseInt(parts[2].trim()) : 0;
                List<ChatMessage> saved = parts.length >= 4
                        ? JsonUtil.fromJson(parts[3], new TypeReference<List<ChatMessage>>() {
                })
                        : new ArrayList<>();
                return new BroadcastResult(true, sent, failed, saved, "");
            }
            lastErrorMessage = extractMessage(resp);
            return new BroadcastResult(false, 0, cleaned.size(), new ArrayList<>(), lastErrorMessage);
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
            return new BroadcastResult(false, 0, toEmails == null ? 0 : toEmails.size(), new ArrayList<>(), lastErrorMessage);
        }
    }

    public ChatGroup createGroup(String creatorEmail, String groupName, List<String> memberEmails) {
        lastErrorMessage = "";
        try {
            List<String> cleanedMembers = new ArrayList<>();
            if (memberEmails != null) {
                for (String m : memberEmails) {
                    String n = ValidationUtil.normalizeEmail(m);
                    if (!n.isEmpty()) {
                        cleanedMembers.add(n);
                    }
                }
            }
            String csvMembers = String.join(",", cleanedMembers);
            String encodedName = ValidationUtil.encodeSingleLine(groupName == null ? "" : groupName.trim());
            String cmd = "GROUP_CREATE|" + ValidationUtil.normalizeEmail(creatorEmail)
                    + "|" + csvMembers
                    + "|" + encodedName;
            TcpSocketClient client = new TcpSocketClient(serverHost, serverPort);
            String resp = client.sendSingleCommand(cmd);
            if (resp != null && resp.startsWith("GROUP_OK|")) {
                return JsonUtil.fromJson(resp.substring("GROUP_OK|".length()), ChatGroup.class);
            }
            lastErrorMessage = extractMessage(resp);
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return null;
    }

    public List<ChatGroup> getGroups(String userEmail) {
        lastErrorMessage = "";
        try {
            TcpSocketClient client = new TcpSocketClient(serverHost, serverPort);
            String resp = client.sendSingleCommand("GROUP_LIST|" + ValidationUtil.normalizeEmail(userEmail));
            if (resp != null && resp.startsWith("RES_GROUPS|")) {
                String json = resp.substring("RES_GROUPS|".length());
                return JsonUtil.fromJson(json, new TypeReference<List<ChatGroup>>() {
                });
            }
            lastErrorMessage = extractMessage(resp);
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return new ArrayList<>();
    }

    public List<ChatMessage> getGroupHistory(int groupId, String userEmail) {
        return getGroupHistory(groupId, userEmail, 0);
    }

    public List<ChatMessage> getGroupHistory(int groupId, String userEmail, int afterMessageId) {
        lastErrorMessage = "";
        try {
            TcpSocketClient client = new TcpSocketClient(serverHost, serverPort);
            String cmd = "GROUP_HISTORY|" + groupId
                    + "|" + ValidationUtil.normalizeEmail(userEmail)
                    + "|" + Math.max(0, afterMessageId);
            String resp = client.sendSingleCommand(cmd);
            if (resp != null && resp.startsWith("RES_GROUP_HIST|")) {
                String json = resp.substring("RES_GROUP_HIST|".length());
                return JsonUtil.fromJson(json, new TypeReference<List<ChatMessage>>() {
                });
            }
            lastErrorMessage = extractMessage(resp);
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return new ArrayList<>();
    }

    public ChatMessage sendGroupMessage(int groupId, String senderEmail, String messageText) {
        lastErrorMessage = "";
        try {
            TcpSocketClient client = new TcpSocketClient(serverHost, serverPort);
            String encodedMsg = ValidationUtil.encodeSingleLine(messageText);
            String cmd = "GROUP_SEND|" + groupId
                    + "|" + ValidationUtil.normalizeEmail(senderEmail)
                    + "|" + encodedMsg;
            String resp = client.sendSingleCommand(cmd);
            if (resp != null && resp.startsWith("GROUP_MSG_OK|")) {
                return JsonUtil.fromJson(resp.substring("GROUP_MSG_OK|".length()), ChatMessage.class);
            }
            lastErrorMessage = extractMessage(resp);
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
        }
        return null;
    }

    private String extractMessage(String resp) {
        if (resp == null) {
            return "Không nhận được phản hồi từ Server";
        }
        return resp.contains("|") ? resp.substring(resp.indexOf('|') + 1) : resp;
    }
}
