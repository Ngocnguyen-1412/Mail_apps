package com. mailworkspace.model;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.Base64;

/**
 * Thực thể ánh xạ 1-1 với bảng attachments trong PostgreSQL.
 */
public class EmailAttachment {
    private int attachmentId;
    private int emailId;
    private String fileName;
    private String fileType;
    private long fileSize;
    private String base64Data;
    private LocalDateTime uploadedAt;

    public EmailAttachment() {
    }

    public static EmailAttachment fromFile(File file) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        String mime = Files.probeContentType(file.toPath());
        if (mime == null || mime.isBlank()) {
            mime = "application/octet-stream";
        }
        EmailAttachment att = new EmailAttachment();
        att.setFileName(file.getName());
        att.setFileType(mime);
        att.setFileSize(bytes.length);
        att.setBase64Data(Base64.getEncoder().encodeToString(bytes));
        return att;
    }

    public void saveToDisk(File destination) throws IOException {
        if (base64Data == null || base64Data.isEmpty()) {
            throw new IOException("Không có dữ liệu tệp đính kèm để lưu.");
        }
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        byte[] bytes = Base64.getDecoder().decode(base64Data);
        Files.write(destination.toPath(), bytes);
    }

    public int getAttachmentId() {
        return attachmentId;
    }

    public void setAttachmentId(int attachmentId) {
        this.attachmentId = attachmentId;
    }

    public int getEmailId() {
        return emailId;
    }

    public void setEmailId(int emailId) {
        this.emailId = emailId;
    }

    public String getFileName() {
        return fileName == null ? "" : fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFileType() {
        return fileType == null ? "application/octet-stream" : fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    public String getBase64Data() {
        return base64Data;
    }

    public void setBase64Data(String base64Data) {
        this.base64Data = base64Data;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }
}
