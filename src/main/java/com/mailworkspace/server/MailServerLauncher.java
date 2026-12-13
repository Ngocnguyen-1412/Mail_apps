package com.mailworkspace.server;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;

import com.mailworkspace.config.DatabaseConfig;
import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.repository.AttachmentRepository;
import com.mailworkspace.repository.ChatRepository;
import com.mailworkspace.repository.EmailRepository;
import com.mailworkspace.repository.UserRepository;


public class MailServerLauncher {
    private ExecutorService threadPool;
    private SmtpTcpServer smtpServer;
    private ImapWorkspaceServer imapServer;
    private Pop3TcpServer pop3Server;
    private volatile long startedAtMillis = 0L;

    public void startAllServers() throws Exception {
        System.out.println("==========================================================");
        System.out.println("   KHỞI ĐỘNG MAIL WORKSPACE SERVER ");
        System.out.println("==========================================================");

        DatabaseConfig.initialize();
        DatabaseConfig.initDatabaseSchema();
        System.out.println("[PostgreSQL] Kết nối HikariCP & kiểm tra lược đồ bảng thành công.");

        UserRepository userRepo = new UserRepository();
        AttachmentRepository attachmentRepo = new AttachmentRepository();
        EmailRepository emailRepo = new EmailRepository(attachmentRepo);
        ChatRepository chatRepo = new ChatRepository();

        userRepo.ensureSampleAccounts();
        System.out.println("[PostgreSQL] Tài khoản mẫu sẵn sàng: alice@gmail.com / bob@hotmail.com (pass: 12345678)");

        threadPool = Executors.newFixedThreadPool(ServerProperties.SERVER_THREAD_POOL_SIZE);

        smtpServer = new SmtpTcpServer(ServerProperties.SMTP_PORT, threadPool, emailRepo);
        imapServer = new ImapWorkspaceServer(ServerProperties.IMAP_WORKSPACE_PORT, threadPool, userRepo, emailRepo, attachmentRepo, chatRepo);
        pop3Server = new Pop3TcpServer(ServerProperties.POP3_PORT, threadPool, userRepo, emailRepo);

        Thread tSmtp = new Thread(smtpServer, "SMTP-Accept-Thread");
        Thread tImap = new Thread(imapServer, "IMAP-Accept-Thread");
        Thread tPop3 = new Thread(pop3Server, "POP3-Accept-Thread");

        tSmtp.start();
        tImap.start();
        tPop3.start();

        startedAtMillis = System.currentTimeMillis();

        Runtime.getRuntime().addShutdownHook(new Thread(this::stopAllServers, "Server-Shutdown-Hook"));

        System.out.println("----------------------------------------------------------");
        System.out.println("  • SMTP Server           : " + ServerProperties.DEFAULT_SERVER_HOST + ":" + ServerProperties.SMTP_PORT);
        System.out.println("  • IMAP & Workspace Hub  : " + ServerProperties.DEFAULT_SERVER_HOST + ":" + ServerProperties.IMAP_WORKSPACE_PORT);
        System.out.println("  • POP3 Server           : " + ServerProperties.DEFAULT_SERVER_HOST + ":" + ServerProperties.POP3_PORT);
        System.out.println("==========================================================");
    }

    public long getStartedAtMillis() {
    return startedAtMillis;
    }

    public int[] getThreadPoolStats() {
    if (threadPool instanceof ThreadPoolExecutor tpe) {
        return new int[]{tpe.getActiveCount(), tpe.getPoolSize(), tpe.getMaximumPoolSize()};
    }
    return new int[]{0, 0, ServerProperties.SERVER_THREAD_POOL_SIZE};
    }

    public void stopAllServers() {
        startedAtMillis = 0L;
        ServerMonitorService.getInstance().clearOnlineSessions();
        System.out.println("\n[MailServerLauncher] Đang dừng toàn bộ các dịch vụ Server...");
        if (smtpServer != null) smtpServer.stop();
        if (imapServer != null) imapServer.stop();
        if (pop3Server != null) pop3Server.stop();
        if (threadPool != null) threadPool.shutdownNow();
        DatabaseConfig.shutdown();
    }

    public static void main(String[] args) {
        MailServerLauncher launcher = new MailServerLauncher();
        try {
            launcher.startAllServers();
        } catch (Exception e) {
            System.err.println("[MailServerLauncher] Không thể khởi động Server: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
