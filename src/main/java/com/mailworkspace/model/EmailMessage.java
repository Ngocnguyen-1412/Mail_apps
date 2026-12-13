package com.mailworkspace.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mailworkspace.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Thực thể ánh xạ 1-1 với bảng emails trong PostgreSQL.
 */
public class EmailMessage {
    private int emailId;
    private String senderEmail;
    private String recipientEmail;
    private String subject;
    private String body;
    private String sendMethod = "LOCAL_TCP";
    private boolean read;
    private boolean starred;
    private boolean deletedBySender;
    private boolean deletedByRecipient;
    private boolean hasAttachment;
    private String attachmentSummary = "";
    private LocalDateTime sentAt;
    private List<EmailAttachment> attachments = new ArrayList<>();

    public EmailMessage() {
    }

    public int getEmailId() {
        return emailId;
    }

    public void setEmailId(int emailId) {
        this.emailId = emailId;
    }

    public String getSenderEmail() {
        return senderEmail == null ? "" : senderEmail;
    }

    public void setSenderEmail(String senderEmail) {
        this.senderEmail = senderEmail;
    }

    public String getRecipientEmail() {
        return recipientEmail == null ? "" : recipientEmail;
    }

    public void setRecipientEmail(String recipientEmail) {
        this.recipientEmail = recipientEmail;
    }

    public String getSubject() {
        return subject == null ? "" : subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getBody() {
        return body == null ? "" : body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public String getSendMethod() {
        return (sendMethod == null || sendMethod.isBlank()) ? "LOCAL_TCP" : sendMethod;
    }

    public void setSendMethod(String sendMethod) {
        this.sendMethod = sendMethod;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public boolean isStarred() {
        return starred;
    }

    public void setStarred(boolean starred) {
        this.starred = starred;
    }

    public boolean isDeletedBySender() {
        return deletedBySender;
    }

    public void setDeletedBySender(boolean deletedBySender) {
        this.deletedBySender = deletedBySender;
    }

    public boolean isDeletedByRecipient() {
        return deletedByRecipient;
    }

    public void setDeletedByRecipient(boolean deletedByRecipient) {
        this.deletedByRecipient = deletedByRecipient;
    }

    public boolean isHasAttachment() {
        return hasAttachment;
    }

    public void setHasAttachment(boolean hasAttachment) {
        this.hasAttachment = hasAttachment;
    }

    public String getAttachmentSummary() {
        return attachmentSummary == null ? "" : attachmentSummary;
    }

    public void setAttachmentSummary(String attachmentSummary) {
        this.attachmentSummary = attachmentSummary;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }

    public List<EmailAttachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<EmailAttachment> attachments) {
        this.attachments = (attachments == null) ? new ArrayList<>() : attachments;
    }

    @JsonIgnore
    public String getFormattedSentAt() {
        return ValidationUtil.formatTime(sentAt);
    }
}
