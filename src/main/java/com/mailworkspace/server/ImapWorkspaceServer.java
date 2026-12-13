package com.mailworkspace.server;

import com.mailworkspace.repository.AttachmentRepository;
import com.mailworkspace.repository.ChatRepository;
import com.mailworkspace.repository.EmailRepository;
import com.mailworkspace.repository.UserRepository;
import com.mailworkspace.server.handler.ImapSessionHandler;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;

/**
 * ServerSocket lắng nghe cổng IMAP & Workspace (mặc định 1143).
 */
public class ImapWorkspaceServer implements Runnable {
    private final int port;
    private final ExecutorService threadPool;
    private final UserRepository userRepo;
    private final EmailRepository emailRepo;
    private final AttachmentRepository attachmentRepo;
    private final ChatRepository chatRepo;
    private volatile boolean running = true;
    private ServerSocket serverSocket;

    public ImapWorkspaceServer(int port,
                               ExecutorService threadPool,
                               UserRepository userRepo,
                               EmailRepository emailRepo,
                               AttachmentRepository attachmentRepo,
                               ChatRepository chatRepo) {
        this.port = port;
        this.threadPool = threadPool;
        this.userRepo = userRepo;
        this.emailRepo = emailRepo;
        this.attachmentRepo = attachmentRepo;
        this.chatRepo = chatRepo;
    }

    @Override
    public void run() {
        try (ServerSocket ss = new ServerSocket(port)) {
            this.serverSocket = ss;
            System.out.println("[IMAP & Workspace Server] Đang lắng nghe tại cổng TCP " + port + "...");
            while (running) {
                Socket client = ss.accept();
                threadPool.submit(new ImapSessionHandler(client, userRepo, emailRepo, attachmentRepo, chatRepo));
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("[IMAP & Workspace Server] Lỗi cổng " + port + ": " + e.getMessage());
            }
        }
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
        }
    }
}
