package com.mailworkspace.client.network;

import com.fasterxml.jackson.core.type.TypeReference;
import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.model.ChatMessage;
import com.mailworkspace.util.JsonUtil;
import com.mailworkspace.util.ValidationUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Dịch vụ mạng cho tab Trò chuyện (Chat): lấy danh sách Đã liên lạc, lịch sử chat và gửi tin nhắn tức thời.
 */
public class ChatClientService {
    private String serverHost;
    private int serverPort;
    private String lastErrorMessage = "";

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
            lastErrorMessage = (resp != null && resp.contains("|")) ? resp.substring(resp.indexOf('|') + 1) : String.valueOf(resp);
            return false;
        } catch (Exception ex) {
            lastErrorMessage = ex.getMessage();
            return false;
        }
    }
}
