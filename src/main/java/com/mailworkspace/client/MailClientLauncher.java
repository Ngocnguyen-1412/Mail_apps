package com.mailworkspace.client;

import com.mailworkspace.client.ui.MailClientGUI;

/**
 * Điểm khởi chạy phân hệ Mail Client (Giao diện Mail Workspace).
 * Lưu ý: Cần chạy MailServerLauncher trước để mở 3 cổng TCP (2525, 1143, 1110).
 */
public class MailClientLauncher {
    public static void main(String[] args) {
        MailClientGUI.launch();
    }
}
