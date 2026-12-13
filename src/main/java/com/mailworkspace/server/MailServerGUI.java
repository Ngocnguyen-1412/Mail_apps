package com.mailworkspace.server;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

import com.mailworkspace.config.DatabaseConfig;
import com.mailworkspace.config.EnvConfig;
import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.repository.ServerStatsRepository;
import com.mailworkspace.repository.ServerStatsRepository.DailyEmailStat;
import com.mailworkspace.repository.ServerStatsRepository.SystemOverviewStats;
import com.mailworkspace.repository.ServerStatsRepository.TopUserStat;
import com.mailworkspace.repository.ServerStatsRepository.UserMonitorRow;
import com.mailworkspace.server.ServerMonitorService.OnlineSession;
import com.mailworkspace.server.ServerMonitorService.ServerLogEntry;
import com.mailworkspace.util.ValidationUtil;

/**
 * Giao diện quản trị và giám sát hệ thống Mail Workspace Server (Dashboard 4 Tab):
 * 1. Tổng quan hệ thống (4 dịch vụ, KPI, tài nguyên JVM/ThreadPool/HikariCP)
 * 2. Người dùng & Trực tuyến (Danh sách đăng ký, Online/Offline thời gian thực)
 * 3. Thống kê Email (Kênh gửi, biểu đồ 7 ngày Graphics2D, Top người dùng)
 * 4. Bảng Log (Cấu trúc 5 cột, lọc dịch vụ/mức độ/từ khóa, xuất CSV)
 */
public class MailServerGUI extends JFrame {
    private static final Color COL_BG = new Color(246, 248, 252);
    private static final Color COL_SURFACE = Color.WHITE;
    private static final Color COL_SUBTLE = new Color(248, 250, 253);
    private static final Color COL_BORDER = new Color(226, 232, 240);
    private static final Color COL_PRIMARY = new Color(11, 87, 208);
    private static final Color COL_SUCCESS = new Color(22, 163, 74);
    private static final Color COL_WARNING = new Color(217, 119, 6);
    private static final Color COL_DANGER = new Color(220, 38, 38);
    private static final Color COL_TEXT = new Color(15, 23, 42);
    private static final Color COL_MUTED = new Color(100, 116, 139);

    private static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 18);
    private static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 14);
    private static final Font FONT_KPI = new Font("Segoe UI", Font.BOLD, 24);
    private static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    private static final Font FONT_PLAIN = new Font("Segoe UI", Font.PLAIN, 12);

    private MailServerLauncher serverLauncher;
    private final ServerStatsRepository statsRepo = new ServerStatsRepository();
    private volatile boolean running = false;
    private volatile boolean refreshingStats = false;

    private Timer statsRefreshTimer;
    private Timer logRefreshTimer;
    private long lastRenderedLogVersion = -1L;

    // Header & Service Status
    private JLabel lblOverallStatus;
    private JLabel lblSmtpStatus;
    private JLabel lblImapStatus;
    private JLabel lblPop3Status;
    private JLabel lblDbStatus;
    private JButton btnStart;
    private JButton btnStop;

    // Tab 1: Overview KPIs & Resources
    private JLabel lblKpiUsers;
    private JLabel lblKpiUsersSub;
    private JLabel lblKpiOnline;
    private JLabel lblKpiEmails;
    private JLabel lblKpiEmailsSub;
    private JLabel lblKpiEmailsToday;
    private JLabel lblKpiAttachEmails;
    private JLabel lblKpiAttachSize;
    private JLabel lblUptimeValue;
    private JLabel lblDbPoolValue;
    private JProgressBar barHeapMem;
    private JProgressBar barThreadPool;

    // Tab 2: Users Table
    private JComboBox<String> cbUserFilter;
    private JTextField txtUserSearch;
    private JLabel lblUserSummary;
    private DefaultTableModel modelUsersTable;
    private List<UserMonitorRow> cachedUsers = new ArrayList<>();

    // Tab 3: Email Analytics
    private JLabel lblStatLocalTcp;
    private JLabel lblStatGmailTls;
    private JLabel lblStatReadRate;
    private JLabel lblStatChatTotal;
    private DailyEmailChartPanel chartPanel;
    private DefaultTableModel modelTopUsers;

    // Tab 4: Structured Log Table
    private JComboBox<String> cbLogServiceFilter;
    private JComboBox<String> cbLogLevelFilter;
    private JTextField txtLogSearch;
    private JLabel lblLogCount;
    private DefaultTableModel modelLogTable;
    private JTable tblLogs;
    private List<ServerLogEntry> lastFilteredLogs = new ArrayList<>();

    public MailServerGUI() {
        super("Mail Workspace Server Control Panel — Giám sát hệ thống");
        setSize(1180, 760);
        setMinimumSize(new Dimension(960, 620));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        buildUi();
        redirectSystemStreams();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                stopTimers();
                stopServer();
                dispose();
                System.exit(0);
            }
        });

        startTimers();
        startServer();
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(COL_BG);
        root.setBorder(new EmptyBorder(14, 16, 14, 16));

        root.add(buildHeaderBar(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(FONT_BOLD);
        tabs.setBackground(COL_SURFACE);
        tabs.addTab("  Tổng quan hệ thống  ", buildOverviewTab());
        tabs.addTab("  Người dùng & Trực tuyến  ", buildUsersTab());
        tabs.addTab("  Thống kê Email  ", buildAnalyticsTab());
        tabs.addTab("  Bảng Log  ", buildLogsTab());

        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildHeaderBar() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBackground(COL_SURFACE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COL_BORDER, 1, true),
                new EmptyBorder(12, 18, 12, 18)
        ));

        JPanel titleCol = new JPanel();
        titleCol.setLayout(new BoxLayout(titleCol, BoxLayout.Y_AXIS));
        titleCol.setOpaque(false);

        JLabel lblTitle = new JLabel("Mail Workspace Server Hub — Bảng Giám sát Hệ thống");
        lblTitle.setFont(FONT_TITLE);
        lblTitle.setForeground(COL_TEXT);

        lblOverallStatus = new JLabel("● Đang khởi tạo...");
        lblOverallStatus.setFont(FONT_BOLD);
        lblOverallStatus.setForeground(COL_MUTED);

        titleCol.add(lblTitle);
        titleCol.add(Box.createVerticalStrut(4));
        titleCol.add(lblOverallStatus);

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnBar.setOpaque(false);

        btnStart = createButton("Khởi động Server", COL_SUCCESS, Color.WHITE);
        btnStop = createButton("Dừng Server", COL_DANGER, Color.WHITE);
        JButton btnRefresh = createButton("Làm mới ngay", new Color(241, 245, 249), COL_TEXT);

        btnStart.addActionListener(e -> startServer());
        btnStop.addActionListener(e -> stopServer());
        btnRefresh.addActionListener(e -> {
            refreshDashboardAsync();
            refreshLogTable(true);
        });

        btnStop.setEnabled(false);
        btnBar.add(btnStart);
        btnBar.add(btnStop);
        btnBar.add(btnRefresh);

        header.add(titleCol, BorderLayout.WEST);
        header.add(btnBar, BorderLayout.EAST);
        return header;
    }

    // ==================== TAB 1: OVERVIEW ====================

    private JPanel buildOverviewTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(COL_BG);
        panel.setBorder(new EmptyBorder(14, 14, 14, 14));

        // 1. 4 thẻ trạng thái cổng & Database
        JPanel serviceGrid = new JPanel(new GridLayout(1, 4, 12, 0));
        serviceGrid.setOpaque(false);

        String host = ServerProperties.DEFAULT_SERVER_HOST;
        String dbHost = EnvConfig.get("DB_HOST", "127.0.0.1");
        String dbPort = EnvConfig.get("DB_PORT", "5432");
        String dbName = EnvConfig.get("DB_NAME", "mail_workspace_db");

        lblSmtpStatus = new JLabel("○ Stopped");
        lblImapStatus = new JLabel("○ Stopped");
        lblPop3Status = new JLabel("○ Stopped");
        lblDbStatus = new JLabel("○ Disconnected");

        serviceGrid.add(createServiceCard("SMTP Server", host + ":" + ServerProperties.SMTP_PORT, lblSmtpStatus));
        serviceGrid.add(createServiceCard("IMAP & Workspace", host + ":" + ServerProperties.IMAP_WORKSPACE_PORT, lblImapStatus));
        serviceGrid.add(createServiceCard("POP3 Server", host + ":" + ServerProperties.POP3_PORT, lblPop3Status));
        serviceGrid.add(createServiceCard("PostgreSQL DB", dbHost + ":" + dbPort + "/" + dbName, lblDbStatus));

        panel.add(serviceGrid, BorderLayout.NORTH);

        // 2. 6 thẻ KPI chính (2 hàng x 3 cột)
        JPanel kpiGrid = new JPanel(new GridLayout(2, 3, 12, 12));
        kpiGrid.setOpaque(false);

        lblKpiUsers = new JLabel("0");
        lblKpiUsersSub = new JLabel("Liên kết Gmail thật: 0");
        lblKpiOnline = new JLabel("0");
        JLabel lblKpiOnlineSub = new JLabel("Hoạt động trong 15s gần nhất");
        lblKpiEmails = new JLabel("0");
        lblKpiEmailsSub = new JLabel("Chưa đọc: 0");
        lblKpiEmailsToday = new JLabel("0");
        JLabel lblKpiTodaySub = new JLabel("Tính theo ngày hiện tại");
        lblKpiAttachEmails = new JLabel("0");
        JLabel lblKpiAttachSub = new JLabel("Tổng số tệp: 0");
        lblKpiAttachSize = new JLabel("0 B");
        JLabel lblKpiSizeSub = new JLabel("Lưu trữ Base64 trong PostgreSQL");

        kpiGrid.add(createKpiCard("Người dùng đã đăng ký", lblKpiUsers, lblKpiUsersSub, COL_PRIMARY));
        kpiGrid.add(createKpiCard("Người dùng trực tuyến", lblKpiOnline, lblKpiOnlineSub, COL_SUCCESS));
        kpiGrid.add(createKpiCard("Tổng số Email", lblKpiEmails, lblKpiEmailsSub, COL_TEXT));
        kpiGrid.add(createKpiCard("Email gửi hôm nay", lblKpiEmailsToday, lblKpiTodaySub, COL_PRIMARY));
        kpiGrid.add(createKpiCard("Thư có tệp đính kèm", lblKpiAttachEmails, lblKpiAttachSub, COL_WARNING));
        kpiGrid.add(createKpiCard("Dung lượng tệp đính kèm", lblKpiAttachSize, lblKpiSizeSub, COL_TEXT));

        panel.add(kpiGrid, BorderLayout.CENTER);

        // 3. Cụm giám sát tài nguyên hệ thống
        JPanel resCard = createSectionCard("Giám sát Tài nguyên Hệ thống (Realtime)");
        JPanel resGrid = new JPanel(new GridLayout(2, 2, 18, 12));
        resGrid.setBackground(COL_SURFACE);
        resGrid.setBorder(new EmptyBorder(14, 18, 16, 18));

        lblUptimeValue = new JLabel("00:00:00");
        lblUptimeValue.setFont(new Font("Consolas", Font.BOLD, 16));
        lblUptimeValue.setForeground(COL_PRIMARY);

        lblDbPoolValue = new JLabel("Active: 0  |  Idle: 0  |  Total: 0");
        lblDbPoolValue.setFont(FONT_BOLD);
        lblDbPoolValue.setForeground(COL_TEXT);

        barHeapMem = new JProgressBar(0, 100);
        barHeapMem.setStringPainted(true);
        barHeapMem.setFont(FONT_PLAIN);
        barHeapMem.setForeground(COL_PRIMARY);
        barHeapMem.setString("0 MB / 0 MB (0%)");

        barThreadPool = new JProgressBar(0, Math.max(1, ServerProperties.SERVER_THREAD_POOL_SIZE));
        barThreadPool.setStringPainted(true);
        barThreadPool.setFont(FONT_PLAIN);
        barThreadPool.setForeground(COL_SUCCESS);
        barThreadPool.setString("Active: 0 / Pool: 0 / Max: " + ServerProperties.SERVER_THREAD_POOL_SIZE);

        resGrid.add(wrapLabeledMetric("Thời gian hoạt động (Uptime):", lblUptimeValue));
        resGrid.add(wrapLabeledMetric("HikariCP Connection Pool:", lblDbPoolValue));
        resGrid.add(wrapLabeledMetric("Bộ nhớ JVM Heap:", barHeapMem));
        resGrid.add(wrapLabeledMetric("ThreadPool xử lý TCP:", barThreadPool));

        resCard.add(resGrid, BorderLayout.CENTER);
        panel.add(resCard, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel wrapLabeledMetric(String label, Component comp) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel lbl = new JLabel(label);
        lbl.setFont(FONT_BOLD);
        lbl.setForeground(COL_MUTED);
        p.add(lbl, BorderLayout.NORTH);
        p.add(comp, BorderLayout.CENTER);
        return p;
    }

    // ==================== TAB 2: USERS & ONLINE ====================

    private JPanel buildUsersTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(COL_BG);
        panel.setBorder(new EmptyBorder(14, 14, 14, 14));

        JPanel toolbar = new JPanel(new BorderLayout(12, 0));
        toolbar.setBackground(COL_SURFACE);
        toolbar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COL_BORDER, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JPanel leftFilters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leftFilters.setOpaque(false);

        JLabel lblFilter = new JLabel("Trạng thái:");
        lblFilter.setFont(FONT_BOLD);
        cbUserFilter = new JComboBox<>(new String[]{"Tất cả", "Chỉ đang Online", "Chỉ Offline"});
        cbUserFilter.setFont(FONT_PLAIN);
        cbUserFilter.addActionListener(e -> renderUsersTable());

        JLabel lblSearch = new JLabel("Tìm email:");
        lblSearch.setFont(FONT_BOLD);
        txtUserSearch = new JTextField(22);
        txtUserSearch.setFont(FONT_PLAIN);
        txtUserSearch.getDocument().addDocumentListener(simpleDocListener(this::renderUsersTable));

        leftFilters.add(lblFilter);
        leftFilters.add(cbUserFilter);
        leftFilters.add(Box.createHorizontalStrut(8));
        leftFilters.add(lblSearch);
        leftFilters.add(txtUserSearch);

        lblUserSummary = new JLabel("Tổng: 0 tài khoản  •  Online: 0");
        lblUserSummary.setFont(FONT_BOLD);
        lblUserSummary.setForeground(COL_PRIMARY);

        toolbar.add(leftFilters, BorderLayout.WEST);
        toolbar.add(lblUserSummary, BorderLayout.EAST);
        panel.add(toolbar, BorderLayout.NORTH);

        modelUsersTable = new DefaultTableModel(
                new String[]{"Email", "Trạng thái", "Giao thức", "Gmail thật", "Thư gửi", "Thư nhận", "Hoạt động / Đăng nhập cuối"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        JTable tblUsers = new JTable(modelUsersTable);
        styleDataTable(tblUsers);
        tblUsers.getColumnModel().getColumn(0).setPreferredWidth(230);
        tblUsers.getColumnModel().getColumn(1).setPreferredWidth(115);
        tblUsers.getColumnModel().getColumn(2).setPreferredWidth(90);
        tblUsers.getColumnModel().getColumn(3).setPreferredWidth(110);
        tblUsers.getColumnModel().getColumn(4).setPreferredWidth(80);
        tblUsers.getColumnModel().getColumn(5).setPreferredWidth(80);
        tblUsers.getColumnModel().getColumn(6).setPreferredWidth(200);

        tblUsers.getColumnModel().getColumn(1).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSel, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSel, false, row, col);
                lbl.setBorder(new EmptyBorder(0, 10, 0, 10));
                String text = String.valueOf(value);
                lbl.setFont(FONT_BOLD);
                lbl.setForeground(text.contains("Online") ? COL_SUCCESS : COL_MUTED);
                lbl.setBackground(isSel ? new Color(224, 242, 254) : Color.WHITE);
                return lbl;
            }
        });

        JScrollPane scroll = new JScrollPane(tblUsers);
        scroll.setBorder(BorderFactory.createLineBorder(COL_BORDER, 1, true));
        scroll.getViewport().setBackground(Color.WHITE);
        panel.add(scroll, BorderLayout.CENTER);

        return panel;
    }

    private void renderUsersTable() {
        if (modelUsersTable == null) {
            return;
        }
        String mode = (String) cbUserFilter.getSelectedItem();
        String kw = txtUserSearch.getText().trim().toLowerCase(Locale.ROOT);
        Map<String, OnlineSession> activeMap = ServerMonitorService.getInstance().getOnlineSessionsSnapshot();

        modelUsersTable.setRowCount(0);
        int onlineCount = 0;

        for (UserMonitorRow row : cachedUsers) {
            String emailKey = ValidationUtil.normalizeEmail(row.email);
            OnlineSession session = activeMap.get(emailKey);
            boolean isOnline = session != null;
            if (isOnline) {
                onlineCount++;
            }

            if ("Chỉ đang Online".equals(mode) && !isOnline) {
                continue;
            }
            if ("Chỉ Offline".equals(mode) && isOnline) {
                continue;
            }
            if (!kw.isEmpty() && !emailKey.contains(kw)
                    && (row.displayName == null || !row.displayName.toLowerCase(Locale.ROOT).contains(kw))) {
                continue;
            }

            String statusText = isOnline ? ("● Online (" + session.protocol + ")") : "○ Offline";
            String proto = (row.receiveProtocol == null || row.receiveProtocol.isBlank()) ? "IMAP" : row.receiveProtocol;
            String gmailText = row.gmailLinked ? "Đã xác nhận" : "Chưa liên kết";
            String lastActivity;
            if (isOnline) {
                LocalDateTime seenTime = LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(session.lastSeenMillis), ZoneId.systemDefault());
                lastActivity = ValidationUtil.formatTime(seenTime) + " (" + session.remoteIp + ")";
            } else {
                lastActivity = row.lastLogin != null ? ValidationUtil.formatTime(row.lastLogin) : "-";
            }

            modelUsersTable.addRow(new Object[]{
                    row.email, statusText, proto, gmailText, row.sentCount, row.receivedCount, lastActivity
            });
        }

        lblUserSummary.setText("Tổng: " + cachedUsers.size() + " tài khoản  •  Đang Online: " + onlineCount);
    }

    // ==================== TAB 3: EMAIL ANALYTICS ====================

    private JPanel buildAnalyticsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(COL_BG);
        panel.setBorder(new EmptyBorder(14, 14, 14, 14));

        // Hàng 1: 4 thẻ tổng hợp kênh gửi & chat
        JPanel topCards = new JPanel(new GridLayout(1, 4, 12, 0));
        topCards.setOpaque(false);

        lblStatLocalTcp = new JLabel("0");
        lblStatGmailTls = new JLabel("0");
        lblStatReadRate = new JLabel("0%");
        lblStatChatTotal = new JLabel("0");

        topCards.add(createKpiCard("Kênh Local TCP (2525)", lblStatLocalTcp, new JLabel("Thư nội bộ & LAN"), COL_PRIMARY));
        topCards.add(createKpiCard("Kênh Gmail TLS (587)", lblStatGmailTls, new JLabel("Thư gửi Internet thật"), COL_SUCCESS));
        topCards.add(createKpiCard("Tỷ lệ thư đã đọc", lblStatReadRate, new JLabel("Trên tổng thư trong hệ thống"), COL_WARNING));
        topCards.add(createKpiCard("Tin nhắn Trò chuyện", lblStatChatTotal, new JLabel("Lưu trong bảng chat_messages"), COL_TEXT));

        panel.add(topCards, BorderLayout.NORTH);

        // Hàng 2: Biểu đồ 7 ngày (trái) + Top người dùng tích cực (phải)
        JPanel centerSplit = new JPanel(new GridLayout(1, 2, 14, 0));
        centerSplit.setOpaque(false);

        JPanel chartCard = createSectionCard("Lưu lượng Email 7 ngày gần nhất (Local TCP vs Gmail TLS)");
        chartPanel = new DailyEmailChartPanel();
        chartCard.add(chartPanel, BorderLayout.CENTER);

        JPanel topUsersCard = createSectionCard("Top người dùng hoạt động nhiều nhất");
        modelTopUsers = new DefaultTableModel(new String[]{"Email", "Đã gửi", "Đã nhận", "Tổng"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblTop = new JTable(modelTopUsers);
        styleDataTable(tblTop);
        tblTop.getColumnModel().getColumn(0).setPreferredWidth(220);
        JScrollPane scrollTop = new JScrollPane(tblTop);
        scrollTop.setBorder(null);
        scrollTop.getViewport().setBackground(Color.WHITE);
        topUsersCard.add(scrollTop, BorderLayout.CENTER);

        centerSplit.add(chartCard);
        centerSplit.add(topUsersCard);
        panel.add(centerSplit, BorderLayout.CENTER);

        return panel;
    }

    // ==================== TAB 4: STRUCTURED LOGS ====================

    private JPanel buildLogsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(COL_BG);
        panel.setBorder(new EmptyBorder(14, 14, 14, 14));

        JPanel toolbar = new JPanel(new BorderLayout(10, 0));
        toolbar.setBackground(COL_SURFACE);
        toolbar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COL_BORDER, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);

        cbLogServiceFilter = new JComboBox<>(new String[]{"Tất cả", "SMTP", "IMAP", "POP3", "DB", "SYSTEM"});
        cbLogServiceFilter.setFont(FONT_PLAIN);
        cbLogServiceFilter.addActionListener(e -> refreshLogTable(true));

        cbLogLevelFilter = new JComboBox<>(new String[]{"Tất cả", "INFO", "WARN", "ERROR"});
        cbLogLevelFilter.setFont(FONT_PLAIN);
        cbLogLevelFilter.addActionListener(e -> refreshLogTable(true));

        txtLogSearch = new JTextField(18);
        txtLogSearch.setFont(FONT_PLAIN);
        txtLogSearch.getDocument().addDocumentListener(simpleDocListener(() -> refreshLogTable(true)));

        left.add(new JLabel("Dịch vụ:"));
        left.add(cbLogServiceFilter);
        left.add(new JLabel("Mức độ:"));
        left.add(cbLogLevelFilter);
        left.add(new JLabel("Tìm:"));
        left.add(txtLogSearch);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);

        lblLogCount = new JLabel("0 dòng");
        lblLogCount.setFont(FONT_BOLD);
        lblLogCount.setForeground(COL_MUTED);

        JButton btnExportCsv = createButton("Xuất CSV", COL_PRIMARY, Color.WHITE);
        btnExportCsv.addActionListener(e -> exportLogsCsv());

        JButton btnClearLogs = createButton("Xóa log", new Color(241, 245, 249), COL_DANGER);
        btnClearLogs.addActionListener(e -> {
            ServerMonitorService.getInstance().clearLogs();
            refreshLogTable(true);
        });

        right.add(lblLogCount);
        right.add(btnExportCsv);
        right.add(btnClearLogs);

        toolbar.add(left, BorderLayout.WEST);
        toolbar.add(right, BorderLayout.EAST);
        panel.add(toolbar, BorderLayout.NORTH);

        modelLogTable = new DefaultTableModel(
                new String[]{"Thời gian", "Mức độ", "Dịch vụ", "Tài khoản / IP", "Nội dung"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tblLogs = new JTable(modelLogTable);
        styleDataTable(tblLogs);
        tblLogs.setRowHeight(30);
        tblLogs.getColumnModel().getColumn(0).setPreferredWidth(85);
        tblLogs.getColumnModel().getColumn(1).setPreferredWidth(75);
        tblLogs.getColumnModel().getColumn(2).setPreferredWidth(85);
        tblLogs.getColumnModel().getColumn(3).setPreferredWidth(180);
        tblLogs.getColumnModel().getColumn(4).setPreferredWidth(620);

        tblLogs.getColumnModel().getColumn(1).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSel, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSel, false, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setFont(FONT_BOLD);
                String lvl = String.valueOf(value);
                if ("ERROR".equals(lvl)) {
                    lbl.setForeground(COL_DANGER);
                } else if ("WARN".equals(lvl)) {
                    lbl.setForeground(COL_WARNING);
                } else {
                    lbl.setForeground(COL_PRIMARY);
                }
                lbl.setBackground(isSel ? new Color(224, 242, 254) : Color.WHITE);
                return lbl;
            }
        });

        JScrollPane scrollLogs = new JScrollPane(tblLogs);
        scrollLogs.setBorder(BorderFactory.createLineBorder(COL_BORDER, 1, true));
        scrollLogs.getViewport().setBackground(Color.WHITE);
        panel.add(scrollLogs, BorderLayout.CENTER);

        return panel;
    }

    private void refreshLogTable(boolean force) {
        ServerMonitorService monitor = ServerMonitorService.getInstance();
        long ver = monitor.getLogVersion();
        if (!force && ver == lastRenderedLogVersion) {
            return;
        }
        lastRenderedLogVersion = ver;

        String svcFilter = (String) cbLogServiceFilter.getSelectedItem();
        String lvlFilter = (String) cbLogLevelFilter.getSelectedItem();
        String kw = txtLogSearch.getText().trim().toLowerCase(Locale.ROOT);

        List<ServerLogEntry> all = monitor.getLogsSnapshot();
        List<ServerLogEntry> filtered = new ArrayList<>();
        for (ServerLogEntry e : all) {
            if (!"Tất cả".equals(svcFilter) && !e.service.equalsIgnoreCase(svcFilter)) {
                continue;
            }
            if (!"Tất cả".equals(lvlFilter) && !e.level.equalsIgnoreCase(lvlFilter)) {
                continue;
            }
            if (!kw.isEmpty()) {
                boolean match = e.message.toLowerCase(Locale.ROOT).contains(kw)
                        || e.actor.toLowerCase(Locale.ROOT).contains(kw)
                        || e.service.toLowerCase(Locale.ROOT).contains(kw);
                if (!match) {
                    continue;
                }
            }
            filtered.add(e);
        }

        lastFilteredLogs = filtered;
        modelLogTable.setRowCount(0);
        for (ServerLogEntry e : filtered) {
            modelLogTable.addRow(new Object[]{e.timestamp, e.level, e.service, e.actor, e.message});
        }
        lblLogCount.setText(filtered.size() + " / " + all.size() + " dòng");

        if (!filtered.isEmpty()) {
            int lastRow = filtered.size() - 1;
            tblLogs.scrollRectToVisible(tblLogs.getCellRect(lastRow, 0, true));
        }
    }

    private void exportLogsCsv() {
        if (lastFilteredLogs.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Không có dòng log nào để xuất!", "Thông báo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Xuất bảng Log ra tệp CSV");
        chooser.setSelectedFile(new File("mail_server_logs.csv"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File target = chooser.getSelectedFile();
            try {
                ServerMonitorService.getInstance().exportLogsToCsv(target, lastFilteredLogs);
                JOptionPane.showMessageDialog(this, "Đã xuất " + lastFilteredLogs.size() + " dòng log tới:\n" + target.getAbsolutePath());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Lỗi xuất CSV: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // ==================== TIMERS & ASYNC REFRESH ====================

    private void startTimers() {
        statsRefreshTimer = new Timer(3000, e -> {
            updateRuntimeMetrics();
            if (running) {
                refreshDashboardAsync();
            }
        });
        statsRefreshTimer.start();

        logRefreshTimer = new Timer(1000, e -> refreshLogTable(false));
        logRefreshTimer.start();
    }

    private void stopTimers() {
        if (statsRefreshTimer != null) statsRefreshTimer.stop();
        if (logRefreshTimer != null) logRefreshTimer.stop();
    }

    private void updateRuntimeMetrics() {
        // Uptime
        if (running && serverLauncher != null && serverLauncher.getStartedAtMillis() > 0) {
            long sec = Math.max(0, (System.currentTimeMillis() - serverLauncher.getStartedAtMillis()) / 1000L);
            long h = sec / 3600;
            long m = (sec % 3600) / 60;
            long s = sec % 60;
            lblUptimeValue.setText(String.format("%02d:%02d:%02d", h, m, s));
        } else {
            lblUptimeValue.setText("00:00:00 (Stopped)");
        }

        // JVM Heap Memory
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = Math.max(1, rt.maxMemory() / (1024 * 1024));
        int memPct = (int) Math.min(100, (usedMb * 100L) / maxMb);
        barHeapMem.setValue(memPct);
        barHeapMem.setString(usedMb + " MB / " + maxMb + " MB (" + memPct + "%)");

        // ThreadPool
        if (running && serverLauncher != null) {
            int[] tp = serverLauncher.getThreadPoolStats();
            barThreadPool.setMaximum(Math.max(1, tp[2]));
            barThreadPool.setValue(tp[0]);
            barThreadPool.setString("Active: " + tp[0] + " / Pool: " + tp[1] + " / Max: " + tp[2]);
        } else {
            barThreadPool.setValue(0);
            barThreadPool.setString("Active: 0 / Pool: 0 / Max: " + ServerProperties.SERVER_THREAD_POOL_SIZE);
        }

        // HikariCP Pool
        int[] dbPool = running ? DatabaseConfig.getPoolStats() : new int[]{0, 0, 0};
        lblDbPoolValue.setText("Active: " + dbPool[0] + "  |  Idle: " + dbPool[1] + "  |  Total: " + dbPool[2]);

        // Online count realtime
        lblKpiOnline.setText(String.valueOf(ServerMonitorService.getInstance().getOnlineCount()));
    }

    private void refreshDashboardAsync() {
        if (!running || refreshingStats) {
            return;
        }
        refreshingStats = true;
        new SwingWorker<DashboardSnapshot, Void>() {
            @Override
            protected DashboardSnapshot doInBackground() throws Exception {
                DashboardSnapshot snap = new DashboardSnapshot();
                snap.overview = statsRepo.fetchOverviewStats();
                snap.users = statsRepo.fetchAllUserRows();
                snap.dailyStats = statsRepo.fetchLast7DaysEmailStats();
                snap.topUsers = statsRepo.fetchTopActiveUsers(10);
                return snap;
            }

            @Override
            protected void done() {
                refreshingStats = false;
                try {
                    DashboardSnapshot snap = get();
                    applySnapshotToUi(snap);
                } catch (Exception ex) {
                    ServerMonitorService.getInstance().logError("DB", "-", "Lỗi tải thống kê Dashboard: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void applySnapshotToUi(DashboardSnapshot snap) {
        if (snap == null || snap.overview == null) {
            return;
        }
        SystemOverviewStats o = snap.overview;
        lblKpiUsers.setText(String.valueOf(o.totalUsers));
        lblKpiUsersSub.setText("Liên kết Gmail thật: " + o.gmailLinkedUsers);
        lblKpiOnline.setText(String.valueOf(ServerMonitorService.getInstance().getOnlineCount()));
        lblKpiEmails.setText(String.valueOf(o.totalEmails));
        lblKpiEmailsSub.setText("Chưa đọc: " + o.unreadEmails);
        lblKpiEmailsToday.setText(String.valueOf(o.emailsToday));
        lblKpiAttachEmails.setText(String.valueOf(o.emailsWithAttachments));
        lblKpiAttachSize.setText(formatByteSize(o.totalAttachmentBytes));

        // Tab 2: Users
        cachedUsers = snap.users != null ? snap.users : new ArrayList<>();
        renderUsersTable();

        // Tab 3: Analytics
        lblStatLocalTcp.setText(String.valueOf(o.localTcpEmails));
        lblStatGmailTls.setText(String.valueOf(o.gmailTlsEmails));
        int readCount = Math.max(0, o.totalEmails - o.unreadEmails);
        int readPct = o.totalEmails > 0 ? (int) Math.round((readCount * 100.0) / o.totalEmails) : 0;
        lblStatReadRate.setText(readPct + "%");
        lblStatChatTotal.setText(String.valueOf(o.totalChatMessages));

        chartPanel.setData(snap.dailyStats);

        modelTopUsers.setRowCount(0);
        if (snap.topUsers != null) {
            for (TopUserStat t : snap.topUsers) {
                modelTopUsers.addRow(new Object[]{t.email, t.sentCount, t.receivedCount, t.totalCount});
            }
        }
    }

    // ==================== SERVER LIFECYCLE ====================

    private void startServer() {
        if (running) {
            return;
        }
        btnStart.setEnabled(false);
        lblOverallStatus.setText("● Đang khởi động các dịch vụ TCP & PostgreSQL...");
        lblOverallStatus.setForeground(COL_PRIMARY);

        new Thread(() -> {
            try {
                serverLauncher = new MailServerLauncher();
                serverLauncher.startAllServers();
                running = true;
                SwingUtilities.invokeLater(() -> {
                    btnStart.setEnabled(false);
                    btnStop.setEnabled(true);
                    lblOverallStatus.setText("● Server đang hoạt động (3 cổng TCP sẵn sàng)");
                    lblOverallStatus.setForeground(COL_SUCCESS);
                    setBadge(lblSmtpStatus, "● Listening", COL_SUCCESS);
                    setBadge(lblImapStatus, "● Listening", COL_SUCCESS);
                    setBadge(lblPop3Status, "● Listening", COL_SUCCESS);
                    setBadge(lblDbStatus, "● Connected", COL_SUCCESS);
                    updateRuntimeMetrics();
                    refreshDashboardAsync();
                });
            } catch (Exception ex) {
                running = false;
                ServerMonitorService.getInstance().logError("SYSTEM", "-", "Lỗi khởi động Server: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> {
                    btnStart.setEnabled(true);
                    btnStop.setEnabled(false);
                    lblOverallStatus.setText("● Khởi động thất bại — kiểm tra Bảng Log");
                    lblOverallStatus.setForeground(COL_DANGER);
                    setBadge(lblSmtpStatus, "✕ Error", COL_DANGER);
                    setBadge(lblImapStatus, "✕ Error", COL_DANGER);
                    setBadge(lblPop3Status, "✕ Error", COL_DANGER);
                    setBadge(lblDbStatus, "✕ Error", COL_DANGER);
                });
            }
        }, "Server-GUI-Starter").start();
    }

    private void stopServer() {
        if (!running && serverLauncher == null) {
            return;
        }
        running = false;
        if (serverLauncher != null) {
            serverLauncher.stopAllServers();
            serverLauncher = null;
        }
        SwingUtilities.invokeLater(() -> {
            btnStart.setEnabled(true);
            btnStop.setEnabled(false);
            lblOverallStatus.setText("○ Server đã dừng");
            lblOverallStatus.setForeground(COL_MUTED);
            setBadge(lblSmtpStatus, "○ Stopped", COL_MUTED);
            setBadge(lblImapStatus, "○ Stopped", COL_MUTED);
            setBadge(lblPop3Status, "○ Stopped", COL_MUTED);
            setBadge(lblDbStatus, "○ Disconnected", COL_MUTED);
            updateRuntimeMetrics();
            renderUsersTable();
        });
    }

    // ==================== UI COMPONENT HELPERS ====================

    private JPanel createServiceCard(String title, String endpoint, JLabel statusLabel) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(COL_SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COL_BORDER, 1, true),
                new EmptyBorder(12, 14, 12, 14)
        ));

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(FONT_BOLD);
        lblTitle.setForeground(COL_PRIMARY);

        JLabel lblEndpoint = new JLabel(endpoint);
        lblEndpoint.setFont(FONT_PLAIN);
        lblEndpoint.setForeground(COL_MUTED);

        statusLabel.setFont(FONT_BOLD);
        statusLabel.setForeground(COL_MUTED);

        card.add(lblTitle);
        card.add(Box.createVerticalStrut(4));
        card.add(lblEndpoint);
        card.add(Box.createVerticalStrut(8));
        card.add(statusLabel);
        return card;
    }

    private JPanel createKpiCard(String title, JLabel valueLabel, JLabel subLabel, Color accentColor) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(COL_SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COL_BORDER, 1, true),
                new EmptyBorder(14, 18, 14, 18)
        ));

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(FONT_BOLD);
        lblTitle.setForeground(COL_MUTED);

        valueLabel.setFont(FONT_KPI);
        valueLabel.setForeground(accentColor);

        subLabel.setFont(FONT_PLAIN);
        subLabel.setForeground(COL_MUTED);

        card.add(lblTitle);
        card.add(Box.createVerticalStrut(8));
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(6));
        card.add(subLabel);
        return card;
    }

    private JPanel createSectionCard(String title) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(COL_SURFACE);
        card.setBorder(BorderFactory.createLineBorder(COL_BORDER, 1, true));

        JLabel lbl = new JLabel(title);
        lbl.setFont(FONT_SECTION);
        lbl.setForeground(COL_TEXT);
        lbl.setOpaque(true);
        lbl.setBackground(COL_SUBTLE);
        lbl.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(10, 16, 10, 16)
        ));
        card.add(lbl, BorderLayout.NORTH);
        return card;
    }

    private JButton createButton(String text, Color bg, Color fg) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BOLD);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(8, 14, 8, 14));
        return btn;
    }

    private void styleDataTable(JTable table) {
        table.setFont(FONT_PLAIN);
        table.setRowHeight(34);
        table.setGridColor(new Color(241, 245, 249));
        table.setSelectionBackground(new Color(224, 242, 254));
        table.setSelectionForeground(COL_TEXT);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(COL_SUBTLE);
        header.setForeground(COL_MUTED);
        header.setPreferredSize(new Dimension(header.getWidth(), 34));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER));

        DefaultTableCellRenderer padRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean isSel, boolean hasFocus, int r, int c) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, val, isSel, false, r, c);
                lbl.setBorder(new EmptyBorder(0, 10, 0, 10));
                lbl.setBackground(isSel ? new Color(224, 242, 254) : Color.WHITE);
                return lbl;
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(padRenderer);
        }
    }

    private DocumentListener simpleDocListener(Runnable callback) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                callback.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                callback.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                callback.run();
            }
        };
    }

    private void setBadge(JLabel label, String text, Color color) {
        label.setText(text);
        label.setForeground(color);
    }

    private String formatByteSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    // ==================== STREAM REDIRECTION ====================

    private void redirectSystemStreams() {
        PrintStream origOut = System.out;
        PrintStream origErr = System.err;
        System.setOut(new PrintStream(new GuiLogOutputStream(origOut, false), true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(new GuiLogOutputStream(origErr, true), true, StandardCharsets.UTF_8));
    }

    private static final class GuiLogOutputStream extends OutputStream {
        private final PrintStream mirror;
        private final boolean isErr;
        private final StringBuilder lineBuf = new StringBuilder();

        GuiLogOutputStream(PrintStream mirror, boolean isErr) {
            this.mirror = mirror;
            this.isErr = isErr;
        }

        @Override
        public void write(int b) {
            mirror.write(b);
            if (b == '\n') {
                flushLine();
            } else if (b != '\r') {
                lineBuf.append((char) b);
            }
        }

        @Override
        public void write(byte[] b, int off, int len) {
            mirror.write(b, off, len);
            String chunk = new String(b, off, len, StandardCharsets.UTF_8);
            for (int i = 0; i < chunk.length(); i++) {
                char c = chunk.charAt(i);
                if (c == '\n') {
                    flushLine();
                } else if (c != '\r') {
                    lineBuf.append(c);
                }
            }
        }

        private void flushLine() {
            String msg = lineBuf.toString();
            lineBuf.setLength(0);
            ServerMonitorService.getInstance().ingestConsoleLine(msg, isErr);
        }
    }

    // ==================== CUSTOM 7-DAY BAR CHART (Graphics2D) ====================

    private static final class DailyEmailChartPanel extends JPanel {
        private List<DailyEmailStat> data = new ArrayList<>();

        DailyEmailChartPanel() {
            setBackground(COL_SURFACE);
            setPreferredSize(new Dimension(460, 280));
        }

        void setData(List<DailyEmailStat> stats) {
            this.data = (stats == null) ? new ArrayList<>() : new ArrayList<>(stats);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);

            int w = getWidth();
            int h = getHeight();
            int padLeft = 42;
            int padRight = 20;
            int padTop = 36;
            int padBottom = 42;
            int chartW = Math.max(40, w - padLeft - padRight);
            int chartH = Math.max(40, h - padTop - padBottom);

            // Legend
            g2.setFont(FONT_PLAIN);
            g2.setColor(COL_PRIMARY);
            g2.fillRoundRect(padLeft, 12, 12, 12, 3, 3);
            g2.setColor(COL_TEXT);
            g2.drawString("Local TCP (2525)", padLeft + 18, 22);

            g2.setColor(COL_SUCCESS);
            g2.fillRoundRect(padLeft + 145, 12, 12, 12, 3, 3);
            g2.setColor(COL_TEXT);
            g2.drawString("Gmail TLS (587)", padLeft + 163, 22);

            if (data.isEmpty()) {
                g2.setColor(COL_MUTED);
                g2.drawString("Chưa có dữ liệu email 7 ngày gần nhất", padLeft, padTop + chartH / 2);
                g2.dispose();
                return;
            }

            int maxVal = 4;
            for (DailyEmailStat d : data) {
                if (d.total() > maxVal) {
                    maxVal = d.total();
                }
            }

            // Grid lines (4 mức)
            g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            for (int i = 0; i <= 4; i++) {
                int y = padTop + chartH - (chartH * i) / 4;
                g2.setColor(new Color(241, 245, 249));
                g2.drawLine(padLeft, y, padLeft + chartW, y);
                int tickVal = (maxVal * i) / 4;
                g2.setColor(COL_MUTED);
                String lbl = String.valueOf(tickVal);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(lbl, padLeft - fm.stringWidth(lbl) - 8, y + 4);
            }

            // Trục đáy
            g2.setColor(COL_BORDER);
            g2.drawLine(padLeft, padTop + chartH, padLeft + chartW, padTop + chartH);

            int n = data.size();
            int slotW = chartW / n;
            int barW = Math.min(36, Math.max(14, slotW - 18));

            for (int i = 0; i < n; i++) {
                DailyEmailStat d = data.get(i);
                int cx = padLeft + i * slotW + slotW / 2;
                int x = cx - barW / 2;
                int baseY = padTop + chartH;

                int localH = (int) Math.round((d.localCount * (double) chartH) / maxVal);
                int gmailH = (int) Math.round((d.gmailCount * (double) chartH) / maxVal);

                if (localH > 0) {
                    g2.setColor(COL_PRIMARY);
                    g2.fillRoundRect(x, baseY - localH, barW, localH, 6, 6);
                }
                if (gmailH > 0) {
                    g2.setColor(COL_SUCCESS);
                    g2.fillRoundRect(x, baseY - localH - gmailH, barW, gmailH, 6, 6);
                }

                // Tổng số trên đỉnh cột
                if (d.total() > 0) {
                    g2.setColor(COL_TEXT);
                    String totalStr = String.valueOf(d.total());
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(totalStr, cx - fm.stringWidth(totalStr) / 2, baseY - localH - gmailH - 5);
                }

                // Nhãn ngày
                g2.setColor(COL_MUTED);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(d.dayLabel, cx - fm.stringWidth(d.dayLabel) / 2, baseY + 18);
            }
            g2.dispose();
        }
    }

    private static final class DashboardSnapshot {
        SystemOverviewStats overview;
        List<UserMonitorRow> users;
        List<DailyEmailStat> dailyStats;
        List<TopUserStat> topUsers;
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> {
            MailServerGUI gui = new MailServerGUI();
            gui.setVisible(true);
            gui.toFront();
        });
    }
}