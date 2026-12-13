package com.mailworkspace.server;

import com.mailworkspace.repository.EmailRepository;
import com.mailworkspace.server.handler.SmtpSessionHandler;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;

/**
 * ServerSocket lắng nghe cổng SMTP cục bộ (mặc định 2525).
 */
public class SmtpTcpServer implements Runnable {
    private final int port;
    private final ExecutorService threadPool;
    private final EmailRepository emailRepo;
    private volatile boolean running = true;
    private ServerSocket serverSocket;

    public SmtpTcpServer(int port, ExecutorService threadPool, EmailRepository emailRepo) {
        this.port = port;
        this.threadPool = threadPool;
        this.emailRepo = emailRepo;
    }

    @Override
    public void run() {
        try (ServerSocket ss = new ServerSocket(port)) {
            this.serverSocket = ss;
            System.out.println("[SMTP Server] Đang lắng nghe tại cổng TCP " + port + "...");
            while (running) {
                Socket client = ss.accept();
                threadPool.submit(new SmtpSessionHandler(client, emailRepo));
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("[SMTP Server] Lỗi cổng " + port + ": " + e.getMessage());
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
