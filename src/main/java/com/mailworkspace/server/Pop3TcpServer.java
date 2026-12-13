package com.mailworkspace.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;

import com.mailworkspace.repository.EmailRepository;
import com.mailworkspace.repository.UserRepository;
import com.mailworkspace.server.handler.Pop3SessionHandler;

public class Pop3TcpServer implements Runnable {
    private final int port;
    private final ExecutorService threadPool;
    private final UserRepository userRepo;
    private final EmailRepository emailRepo;
    private volatile boolean running = true;
    private ServerSocket serverSocket;

    public Pop3TcpServer(int port, ExecutorService threadPool, UserRepository userRepo, EmailRepository emailRepo) {
        this.port = port;
        this.threadPool = threadPool;
        this.userRepo = userRepo;
        this.emailRepo = emailRepo;
    }

    @Override
    public void run() {
        try (ServerSocket ss = new ServerSocket(port)) {
            this.serverSocket = ss;
            System.out.println("[POP3 Server] Đang lắng nghe tại cổng TCP " + port + "...");
            while (running) {
                Socket client = ss.accept();
                threadPool.submit(new Pop3SessionHandler(client, userRepo, emailRepo));
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("[POP3 Server] Lỗi cổng " + port + ": " + e.getMessage());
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
