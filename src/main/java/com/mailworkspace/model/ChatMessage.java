package com.mailworkspace.model;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mailworkspace.util.ValidationUtil;

public class ChatMessage {
    private int messageId;
    private int groupId;
    private String senderEmail;
    private String receiverEmail;
    private String messageText;
    private boolean read;
    private LocalDateTime sentAt;

    public ChatMessage() {
    }

    public ChatMessage(String senderEmail, String receiverEmail, String messageText) {
        this.senderEmail = senderEmail;
        this.receiverEmail = receiverEmail;
        this.messageText = messageText;
        this.sentAt = LocalDateTime.now();
    }

    public ChatMessage(int groupId, String senderEmail, String messageText) {
        this.groupId = groupId;
        this.senderEmail = senderEmail;
        this.receiverEmail = "";
        this.messageText = messageText;
        this.sentAt = LocalDateTime.now();
    }

    public int getMessageId() {
        return messageId;
    }

    public void setMessageId(int messageId) {
        this.messageId = messageId;
    }

    public int getGroupId() {
        return groupId;
    }

    public void setGroupId(int groupId) {
        this.groupId = groupId;
    }

    public String getSenderEmail() {
        return senderEmail == null ? "" : senderEmail;
    }

    public void setSenderEmail(String senderEmail) {
        this.senderEmail = senderEmail;
    }

    public String getReceiverEmail() {
        return receiverEmail == null ? "" : receiverEmail;
    }

    public void setReceiverEmail(String receiverEmail) {
        this.receiverEmail = receiverEmail;
    }

    public String getMessageText() {
        return messageText == null ? "" : messageText;
    }

    public void setMessageText(String messageText) {
        this.messageText = messageText;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }

    @JsonIgnore
    public String getFormattedSentAt() {
        return ValidationUtil.formatTime(sentAt);
    }
}
