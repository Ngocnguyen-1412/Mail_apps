-- ============================================================================
-- SCRIPT KHỞI TẠO CƠ SỞ DỮ LIỆU POSTGRESQL CHO MAIL WORKSPACE
-- ============================================================================
-- Bước 1: Tạo cơ sở dữ liệu (chạy riêng trên database mặc định 'postgres'):
--   CREATE DATABASE mail_workspace_db WITH ENCODING 'UTF8';
--
-- Bước 2: Kết nối vào database 'mail_workspace_db' rồi chạy toàn bộ script dưới đây.
-- ============================================================================

-- 1. Bảng USERS: Quản lý tài khoản, cấu hình giao thức TCP/IP và liên kết Gmail thực tế
CREATE TABLE IF NOT EXISTS users (
    user_id SERIAL PRIMARY KEY,
    email VARCHAR(150) UNIQUE NOT NULL,                  -- VD: alice@gmail.com
    password_hash VARCHAR(255) NOT NULL,                 -- Mật khẩu (>= 8 ký tự, băm BCrypt)
    display_name VARCHAR(100),
    -- Cấu hình liên kết Gmail thực tế (Màn hình Settings - Mục 1)
    real_gmail_address VARCHAR(150),                     -- Địa chỉ Gmail thật
    gmail_app_password VARCHAR(64),                      -- App Password 16 ký tự của Google
    is_gmail_linked BOOLEAN DEFAULT FALSE,               -- Trạng thái: Đã xác nhận / Chưa liên kết
    -- Cấu hình Giao thức TCP/IP (Màn hình Settings - Mục 2)
    receive_protocol VARCHAR(10) DEFAULT 'IMAP',         -- 'IMAP' (Port 1143) hoặc 'POP3' (Port 1110)
    tcp_server_host VARCHAR(100) DEFAULT '127.0.0.1',    -- Mặc định 127.0.0.1
    smtp_server_port INT DEFAULT 2525,                   -- Mặc định 2525
    email_signature TEXT DEFAULT '',                     -- Chữ ký email mặc định
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_login TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE users ADD COLUMN IF NOT EXISTS email_signature TEXT DEFAULT '';

-- 2. Bảng EMAILS: Lưu trữ toàn bộ thư gửi/nhận (Hộp thư đến & Thư đã gửi)
CREATE TABLE IF NOT EXISTS emails (
    email_id SERIAL PRIMARY KEY,
    sender_email VARCHAR(150) NOT NULL,                  -- Từ (From)
    recipient_email VARCHAR(150) NOT NULL,               -- Đến (Email nhận)
    subject VARCHAR(255) NOT NULL,                       -- Chủ đề (Subject)
    body TEXT NOT NULL,                                  -- Nội dung bức thư
    send_method VARCHAR(30) DEFAULT 'LOCAL_TCP',         -- 'LOCAL_TCP' (Port 2525) hoặc 'GMAIL_TLS_587'
    is_read BOOLEAN DEFAULT FALSE,                       -- Trạng thái Đã đọc / Chưa đọc
    is_starred BOOLEAN DEFAULT FALSE,                    -- Đánh dấu thư quan trọng
    is_deleted_by_sender BOOLEAN DEFAULT FALSE,          -- Xóa mềm khỏi mục "Thư đã gửi"
    is_deleted_by_recipient BOOLEAN DEFAULT FALSE,       -- Xóa mềm khỏi mục "Hộp thư đến"
    has_attachment BOOLEAN DEFAULT FALSE,                -- Cờ báo có tệp đính kèm (cột "Tệp")
    attachment_summary VARCHAR(255) DEFAULT '',          -- Tên file hiển thị nhanh trên bảng Inbox/Sent
    sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP          -- Thời gian gửi/nhận
);

-- 3. Bảng ATTACHMENTS: Lưu trữ tệp đính kèm của mỗi bức thư
CREATE TABLE IF NOT EXISTS attachments (
    attachment_id SERIAL PRIMARY KEY,
    email_id INT NOT NULL REFERENCES emails(email_id) ON DELETE CASCADE,
    file_name VARCHAR(255) NOT NULL,                     -- Tên tệp gốc (VD: ado.jpg, bao_cao.pdf)
    file_type VARCHAR(100),                              -- MIME type (VD: image/jpeg, application/pdf)
    file_size BIGINT NOT NULL,                           -- Kích thước tệp (bytes)
    base64_data TEXT NOT NULL,                           -- Nội dung tệp mã hóa Base64
    uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 4. Bảng CHAT_MESSAGES: Lưu lịch sử mục "Trò chuyện" giữa các Email đã liên lạc
CREATE TABLE IF NOT EXISTS chat_messages (
    message_id SERIAL PRIMARY KEY,
    sender_email VARCHAR(150) NOT NULL,
    receiver_email VARCHAR(150) NOT NULL,
    message_text TEXT NOT NULL,
    is_read BOOLEAN DEFAULT FALSE,
    sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS chat_groups (
    group_id SERIAL PRIMARY KEY,
    group_name VARCHAR(120) NOT NULL,
    created_by VARCHAR(150) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS chat_group_members (
    group_id INT NOT NULL REFERENCES chat_groups(group_id) ON DELETE CASCADE,
    member_email VARCHAR(150) NOT NULL,
    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (group_id, member_email)
);

CREATE TABLE IF NOT EXISTS chat_group_messages (
    message_id SERIAL PRIMARY KEY,
    group_id INT NOT NULL REFERENCES chat_groups(group_id) ON DELETE CASCADE,
    sender_email VARCHAR(150) NOT NULL,
    message_text TEXT NOT NULL,
    sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 5. Chỉ mục (Indexes) tối ưu truy vấn
CREATE INDEX IF NOT EXISTS idx_emails_recipient
    ON emails(recipient_email, is_deleted_by_recipient, sent_at DESC);
CREATE INDEX IF NOT EXISTS idx_emails_sender
    ON emails(sender_email, is_deleted_by_sender, sent_at DESC);
CREATE INDEX IF NOT EXISTS idx_attachments_email
    ON attachments(email_id);
CREATE INDEX IF NOT EXISTS idx_chat_participants
    ON chat_messages(sender_email, receiver_email, sent_at ASC);
CREATE INDEX IF NOT EXISTS idx_chat_groups_creator
    ON chat_groups(created_by);
CREATE INDEX IF NOT EXISTS idx_chat_group_members_email
    ON chat_group_members(member_email, group_id);
CREATE INDEX IF NOT EXISTS idx_chat_group_messages_group
    ON chat_group_messages(group_id, sent_at ASC, message_id ASC);
