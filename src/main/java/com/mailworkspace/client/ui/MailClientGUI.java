package com.mailworkspace.client.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

import com.mailworkspace.client.network.ChatClientService;
import com.mailworkspace.client.network.GmailSmtpRelayService;
import com.mailworkspace.client.network.LocalSmtpClientService;
import com.mailworkspace.client.network.MailSyncClientService;
import com.mailworkspace.config.ServerProperties;
import com.mailworkspace.model.ChatGroup;
import com.mailworkspace.model.ChatMessage;
import com.mailworkspace.model.EmailAttachment;
import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.model.UserAccount;
import com.mailworkspace.util.MailUiLogicUtil;
import com.mailworkspace.util.MailUiLogicUtil.RecipientDisplayResult;
import com.mailworkspace.util.ValidationUtil;

public class MailClientGUI extends JFrame {

    public static final int WINDOW_WIDTH = 1340;
    public static final int WINDOW_HEIGHT = 840;

    public static final Color COL_BG_APP = new Color(246, 248, 252);
    public static final Color COL_SURFACE = Color.WHITE;
    public static final Color COL_SURFACE_SUBTLE = new Color(248, 250, 253);
    public static final Color COL_SIDEBAR = new Color(246, 248, 252);
    public static final Color COL_BORDER = new Color(226, 232, 240);
    public static final Color COL_BORDER_FOCUS = new Color(59, 130, 246);
    public static final Color COL_PRIMARY = new Color(11, 87, 208);
    public static final Color COL_PRIMARY_HOVER = new Color(8, 66, 160);
    public static final Color COL_COMPOSE_FAB = new Color(194, 231, 255);
    public static final Color COL_COMPOSE_FAB_HOVER = new Color(168, 218, 252);
    public static final Color COL_COMPOSE_FAB_FG = new Color(0, 29, 53);
    public static final Color COL_NAV_ACTIVE_BG = new Color(211, 227, 253);
    public static final Color COL_NAV_HOVER_BG = new Color(231, 237, 248);
    public static final Color COL_NAV_ACTIVE_FG = new Color(4, 30, 73);
    public static final Color COL_SUCCESS = new Color(22, 163, 74);
    public static final Color COL_SUCCESS_HOVER = new Color(21, 128, 61);
    public static final Color COL_DANGER = new Color(220, 38, 38);
    public static final Color COL_DANGER_HOVER = new Color(185, 28, 28);
    public static final Color COL_SECONDARY_BG = new Color(241, 245, 249);
    public static final Color COL_SECONDARY_HOVER = new Color(226, 232, 240);
    public static final Color COL_SECONDARY_FG = new Color(30, 41, 59);
    public static final Color COL_TEXT_MAIN = new Color(15, 23, 42);
    public static final Color COL_TEXT_MUTED = new Color(100, 116, 139);
    public static final Color COL_CHAT_ME = new Color(219, 234, 254);
    public static final Color COL_CHAT_PEER = new Color(241, 245, 249);

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 18);
    public static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_UI = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_UI_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);

    private static final String CARD_MAILBOX = "MAILBOX";
    private static final String CARD_COMPOSE = "COMPOSE";
    private static final String CARD_CHAT = "CHAT";
    private static final String CARD_SETTINGS = "SETTINGS";

    private UserAccount currentUser;
    private String sessionPlainPassword;
    private final MailSyncClientService mailSyncService;
    private final LocalSmtpClientService localSmtpService;
    private final GmailSmtpRelayService gmailRelayService;
    private final ChatClientService chatService;
    private Timer autoSyncTimer;
    private Timer chatSyncTimer;
    private boolean viewingChatTab = false;
    private volatile boolean chatPollInFlight = false;
    private String lastRenderedChatPeer = null;
    private int lastRenderedChatMsgId = 0;
    private int lastRenderedGroupId = 0;
    private int lastRenderedGroupMsgId = 0;
    private boolean updatingChatSelection = false;
    private String lastSyncSignature = "";

    private boolean viewingInbox = true;
    private String activeReceiveProtocol = "IMAP";
    private String tcpServerHost = ServerProperties.DEFAULT_SERVER_HOST;
    private int tcpSmtpPort = ServerProperties.SMTP_PORT;
    private int tcpPop3Port = ServerProperties.POP3_PORT;
    private int tcpImapPort = ServerProperties.IMAP_WORKSPACE_PORT;

    private String savedGmailAddress = "";
    private String savedGmailAppPass = "";
    private boolean gmailVerified = false;
    private String savedEmailSignature = "";

    private List<EmailMessage> inboxEmails = new ArrayList<>();
    private List<EmailMessage> sentEmails = new ArrayList<>();
    private final List<EmailMessage> displayedMailboxEmails = new ArrayList<>();
    private final Map<String, List<ChatMessage>> chatThreadsMap = new LinkedHashMap<>();
    private final List<ChatGroup> chatGroupsList = new ArrayList<>();
    private final Map<Integer, List<ChatMessage>> groupMessagesMap = new LinkedHashMap<>();
    private String selectedChatPeer = null;
    private ChatGroup selectedChatGroup = null;
    private EmailMessage activeSelectedEmailDetail = null;
    private final List<File> selectedComposeAttachmentFiles = new ArrayList<>();
    private volatile List<String> cachedContactEmails = Collections.emptyList();
    private final AtomicBoolean contactRefreshInFlight = new AtomicBoolean(false);
    private final AtomicBoolean contactRefreshPending = new AtomicBoolean(false);

    private CardLayout workspaceCardLayout;
    private JPanel workspaceContainer;

    private NavPillButton navBtnInbox;
    private NavPillButton navBtnSent;
    private NavPillButton navBtnCompose;
    private NavPillButton navBtnChat;
    private NavPillButton navBtnSettings;
    private JLabel lblSidebarProtocolBadge;
    private JLabel lblSidebarGmailBadge;

    private JLabel lblMailboxTitle;
    private JTextField txtSearchMail;
    private JButton btnReplyMail;
    private JButton btnForwardMail;
    private DefaultTableModel modelMailTable;
    private JTable tblMail;
    private AvatarBadge readerAvatarBadge;
    private JLabel lblReaderSubject;
    private JPanel readerSenderRow;
    private JLabel lblReaderSender;
    private JButton btnReaderRecipientsMore;
    private JLabel lblReaderMeta;
    private JTextArea txtReaderBody;
    private JPanel pnlReaderAttachment;
    private JPopupMenu activeRecipientsPopup;

    private JComboBox<String> cbComposeChannel;
    private JLabel lblComposeFrom;
    private JTextField txtComposeTo;
    private EmailAutocompletePopup composeToAutocomplete;
    private JTextField txtComposeSubject;
    private JTextField txtComposeAttachment;
    private JTextArea txtComposeBody;
    private JCheckBox chkIncludeSignature;
    private JButton btnSendMail;

    private DefaultListModel<String> modelChatContacts;
    private JList<String> listChatContacts;
    private DefaultListModel<ChatGroup> modelChatGroups;
    private JList<ChatGroup> listChatGroups;
    private CardLayout chatRightCardLayout;
    private JPanel chatRightContainer;
    private AvatarBadge chatHeaderAvatar;
    private JLabel lblChatPeerHeader;
    private JLabel lblChatPeerSub;
    private JButton btnViewGroupMembers;
    private JDialog activeGroupMembersDialog;
    private int activeGroupMembersDialogGroupId = -1;
    private long lastGroupDialogLostFocusAt = 0L;
    private JPanel pnlChatMessagesList;
    private JScrollPane scrollChatMessages;
    private JTextField txtChatInput;
    private JButton btnChatSend;

    private JTextField txtSettingGmailUser;
    private JPasswordField txtSettingGmailPass;
    private JLabel lblGmailVerifyStatus;
    private JButton btnVerifyGmail;
    private JComboBox<String> cbSettingReceiveProtocol;
    private JTextField txtSettingServerHost;
    private JTextField txtSettingSmtpPort;
    private JPasswordField txtSettingNewAccountPass;
    private JTextArea txtSettingSignature;
    private JButton btnSaveSignature;
    private JButton btnClearSignature;

    public MailClientGUI(MailSyncClientService mailSyncService, UserAccount loggedInUser, String plainPassword) {
        this.mailSyncService = mailSyncService;
        this.currentUser = loggedInUser;
        this.sessionPlainPassword = plainPassword == null ? "" : plainPassword;
        this.tcpServerHost = resolveEffectiveServerHost(loggedInUser.getTcpServerHost());
        this.tcpSmtpPort = loggedInUser.getSmtpServerPort();
        this.localSmtpService = new LocalSmtpClientService(this.tcpServerHost, this.tcpSmtpPort);
        this.gmailRelayService = new GmailSmtpRelayService();
        this.chatService = new ChatClientService(this.tcpServerHost, this.tcpImapPort);

        setTitle("Mail Workspace - " + currentUser.getEmail());
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setMinimumSize(new Dimension(1080, 680));
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (autoSyncTimer != null) {
                    autoSyncTimer.stop();
                }
                if (chatSyncTimer != null) {
                    chatSyncTimer.stop();
                }
                closeFloatingPopups();
                if (currentUser != null) {
                    mailSyncService.logout(currentUser.getEmail());
                }
                dispose();
                System.exit(0);
            }
        });

        loadUserSettings();
        initLayout();
        syncMailboxData(true);
        refreshContactSuggestionsAsync();
        startAutoSyncTimer();
    }

    public static void applyQualityHints(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    public static class RoundedPanel extends JPanel {
        private final int radius;
        private Color fillColor;
        private Color borderColor;

        public RoundedPanel(int radius, Color fillColor, Color borderColor) {
            super(new BorderLayout(0, 0));
            this.radius = radius;
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            setOpaque(false);
        }

        public void setFillColor(Color fillColor) {
            this.fillColor = fillColor;
            repaint();
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            applyQualityHints(g2);
            if (fillColor != null) {
                g2.setColor(fillColor);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            }
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class AvatarBadge extends JComponent {
        private String label = "M";
        private Color badgeColor = COL_PRIMARY;
        private final int diameter;

        public AvatarBadge(String textOrEmail, int diameter) {
            this.diameter = diameter;
            setPreferredSize(new Dimension(diameter, diameter));
            setMinimumSize(new Dimension(diameter, diameter));
            setMaximumSize(new Dimension(diameter, diameter));
            updateIdentity(textOrEmail);
        }

        public void updateIdentity(String textOrEmail) {
            String clean = (textOrEmail == null || textOrEmail.trim().isEmpty()) ? "M" : textOrEmail.trim().toUpperCase();
            this.label = clean.substring(0, 1);
            Color[] palette = new Color[]{
                    new Color(37, 99, 235),
                    new Color(13, 148, 136),
                    new Color(124, 58, 237),
                    new Color(219, 39, 119),
                    new Color(234, 88, 12),
                    new Color(22, 163, 74)
            };
            int hash = Math.abs(clean.hashCode());
            this.badgeColor = palette[hash % palette.length];
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            applyQualityHints(g2);
            g2.setColor(badgeColor);
            g2.fillOval(0, 0, diameter - 1, diameter - 1);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Segoe UI", Font.BOLD, Math.max(12, diameter / 2 - 2)));
            FontMetrics fm = g2.getFontMetrics();
            int x = (diameter - fm.stringWidth(label)) / 2;
            int y = (diameter - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(label, x, y);
            g2.dispose();
        }
    }

    public static class NavPillButton extends JButton {
        private boolean active = false;
        private boolean hovered = false;

        public NavPillButton(String text) {
            super(text);
            setFont(FONT_UI);
            setHorizontalAlignment(SwingConstants.LEFT);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setPreferredSize(new Dimension(210, 40));
            setBorder(new EmptyBorder(8, 18, 8, 14));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        public void setActive(boolean active) {
            this.active = active;
            setFont(active ? FONT_UI_BOLD : FONT_UI);
            setForeground(active ? COL_NAV_ACTIVE_FG : COL_TEXT_MAIN);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            applyQualityHints(g2);
            if (active) {
                g2.setColor(COL_NAV_ACTIVE_BG);
                g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 20, 20);
            } else if (hovered) {
                g2.setColor(COL_NAV_HOVER_BG);
                g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 20, 20);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static JButton createFlatButton(String text, Color bgColor, Color fgColor, Color hoverColor, boolean bold, int radius) {
        JButton btn = new JButton(text) {
            private boolean hovered = false;
            {
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hovered = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hovered = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                applyQualityHints(g2);
                if (!isEnabled()) {
                    g2.setColor(new Color(203, 213, 225));
                } else if (hovered && hoverColor != null) {
                    g2.setColor(hoverColor);
                } else {
                    g2.setColor(getBackground());
                }
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
                if (getBackground().equals(COL_SECONDARY_BG) || getBackground().equals(Color.WHITE)) {
                    g2.setColor(COL_BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(bold ? FONT_UI_BOLD : FONT_UI);
        btn.setBackground(bgColor);
        btn.setForeground(fgColor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setMargin(new Insets(8, 16, 8, 16));
        return btn;
    }

    public static void styleTextField(JTextField tf) {
        tf.setFont(FONT_UI);
        tf.setForeground(COL_TEXT_MAIN);
        tf.setBackground(Color.WHITE);
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COL_BORDER, 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));
        tf.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                tf.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(COL_BORDER_FOCUS, 1, true),
                        new EmptyBorder(8, 12, 8, 12)
                ));
            }

            @Override
            public void focusLost(FocusEvent e) {
                tf.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(COL_BORDER, 1, true),
                        new EmptyBorder(8, 12, 8, 12)
                ));
            }
        });
    }

    public static void styleSplitPaneSmooth(JSplitPane splitPane) {
        splitPane.setOpaque(false);
        splitPane.setBorder(null);
        splitPane.setDividerSize(10);
        splitPane.setContinuousLayout(true);
        splitPane.setUI(new BasicSplitPaneUI() {
            @Override
            public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        applyQualityHints(g2);
                        int w = getWidth();
                        int h = getHeight();
                        g2.setColor(new Color(203, 213, 225));
                        if (splitPane.getOrientation() == JSplitPane.HORIZONTAL_SPLIT) {
                            g2.fillRoundRect(w / 2 - 1, h / 2 - 18, 3, 36, 3, 3);
                        } else {
                            g2.fillRoundRect(w / 2 - 18, h / 2 - 1, 36, 3, 3, 3);
                        }
                        g2.dispose();
                    }
                };
            }
        });
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_UI);
        table.setRowHeight(40);
        table.setGridColor(new Color(241, 245, 249));
        table.setSelectionBackground(new Color(224, 242, 254));
        table.setSelectionForeground(COL_TEXT_MAIN);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_UI_BOLD);
        header.setBackground(COL_SURFACE_SUBTLE);
        header.setForeground(COL_TEXT_MUTED);
        header.setPreferredSize(new Dimension(header.getWidth(), 38));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER));

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean isSel, boolean hasFocus, int r, int c) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, val, isSel, false, r, c);
                lbl.setBorder(new EmptyBorder(0, 14, 0, 10));
                lbl.setFont(c == 0 ? FONT_UI_BOLD : FONT_UI);
                lbl.setForeground(c == 2 ? COL_TEXT_MUTED : COL_TEXT_MAIN);
                lbl.setBackground(isSel ? new Color(224, 242, 254) : Color.WHITE);
                return lbl;
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(cellRenderer);
        }
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(COL_BG_APP);

        root.add(buildSidebar(), BorderLayout.WEST);

        workspaceCardLayout = new CardLayout();
        workspaceContainer = new JPanel(workspaceCardLayout);
        workspaceContainer.setOpaque(false);
        workspaceContainer.setBorder(new EmptyBorder(14, 8, 14, 14));

        workspaceContainer.add(buildMailboxView(), CARD_MAILBOX);
        workspaceContainer.add(buildComposeView(), CARD_COMPOSE);
        workspaceContainer.add(buildChatView(), CARD_CHAT);
        workspaceContainer.add(buildSettingsView(), CARD_SETTINGS);

        root.add(workspaceContainer, BorderLayout.CENTER);
        setContentPane(root);
        switchNavigation(0);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 0));
        sidebar.setBackground(COL_SIDEBAR);
        sidebar.setPreferredSize(new Dimension(252, 100));
        sidebar.setBorder(new EmptyBorder(14, 14, 14, 8));

        JPanel topBox = new JPanel();
        topBox.setLayout(new BoxLayout(topBox, BoxLayout.Y_AXIS));
        topBox.setOpaque(false);
        topBox.setBorder(new EmptyBorder(4, 6, 10, 6));

        JPanel brandRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandRow.setOpaque(false);
        brandRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        AvatarBadge appLogo = new AvatarBadge("M", 36);
        JPanel brandText = new JPanel();
        brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
        brandText.setOpaque(false);

        JLabel lblBrand = new JLabel("Mail Workspace");
        lblBrand.setFont(new Font("Segoe UI", Font.BOLD, 18));
        lblBrand.setForeground(COL_TEXT_MAIN);

        JLabel lblSubBrand = new JLabel("TCP/IP • SMTP • POP3 • IMAP");
        lblSubBrand.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblSubBrand.setForeground(COL_TEXT_MUTED);

        brandText.add(lblBrand);
        brandText.add(lblSubBrand);
        brandRow.add(appLogo);
        brandRow.add(brandText);

        topBox.add(brandRow);
        topBox.add(Box.createVerticalStrut(18));

        JButton btnFabCompose = createFlatButton(
                "+   Soạn thư mới",
                COL_COMPOSE_FAB, COL_COMPOSE_FAB_FG, COL_COMPOSE_FAB_HOVER, true, 24
        );
        btnFabCompose.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnFabCompose.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        btnFabCompose.setPreferredSize(new Dimension(210, 48));
        btnFabCompose.addActionListener(e -> switchNavigation(2));
        topBox.add(btnFabCompose);
        topBox.add(Box.createVerticalStrut(16));

        navBtnInbox = new NavPillButton("Hộp thư đến (0)");
        navBtnInbox.addActionListener(e -> {
            viewingInbox = true;
            switchNavigation(0);
        });

        navBtnSent = new NavPillButton("Thư đã gửi (0)");
        navBtnSent.addActionListener(e -> {
            viewingInbox = false;
            switchNavigation(1);
        });

        navBtnCompose = new NavPillButton("Soạn thư");
        navBtnCompose.addActionListener(e -> switchNavigation(2));

        navBtnChat = new NavPillButton("Trò chuyện (0)");
        navBtnChat.addActionListener(e -> switchNavigation(3));

        navBtnSettings = new NavPillButton("Cài đặt (Settings)");
        navBtnSettings.addActionListener(e -> switchNavigation(4));

        topBox.add(navBtnInbox);
        topBox.add(Box.createVerticalStrut(4));
        topBox.add(navBtnSent);
        topBox.add(Box.createVerticalStrut(4));
        topBox.add(navBtnCompose);
        topBox.add(Box.createVerticalStrut(4));
        topBox.add(navBtnChat);
        topBox.add(Box.createVerticalStrut(4));
        topBox.add(navBtnSettings);

        sidebar.add(topBox, BorderLayout.NORTH);

        RoundedPanel bottomCard = new RoundedPanel(18, COL_SURFACE, COL_BORDER);
        bottomCard.setBorder(new EmptyBorder(12, 14, 12, 14));

        JPanel profileStack = new JPanel();
        profileStack.setLayout(new BoxLayout(profileStack, BoxLayout.Y_AXIS));
        profileStack.setOpaque(false);

        JPanel userHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        userHeader.setOpaque(false);
        userHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        userHeader.add(new AvatarBadge(currentUser.getEmail(), 30));

        JLabel lblCurrentEmail = new JLabel(currentUser.getEmail());
        lblCurrentEmail.setFont(FONT_UI_BOLD);
        lblCurrentEmail.setForeground(COL_TEXT_MAIN);
        userHeader.add(lblCurrentEmail);

        lblSidebarProtocolBadge = new JLabel("Giao thức: " + activeReceiveProtocol + " & SMTP");
        lblSidebarProtocolBadge.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblSidebarProtocolBadge.setForeground(COL_PRIMARY);
        lblSidebarProtocolBadge.setAlignmentX(Component.LEFT_ALIGNMENT);

        lblSidebarGmailBadge = new JLabel();
        lblSidebarGmailBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblSidebarGmailBadge.setAlignmentX(Component.LEFT_ALIGNMENT);
        updateSidebarBadges();

        JButton btnLogout = createFlatButton(
                "Đăng xuất tài khoản", COL_SECONDARY_BG, COL_DANGER, new Color(254, 226, 226), true, 14
        );
        btnLogout.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnLogout.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        btnLogout.addActionListener(e -> handleLogout());

        profileStack.add(userHeader);
        profileStack.add(Box.createVerticalStrut(8));
        profileStack.add(lblSidebarProtocolBadge);
        profileStack.add(Box.createVerticalStrut(2));
        profileStack.add(lblSidebarGmailBadge);
        profileStack.add(Box.createVerticalStrut(10));
        profileStack.add(btnLogout);

        bottomCard.add(profileStack, BorderLayout.CENTER);
        sidebar.add(bottomCard, BorderLayout.SOUTH);
        return sidebar;
    }

    private void switchNavigation(int index) {
        closeFloatingPopups();
        viewingChatTab = (index == 3);
        navBtnInbox.setActive(index == 0);
        navBtnSent.setActive(index == 1);
        navBtnCompose.setActive(index == 2);
        navBtnChat.setActive(index == 3);
        navBtnSettings.setActive(index == 4);

        if (index == 0 || index == 1) {
            workspaceCardLayout.show(workspaceContainer, CARD_MAILBOX);
            syncMailboxData(false);
        } else if (index == 2) {
            refreshComposeChannelOptions();
            ensureSignatureInsertedForNewCompose();
            refreshContactSuggestionsAsync();
            workspaceCardLayout.show(workspaceContainer, CARD_COMPOSE);
            txtComposeTo.requestFocusInWindow();
        } else if (index == 3) {
            rebuildChatThreadsFromEmails();
            workspaceCardLayout.show(workspaceContainer, CARD_CHAT);
        } else if (index == 4) {
            workspaceCardLayout.show(workspaceContainer, CARD_SETTINGS);
        }
    }

    private void updateSidebarBadges() {
        if (lblSidebarProtocolBadge != null) {
            lblSidebarProtocolBadge.setText("Giao thức: " + activeReceiveProtocol + " & SMTP (TCP/IP)");
        }
        if (lblSidebarGmailBadge != null) {
            if (gmailVerified && !savedGmailAddress.isEmpty()) {
                lblSidebarGmailBadge.setText("● Gmail thật: Đã xác nhận");
                lblSidebarGmailBadge.setForeground(COL_SUCCESS);
            } else {
                lblSidebarGmailBadge.setText("○ Gmail thật: Chưa liên kết");
                lblSidebarGmailBadge.setForeground(COL_TEXT_MUTED);
            }
        }
    }

    private JPanel buildMailboxView() {
        JPanel container = new JPanel(new BorderLayout(0, 12));
        container.setOpaque(false);

        RoundedPanel topBar = new RoundedPanel(18, COL_SURFACE, COL_BORDER);
        topBar.setBorder(new EmptyBorder(10, 18, 10, 18));

        lblMailboxTitle = new JLabel("Hộp thư đến");
        lblMailboxTitle.setFont(FONT_TITLE);
        lblMailboxTitle.setForeground(COL_TEXT_MAIN);
        topBar.add(lblMailboxTitle, BorderLayout.WEST);

        RoundedPanel searchPill = new RoundedPanel(22, COL_SURFACE_SUBTLE, COL_BORDER);
        searchPill.setBorder(new EmptyBorder(4, 14, 4, 14));
        JLabel lblSearchIcon = new JLabel("Tìm kiếm:");
        lblSearchIcon.setFont(FONT_UI_BOLD);
        lblSearchIcon.setForeground(COL_TEXT_MUTED);

        txtSearchMail = new JTextField();
        txtSearchMail.setFont(FONT_UI);
        txtSearchMail.setOpaque(false);
        txtSearchMail.setBorder(new EmptyBorder(4, 8, 4, 8));
        txtSearchMail.setToolTipText("Lọc nhanh theo người gửi, chủ đề hoặc nội dung...");
        txtSearchMail.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                populateMailboxTable();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                populateMailboxTable();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                populateMailboxTable();
            }
        });
        searchPill.add(lblSearchIcon, BorderLayout.WEST);
        searchPill.add(txtSearchMail, BorderLayout.CENTER);

        JPanel searchCenterWrap = new JPanel(new BorderLayout());
        searchCenterWrap.setOpaque(false);
        searchCenterWrap.setBorder(new EmptyBorder(0, 18, 0, 18));
        searchCenterWrap.add(searchPill, BorderLayout.CENTER);
        topBar.add(searchCenterWrap, BorderLayout.CENTER);

        JPanel actionsBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionsBar.setOpaque(false);

        JButton btnSync = createFlatButton("Làm mới", COL_SECONDARY_BG, COL_SECONDARY_FG, COL_SECONDARY_HOVER, false, 14);
        btnSync.addActionListener(e -> syncMailboxData(true));

        btnReplyMail = createFlatButton("Trả lời", COL_SECONDARY_BG, COL_PRIMARY, COL_NAV_ACTIVE_BG, true, 14);
        btnReplyMail.addActionListener(e -> replyToSelectedEmail());

        btnForwardMail = createFlatButton("Chuyển tiếp", COL_SECONDARY_BG, COL_PRIMARY, COL_NAV_ACTIVE_BG, true, 14);
        btnForwardMail.addActionListener(e -> forwardSelectedEmail());

        JButton btnAttachment = createFlatButton("Đính kèm", COL_SECONDARY_BG, COL_SUCCESS, COL_NAV_ACTIVE_BG, true, 14);
        btnAttachment.addActionListener(e -> openOrSaveSelectedAttachment());

        JButton btnDelete = createFlatButton("Xóa", COL_SECONDARY_BG, COL_DANGER, new Color(254, 226, 226), false, 14);
        btnDelete.addActionListener(e -> deleteSelectedEmail());

        actionsBar.add(btnSync);
        actionsBar.add(btnReplyMail);
        actionsBar.add(btnForwardMail);
        actionsBar.add(btnAttachment);
        actionsBar.add(btnDelete);
        topBar.add(actionsBar, BorderLayout.EAST);

        container.add(topBar, BorderLayout.NORTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setResizeWeight(0.45);
        styleSplitPaneSmooth(splitPane);

        modelMailTable = new DefaultTableModel(
                new String[]{"Người liên hệ", "Chủ đề", "Thời gian", "Tệp"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tblMail = new JTable(modelMailTable);
        styleTable(tblMail);
        tblMail.getColumnModel().getColumn(0).setCellRenderer(new SentRecipientTableCellRenderer());
        tblMail.getColumnModel().getColumn(0).addPropertyChangeListener(evt -> {
            if ("width".equals(evt.getPropertyName())) {
                tblMail.repaint();
            }
        });
        tblMail.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (viewingInbox) {
                    return;
                }
                int row = tblMail.rowAtPoint(e.getPoint());
                int col = tblMail.columnAtPoint(e.getPoint());
                if (row < 0 || col != 0 || row >= displayedMailboxEmails.size()) {
                    return;
                }
                Rectangle cellRect = tblMail.getCellRect(row, col, true);
                if (e.getX() < cellRect.x + cellRect.width - 36) {
                    return;
                }
                EmailMessage email = displayedMailboxEmails.get(row);
                List<String> recList = email.getEffectiveRecipients();
                FontMetrics fm = tblMail.getFontMetrics(FONT_UI_BOLD);
                int innerW = Math.max(0, cellRect.width - 24);
                RecipientDisplayResult res = MailUiLogicUtil.formatRecipientsWithOverflow(
                        recList, "Đến: ", innerW, fm::stringWidth, 34
                );
                if (res.overflowed) {
                    int anchorX = cellRect.x + Math.max(0, cellRect.width - 316);
                    int anchorY = cellRect.y + cellRect.height + 2;
                    showAllRecipientsPopup(tblMail, anchorX, anchorY, recList);
                }
            }
        });
        tblMail.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblMail.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                displaySelectedEmailDetails();
            }
        });

        JScrollPane scrollTable = new JScrollPane(tblMail);
        scrollTable.setBorder(null);
        scrollTable.getViewport().setBackground(Color.WHITE);

        RoundedPanel tableCard = new RoundedPanel(18, COL_SURFACE, COL_BORDER);
        tableCard.setBorder(new EmptyBorder(6, 6, 6, 6));
        tableCard.add(scrollTable, BorderLayout.CENTER);
        splitPane.setLeftComponent(tableCard);

        RoundedPanel readerCard = new RoundedPanel(18, COL_SURFACE, COL_BORDER);

        JPanel readerHeader = new JPanel(new BorderLayout(12, 8));
        readerHeader.setBackground(COL_SURFACE_SUBTLE);
        readerHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(16, 20, 16, 20)
        ));

        lblReaderSubject = new JLabel("Chọn một thư để xem nội dung");
        lblReaderSubject.setFont(new Font("Segoe UI", Font.BOLD, 18));
        lblReaderSubject.setForeground(COL_TEXT_MAIN);
        readerHeader.add(lblReaderSubject, BorderLayout.NORTH);

        JPanel senderRow = new JPanel(new BorderLayout(12, 0));
        senderRow.setOpaque(false);
        readerAvatarBadge = new AvatarBadge("M", 40);
        senderRow.add(readerAvatarBadge, BorderLayout.WEST);

        JPanel senderTextBox = new JPanel();
        senderTextBox.setLayout(new BoxLayout(senderTextBox, BoxLayout.Y_AXIS));
        senderTextBox.setOpaque(false);

        readerSenderRow = new JPanel(new BorderLayout(6, 0));
        readerSenderRow.setOpaque(false);
        readerSenderRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        readerSenderRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        readerSenderRow.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                updateReaderRecipientsDisplay();
            }
        });

        lblReaderSender = new JLabel(" ");
        lblReaderSender.setFont(FONT_UI_BOLD);
        lblReaderSender.setForeground(COL_TEXT_MAIN);
        lblReaderSender.setMinimumSize(new Dimension(0, 20));

        btnReaderRecipientsMore = createCompactEllipsisButton();
        btnReaderRecipientsMore.setVisible(false);
        btnReaderRecipientsMore.addActionListener(e -> {
            if (activeSelectedEmailDetail != null) {
                List<String> recs = activeSelectedEmailDetail.getEffectiveRecipients();
                if (!recs.isEmpty()) {
                    int anchorX = Math.min(0, btnReaderRecipientsMore.getWidth() - 316);
                    showAllRecipientsPopup(btnReaderRecipientsMore, anchorX, btnReaderRecipientsMore.getHeight() + 4, recs);
                }
            }
        });

        readerSenderRow.add(lblReaderSender, BorderLayout.CENTER);
        readerSenderRow.add(btnReaderRecipientsMore, BorderLayout.EAST);

        lblReaderMeta = new JLabel(" ");
        lblReaderMeta.setFont(FONT_SMALL);
        lblReaderMeta.setForeground(COL_TEXT_MUTED);
        lblReaderMeta.setAlignmentX(Component.LEFT_ALIGNMENT);

        senderTextBox.add(readerSenderRow);
        senderTextBox.add(Box.createVerticalStrut(2));
        senderTextBox.add(lblReaderMeta);
        senderRow.add(senderTextBox, BorderLayout.CENTER);

        readerHeader.add(senderRow, BorderLayout.CENTER);
        readerCard.add(readerHeader, BorderLayout.NORTH);

        JPanel readerBodyWrap = new JPanel(new BorderLayout(0, 12));
        readerBodyWrap.setBackground(COL_SURFACE);
        readerBodyWrap.setBorder(new EmptyBorder(18, 22, 18, 22));

        txtReaderBody = new JTextArea();
        txtReaderBody.setEditable(false);
        txtReaderBody.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        txtReaderBody.setForeground(COL_TEXT_MAIN);
        txtReaderBody.setLineWrap(true);
        txtReaderBody.setWrapStyleWord(true);
        txtReaderBody.setBorder(null);

        pnlReaderAttachment = new JPanel(new BorderLayout(0, 10));
        pnlReaderAttachment.setBackground(COL_SURFACE);
        pnlReaderAttachment.setVisible(false);

        readerBodyWrap.add(txtReaderBody, BorderLayout.CENTER);
        readerBodyWrap.add(pnlReaderAttachment, BorderLayout.SOUTH);

        JScrollPane scrollReader = new JScrollPane(readerBodyWrap);
        scrollReader.setBorder(null);
        readerCard.add(scrollReader, BorderLayout.CENTER);

        splitPane.setRightComponent(readerCard);
        container.add(splitPane, BorderLayout.CENTER);
        return container;
    }

    private void populateMailboxTable() {
        List<EmailMessage> sourceList = viewingInbox ? inboxEmails : sentEmails;
        String query = txtSearchMail == null ? "" : txtSearchMail.getText().trim().toLowerCase();

        displayedMailboxEmails.clear();
        modelMailTable.setRowCount(0);

        for (EmailMessage e : sourceList) {
            if (!MailUiLogicUtil.matchesEmailQuery(e, query)) {
                continue;
            }
            displayedMailboxEmails.add(e);
            String peer;
            if (viewingInbox) {
                peer = e.getSenderEmail();
            } else {
                List<String> recList = e.getEffectiveRecipients();
                peer = "Đến: " + (recList.isEmpty() ? e.getRecipientEmail() : String.join(", ", recList));
            }
            String att = e.isHasAttachment() ? e.getAttachmentSummary() : "";
            String subjDisplay = (viewingInbox && !e.isRead()) ? ("● " + e.getSubject()) : e.getSubject();
            modelMailTable.addRow(new Object[]{peer, subjDisplay, e.getFormattedSentAt(), att});
        }

        if (displayedMailboxEmails.isEmpty()) {
            activeSelectedEmailDetail = null;
            lblReaderSubject.setText(viewingInbox ? "Hộp thư đến đang trống" : "Chưa có thư đã gửi");
            lblReaderSender.setText(currentUser.getEmail());
            lblReaderSender.setToolTipText(null);
            if (btnReaderRecipientsMore != null) {
                btnReaderRecipientsMore.setVisible(false);
            }
            lblReaderMeta.setText("Giao thức đồng bộ: " + activeReceiveProtocol);
            readerAvatarBadge.updateIdentity(currentUser.getEmail());
            txtReaderBody.setText("");
            pnlReaderAttachment.removeAll();
            pnlReaderAttachment.setVisible(false);
        } else {
            tblMail.setRowSelectionInterval(0, 0);
            displaySelectedEmailDetails();
        }
    }

    private void displaySelectedEmailDetails() {
        int row = tblMail.getSelectedRow();
        if (row < 0 || row >= displayedMailboxEmails.size()) {
            return;
        }
        EmailMessage e = displayedMailboxEmails.get(row);
        activeSelectedEmailDetail = e;

        lblReaderSubject.setText(e.getSubject());
        updateReaderRecipientsDisplay();
        SwingUtilities.invokeLater(this::updateReaderRecipientsDisplay);
        lblReaderMeta.setText("Thời gian: " + e.getFormattedSentAt() + "   •   Giao thức: " + activeReceiveProtocol
                + "   •   Kênh gửi: " + e.getSendMethod());
        readerAvatarBadge.updateIdentity(viewingInbox ? e.getSenderEmail() : e.getRecipientEmail());
        txtReaderBody.setText(e.getBody());
        txtReaderBody.setCaretPosition(0);

        pnlReaderAttachment.removeAll();
        if (e.isHasAttachment() && !e.getAttachmentSummary().isBlank()) {
            pnlReaderAttachment.setVisible(true);
            pnlReaderAttachment.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, COL_BORDER),
                    new EmptyBorder(12, 0, 0, 0)
            ));

            JPanel attBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            attBar.setOpaque(false);
            JLabel lblAttName = new JLabel("Tệp đính kèm: " + e.getAttachmentSummary());
            lblAttName.setFont(FONT_UI_BOLD);
            lblAttName.setForeground(COL_PRIMARY);

            JButton btnOpenAtt = createFlatButton("Mở / Lưu tệp", COL_SECONDARY_BG, COL_SUCCESS, COL_NAV_ACTIVE_BG, true, 12);
            btnOpenAtt.addActionListener(ev -> openOrSaveSelectedAttachment());

            attBar.add(lblAttName);
            attBar.add(btnOpenAtt);
            pnlReaderAttachment.add(attBar, BorderLayout.NORTH);
        } else {
            pnlReaderAttachment.setVisible(false);
        }
        pnlReaderAttachment.revalidate();
        pnlReaderAttachment.repaint();

        final int targetEmailId = e.getEmailId();
        final boolean needMarkRead = viewingInbox && !e.isRead();
        final boolean needLoadAttachment = e.isHasAttachment();

        if (needMarkRead || needLoadAttachment) {
            new SwingWorker<File, Void>() {
                private EmailMessage fullDetail;

                @Override
                protected File doInBackground() {
                    if (needMarkRead) {
                        mailSyncService.markAsRead(targetEmailId);
                        e.setRead(true);
                    }
                    if (needLoadAttachment) {
                        fullDetail = mailSyncService.fetchEmailDetails(targetEmailId);
                        if (fullDetail != null && !fullDetail.getAttachments().isEmpty()) {
                            for (EmailAttachment meta : fullDetail.getAttachments()) {
                                String lower = meta.getFileName().toLowerCase(Locale.ROOT);
                                if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".gif")) {
                                    return ensureAttachmentCachedLocally(meta);
                                }
                            }
                            return ensureAttachmentCachedLocally(fullDetail.getAttachments().get(0));
                        }
                    }
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        if (fullDetail != null) {
                            e.setAttachments(fullDetail.getAttachments());
                            if (activeSelectedEmailDetail != null && activeSelectedEmailDetail.getEmailId() == targetEmailId) {
                                activeSelectedEmailDetail.setAttachments(fullDetail.getAttachments());
                            }
                        }
                        if (needMarkRead && row < modelMailTable.getRowCount()) {
                            modelMailTable.setValueAt(e.getSubject(), row, 1);
                        }
                        File cachedFile = get();
                        if (cachedFile != null && cachedFile.exists()
                                && activeSelectedEmailDetail != null
                                && activeSelectedEmailDetail.getEmailId() == targetEmailId) {
                            renderImagePreviewIfSupported(cachedFile);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }.execute();
        }
    }

    private void renderImagePreviewIfSupported(File file) {
        String lower = file.getName().toLowerCase();
        if (!(lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".gif"))) {
            return;
        }
        ImageIcon icon = new ImageIcon(file.getAbsolutePath());
        if (icon.getIconWidth() <= 0) {
            return;
        }
        int maxW = 460;
        int maxH = 260;
        int w = icon.getIconWidth();
        int h = icon.getIconHeight();
        if (w > maxW || h > maxH) {
            double scale = Math.min((double) maxW / w, (double) maxH / h);
            w = (int) (w * scale);
            h = (int) (h * scale);
        }
        Image scaled = icon.getImage().getScaledInstance(w, h, Image.SCALE_SMOOTH);
        JLabel imgLabel = new JLabel(new ImageIcon(scaled));
        imgLabel.setBorder(BorderFactory.createLineBorder(COL_BORDER, 1, true));
        pnlReaderAttachment.add(imgLabel, BorderLayout.CENTER);
        pnlReaderAttachment.revalidate();
        pnlReaderAttachment.repaint();
    }

    private JPanel buildComposeView() {
        RoundedPanel card = new RoundedPanel(18, COL_SURFACE, COL_BORDER);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(COL_SURFACE_SUBTLE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(16, 24, 16, 24)
        ));
        JLabel lblTitle = new JLabel("Soạn thư mới (SMTP)");
        lblTitle.setFont(FONT_TITLE);
        lblTitle.setForeground(COL_TEXT_MAIN);
        header.add(lblTitle, BorderLayout.WEST);
        card.add(header, BorderLayout.NORTH);

        JPanel bodyWrap = new JPanel(new BorderLayout(0, 12));
        bodyWrap.setBackground(COL_SURFACE);
        bodyWrap.setBorder(new EmptyBorder(18, 26, 18, 26));

        JPanel formGrid = new JPanel(new GridBagLayout());
        formGrid.setBackground(COL_SURFACE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        cbComposeChannel = new JComboBox<>();
        cbComposeChannel.setFont(FONT_UI);
        refreshComposeChannelOptions();

        lblComposeFrom = new JLabel(currentUser.getEmail());
        lblComposeFrom.setFont(FONT_UI_BOLD);
        lblComposeFrom.setForeground(COL_PRIMARY);

        txtComposeTo = new JTextField("");
        txtComposeTo.setToolTipText("Có thể nhập nhiều địa chỉ email, cách nhau bởi dấu phẩy (,), chấm phẩy (;) hoặc khoảng trắng");
        txtComposeSubject = new JTextField("");
        txtComposeAttachment = new JTextField("");
        txtComposeAttachment.setEditable(false);
        styleTextField(txtComposeTo);
        styleTextField(txtComposeSubject);
        styleTextField(txtComposeAttachment);
        composeToAutocomplete = new EmailAutocompletePopup(
                txtComposeTo,
                () -> cachedContactEmails,
                () -> currentUser == null ? "" : currentUser.getEmail()
        );

        JButton btnPickFile = createFlatButton("Chọn tệp...", COL_SECONDARY_BG, COL_SECONDARY_FG, COL_SECONDARY_HOVER, false, 12);
        btnPickFile.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Chọn tệp đính kèm");
            chooser.setMultiSelectionEnabled(true);
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                File[] chosen = chooser.getSelectedFiles();
                if (chosen == null || chosen.length == 0) {
                    File single = chooser.getSelectedFile();
                    if (single != null) {
                        addComposeAttachmentFile(single);
                    }
                } else {
                    for (File f : chosen) {
                        addComposeAttachmentFile(f);
                    }
                }
                updateComposeAttachmentField();
            }
        });

        JButton btnClearFile = createFlatButton("Bỏ tệp", COL_SECONDARY_BG, COL_DANGER, new Color(254, 226, 226), false, 12);
        btnClearFile.addActionListener(e -> {
            selectedComposeAttachmentFiles.clear();
            updateComposeAttachmentField();
        });

        JButton btnOpenSettingQuick = createFlatButton("Cài đặt Gmail thật", COL_SECONDARY_BG, COL_PRIMARY, COL_NAV_ACTIVE_BG, true, 12);
        btnOpenSettingQuick.addActionListener(e -> switchNavigation(4));

        addComposeRow(formGrid, gbc, 0, "Phương thức gửi:", cbComposeChannel, btnOpenSettingQuick);
        addComposeRow(formGrid, gbc, 1, "Từ (From):", lblComposeFrom, null);
        addComposeRow(formGrid, gbc, 2, "Người nhận:", txtComposeTo, null);
        addComposeRow(formGrid, gbc, 3, "Chủ đề (Subject):", txtComposeSubject, null);

        JPanel fileActionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        fileActionPanel.setOpaque(false);
        fileActionPanel.add(btnPickFile);
        fileActionPanel.add(btnClearFile);
        addComposeRow(formGrid, gbc, 4, "Tệp đính kèm:", txtComposeAttachment, fileActionPanel);

        bodyWrap.add(formGrid, BorderLayout.NORTH);

        txtComposeBody = new JTextArea();
        txtComposeBody.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        txtComposeBody.setLineWrap(true);
        txtComposeBody.setWrapStyleWord(true);
        txtComposeBody.setMargin(new Insets(14, 14, 14, 14));

        JScrollPane scrollBody = new JScrollPane(txtComposeBody);
        scrollBody.setBorder(BorderFactory.createLineBorder(COL_BORDER, 1, true));
        bodyWrap.add(scrollBody, BorderLayout.CENTER);

        card.add(bodyWrap, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setBackground(COL_SURFACE_SUBTLE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, COL_BORDER),
                new EmptyBorder(14, 26, 14, 26)
        ));

        chkIncludeSignature = new JCheckBox("Tự động chèn chữ ký email khi gửi", true);
        chkIncludeSignature.setOpaque(false);
        chkIncludeSignature.setFont(FONT_UI);
        chkIncludeSignature.setForeground(COL_TEXT_MAIN);
        chkIncludeSignature.addActionListener(e -> {
            String updated = applySignaturePolicy(txtComposeBody.getText(), savedEmailSignature, chkIncludeSignature.isSelected());
            txtComposeBody.setText(updated);
            txtComposeBody.setCaretPosition(0);
        });

        JPanel footerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footerRight.setOpaque(false);

        JButton btnResetCompose = createFlatButton("Xóa trắng", COL_SECONDARY_BG, COL_SECONDARY_FG, COL_SECONDARY_HOVER, false, 16);
        btnResetCompose.addActionListener(e -> resetComposeForm(true));

        btnSendMail = createFlatButton("Gửi thư ngay (SMTP)", COL_PRIMARY, Color.WHITE, COL_PRIMARY_HOVER, true, 20);
        btnSendMail.addActionListener(e -> executeSendMailFromCompose());

        footerRight.add(btnResetCompose);
        footerRight.add(btnSendMail);
        footer.add(chkIncludeSignature, BorderLayout.WEST);
        footer.add(footerRight, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);

        return card;
    }

    private void addComposeAttachmentFile(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            return;
        }
        String candidatePath = file.getAbsolutePath();
        for (File existing : selectedComposeAttachmentFiles) {
            if (existing.getAbsolutePath().equalsIgnoreCase(candidatePath)) {
                return;
            }
        }
        selectedComposeAttachmentFiles.add(file);
    }

    private void updateComposeAttachmentField() {
        if (txtComposeAttachment == null) {
            return;
        }
        if (selectedComposeAttachmentFiles.isEmpty()) {
            txtComposeAttachment.setText("");
            txtComposeAttachment.setToolTipText(null);
            return;
        }
        if (selectedComposeAttachmentFiles.size() == 1) {
            File f = selectedComposeAttachmentFiles.get(0);
            txtComposeAttachment.setText(f.getName() + " (" + f.length() + " bytes - " + f.getAbsolutePath() + ")");
            txtComposeAttachment.setToolTipText(f.getAbsolutePath());
            return;
        }
        long totalBytes = 0L;
        List<String> names = new ArrayList<>();
        for (File f : selectedComposeAttachmentFiles) {
            names.add(f.getName());
            totalBytes += f.length();
        }
        String summary = selectedComposeAttachmentFiles.size() + " tệp: " + String.join(", ", names) + " (" + totalBytes + " bytes)";
        txtComposeAttachment.setText(summary);
        txtComposeAttachment.setToolTipText(summary);
    }

    private void resetComposeForm(boolean includeSignatureIfEnabled) {
        if (composeToAutocomplete != null) {
            composeToAutocomplete.hidePopup();
        }
        txtComposeTo.setText("");
        txtComposeSubject.setText("");
        selectedComposeAttachmentFiles.clear();
        updateComposeAttachmentField();
        if (includeSignatureIfEnabled && chkIncludeSignature != null && chkIncludeSignature.isSelected() && !savedEmailSignature.isBlank()) {
            txtComposeBody.setText("\n\n--\n" + savedEmailSignature.trim());
            txtComposeBody.setCaretPosition(0);
        } else {
            txtComposeBody.setText("");
        }
    }

    private void ensureSignatureInsertedForNewCompose() {
        if (txtComposeBody == null || chkIncludeSignature == null) {
            return;
        }
        if (txtComposeBody.getText().isBlank() && chkIncludeSignature.isSelected() && !savedEmailSignature.isBlank()) {
            txtComposeBody.setText("\n\n--\n" + savedEmailSignature.trim());
            txtComposeBody.setCaretPosition(0);
        }
    }

    public static String applySignaturePolicy(String body, String signature, boolean includeSignature) {
        String safeBody = body == null ? "" : body;
        String cleanSig = signature == null ? "" : signature.trim();
        if (cleanSig.isEmpty()) {
            return safeBody;
        }
        String normalizedBody = safeBody.replace("\r\n", "\n").replace("\r", "\n");
        String normalizedSig = cleanSig.replace("\r\n", "\n").replace("\r", "\n");
        String sigBlock = "--\n" + normalizedSig;

        if (!includeSignature) {
            String removed = normalizedBody
                    .replace("\n\n" + sigBlock + "\n\n", "\n\n")
                    .replace("\n\n" + sigBlock, "")
                    .replace(sigBlock + "\n\n", "")
                    .replace(sigBlock, "");
            return removed.stripTrailing();
        }
        if (normalizedBody.contains(sigBlock)) {
            return normalizedBody;
        }
        if (normalizedBody.isBlank()) {
            return "\n\n" + sigBlock;
        }
        return normalizedBody.stripTrailing() + "\n\n" + sigBlock;
    }

    private void addComposeRow(JPanel grid, GridBagConstraints gbc, int row, String label, Component field, Component rightAction) {
        JLabel lbl = new JLabel(label);
        lbl.setFont(FONT_UI_BOLD);
        lbl.setForeground(COL_TEXT_MUTED);
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        gbc.gridwidth = 1;
        lbl.setPreferredSize(new Dimension(150, 34));
        grid.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.gridwidth = (rightAction == null) ? 2 : 1;
        grid.add(field, gbc);

        if (rightAction != null) {
            gbc.gridx = 2;
            gbc.gridy = row;
            gbc.weightx = 0;
            gbc.gridwidth = 1;
            grid.add(rightAction, gbc);
        }
    }

    private void refreshComposeChannelOptions() {
        if (cbComposeChannel == null) {
            return;
        }
        int prev = cbComposeChannel.getSelectedIndex();
        cbComposeChannel.removeAllItems();
        cbComposeChannel.addItem("1. TCP/IP Mail Server");
        if (!savedGmailAddress.isEmpty() && !savedGmailAppPass.isEmpty()) {
            String status = gmailVerified ? "Đã xác nhận" : "Đã lưu";
            cbComposeChannel.addItem("2. Gmail");
        } else {
            cbComposeChannel.addItem("2. Gmail(Chưa cấu hình - Bấm 'Cài đặt Gmail thật')");
        }
        if (prev >= 0 && prev < cbComposeChannel.getItemCount()) {
            cbComposeChannel.setSelectedIndex(prev);
        } else if (gmailVerified) {
            cbComposeChannel.setSelectedIndex(1);
        }
    }

    private void executeSendMailFromCompose() {
        List<String> parsedRecipients = ValidationUtil.parseEmailList(txtComposeTo.getText());
        if (parsedRecipients.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Vui lòng nhập ít nhất 1 địa chỉ Email người nhận (cách nhau bởi dấu phẩy, chấm phẩy hoặc khoảng trắng)!",
                    "Thiếu người nhận", JOptionPane.WARNING_MESSAGE);
            txtComposeTo.requestFocusInWindow();
            return;
        }

        List<String> validRecipients = new ArrayList<>();
        List<String> invalidRecipients = new ArrayList<>();
        for (String addr : parsedRecipients) {
            if (ValidationUtil.isValidEmailSyntax(addr)) {
                validRecipients.add(addr);
            } else {
                invalidRecipients.add(addr);
            }
        }

        if (validRecipients.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Không có địa chỉ Email nào hợp lệ:\n" + String.join(", ", invalidRecipients),
                    "Email không hợp lệ", JOptionPane.WARNING_MESSAGE);
            txtComposeTo.requestFocusInWindow();
            return;
        }

        if (!invalidRecipients.isEmpty()) {
            int proceed = JOptionPane.showConfirmDialog(this,
                    "Phát hiện địa chỉ Email không hợp lệ:\n" + String.join(", ", invalidRecipients)
                            + "\n\nTiếp tục gửi tới " + validRecipients.size() + " địa chỉ hợp lệ?",
                    "Cảnh báo người nhận không hợp lệ", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (proceed != JOptionPane.YES_OPTION) {
                txtComposeTo.requestFocusInWindow();
                return;
            }
        }

        String rawSub = txtComposeSubject.getText().trim();
        final String subject = rawSub.isEmpty() ? "(Không có chủ đề)" : rawSub;
        final boolean includeSig = chkIncludeSignature != null && chkIncludeSignature.isSelected();
        final String body = applySignaturePolicy(txtComposeBody.getText(), savedEmailSignature, includeSig).trim();
        final List<File> attachmentFiles = new ArrayList<>(selectedComposeAttachmentFiles);

        if (body.isEmpty() && attachmentFiles.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Vui lòng nhập nội dung thư hoặc chọn tệp đính kèm!",
                    "Thiếu nội dung", JOptionPane.WARNING_MESSAGE);
            txtComposeBody.requestFocusInWindow();
            return;
        }

        final int channelIdx = cbComposeChannel.getSelectedIndex();
        if (channelIdx == 1 && (savedGmailAddress.isEmpty() || savedGmailAppPass.isEmpty())) {
            int confirm = JOptionPane.showConfirmDialog(this,
                    "Bạn chưa nhập Email & App Password của Gmail thực tế trong phần Cài đặt.\n"
                            + "Chuyển sang tab Cài đặt (Settings) ngay bây giờ?",
                    "Chưa cấu hình Gmail thực tế", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                switchNavigation(4);
            }
            return;
        }

        btnSendMail.setEnabled(false);
        btnSendMail.setText("Đang gửi (" + validRecipients.size() + " người)...");

        new Thread(() -> {
            List<String> sentOk = new ArrayList<>();
            List<String> failedEmails = new ArrayList<>();
            List<String> failedDetails = new ArrayList<>();
            List<String> backupWarnings = new ArrayList<>();

            for (String invalid : invalidRecipients) {
                failedDetails.add(invalid + " (sai định dạng email)");
            }

            if (channelIdx == 1) {
                currentUser.setRealGmailAddress(savedGmailAddress);
                currentUser.setGmailAppPassword(savedGmailAppPass);
                currentUser.setGmailLinked(gmailVerified);
            }

            final String batchId = validRecipients.size() > 1 ? UUID.randomUUID().toString() : "";

            for (String toEmail : validRecipients) {
                EmailMessage msg = new EmailMessage();
                msg.setSenderEmail(currentUser.getEmail());
                msg.setRecipientEmail(toEmail);
                msg.setSubject(subject);
                msg.setBody(body);
                msg.setBatchId(batchId);

                boolean ok;
                String statusMsg;
                if (channelIdx == 1) {
                    msg.setSendMethod("GMAIL_TLS_587");
                    ok = gmailRelayService.sendRealGmail(currentUser, msg, attachmentFiles);
                    statusMsg = gmailRelayService.getLastStatusMessage();
                    if (ok) {
                        EmailMessage copy = new EmailMessage();
                        copy.setSenderEmail(currentUser.getEmail());
                        copy.setRecipientEmail(toEmail);
                        copy.setSubject(subject);
                        copy.setBody(body);
                        copy.setSendMethod("GMAIL_TLS_587");
                        copy.setBatchId(batchId);
                        boolean savedLocal = localSmtpService.sendMailViaLocalTcp(copy, attachmentFiles);
                        if (!savedLocal) {
                            backupWarnings.add(toEmail + ": chưa lưu được bản sao vào Thư đã gửi");
                        }
                    }
                } else {
                    msg.setSendMethod("LOCAL_TCP");
                    ok = localSmtpService.sendMailViaLocalTcp(msg, attachmentFiles);
                    statusMsg = localSmtpService.getLastStatusMessage();
                }

                if (ok) {
                    sentOk.add(toEmail);
                } else {
                    failedEmails.add(toEmail);
                    failedDetails.add(toEmail + ": " + statusMsg);
                }
            }

            final int successCount = sentOk.size();
            final int totalFailCount = failedEmails.size() + invalidRecipients.size();

            SwingUtilities.invokeLater(() -> {
                btnSendMail.setEnabled(true);
                btnSendMail.setText("Gửi thư ngay (SMTP)");
                if (!sentOk.isEmpty()) {
                    addContactsToCacheOptimistically(sentOk);
                    refreshContactSuggestionsAsync();
                }
                syncMailboxData(false);

                if (totalFailCount == 0) {
                    resetComposeForm(true);
                    StringBuilder info = new StringBuilder();
                    info.append("Gửi thư hoàn tất: ").append(successCount).append(" thành công, 0 thất bại.");
                    if (!backupWarnings.isEmpty()) {
                        info.append("\n\nLưu ý đồng bộ bản sao Local:\n- ").append(String.join("\n- ", backupWarnings));
                    }
                    JOptionPane.showMessageDialog(this, info.toString(), "Gửi thư thành công", JOptionPane.INFORMATION_MESSAGE);
                    viewingInbox = false;
                    switchNavigation(1);
                } else {
                    if (!failedEmails.isEmpty()) {
                        txtComposeTo.setText(String.join(", ", failedEmails));
                    }
                    StringBuilder summary = new StringBuilder();
                    summary.append("Gửi thư hoàn tất: ").append(successCount).append(" thành công, ")
                            .append(totalFailCount).append(" thất bại.");
                    if (!failedDetails.isEmpty()) {
                        summary.append("\n\nChi tiết lỗi:\n- ").append(String.join("\n- ", failedDetails));
                    }
                    if (!backupWarnings.isEmpty()) {
                        summary.append("\n\nLưu ý bản sao Local:\n- ").append(String.join("\n- ", backupWarnings));
                    }
                    JOptionPane.showMessageDialog(this, summary.toString(),
                            successCount > 0 ? "Gửi thành công một phần" : "Gửi thư thất bại",
                            successCount > 0 ? JOptionPane.WARNING_MESSAGE : JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private JPanel buildChatView() {
        JPanel chatOuter = new JPanel(new BorderLayout(0, 0));
        chatOuter.setOpaque(false);

        JSplitPane chatSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        chatSplit.setResizeWeight(0.30);
        styleSplitPaneSmooth(chatSplit);

        JPanel leftColumn = new JPanel(new BorderLayout(0, 0));
        leftColumn.setOpaque(false);
        leftColumn.setPreferredSize(new Dimension(310, 100));

        JSplitPane leftVerticalSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        leftVerticalSplit.setResizeWeight(0.56);
        styleSplitPaneSmooth(leftVerticalSplit);

        RoundedPanel contactsCard = new RoundedPanel(18, COL_SURFACE, COL_BORDER);
        JPanel leftHeader = new JPanel(new BorderLayout(6, 0));
        leftHeader.setBackground(COL_SURFACE_SUBTLE);
        leftHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(12, 14, 12, 14)
        ));

        JLabel lblContactTitle = new JLabel("Đã liên lạc");
        lblContactTitle.setFont(FONT_SECTION);
        lblContactTitle.setForeground(COL_TEXT_MAIN);

        JPanel contactActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        contactActions.setOpaque(false);

        JButton btnBroadcastSmall = createFlatButton("Gửi nhiều", COL_SECONDARY_BG, COL_PRIMARY, COL_NAV_ACTIVE_BG, true, 12);
        btnBroadcastSmall.setMargin(new Insets(4, 9, 4, 9));
        btnBroadcastSmall.addActionListener(e -> promptBroadcastChatMessage());

        JButton btnAddChatSmall = createFlatButton("+ Mới", COL_PRIMARY, Color.WHITE, COL_PRIMARY_HOVER, true, 12);
        btnAddChatSmall.setMargin(new Insets(4, 10, 4, 10));
        btnAddChatSmall.addActionListener(e -> promptStartNewChatConversation());

        contactActions.add(btnBroadcastSmall);
        contactActions.add(btnAddChatSmall);
        leftHeader.add(lblContactTitle, BorderLayout.WEST);
        leftHeader.add(contactActions, BorderLayout.EAST);
        contactsCard.add(leftHeader, BorderLayout.NORTH);

        modelChatContacts = new DefaultListModel<>();
        listChatContacts = new JList<>(modelChatContacts);
        listChatContacts.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listChatContacts.setBackground(COL_SURFACE);
        listChatContacts.setFixedCellHeight(62);
        listChatContacts.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                RoundedPanel row = new RoundedPanel(14, isSelected ? COL_NAV_ACTIVE_BG : COL_SURFACE, null);
                row.setBorder(new EmptyBorder(8, 12, 8, 12));

                String email = String.valueOf(value);
                List<ChatMessage> history = chatThreadsMap.get(email);
                int count = history == null ? 0 : history.size();
                String lastPreview = (history != null && !history.isEmpty())
                        ? history.get(history.size() - 1).getMessageText().replace("\n", " ")
                        : "Chưa có tin nhắn";
                if (lastPreview.length() > 28) {
                    lastPreview = lastPreview.substring(0, 28) + "...";
                }

                AvatarBadge avatar = new AvatarBadge(email, 36);
                JPanel textCol = new JPanel();
                textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
                textCol.setOpaque(false);
                textCol.setBorder(new EmptyBorder(0, 10, 0, 0));

                JLabel lblEmail = new JLabel(email + " (" + count + ")");
                lblEmail.setFont(FONT_UI_BOLD);
                lblEmail.setForeground(isSelected ? COL_NAV_ACTIVE_FG : COL_TEXT_MAIN);

                JLabel lblSub = new JLabel(lastPreview.isEmpty() ? "(Trống)" : lastPreview);
                lblSub.setFont(FONT_SMALL);
                lblSub.setForeground(COL_TEXT_MUTED);

                textCol.add(lblEmail);
                textCol.add(Box.createVerticalStrut(2));
                textCol.add(lblSub);

                row.add(avatar, BorderLayout.WEST);
                row.add(textCol, BorderLayout.CENTER);
                return row;
            }
        });
        listChatContacts.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updatingChatSelection) {
                String sel = listChatContacts.getSelectedValue();
                if (sel != null) {
                    updatingChatSelection = true;
                    listChatGroups.clearSelection();
                    updatingChatSelection = false;
                    selectedChatGroup = null;
                    selectedChatPeer = sel;
                    renderSelectedChatThread();
                }
            }
        });

        JScrollPane scrollContacts = new JScrollPane(listChatContacts);
        scrollContacts.setBorder(new EmptyBorder(6, 6, 6, 6));
        scrollContacts.getViewport().setBackground(COL_SURFACE);
        contactsCard.add(scrollContacts, BorderLayout.CENTER);

        RoundedPanel groupsCard = new RoundedPanel(18, COL_SURFACE, COL_BORDER);
        JPanel groupHeader = new JPanel(new BorderLayout(6, 0));
        groupHeader.setBackground(COL_SURFACE_SUBTLE);
        groupHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JLabel lblGroupTitle = new JLabel("Nhóm chat");
        lblGroupTitle.setFont(FONT_SECTION);
        lblGroupTitle.setForeground(COL_TEXT_MAIN);

        JButton btnCreateGroupPlus = createFlatButton("+", COL_PRIMARY, Color.WHITE, COL_PRIMARY_HOVER, true, 12);
        btnCreateGroupPlus.setMargin(new Insets(3, 11, 3, 11));
        btnCreateGroupPlus.setToolTipText("Tạo nhóm chat mới");
        btnCreateGroupPlus.addActionListener(e -> promptCreateChatGroup());

        groupHeader.add(lblGroupTitle, BorderLayout.WEST);
        groupHeader.add(btnCreateGroupPlus, BorderLayout.EAST);
        groupsCard.add(groupHeader, BorderLayout.NORTH);

        modelChatGroups = new DefaultListModel<>();
        listChatGroups = new JList<>(modelChatGroups);
        listChatGroups.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listChatGroups.setBackground(COL_SURFACE);
        listChatGroups.setFixedCellHeight(62);
        listChatGroups.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                RoundedPanel row = new RoundedPanel(14, isSelected ? COL_NAV_ACTIVE_BG : COL_SURFACE, null);
                row.setBorder(new EmptyBorder(8, 12, 8, 12));

                ChatGroup group = (ChatGroup) value;
                List<ChatMessage> history = groupMessagesMap.get(group.getGroupId());
                int msgCount = history == null ? 0 : history.size();
                int memberCount = group.getMembers().size();

                AvatarBadge avatar = new AvatarBadge(group.getGroupName(), 36);
                JPanel textCol = new JPanel();
                textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
                textCol.setOpaque(false);
                textCol.setBorder(new EmptyBorder(0, 10, 0, 0));

                JLabel lblName = new JLabel(group.getGroupName() + (msgCount > 0 ? " (" + msgCount + ")" : ""));
                lblName.setFont(FONT_UI_BOLD);
                lblName.setForeground(isSelected ? COL_NAV_ACTIVE_FG : COL_TEXT_MAIN);

                JLabel lblMembers = new JLabel(memberCount + " thành viên");
                lblMembers.setFont(FONT_SMALL);
                lblMembers.setForeground(COL_TEXT_MUTED);

                textCol.add(lblName);
                textCol.add(Box.createVerticalStrut(2));
                textCol.add(lblMembers);

                row.add(avatar, BorderLayout.WEST);
                row.add(textCol, BorderLayout.CENTER);
                return row;
            }
        });
        listChatGroups.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updatingChatSelection) {
                ChatGroup sel = listChatGroups.getSelectedValue();
                if (sel != null) {
                    updatingChatSelection = true;
                    listChatContacts.clearSelection();
                    updatingChatSelection = false;
                    selectedChatPeer = null;
                    selectedChatGroup = sel;
                    renderSelectedGroupThread();
                }
            }
        });

        JScrollPane scrollGroups = new JScrollPane(listChatGroups);
        scrollGroups.setBorder(new EmptyBorder(6, 6, 6, 6));
        scrollGroups.getViewport().setBackground(COL_SURFACE);
        groupsCard.add(scrollGroups, BorderLayout.CENTER);

        leftVerticalSplit.setTopComponent(contactsCard);
        leftVerticalSplit.setBottomComponent(groupsCard);
        leftColumn.add(leftVerticalSplit, BorderLayout.CENTER);

        chatRightCardLayout = new CardLayout();
        chatRightContainer = new RoundedPanel(18, COL_SURFACE, COL_BORDER);
        chatRightContainer.setLayout(chatRightCardLayout);

        chatRightContainer.add(buildEmptyChatBubblePanel(), "EMPTY_CHAT");
        chatRightContainer.add(buildActiveChatThreadPanel(), "ACTIVE_CHAT");

        chatSplit.setLeftComponent(leftColumn);
        chatSplit.setRightComponent(chatRightContainer);
        chatOuter.add(chatSplit, BorderLayout.CENTER);
        return chatOuter;
    }

    private JPanel buildEmptyChatBubblePanel() {
        JPanel emptyPanel = new JPanel(new GridBagLayout());
        emptyPanel.setOpaque(false);

        JPanel centerBox = new JPanel();
        centerBox.setLayout(new BoxLayout(centerBox, BoxLayout.Y_AXIS));
        centerBox.setOpaque(false);

        JButton plusBubbleButton = new JButton() {
            private boolean hovered = false;
            {
                setPreferredSize(new Dimension(96, 96));
                setMaximumSize(new Dimension(96, 96));
                setMinimumSize(new Dimension(96, 96));
                setFocusPainted(false);
                setBorderPainted(false);
                setContentAreaFilled(false);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setAlignmentX(Component.CENTER_ALIGNMENT);
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hovered = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hovered = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                applyQualityHints(g2);
                g2.setColor(hovered ? new Color(219, 234, 254) : new Color(239, 246, 255));
                g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                g2.setColor(hovered ? COL_PRIMARY : COL_COMPOSE_FAB);
                g2.fillOval(10, 10, getWidth() - 21, getHeight() - 21);
                g2.setColor(hovered ? Color.WHITE : COL_PRIMARY);
                g2.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = getWidth() / 2;
                int cy = getHeight() / 2;
                g2.drawLine(cx - 14, cy, cx + 14, cy);
                g2.drawLine(cx, cy - 14, cx, cy + 14);
                g2.dispose();
            }
        };
        plusBubbleButton.addActionListener(e -> promptStartNewChatConversation());

        JLabel lblEmptyTitle = new JLabel("Trò chuyện với các Email đã liên lạc");
        lblEmptyTitle.setFont(FONT_TITLE);
        lblEmptyTitle.setForeground(COL_TEXT_MAIN);
        lblEmptyTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblEmptySub = new JLabel("Những Email chưa từng giao tiếp với bạn sẽ được ẩn khỏi danh sách.");
        lblEmptySub.setFont(FONT_UI);
        lblEmptySub.setForeground(COL_TEXT_MUTED);
        lblEmptySub.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblEmptyAction = new JLabel("Nhấn vào bong bóng dấu (+) để bắt đầu cuộc trò chuyện mới");
        lblEmptyAction.setFont(FONT_UI_BOLD);
        lblEmptyAction.setForeground(COL_PRIMARY);
        lblEmptyAction.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel quickBtns = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        quickBtns.setOpaque(false);
        quickBtns.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton btnEmptyBroadcast = createFlatButton("Gửi nhiều người", COL_SECONDARY_BG, COL_PRIMARY, COL_NAV_ACTIVE_BG, true, 14);
        btnEmptyBroadcast.addActionListener(e -> promptBroadcastChatMessage());

        JButton btnEmptyGroup = createFlatButton("+ Tạo nhóm chat", COL_PRIMARY, Color.WHITE, COL_PRIMARY_HOVER, true, 14);
        btnEmptyGroup.addActionListener(e -> promptCreateChatGroup());

        quickBtns.add(btnEmptyBroadcast);
        quickBtns.add(btnEmptyGroup);

        centerBox.add(plusBubbleButton);
        centerBox.add(Box.createVerticalStrut(18));
        centerBox.add(lblEmptyTitle);
        centerBox.add(Box.createVerticalStrut(6));
        centerBox.add(lblEmptySub);
        centerBox.add(Box.createVerticalStrut(8));
        centerBox.add(lblEmptyAction);
        centerBox.add(Box.createVerticalStrut(14));
        centerBox.add(quickBtns);

        emptyPanel.add(centerBox);
        return emptyPanel;
    }

    private JPanel buildActiveChatThreadPanel() {
        JPanel activePanel = new JPanel(new BorderLayout(0, 0));
        activePanel.setOpaque(false);

        JPanel topPeerBar = new JPanel(new BorderLayout(12, 0));
        topPeerBar.setBackground(COL_SURFACE_SUBTLE);
        topPeerBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(12, 20, 12, 20)
        ));

        JPanel peerLeft = new JPanel(new BorderLayout(10, 0));
        peerLeft.setOpaque(false);
        chatHeaderAvatar = new AvatarBadge("U", 34);
        JPanel peerTextStack = new JPanel();
        peerTextStack.setLayout(new BoxLayout(peerTextStack, BoxLayout.Y_AXIS));
        peerTextStack.setOpaque(false);
        lblChatPeerHeader = new JLabel("Cuộc trò chuyện");
        lblChatPeerHeader.setFont(FONT_SECTION);
        lblChatPeerHeader.setForeground(COL_TEXT_MAIN);
        lblChatPeerHeader.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel peerSubRow = new JPanel();
        peerSubRow.setLayout(new BoxLayout(peerSubRow, BoxLayout.X_AXIS));
        peerSubRow.setOpaque(false);
        peerSubRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        peerSubRow.setPreferredSize(new Dimension(220, 22));
        peerSubRow.setMinimumSize(new Dimension(80, 22));
        peerSubRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));

        lblChatPeerSub = new JLabel(" ");
        lblChatPeerSub.setFont(FONT_SMALL);
        lblChatPeerSub.setForeground(COL_TEXT_MUTED);

        btnViewGroupMembers = createGroupMembersIconButton();
        btnViewGroupMembers.setVisible(false);
        btnViewGroupMembers.addActionListener(e -> toggleGroupMembersPopup());

        peerSubRow.add(lblChatPeerSub);
        peerSubRow.add(Box.createHorizontalStrut(6));
        peerSubRow.add(btnViewGroupMembers);
        peerSubRow.add(Box.createHorizontalGlue());

        peerTextStack.add(lblChatPeerHeader);
        peerTextStack.add(peerSubRow);
        peerLeft.add(chatHeaderAvatar, BorderLayout.WEST);
        peerLeft.add(peerTextStack, BorderLayout.CENTER);

        JPanel topPeerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topPeerActions.setOpaque(false);

        JButton btnHeaderBroadcast = createFlatButton("Gửi nhiều", COL_SECONDARY_BG, COL_PRIMARY, COL_NAV_ACTIVE_BG, true, 14);
        btnHeaderBroadcast.addActionListener(e -> promptBroadcastChatMessage());

        JButton btnBackToPlusBubble = createFlatButton("+ Hội thoại mới", COL_SECONDARY_BG, COL_PRIMARY, COL_NAV_ACTIVE_BG, true, 14);
        btnBackToPlusBubble.addActionListener(e -> {
            closeGroupMembersDialog();
            updatingChatSelection = true;
            listChatContacts.clearSelection();
            listChatGroups.clearSelection();
            updatingChatSelection = false;
            selectedChatPeer = null;
            selectedChatGroup = null;
            chatRightCardLayout.show(chatRightContainer, "EMPTY_CHAT");
        });

        topPeerActions.add(btnHeaderBroadcast);
        topPeerActions.add(btnBackToPlusBubble);
        topPeerBar.add(peerLeft, BorderLayout.CENTER);
        topPeerBar.add(topPeerActions, BorderLayout.EAST);
        activePanel.add(topPeerBar, BorderLayout.NORTH);

        pnlChatMessagesList = new JPanel();
        pnlChatMessagesList.setLayout(new BoxLayout(pnlChatMessagesList, BoxLayout.Y_AXIS));
        pnlChatMessagesList.setBackground(COL_SURFACE);
        pnlChatMessagesList.setBorder(new EmptyBorder(12, 18, 12, 18));

        JPanel chatListTopAnchor = new JPanel(new BorderLayout());
        chatListTopAnchor.setBackground(COL_SURFACE);
        chatListTopAnchor.add(pnlChatMessagesList, BorderLayout.NORTH);

        scrollChatMessages = new JScrollPane(chatListTopAnchor);
        scrollChatMessages.setBorder(null);
        scrollChatMessages.getVerticalScrollBar().setUnitIncrement(16);
        activePanel.add(scrollChatMessages, BorderLayout.CENTER);

        JPanel inputBar = new JPanel(new BorderLayout(10, 0));
        inputBar.setBackground(COL_SURFACE_SUBTLE);
        inputBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, COL_BORDER),
                new EmptyBorder(12, 18, 12, 18)
        ));

        txtChatInput = new JTextField();
        styleTextField(txtChatInput);
        txtChatInput.addActionListener(e -> sendQuickChatMessage());

        btnChatSend = createFlatButton("Gửi tin nhắn", COL_PRIMARY, Color.WHITE, COL_PRIMARY_HOVER, true, 18);
        btnChatSend.addActionListener(e -> sendQuickChatMessage());

        inputBar.add(txtChatInput, BorderLayout.CENTER);
        inputBar.add(btnChatSend, BorderLayout.EAST);
        activePanel.add(inputBar, BorderLayout.SOUTH);

        return activePanel;
    }

    private void rebuildChatThreadsFromEmails() {
        String me = ValidationUtil.normalizeEmail(currentUser.getEmail());
        new SwingWorker<Void, Void>() {
            private Map<String, List<ChatMessage>> fetchedThreads;
            private List<ChatGroup> fetchedGroups;

            @Override
            protected Void doInBackground() {
                Map<String, List<ChatMessage>> map = new LinkedHashMap<>();
                List<String> contacts = chatService.getContactedEmails(me);
                for (String peer : contacts) {
                    List<ChatMessage> history = chatService.getChatHistory(me, peer);
                    map.put(peer, history);
                }
                fetchedThreads = map;
                fetchedGroups = chatService.getGroups(me);
                return null;
            }

            @Override
            protected void done() {
                try {
                    if (fetchedThreads != null) {
                        chatThreadsMap.clear();
                        chatThreadsMap.putAll(fetchedThreads);
                    }
                    if (fetchedGroups != null) {
                        chatGroupsList.clear();
                        chatGroupsList.addAll(fetchedGroups);
                    }

                    if (navBtnChat != null) {
                        int total = chatThreadsMap.size() + chatGroupsList.size();
                        navBtnChat.setText("Trò chuyện (" + total + ")");
                    }
                    if (modelChatContacts == null || modelChatGroups == null) {
                        return;
                    }

                    String prevPeer = selectedChatPeer;
                    int prevGroupId = selectedChatGroup == null ? -1 : selectedChatGroup.getGroupId();

                    updatingChatSelection = true;
                    modelChatContacts.clear();
                    int peerIdxToSelect = -1;
                    int idx = 0;
                    for (String peer : chatThreadsMap.keySet()) {
                        modelChatContacts.addElement(peer);
                        if (prevGroupId <= 0 && peer.equalsIgnoreCase(prevPeer)) {
                            peerIdxToSelect = idx;
                        }
                        idx++;
                    }

                    modelChatGroups.clear();
                    int groupIdxToSelect = -1;
                    for (int i = 0; i < chatGroupsList.size(); i++) {
                        ChatGroup g = chatGroupsList.get(i);
                        modelChatGroups.addElement(g);
                        if (prevGroupId > 0 && g.getGroupId() == prevGroupId) {
                            groupIdxToSelect = i;
                        }
                    }

                    if (groupIdxToSelect >= 0) {
                        selectedChatGroup = chatGroupsList.get(groupIdxToSelect);
                        selectedChatPeer = null;
                        listChatContacts.clearSelection();
                        listChatGroups.setSelectedIndex(groupIdxToSelect);
                        updatingChatSelection = false;
                        renderSelectedGroupThread();
                    } else if (peerIdxToSelect >= 0) {
                        selectedChatGroup = null;
                        selectedChatPeer = modelChatContacts.get(peerIdxToSelect);
                        listChatGroups.clearSelection();
                        listChatContacts.setSelectedIndex(peerIdxToSelect);
                        updatingChatSelection = false;
                        renderSelectedChatThread();
                    } else {
                        updatingChatSelection = false;
                        selectedChatPeer = null;
                        selectedChatGroup = null;
                        chatRightCardLayout.show(chatRightContainer, "EMPTY_CHAT");
                    }
                } catch (Exception ignored) {
                    updatingChatSelection = false;
                }
            }
        }.execute();
    }

    private void renderSelectedChatThread() {
        closeGroupMembersDialog();
        if (selectedChatPeer == null || !chatThreadsMap.containsKey(selectedChatPeer)) {
            chatRightCardLayout.show(chatRightContainer, "EMPTY_CHAT");
            return;
        }
        chatRightCardLayout.show(chatRightContainer, "ACTIVE_CHAT");
        chatHeaderAvatar.updateIdentity(selectedChatPeer);
        lblChatPeerHeader.setText(selectedChatPeer);
        lblChatPeerSub.setText("Trò chuyện trực tiếp");
        lblChatPeerSub.setToolTipText(null);
        if (btnViewGroupMembers != null) {
            btnViewGroupMembers.setVisible(false);
        }

        pnlChatMessagesList.removeAll();
        String me = ValidationUtil.normalizeEmail(currentUser.getEmail());
        List<ChatMessage> messages = chatThreadsMap.get(selectedChatPeer);
        lastRenderedChatPeer = selectedChatPeer;
        lastRenderedChatMsgId = 0;
        lastRenderedGroupId = 0;
        lastRenderedGroupMsgId = 0;

        if (messages == null || messages.isEmpty()) {
            JLabel lblHint = new JLabel("Hãy gửi tin nhắn đầu tiên tới " + selectedChatPeer + "!");
            lblHint.setFont(FONT_UI);
            lblHint.setForeground(COL_TEXT_MUTED);
            lblHint.setBorder(new EmptyBorder(16, 12, 16, 12));
            pnlChatMessagesList.add(lblHint);
        } else {
            for (ChatMessage m : messages) {
                pnlChatMessagesList.add(createChatBubbleRow(m, me));
                if (m.getMessageId() > lastRenderedChatMsgId) {
                    lastRenderedChatMsgId = m.getMessageId();
                }
            }
        }

        pnlChatMessagesList.revalidate();
        pnlChatMessagesList.repaint();
        scrollChatToBottom();
    }

    private void renderSelectedGroupThread() {
        if (selectedChatGroup == null) {
            closeGroupMembersDialog();
            chatRightCardLayout.show(chatRightContainer, "EMPTY_CHAT");
            return;
        }
        int groupId = selectedChatGroup.getGroupId();
        if (activeGroupMembersDialogGroupId != groupId) {
            closeGroupMembersDialog();
        }
        chatRightCardLayout.show(chatRightContainer, "ACTIVE_CHAT");
        chatHeaderAvatar.updateIdentity(selectedChatGroup.getGroupName());
        lblChatPeerHeader.setText(selectedChatGroup.getGroupName());
        lblChatPeerSub.setText(selectedChatGroup.getMembers().size() + " thành viên");
        lblChatPeerSub.setToolTipText(null);
        if (btnViewGroupMembers != null) {
            btnViewGroupMembers.setVisible(true);
        }

        pnlChatMessagesList.removeAll();
        String me = ValidationUtil.normalizeEmail(currentUser.getEmail());
        List<ChatMessage> cachedMessages = groupMessagesMap.get(groupId);
        lastRenderedChatPeer = null;
        lastRenderedChatMsgId = 0;
        lastRenderedGroupId = groupId;
        lastRenderedGroupMsgId = 0;

        if (cachedMessages == null || cachedMessages.isEmpty()) {
            JLabel lblHint = new JLabel("Chưa có tin nhắn trong nhóm " + selectedChatGroup.getGroupName() + ". Hãy gửi lời chào!");
            lblHint.setFont(FONT_UI);
            lblHint.setForeground(COL_TEXT_MUTED);
            lblHint.setBorder(new EmptyBorder(16, 12, 16, 12));
            pnlChatMessagesList.add(lblHint);
        } else {
            for (ChatMessage m : cachedMessages) {
                pnlChatMessagesList.add(createChatBubbleRow(m, me));
                if (m.getMessageId() > lastRenderedGroupMsgId) {
                    lastRenderedGroupMsgId = m.getMessageId();
                }
            }
        }

        pnlChatMessagesList.revalidate();
        pnlChatMessagesList.repaint();
        scrollChatToBottom();
        pollActiveGroupIncremental();
    }

    private JPanel createChatBubbleRow(ChatMessage m, String me) {
        boolean fromMe = ValidationUtil.normalizeEmail(m.getSenderEmail()).equalsIgnoreCase(me);
        JPanel row = new JPanel(new FlowLayout(fromMe ? FlowLayout.RIGHT : FlowLayout.LEFT, 0, 3));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        RoundedPanel bubble = new RoundedPanel(
                16,
                fromMe ? COL_CHAT_ME : COL_CHAT_PEER,
                fromMe ? new Color(186, 214, 252) : COL_BORDER
        );
        bubble.setLayout(new BoxLayout(bubble, BoxLayout.Y_AXIS));
        bubble.setBorder(new EmptyBorder(8, 12, 8, 12));

        JLabel lblMeta = new JLabel((fromMe ? "Bạn" : m.getSenderEmail()) + "   •   " + m.getFormattedSentAt());
        lblMeta.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblMeta.setForeground(fromMe ? COL_PRIMARY : COL_TEXT_MUTED);
        lblMeta.setAlignmentX(Component.LEFT_ALIGNMENT);

        String text = m.getMessageText();
        int longestLine = 12;
        for (String ln : text.split("\\r?\\n")) {
            longestLine = Math.max(longestLine, ln.length());
        }
        JTextArea txtMsg = new JTextArea(text);
        txtMsg.setEditable(false);
        txtMsg.setOpaque(false);
        txtMsg.setFont(FONT_UI);
        txtMsg.setForeground(COL_TEXT_MAIN);
        txtMsg.setLineWrap(true);
        txtMsg.setWrapStyleWord(true);
        txtMsg.setColumns(Math.min(34, Math.max(14, longestLine + 2)));
        txtMsg.setAlignmentX(Component.LEFT_ALIGNMENT);

        bubble.add(lblMeta);
        bubble.add(Box.createVerticalStrut(3));
        bubble.add(txtMsg);

        row.add(bubble);
        Dimension pref = row.getPreferredSize();
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, pref.height + 4));
        return row;
    }

    private void scrollChatToBottom() {
        SwingUtilities.invokeLater(() -> {
            if (scrollChatMessages != null) {
                scrollChatMessages.getVerticalScrollBar().setValue(
                        scrollChatMessages.getVerticalScrollBar().getMaximum()
                );
            }
        });
    }

    private void promptStartNewChatConversation() {
        JTextField txtPeerEmail = new JTextField("", 20);
        JTextField txtFirstMessage = new JTextField("", 20);
        styleTextField(txtPeerEmail);
        styleTextField(txtFirstMessage);

        JPanel form = new JPanel(new GridLayout(2, 2, 8, 8));
        form.add(new JLabel("Email người nhận:"));
        form.add(txtPeerEmail);
        form.add(new JLabel("Tin nhắn mở đầu:"));
        form.add(txtFirstMessage);

        if (JOptionPane.showConfirmDialog(this, form, "Bắt đầu cuộc trò chuyện mới",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            String peer = ValidationUtil.normalizeEmail(txtPeerEmail.getText());
            String msg = txtFirstMessage.getText().trim();
            if (!ValidationUtil.isValidEmailSyntax(peer)) {
                JOptionPane.showMessageDialog(this, "Địa chỉ Email không hợp lệ!", "Lỗi", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (msg.isEmpty()) {
                msg = "Xin chào!";
            }
            selectedChatGroup = null;
            selectedChatPeer = peer;
            dispatchChatMessage(peer, msg);
        }
    }

    private void promptBroadcastChatMessage() {
        refreshContactSuggestionsAsync();
        JTextField txtRecipients = new JTextField("", 26);
        styleTextField(txtRecipients);
        txtRecipients.setToolTipText("Nhập nhiều email, cách nhau bởi dấu phẩy (,), chấm phẩy (;) hoặc khoảng trắng");
        EmailAutocompletePopup broadcastAutocomplete = new EmailAutocompletePopup(
                txtRecipients,
                () -> cachedContactEmails,
                () -> currentUser == null ? "" : currentUser.getEmail()
        );

        JTextArea txtMessage = new JTextArea(4, 26);
        txtMessage.setFont(FONT_UI);
        txtMessage.setLineWrap(true);
        txtMessage.setWrapStyleWord(true);
        txtMessage.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane msgScroll = new JScrollPane(txtMessage);
        msgScroll.setBorder(BorderFactory.createLineBorder(COL_BORDER, 1, true));

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        form.add(new JLabel("Email nhận (, ; hoặc khoảng trắng):"), gbc);
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 1.0;
        form.add(txtRecipients, gbc);
        gbc.gridx = 0;
        gbc.gridy = 2;
        form.add(new JLabel("Nội dung tin nhắn:"), gbc);
        gbc.gridx = 0;
        gbc.gridy = 3;
        form.add(msgScroll, gbc);

        if (JOptionPane.showConfirmDialog(this, form, "Gửi tin nhắn cho nhiều người (Broadcast)",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            broadcastAutocomplete.hidePopup();
            return;
        }
        broadcastAutocomplete.hidePopup();

        List<String> parsed = ValidationUtil.parseEmailList(txtRecipients.getText());
        String text = txtMessage.getText().trim();
        if (parsed.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập ít nhất 1 địa chỉ Email!", "Thiếu người nhận", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (text.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập nội dung tin nhắn!", "Thiếu nội dung", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String me = ValidationUtil.normalizeEmail(currentUser.getEmail());
        List<String> validReceivers = new ArrayList<>();
        List<String> invalidReceivers = new ArrayList<>();
        for (String addr : parsed) {
            if (!ValidationUtil.isValidEmailSyntax(addr)) {
                invalidReceivers.add(addr);
            } else if (!addr.equals(me)) {
                validReceivers.add(addr);
            }
        }
        if (validReceivers.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Không có địa chỉ người nhận hợp lệ!", "Email không hợp lệ", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!invalidReceivers.isEmpty()) {
            int ok = JOptionPane.showConfirmDialog(this,
                    "Bỏ qua địa chỉ không hợp lệ: " + String.join(", ", invalidReceivers)
                            + "\nTiếp tục gửi cho " + validReceivers.size() + " người?",
                    "Xác nhận gửi Broadcast", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (ok != JOptionPane.YES_OPTION) {
                return;
            }
        }

        new Thread(() -> {
            ChatClientService.BroadcastResult result = chatService.sendBroadcastMessage(me, validReceivers, text);
            SwingUtilities.invokeLater(() -> {
                if (result.success) {
                    int totalFail = result.failCount + invalidReceivers.size();
                    JOptionPane.showMessageDialog(this,
                            "Đã gửi broadcast: " + result.sentCount + " thành công, " + totalFail + " thất bại.",
                            "Gửi tin nhắn nhiều người", JOptionPane.INFORMATION_MESSAGE);
                    rebuildChatThreadsFromEmails();
                } else {
                    JOptionPane.showMessageDialog(this,
                            "Lỗi gửi broadcast: " + result.errorMessage,
                            "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private void promptCreateChatGroup() {
        refreshContactSuggestionsAsync();
        JTextField txtGroupName = new JTextField("", 24);
        JTextField txtMembers = new JTextField("", 24);
        styleTextField(txtGroupName);
        styleTextField(txtMembers);
        txtMembers.setToolTipText("Nhập email các thành viên, cách nhau bởi dấu phẩy (,), chấm phẩy (;) hoặc khoảng trắng");
        EmailAutocompletePopup groupMembersAutocomplete = new EmailAutocompletePopup(
                txtMembers,
                () -> cachedContactEmails,
                () -> currentUser == null ? "" : currentUser.getEmail()
        );

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        form.add(new JLabel("Tên nhóm chat:"), gbc);
        gbc.gridy = 1;
        form.add(txtGroupName, gbc);
        gbc.gridy = 2;
        form.add(new JLabel("Email thành viên (cách nhau bởi , ; hoặc khoảng trắng):"), gbc);
        gbc.gridy = 3;
        form.add(txtMembers, gbc);
        JLabel lblHint = new JLabel("Tài khoản của bạn sẽ tự động được thêm vào nhóm.");
        lblHint.setFont(FONT_SMALL);
        lblHint.setForeground(COL_TEXT_MUTED);
        gbc.gridy = 4;
        form.add(lblHint, gbc);

        if (JOptionPane.showConfirmDialog(this, form, "Tạo nhóm chat mới",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            groupMembersAutocomplete.hidePopup();
            return;
        }
        groupMembersAutocomplete.hidePopup();

        String groupName = txtGroupName.getText().trim();
        if (groupName.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập tên nhóm chat!", "Thiếu tên nhóm", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (groupName.length() > 120) {
            JOptionPane.showMessageDialog(this, "Tên nhóm tối đa 120 ký tự!", "Tên nhóm quá dài", JOptionPane.WARNING_MESSAGE);
            return;
        }

        List<String> parsedMembers = ValidationUtil.parseEmailList(txtMembers.getText());
        List<String> validMembers = new ArrayList<>();
        List<String> invalidMembers = new ArrayList<>();
        String me = ValidationUtil.normalizeEmail(currentUser.getEmail());
        for (String email : parsedMembers) {
            if (!ValidationUtil.isValidEmailSyntax(email)) {
                invalidMembers.add(email);
            } else if (!email.equals(me)) {
                validMembers.add(email);
            }
        }
        if (!invalidMembers.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Phát hiện email thành viên không hợp lệ:\n" + String.join(", ", invalidMembers),
                    "Email không hợp lệ", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (validMembers.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Vui lòng nhập ít nhất 1 email thành viên khác ngoài bạn!",
                    "Thiếu thành viên", JOptionPane.WARNING_MESSAGE);
            return;
        }

        new Thread(() -> {
            ChatGroup created = chatService.createGroup(me, groupName, validMembers);
            String err = chatService.getLastErrorMessage();
            SwingUtilities.invokeLater(() -> {
                if (created != null) {
                    selectedChatPeer = null;
                    selectedChatGroup = created;
                    groupMessagesMap.put(created.getGroupId(), new ArrayList<>());
                    rebuildChatThreadsFromEmails();
                } else {
                    JOptionPane.showMessageDialog(this, "Không tạo được nhóm chat: " + err, "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private void sendQuickChatMessage() {
        String text = txtChatInput.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        if (selectedChatGroup != null) {
            txtChatInput.setText("");
            dispatchGroupMessage(selectedChatGroup.getGroupId(), text);
            return;
        }
        if (selectedChatPeer == null || selectedChatPeer.isEmpty()) {
            return;
        }
        txtChatInput.setText("");
        dispatchChatMessage(selectedChatPeer, text);
    }

    private void dispatchGroupMessage(int groupId, String content) {
        btnChatSend.setEnabled(false);
        new Thread(() -> {
            ChatMessage saved = chatService.sendGroupMessage(groupId, currentUser.getEmail(), content);
            String err = chatService.getLastErrorMessage();
            SwingUtilities.invokeLater(() -> {
                btnChatSend.setEnabled(true);
                if (saved != null) {
                    pollActiveGroupIncremental();
                } else {
                    JOptionPane.showMessageDialog(this, err,
                            "Lỗi gửi tin nhắn nhóm", JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private void dispatchChatMessage(String targetPeer, String content) {
        btnChatSend.setEnabled(false);
        new Thread(() -> {
            boolean ok = chatService.sendChatMessage(currentUser.getEmail(), targetPeer, content);
            String err = chatService.getLastErrorMessage();
            SwingUtilities.invokeLater(() -> {
                btnChatSend.setEnabled(true);
                if (ok) {
                    selectedChatGroup = null;
                    selectedChatPeer = targetPeer;
                    if (chatThreadsMap.containsKey(targetPeer)) {
                        pollActiveChatIncremental();
                    } else {
                        rebuildChatThreadsFromEmails();
                    }
                } else {
                    JOptionPane.showMessageDialog(this, err,
                            "Lỗi gửi tin nhắn", JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private JPanel buildSettingsView() {
        JPanel outer = new JPanel(new BorderLayout(0, 0));
        outer.setOpaque(false);

        RoundedPanel gmailCard = new RoundedPanel(18, COL_SURFACE, COL_BORDER);

        JPanel gmailHeader = new JPanel(new BorderLayout());
        gmailHeader.setBackground(COL_SURFACE_SUBTLE);
        gmailHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(14, 22, 14, 22)
        ));
        JLabel lblGmailTitle = new JLabel("1. Liên kết & Xác nhận Gmail Thực tế (Gửi Mail Thật qua SMTP TLS 587)");
        lblGmailTitle.setFont(FONT_SECTION);
        lblGmailTitle.setForeground(COL_PRIMARY);
        gmailHeader.add(lblGmailTitle, BorderLayout.WEST);
        gmailCard.add(gmailHeader, BorderLayout.NORTH);

        JPanel gmailForm = new JPanel(new GridBagLayout());
        gmailForm.setBackground(COL_SURFACE);
        gmailForm.setBorder(new EmptyBorder(18, 24, 18, 24));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 6, 6, 6);
        gc.fill = GridBagConstraints.HORIZONTAL;

        txtSettingGmailUser = new JTextField(savedGmailAddress.isEmpty() ? currentUser.getEmail() : savedGmailAddress);
        txtSettingGmailPass = new JPasswordField(savedGmailAppPass);
        styleTextField(txtSettingGmailUser);
        styleTextField(txtSettingGmailPass);

        final char defaultEcho = txtSettingGmailPass.getEchoChar();
        JCheckBox chkShowPass = new JCheckBox("Hiện App Password");
        chkShowPass.setOpaque(false);
        chkShowPass.setFont(FONT_SMALL);
        chkShowPass.addActionListener(e -> txtSettingGmailPass.setEchoChar(chkShowPass.isSelected() ? (char) 0 : defaultEcho));

        lblGmailVerifyStatus = new JLabel(
                gmailVerified
                        ? ("● Đã xác nhận kết nối Gmail thật: " + savedGmailAddress)
                        : "○ Chưa xác nhận (Nhập Gmail và Mật khẩu ứng dụng 16 ký tự của Google rồi bấm Xác nhận)"
        );
        lblGmailVerifyStatus.setFont(FONT_UI_BOLD);
        lblGmailVerifyStatus.setForeground(gmailVerified ? COL_SUCCESS : COL_TEXT_MUTED);

        addComposeRow(gmailForm, gc, 0, "Địa chỉ Gmail thật:", txtSettingGmailUser, null);
        addComposeRow(gmailForm, gc, 1, "App Password (16 ký tự):", txtSettingGmailPass, chkShowPass);

        gc.gridx = 1;
        gc.gridy = 2;
        gc.gridwidth = 2;
        gmailForm.add(lblGmailVerifyStatus, gc);

        JPanel gmailBtnBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        gmailBtnBar.setOpaque(false);

        btnVerifyGmail = createFlatButton(
                "Xác nhận & Lưu tài khoản Gmail thực tế",
                COL_SUCCESS, Color.WHITE, COL_SUCCESS_HOVER, true, 16
        );
        btnVerifyGmail.addActionListener(e -> verifyAndSaveGmailCredentials());

        JButton btnClearGmail = createFlatButton(
                "Xóa liên kết Gmail",
                COL_SECONDARY_BG, COL_DANGER, new Color(254, 226, 226), false, 16
        );
        btnClearGmail.addActionListener(e -> {
            savedGmailAddress = "";
            savedGmailAppPass = "";
            gmailVerified = false;
            txtSettingGmailPass.setText("");
            lblGmailVerifyStatus.setText("○ Đã xóa liên kết Gmail thực tế.");
            lblGmailVerifyStatus.setForeground(COL_TEXT_MUTED);
            saveUserSettings();
            updateSidebarBadges();
            refreshComposeChannelOptions();
        });

        gmailBtnBar.add(btnVerifyGmail);
        gmailBtnBar.add(btnClearGmail);

        gc.gridx = 1;
        gc.gridy = 3;
        gc.gridwidth = 2;
        gmailForm.add(gmailBtnBar, gc);
        gmailCard.add(gmailForm, BorderLayout.CENTER);

        RoundedPanel protoCard = new RoundedPanel(18, COL_SURFACE, COL_BORDER);

        JPanel protoHeader = new JPanel(new BorderLayout());
        protoHeader.setBackground(COL_SURFACE_SUBTLE);
        protoHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(14, 22, 14, 22)
        ));
        JLabel lblProtoTitle = new JLabel("2. Cấu hình Giao thức TCP/IP (POP3 • IMAP • SMTP) & Bảo mật Tài khoản");
        lblProtoTitle.setFont(FONT_SECTION);
        lblProtoTitle.setForeground(COL_TEXT_MAIN);
        protoHeader.add(lblProtoTitle, BorderLayout.WEST);
        protoCard.add(protoHeader, BorderLayout.NORTH);

        JPanel protoForm = new JPanel(new GridBagLayout());
        protoForm.setBackground(COL_SURFACE);
        protoForm.setBorder(new EmptyBorder(18, 24, 18, 24));
        GridBagConstraints pc = new GridBagConstraints();
        pc.insets = new Insets(6, 6, 6, 6);
        pc.fill = GridBagConstraints.HORIZONTAL;

        cbSettingReceiveProtocol = new JComboBox<>(new String[]{
                "IMAP (Đồng bộ trực tiếp trên Mail Server - Port " + tcpImapPort + ")",
                "POP3 (Tải thư về máy trạm - Port " + tcpPop3Port + ")"
        });
        cbSettingReceiveProtocol.setFont(FONT_UI);
        cbSettingReceiveProtocol.setSelectedIndex("IMAP".equalsIgnoreCase(activeReceiveProtocol) ? 0 : 1);

        txtSettingServerHost = new JTextField(tcpServerHost);
        txtSettingSmtpPort = new JTextField(String.valueOf(tcpSmtpPort));
        txtSettingNewAccountPass = new JPasswordField("");
        styleTextField(txtSettingServerHost);
        styleTextField(txtSettingSmtpPort);
        styleTextField(txtSettingNewAccountPass);

        JButton btnSaveProtocol = createFlatButton("Lưu cấu hình TCP/IP", COL_PRIMARY, Color.WHITE, COL_PRIMARY_HOVER, true, 16);
        btnSaveProtocol.addActionListener(e -> {
            activeReceiveProtocol = (cbSettingReceiveProtocol.getSelectedIndex() == 0) ? "IMAP" : "POP3";
            tcpServerHost = txtSettingServerHost.getText().trim().isEmpty() ? ServerProperties.DEFAULT_SERVER_HOST : txtSettingServerHost.getText().trim();
            try {
                tcpSmtpPort = Integer.parseInt(txtSettingSmtpPort.getText().trim());
            } catch (NumberFormatException ignored) {
                tcpSmtpPort = ServerProperties.SMTP_PORT;
            }
            saveUserSettings();
            updateSidebarBadges();
            refreshComposeChannelOptions();
            JOptionPane.showMessageDialog(this, "Đã lưu cấu hình giao thức " + activeReceiveProtocol + " / SMTP (" + tcpServerHost + ":" + tcpSmtpPort + ")!");
        });

        JButton btnUpdateAccountPass = createFlatButton("Đổi mật khẩu", COL_SECONDARY_BG, COL_SECONDARY_FG, COL_SECONDARY_HOVER, true, 16);
        btnUpdateAccountPass.addActionListener(e -> updateAccountPasswordFromSettings());

        addComposeRow(protoForm, pc, 0, "Giao thức nhận thư:", cbSettingReceiveProtocol, null);
        addComposeRow(protoForm, pc, 1, "TCP/IP Server Host:", txtSettingServerHost, null);
        addComposeRow(protoForm, pc, 2, "Cổng SMTP Server:", txtSettingSmtpPort, btnSaveProtocol);
        addComposeRow(protoForm, pc, 3, "Đổi mật khẩu (>=8 ký tự):", txtSettingNewAccountPass, btnUpdateAccountPass);

        protoCard.add(protoForm, BorderLayout.CENTER);

        RoundedPanel sigCard = new RoundedPanel(18, COL_SURFACE, COL_BORDER);

        JPanel sigHeader = new JPanel(new BorderLayout());
        sigHeader.setBackground(COL_SURFACE_SUBTLE);
        sigHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, COL_BORDER),
                new EmptyBorder(14, 22, 14, 22)
        ));
        JLabel lblSigTitle = new JLabel("3. Chữ ký Email (Tự động chèn khi soạn thư mới / chuyển tiếp)");
        lblSigTitle.setFont(FONT_SECTION);
        lblSigTitle.setForeground(COL_TEXT_MAIN);
        sigHeader.add(lblSigTitle, BorderLayout.WEST);
        sigCard.add(sigHeader, BorderLayout.NORTH);

        JPanel sigForm = new JPanel(new BorderLayout(0, 10));
        sigForm.setBackground(COL_SURFACE);
        sigForm.setBorder(new EmptyBorder(18, 24, 18, 24));

        JLabel lblSigHint = new JLabel("Chữ ký nhiều dòng sẽ được lưu trên tài khoản của bạn và chèn tự động khi bật tùy chọn ở tab Soạn thư.");
        lblSigHint.setFont(FONT_SMALL);
        lblSigHint.setForeground(COL_TEXT_MUTED);

        txtSettingSignature = new JTextArea(savedEmailSignature, 5, 40);
        txtSettingSignature.setFont(FONT_UI);
        txtSettingSignature.setForeground(COL_TEXT_MAIN);
        txtSettingSignature.setLineWrap(true);
        txtSettingSignature.setWrapStyleWord(true);
        txtSettingSignature.setMargin(new Insets(10, 12, 10, 12));

        JScrollPane sigScroll = new JScrollPane(txtSettingSignature);
        sigScroll.setBorder(BorderFactory.createLineBorder(COL_BORDER, 1, true));

        JPanel sigBtnBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        sigBtnBar.setOpaque(false);

        btnSaveSignature = createFlatButton("Lưu chữ ký", COL_PRIMARY, Color.WHITE, COL_PRIMARY_HOVER, true, 16);
        btnSaveSignature.addActionListener(e -> saveEmailSignatureFromSettings(txtSettingSignature.getText()));

        btnClearSignature = createFlatButton("Xóa chữ ký", COL_SECONDARY_BG, COL_DANGER, new Color(254, 226, 226), false, 16);
        btnClearSignature.addActionListener(e -> saveEmailSignatureFromSettings(""));

        sigBtnBar.add(btnSaveSignature);
        sigBtnBar.add(btnClearSignature);

        sigForm.add(lblSigHint, BorderLayout.NORTH);
        sigForm.add(sigScroll, BorderLayout.CENTER);
        sigForm.add(sigBtnBar, BorderLayout.SOUTH);
        sigCard.add(sigForm, BorderLayout.CENTER);

        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        stack.setOpaque(false);
        stack.setBackground(COL_BG_APP);
        stack.setBorder(new EmptyBorder(0, 0, 16, 4));
        stack.add(gmailCard);
        stack.add(Box.createVerticalStrut(16));
        stack.add(protoCard);
        stack.add(Box.createVerticalStrut(16));
        stack.add(sigCard);

        JPanel topAnchor = new JPanel(new BorderLayout());
        topAnchor.setBackground(COL_BG_APP);
        topAnchor.add(stack, BorderLayout.NORTH);

        JScrollPane settingsScroll = new JScrollPane(topAnchor);
        settingsScroll.setBorder(null);
        settingsScroll.getViewport().setBackground(COL_BG_APP);
        settingsScroll.getVerticalScrollBar().setUnitIncrement(16);

        outer.add(settingsScroll, BorderLayout.CENTER);
        return outer;
    }

    private void saveEmailSignatureFromSettings(String rawSignature) {
        final String sig = rawSignature == null ? "" : rawSignature.replace("\r\n", "\n").replace("\r", "\n");
        if (btnSaveSignature != null) {
            btnSaveSignature.setEnabled(false);
        }
        if (btnClearSignature != null) {
            btnClearSignature.setEnabled(false);
        }
        new Thread(() -> {
            boolean ok = mailSyncService.updateSignature(currentUser.getEmail(), sig);
            String err = mailSyncService.getLastErrorMessage();
            SwingUtilities.invokeLater(() -> {
                if (btnSaveSignature != null) {
                    btnSaveSignature.setEnabled(true);
                }
                if (btnClearSignature != null) {
                    btnClearSignature.setEnabled(true);
                }
                if (ok) {
                    String oldSig = savedEmailSignature == null ? "" : savedEmailSignature.trim();
                    savedEmailSignature = sig;
                    currentUser.setEmailSignature(sig);
                    if (txtSettingSignature != null && !txtSettingSignature.getText().equals(sig)) {
                        txtSettingSignature.setText(sig);
                    }
                    if (txtComposeBody != null && chkIncludeSignature != null && chkIncludeSignature.isSelected()) {
                        String currentBody = txtComposeBody.getText();
                        String oldAutoBlock = oldSig.isEmpty() ? "" : ("\n\n--\n" + oldSig);
                        if (currentBody.isBlank() || (!oldAutoBlock.isEmpty() && currentBody.equals(oldAutoBlock))) {
                            txtComposeBody.setText(sig.isBlank() ? "" : ("\n\n--\n" + sig.trim()));
                            txtComposeBody.setCaretPosition(0);
                        }
                    }
                    JOptionPane.showMessageDialog(this,
                            sig.isBlank() ? "Đã xóa chữ ký email thành công!" : "Đã lưu chữ ký email thành công!",
                            "Cài đặt chữ ký", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(this,
                            "Không lưu được chữ ký email: " + err,
                            "Lỗi lưu chữ ký", JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private void verifyAndSaveGmailCredentials() {
        final String gmailUser = ValidationUtil.normalizeEmail(txtSettingGmailUser.getText());
        final String rawPass = new String(txtSettingGmailPass.getPassword()).replace(" ", "").trim();

        if (!ValidationUtil.isValidEmailSyntax(gmailUser)) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập địa chỉ Email hợp lệ!", "Lỗi", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (rawPass.length() < 8) {
            JOptionPane.showMessageDialog(this,
                    "Vui lòng nhập Mật khẩu ứng dụng (App Password 16 ký tự) của Google!",
                    "Thiếu App Password", JOptionPane.WARNING_MESSAGE);
            return;
        }

        btnVerifyGmail.setEnabled(false);
        btnVerifyGmail.setText("Đang kiểm tra kết nối TLS với " + ServerProperties.GMAIL_SMTP_HOST + ":" + ServerProperties.GMAIL_SMTP_TLS_PORT + "...");
        lblGmailVerifyStatus.setText("Đang xác thực STARTTLS + AUTH LOGIN với máy chủ Google...");
        lblGmailVerifyStatus.setForeground(COL_PRIMARY);

        new Thread(() -> {
            final boolean finalSuccess = gmailRelayService.verifyGmailAppPassword(gmailUser, rawPass);
            final String finalMsg = gmailRelayService.getLastStatusMessage();
            mailSyncService.updateGmailSettings(currentUser.getEmail(), gmailUser, rawPass, finalSuccess);

            SwingUtilities.invokeLater(() -> {
                btnVerifyGmail.setEnabled(true);
                btnVerifyGmail.setText("Xác nhận & Lưu tài khoản Gmail thực tế");

                savedGmailAddress = gmailUser;
                savedGmailAppPass = rawPass;
                gmailVerified = finalSuccess;
                currentUser.setRealGmailAddress(gmailUser);
                currentUser.setGmailAppPassword(rawPass);
                currentUser.setGmailLinked(finalSuccess);
                updateSidebarBadges();
                refreshComposeChannelOptions();

                if (finalSuccess) {
                    lblGmailVerifyStatus.setText("● Đã xác nhận thành công: " + gmailUser + " (Sẵn sàng gửi thư ở tab Soạn thư)");
                    lblGmailVerifyStatus.setForeground(COL_SUCCESS);
                    JOptionPane.showMessageDialog(this,
                            finalMsg + "\nBạn có thể chuyển sang tab 'Soạn thư' để gửi mail thật ngay bây giờ!",
                            "Xác nhận Gmail Thành công", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    lblGmailVerifyStatus.setText("● Đã lưu tạm cấu hình (" + gmailUser + ") nhưng chưa xác thực được: " + finalMsg);
                    lblGmailVerifyStatus.setForeground(COL_DANGER);
                    JOptionPane.showMessageDialog(this,
                            finalMsg + "\n(Hãy kiểm tra lại mã App Password 16 ký tự của Google hoặc kết nối mạng)",
                            "Cảnh báo xác thực Gmail", JOptionPane.WARNING_MESSAGE);
                }
            });
        }).start();
    }

    private void updateAccountPasswordFromSettings() {
        String newPass = new String(txtSettingNewAccountPass.getPassword()).trim();
        if (!ValidationUtil.isValidNewPassword(newPass)) {
            JOptionPane.showMessageDialog(this, "Mật khẩu mới phải có ít nhất 8 ký tự!", "Lỗi", JOptionPane.WARNING_MESSAGE);
            return;
        }
        new Thread(() -> {
            boolean ok = mailSyncService.changePassword(currentUser.getEmail(), newPass);
            String err = mailSyncService.getLastErrorMessage();
            SwingUtilities.invokeLater(() -> {
                if (ok) {
                    sessionPlainPassword = newPass;
                    txtSettingNewAccountPass.setText("");
                    JOptionPane.showMessageDialog(this, "Đã cập nhật mật khẩu tài khoản (BCrypt PostgreSQL) thành công!");
                } else {
                    JOptionPane.showMessageDialog(this, "Lỗi cập nhật mật khẩu: " + err, "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private String resolveEffectiveServerHost(String dbHost) {
    String envHost = ServerProperties.DEFAULT_SERVER_HOST;
    if (envHost != null && !envHost.isBlank()
            && !"127.0.0.1".equals(envHost) && !"localhost".equalsIgnoreCase(envHost)) {
        return envHost;
    }
    return (dbHost == null || dbHost.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : dbHost.trim();
}

    private void loadUserSettings() {
        savedGmailAddress = currentUser.getRealGmailAddress();
        savedGmailAppPass = currentUser.getGmailAppPassword();
        gmailVerified = currentUser.isGmailLinked();
        activeReceiveProtocol = currentUser.getReceiveProtocol();
        tcpServerHost = resolveEffectiveServerHost(currentUser.getTcpServerHost());
        tcpSmtpPort = currentUser.getSmtpServerPort();
        savedEmailSignature = currentUser.getEmailSignature();

        localSmtpService.updateEndpoint(tcpServerHost, tcpSmtpPort);
        mailSyncService.setServerHost(tcpServerHost);
        chatService.setServerHost(tcpServerHost);
    }

    private void saveUserSettings() {
        currentUser.setRealGmailAddress(savedGmailAddress);
        currentUser.setGmailAppPassword(savedGmailAppPass);
        currentUser.setGmailLinked(gmailVerified);
        currentUser.setReceiveProtocol(activeReceiveProtocol);
        currentUser.setTcpServerHost(tcpServerHost);
        currentUser.setSmtpServerPort(tcpSmtpPort);

        localSmtpService.updateEndpoint(tcpServerHost, tcpSmtpPort);
        mailSyncService.setServerHost(tcpServerHost);
        chatService.setServerHost(tcpServerHost);

        new Thread(() -> {
            mailSyncService.updateGmailSettings(currentUser.getEmail(), savedGmailAddress, savedGmailAppPass, gmailVerified);
            mailSyncService.updateProtocolSettings(currentUser.getEmail(), activeReceiveProtocol, tcpServerHost, tcpSmtpPort);
        }).start();
    }

    private String sanitizeFileName(String rawName) {
        String base = (rawName == null || rawName.isBlank()) ? "attachment.bin" : new File(rawName).getName();
        String cleaned = base.replaceAll("[\\\\/:*?\"<>|\\x00-\\x1F]", "_").trim();
        return cleaned.isEmpty() ? "attachment.bin" : cleaned;
    }

    private File ensureAttachmentCachedLocally(EmailAttachment meta) {
        if (meta == null || meta.getAttachmentId() <= 0) {
            return null;
        }
        File cacheDir = new File("cache_attachments");
        if (!cacheDir.exists()) {
            cacheDir.mkdirs();
        }
        String safeName = meta.getAttachmentId() + "_" + sanitizeFileName(meta.getFileName());
        File cachedFile = new File(cacheDir, safeName);
        if (cachedFile.exists() && cachedFile.length() > 0) {
            return cachedFile;
        }
        boolean downloaded = mailSyncService.downloadAttachment(meta.getAttachmentId(), cachedFile);
        return downloaded ? cachedFile : null;
    }

    private File cacheForwardAttachmentLocally(EmailAttachment att) {
        if (att == null) {
            return null;
        }
        File baseDir = new File("cache_attachments");
        String folderKey = att.getAttachmentId() > 0 ? ("fwd_" + att.getAttachmentId()) : ("fwd_" + System.nanoTime());
        File subDir = new File(baseDir, folderKey);
        if (!subDir.exists()) {
            subDir.mkdirs();
        }
        File target = new File(subDir, sanitizeFileName(att.getFileName()));
        try {
            if (att.getBase64Data() != null && !att.getBase64Data().isEmpty()) {
                att.saveToDisk(target);
                return target;
            }
            if (att.getAttachmentId() > 0) {
                boolean ok = mailSyncService.downloadAttachment(att.getAttachmentId(), target);
                return ok ? target : null;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private void openOrSaveSelectedAttachment() {
        int row = tblMail.getSelectedRow();
        if (row < 0 || row >= displayedMailboxEmails.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một thư trong danh sách!");
            return;
        }
        EmailMessage email = displayedMailboxEmails.get(row);
        if (!email.isHasAttachment()) {
            JOptionPane.showMessageDialog(this, "Thư này không có tệp đính kèm!");
            return;
        }

        new SwingWorker<EmailMessage, Void>() {
            @Override
            protected EmailMessage doInBackground() {
                return mailSyncService.fetchEmailDetails(email.getEmailId());
            }

            @Override
            protected void done() {
                try {
                    EmailMessage detail = get();
                    if (detail == null || detail.getAttachments().isEmpty()) {
                        JOptionPane.showMessageDialog(MailClientGUI.this,
                                "Không tải được danh sách tệp đính kèm từ Mail Server!",
                                "Lỗi tệp đính kèm", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    EmailAttachment chosenMeta = detail.getAttachments().get(0);
                    if (detail.getAttachments().size() > 1) {
                        String[] labels = new String[detail.getAttachments().size()];
                        for (int i = 0; i < detail.getAttachments().size(); i++) {
                            EmailAttachment a = detail.getAttachments().get(i);
                            labels[i] = (i + 1) + ". " + a.getFileName() + " (" + a.getFileSize() + " bytes)";
                        }
                        String picked = (String) JOptionPane.showInputDialog(
                                MailClientGUI.this,
                                "Chọn tệp đính kèm cần mở hoặc lưu:",
                                "Nhiều tệp đính kèm",
                                JOptionPane.PLAIN_MESSAGE,
                                null,
                                labels,
                                labels[0]
                        );
                        if (picked == null) {
                            return;
                        }
                        for (int i = 0; i < labels.length; i++) {
                            if (labels[i].equals(picked)) {
                                chosenMeta = detail.getAttachments().get(i);
                                break;
                            }
                        }
                    }
                    final EmailAttachment finalMeta = chosenMeta;
                    new SwingWorker<File, Void>() {
                        @Override
                        protected File doInBackground() {
                            return ensureAttachmentCachedLocally(finalMeta);
                        }

                        @Override
                        protected void done() {
                            try {
                                File targetFile = get();
                                if (targetFile == null || !targetFile.exists()) {
                                    JOptionPane.showMessageDialog(MailClientGUI.this,
                                            "Không tải được tệp đính kèm từ Mail Server!",
                                            "Lỗi tệp đính kèm", JOptionPane.WARNING_MESSAGE);
                                    return;
                                }
                                Object[] options = {"Mở tệp trực tiếp", "Lưu về máy (Save As...)", "Đóng"};
                                int choice = JOptionPane.showOptionDialog(MailClientGUI.this,
                                        "Tệp đính kèm: " + finalMeta.getFileName() + " (" + targetFile.length() + " bytes)",
                                        "Quản lý Tệp đính kèm",
                                        JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.INFORMATION_MESSAGE,
                                        null, options, options[0]);

                                if (choice == 0) {
                                    java.awt.Desktop.getDesktop().open(targetFile);
                                } else if (choice == 1) {
                                    JFileChooser saver = new JFileChooser();
                                    saver.setSelectedFile(new File(sanitizeFileName(finalMeta.getFileName())));
                                    if (saver.showSaveDialog(MailClientGUI.this) == JFileChooser.APPROVE_OPTION) {
                                        File dest = saver.getSelectedFile();
                                        Files.copy(targetFile.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
                                        JOptionPane.showMessageDialog(MailClientGUI.this, "Đã lưu tệp tại:\n" + dest.getAbsolutePath());
                                    }
                                }
                            } catch (Exception ex) {
                                JOptionPane.showMessageDialog(MailClientGUI.this, "Lỗi thao tác tệp: " + ex.getMessage());
                            }
                        }
                    }.execute();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MailClientGUI.this, "Lỗi thao tác tệp: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void replyToSelectedEmail() {
        int row = tblMail.getSelectedRow();
        if (row < 0 || row >= displayedMailboxEmails.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một thư để trả lời!");
            return;
        }
        EmailMessage e = displayedMailboxEmails.get(row);
        selectedComposeAttachmentFiles.clear();
        updateComposeAttachmentField();
        txtComposeTo.setText(viewingInbox ? e.getSenderEmail() : e.getRecipientEmail());
        String sub = e.getSubject();
        txtComposeSubject.setText(sub.startsWith("Re:") ? sub : ("Re: " + sub));
        txtComposeBody.setText("\n\n--- Thư gốc từ " + e.getSenderEmail() + " lúc " + e.getFormattedSentAt() + " ---\n" + e.getBody());
        switchNavigation(2);
        txtComposeBody.requestFocusInWindow();
        txtComposeBody.setCaretPosition(0);
    }

    private void forwardSelectedEmail() {
        int row = tblMail.getSelectedRow();
        if (row < 0 || row >= displayedMailboxEmails.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một thư để chuyển tiếp!");
            return;
        }
        final EmailMessage selected = displayedMailboxEmails.get(row);
        final List<String> groupedRecipients = selected.getEffectiveRecipients();
        refreshContactSuggestionsAsync();
        btnForwardMail.setEnabled(false);
        btnForwardMail.setText("Đang tải...");

        new SwingWorker<EmailMessage, Void>() {
            private final List<File> cachedFiles = new ArrayList<>();
            private int failedAttachmentCount = 0;
            private String errorMsg = "";

            @Override
            protected EmailMessage doInBackground() {
                EmailMessage full = mailSyncService.fetchEmailForForward(selected.getEmailId());
                if (full == null) {
                    errorMsg = mailSyncService.getLastErrorMessage();
                    return null;
                }
                for (EmailAttachment att : full.getAttachments()) {
                    File cached = cacheForwardAttachmentLocally(att);
                    if (cached != null && cached.exists()) {
                        cachedFiles.add(cached);
                    } else {
                        failedAttachmentCount++;
                    }
                }
                return full;
            }

            @Override
            protected void done() {
                btnForwardMail.setEnabled(true);
                btnForwardMail.setText("Chuyển tiếp");
                try {
                    EmailMessage full = get();
                    if (full == null) {
                        JOptionPane.showMessageDialog(MailClientGUI.this,
                                "Không tải được dữ liệu thư để chuyển tiếp: " + errorMsg,
                                "Lỗi chuyển tiếp", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    txtComposeTo.setText("");
                    String oldSubject = full.getSubject();
                    String fwdSubject = oldSubject.toLowerCase(Locale.ROOT).startsWith("fwd:")
                            ? oldSubject : ("Fwd: " + oldSubject);
                    txtComposeSubject.setText(fwdSubject);

                    String recipientsDisplay = groupedRecipients.isEmpty()
                            ? full.getRecipientEmail()
                            : String.join(", ", groupedRecipients);
                    String quote = "\n\n---------- Thư chuyển tiếp ----------\n"
                            + "Người gửi: " + full.getSenderEmail() + "\n"
                            + "Người nhận: " + recipientsDisplay + "\n"
                            + "Thời gian: " + full.getFormattedSentAt() + "\n"
                            + "Chủ đề: " + oldSubject + "\n\n"
                            + full.getBody();

                    String composeBody = (chkIncludeSignature != null && chkIncludeSignature.isSelected() && !savedEmailSignature.isBlank())
                            ? ("\n\n--\n" + savedEmailSignature.trim() + quote)
                            : quote;
                    txtComposeBody.setText(composeBody);
                    txtComposeBody.setCaretPosition(0);

                    selectedComposeAttachmentFiles.clear();
                    for (File f : cachedFiles) {
                        addComposeAttachmentFile(f);
                    }
                    updateComposeAttachmentField();

                    switchNavigation(2);
                    txtComposeTo.requestFocusInWindow();

                    if (failedAttachmentCount > 0) {
                        JOptionPane.showMessageDialog(MailClientGUI.this,
                                "Đã tải thư chuyển tiếp nhưng có " + failedAttachmentCount + " tệp đính kèm không thể khôi phục.",
                                "Cảnh báo đính kèm", JOptionPane.WARNING_MESSAGE);
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MailClientGUI.this,
                            "Lỗi chuẩn bị chuyển tiếp thư: " + ex.getMessage(),
                            "Lỗi chuyển tiếp", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void deleteSelectedEmail() {
        int row = tblMail.getSelectedRow();
        if (row < 0 || row >= displayedMailboxEmails.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một thư để xóa!");
            return;
        }
        EmailMessage target = displayedMailboxEmails.get(row);
        final String targetFolder = viewingInbox ? "INBOX" : "SENT";
        if (!viewingInbox && target.isGroupedBatch()) {
            int recipientCount = target.getEffectiveRecipients().size();
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "Thư này đã gửi tới " + recipientCount + " người nhận.\n"
                            + "Xóa mục này khỏi Thư đã gửi sẽ ẩn toàn bộ nhóm gửi ở phía bạn (không ảnh hưởng Hộp thư đến của người nhận).\n\n"
                            + "Bạn có chắc chắn muốn xóa?",
                    "Xác nhận xóa thư nhóm",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
            );
            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }
        }
        new Thread(() -> {
            boolean ok = mailSyncService.deleteMail(
                    target.getEmailId(),
                    currentUser.getEmail(),
                    activeReceiveProtocol,
                    sessionPlainPassword,
                    targetFolder
            );
            String err = mailSyncService.getLastErrorMessage();
            SwingUtilities.invokeLater(() -> {
                if (ok) {
                    syncMailboxData(false);
                } else {
                    JOptionPane.showMessageDialog(this, "Lỗi xóa thư: " + err, "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private void startAutoSyncTimer() {
        autoSyncTimer = new Timer(4000, e -> checkUpdatesInBackground());
        autoSyncTimer.start();

        chatSyncTimer = new Timer(1500, e -> {
            if (!viewingChatTab) {
                return;
            }
            if (selectedChatGroup != null) {
                pollActiveGroupIncremental();
            } else if (selectedChatPeer != null) {
                pollActiveChatIncremental();
            }
        });
        chatSyncTimer.start();
    }

    private void pollActiveChatIncremental() {
        final String peer = selectedChatPeer;
        if (peer == null || peer.isBlank() || chatPollInFlight) {
            return;
        }
        chatPollInFlight = true;
        final String me = ValidationUtil.normalizeEmail(currentUser.getEmail());

        new SwingWorker<List<ChatMessage>, Void>() {
            @Override
            protected List<ChatMessage> doInBackground() {
                return chatService.getChatHistory(me, peer);
            }

            @Override
            protected void done() {
                try {
                    List<ChatMessage> latest = get();
                    if (latest == null || selectedChatGroup != null || !peer.equalsIgnoreCase(selectedChatPeer)) {
                        return;
                    }
                    int latestId = latest.isEmpty() ? 0 : latest.get(latest.size() - 1).getMessageId();
                    if (peer.equalsIgnoreCase(lastRenderedChatPeer) && latestId == lastRenderedChatMsgId) {
                        return;
                    }

                    boolean hadMessages = lastRenderedChatMsgId > 0;
                    chatThreadsMap.put(peer, latest);

                    if (!peer.equalsIgnoreCase(lastRenderedChatPeer) || !hadMessages) {
                        renderSelectedChatThread();
                    } else {
                        for (ChatMessage m : latest) {
                            if (m.getMessageId() > lastRenderedChatMsgId) {
                                pnlChatMessagesList.add(createChatBubbleRow(m, me));
                                lastRenderedChatMsgId = m.getMessageId();
                            }
                        }
                        pnlChatMessagesList.revalidate();
                        pnlChatMessagesList.repaint();
                        scrollChatToBottom();
                    }
                    if (listChatContacts != null) {
                        listChatContacts.repaint();
                    }
                } catch (Exception ignored) {
                } finally {
                    chatPollInFlight = false;
                }
            }
        }.execute();
    }

    private void pollActiveGroupIncremental() {
        final ChatGroup group = selectedChatGroup;
        if (group == null || group.getGroupId() <= 0 || chatPollInFlight) {
            return;
        }
        final int groupId = group.getGroupId();
        final int afterId = (groupId == lastRenderedGroupId) ? lastRenderedGroupMsgId : 0;
        final String me = ValidationUtil.normalizeEmail(currentUser.getEmail());
        chatPollInFlight = true;

        new SwingWorker<List<ChatMessage>, Void>() {
            @Override
            protected List<ChatMessage> doInBackground() {
                return chatService.getGroupHistory(groupId, me, afterId);
            }

            @Override
            protected void done() {
                try {
                    List<ChatMessage> incoming = get();
                    if (incoming == null || incoming.isEmpty()
                            || selectedChatGroup == null
                            || selectedChatGroup.getGroupId() != groupId) {
                        return;
                    }
                    List<ChatMessage> stored = groupMessagesMap.computeIfAbsent(groupId, k -> new ArrayList<>());
                    if (afterId == 0) {
                        stored.clear();
                        stored.addAll(incoming);
                        pnlChatMessagesList.removeAll();
                        lastRenderedGroupId = groupId;
                        lastRenderedGroupMsgId = 0;
                        for (ChatMessage m : stored) {
                            pnlChatMessagesList.add(createChatBubbleRow(m, me));
                            if (m.getMessageId() > lastRenderedGroupMsgId) {
                                lastRenderedGroupMsgId = m.getMessageId();
                            }
                        }
                    } else {
                        boolean hadRendered = lastRenderedGroupMsgId > 0;
                        if (!hadRendered) {
                            pnlChatMessagesList.removeAll();
                        }
                        for (ChatMessage m : incoming) {
                            if (m.getMessageId() > lastRenderedGroupMsgId) {
                                stored.add(m);
                                pnlChatMessagesList.add(createChatBubbleRow(m, me));
                                lastRenderedGroupMsgId = m.getMessageId();
                            }
                        }
                    }
                    pnlChatMessagesList.revalidate();
                    pnlChatMessagesList.repaint();
                    scrollChatToBottom();
                    if (listChatGroups != null) {
                        listChatGroups.repaint();
                    }
                } catch (Exception ignored) {
                } finally {
                    chatPollInFlight = false;
                }
            }
        }.execute();
    }

    private void checkUpdatesInBackground() {
        new SwingWorker<Void, Void>() {
            private List<EmailMessage> fetchedInbox;
            private List<EmailMessage> fetchedSent;

            @Override
            protected Void doInBackground() {
                if ("POP3".equalsIgnoreCase(activeReceiveProtocol)) {
                    fetchedInbox = mailSyncService.fetchInboxPop3(currentUser.getEmail(), sessionPlainPassword);
                } else {
                    fetchedInbox = mailSyncService.fetchMailboxImap("INBOX", currentUser.getEmail(), "");
                }
                fetchedSent = mailSyncService.fetchMailboxImap("SENT", currentUser.getEmail(), "");
                return null;
            }

            @Override
            protected void done() {
                if (fetchedInbox == null || fetchedSent == null) {
                    return;
                }
                List<EmailMessage> groupedSent = MailUiLogicUtil.groupSentEmails(fetchedSent);
                String sig = buildSyncSignature(fetchedInbox, groupedSent);
                if (!sig.equals(lastSyncSignature)) {
                    lastSyncSignature = sig;
                    inboxEmails = fetchedInbox;
                    sentEmails = groupedSent;
                    refreshMailboxUiCountsAndTable();
                    rebuildChatThreadsFromEmails();
                    refreshContactSuggestionsAsync();
                }
            }
        }.execute();
    }

    private String buildSyncSignature(List<EmailMessage> inbox, List<EmailMessage> sent) {
        int latestIn = inbox.isEmpty() ? 0 : inbox.get(0).getEmailId();
        int latestOut = sent.isEmpty() ? 0 : sent.get(0).getEmailId();
        int sentRecipientsTotal = 0;
        for (EmailMessage m : sent) {
            sentRecipientsTotal += m.getEffectiveRecipients().size();
        }
        return inbox.size() + ":" + latestIn + "|" + sent.size() + ":" + latestOut + ":" + sentRecipientsTotal;
    }

    private void syncMailboxData(boolean fetchFromProtocol) {
        new SwingWorker<Void, Void>() {
            private List<EmailMessage> fetchedInbox;
            private List<EmailMessage> fetchedSent;

            @Override
            protected Void doInBackground() {
                if ("POP3".equalsIgnoreCase(activeReceiveProtocol)) {
                    fetchedInbox = mailSyncService.fetchInboxPop3(currentUser.getEmail(), sessionPlainPassword);
                } else {
                    fetchedInbox = mailSyncService.fetchMailboxImap("INBOX", currentUser.getEmail(), "");
                }
                fetchedSent = mailSyncService.fetchMailboxImap("SENT", currentUser.getEmail(), "");
                return null;
            }

            @Override
            protected void done() {
                if (fetchedInbox != null) {
                    inboxEmails = fetchedInbox;
                }
                if (fetchedSent != null) {
                    sentEmails = MailUiLogicUtil.groupSentEmails(fetchedSent);
                }
                lastSyncSignature = buildSyncSignature(inboxEmails, sentEmails);
                refreshMailboxUiCountsAndTable();
                rebuildChatThreadsFromEmails();
                refreshContactSuggestionsAsync();
            }
        }.execute();
    }

    private void refreshMailboxUiCountsAndTable() {
        int inboxCount = inboxEmails.size();
        int sentCount = sentEmails.size();

        if (navBtnInbox != null) {
            navBtnInbox.setText("Hộp thư đến (" + inboxCount + ")");
        }
        if (navBtnSent != null) {
            navBtnSent.setText("Thư đã gửi (" + sentCount + ")");
        }
        if (lblMailboxTitle != null) {
            lblMailboxTitle.setText(viewingInbox
                    ? ("Hộp thư đến (" + inboxCount + ")")
                    : ("Thư đã gửi (" + sentCount + ")"));
        }
        if (btnReplyMail != null) {
            btnReplyMail.setVisible(viewingInbox);
        }

        populateMailboxTable();
    }

    private void closeFloatingPopups() {
        closeGroupMembersDialog();
        if (activeRecipientsPopup != null && activeRecipientsPopup.isVisible()) {
            activeRecipientsPopup.setVisible(false);
        }
        if (composeToAutocomplete != null) {
            composeToAutocomplete.hidePopup();
        }
    }

    private void closeGroupMembersDialog() {
        if (activeGroupMembersDialog != null) {
            activeGroupMembersDialog.dispose();
            activeGroupMembersDialog = null;
            activeGroupMembersDialogGroupId = -1;
        }
    }

    private void addContactsToCacheOptimistically(List<String> newContacts) {
        if (newContacts == null || newContacts.isEmpty() || currentUser == null) {
            return;
        }
        cachedContactEmails = MailUiLogicUtil.mergeContacts(cachedContactEmails, newContacts, currentUser.getEmail());
    }

    private void refreshContactSuggestionsAsync() {
        if (currentUser == null || currentUser.getEmail() == null || currentUser.getEmail().isBlank()) {
            return;
        }
        if (!contactRefreshInFlight.compareAndSet(false, true)) {
            contactRefreshPending.set(true);
            return;
        }
        final String me = ValidationUtil.normalizeEmail(currentUser.getEmail());
        final List<String> localSnapshot = new ArrayList<>();
        for (EmailMessage m : inboxEmails) {
            if (m != null && !m.getSenderEmail().isBlank()) {
                localSnapshot.add(m.getSenderEmail());
            }
        }
        for (EmailMessage m : sentEmails) {
            if (m != null) {
                localSnapshot.addAll(m.getEffectiveRecipients());
            }
        }
        final List<String> existingCache = new ArrayList<>(cachedContactEmails);

        new SwingWorker<List<String>, Void>() {
            @Override
            protected List<String> doInBackground() {
                List<String> remote = chatService.getContactedEmails(me);
                List<String> merged = MailUiLogicUtil.mergeContacts(remote, localSnapshot, me);
                return MailUiLogicUtil.mergeContacts(merged, existingCache, me);
            }

            @Override
            protected void done() {
                contactRefreshInFlight.set(false);
                try {
                    List<String> updated = get();
                    if (updated != null) {
                        cachedContactEmails = updated;
                    }
                } catch (Exception ignored) {
                }
                if (contactRefreshPending.getAndSet(false)) {
                    refreshContactSuggestionsAsync();
                }
            }
        }.execute();
    }

    private JButton createGroupMembersIconButton() {
        JButton btn = new JButton() {
            private boolean hovered = false;
            {
                setPreferredSize(new Dimension(22, 22));
                setMinimumSize(new Dimension(22, 22));
                setMaximumSize(new Dimension(22, 22));
                setFocusPainted(false);
                setBorderPainted(false);
                setContentAreaFilled(false);
                setOpaque(false);
                setToolTipText("Xem thành viên nhóm");
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hovered = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hovered = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                applyQualityHints(g2);
                if (hovered) {
                    g2.setColor(COL_NAV_HOVER_BG);
                    g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                }
                Color stroke = hovered ? COL_PRIMARY : COL_TEXT_MUTED;
                g2.setColor(stroke);
                g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawOval(5, 5, 6, 6);
                g2.drawArc(2, 12, 12, 8, 10, 160);
                g2.drawOval(12, 6, 5, 5);
                g2.drawArc(11, 12, 8, 7, 10, 125);
                g2.dispose();
            }
        };
        return btn;
    }

    private void toggleGroupMembersPopup() {
        if (selectedChatGroup == null || btnViewGroupMembers == null || !btnViewGroupMembers.isShowing()) {
            return;
        }
        if (activeGroupMembersDialog != null && activeGroupMembersDialog.isShowing()) {
            closeGroupMembersDialog();
            return;
        }
        if (System.currentTimeMillis() - lastGroupDialogLostFocusAt < 250L) {
            return;
        }
        showGroupMembersPopup(btnViewGroupMembers, selectedChatGroup);
    }

    private void showGroupMembersPopup(Component anchor, ChatGroup group) {
        closeGroupMembersDialog();
        final List<String> allMembers = MailUiLogicUtil.filterGroupMembers(group.getMembers(), "");
        final String me = ValidationUtil.normalizeEmail(currentUser == null ? "" : currentUser.getEmail());
        final String creator = ValidationUtil.normalizeEmail(group.getCreatedBy());

        JDialog dialog = new JDialog(this);
        dialog.setUndecorated(true);
        dialog.setModal(false);
        dialog.setFocusableWindowState(true);

        boolean translucencyOk = false;
        try {
            GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            translucencyOk = gd.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        } catch (Exception ignored) {
        }
        if (translucencyOk) {
            dialog.setBackground(new Color(0, 0, 0, 0));
        } else {
            dialog.getContentPane().setBackground(COL_SURFACE);
        }

        RoundedPanel card = new RoundedPanel(16, COL_SURFACE, COL_BORDER);
        card.setBorder(new EmptyBorder(12, 12, 12, 12));

        JPanel topSection = new JPanel();
        topSection.setLayout(new BoxLayout(topSection, BoxLayout.Y_AXIS));
        topSection.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout(6, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblTitle = new JLabel("Thành viên nhóm (" + allMembers.size() + ")");
        lblTitle.setFont(FONT_UI_BOLD);
        lblTitle.setForeground(COL_TEXT_MAIN);

        JButton btnClose = new JButton("×");
        btnClose.setFont(new Font("Segoe UI", Font.BOLD, 15));
        btnClose.setForeground(COL_TEXT_MUTED);
        btnClose.setFocusPainted(false);
        btnClose.setBorderPainted(false);
        btnClose.setContentAreaFilled(false);
        btnClose.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnClose.setMargin(new Insets(0, 4, 0, 4));
        btnClose.setToolTipText("Đóng");
        btnClose.addActionListener(e -> closeGroupMembersDialog());

        titleRow.add(lblTitle, BorderLayout.WEST);
        titleRow.add(btnClose, BorderLayout.EAST);

        RoundedPanel searchWrap = new RoundedPanel(12, COL_SURFACE_SUBTLE, COL_BORDER);
        searchWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        searchWrap.setBorder(new EmptyBorder(4, 10, 4, 10));

        JTextField txtMemberSearch = new JTextField() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getText().isEmpty()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    applyQualityHints(g2);
                    g2.setColor(COL_TEXT_MUTED);
                    g2.setFont(FONT_SMALL);
                    FontMetrics fm = g2.getFontMetrics();
                    int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString("Tìm email thành viên...", getInsets().left, y);
                    g2.dispose();
                }
            }
        };
        txtMemberSearch.setFont(FONT_UI);
        txtMemberSearch.setForeground(COL_TEXT_MAIN);
        txtMemberSearch.setOpaque(false);
        txtMemberSearch.setBorder(new EmptyBorder(3, 2, 3, 2));
        txtMemberSearch.setToolTipText("Tìm kiếm thành viên nhóm theo email");
        searchWrap.add(txtMemberSearch, BorderLayout.CENTER);
        searchWrap.setPreferredSize(new Dimension(286, 34));
        searchWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        topSection.add(titleRow);
        topSection.add(Box.createVerticalStrut(8));
        topSection.add(searchWrap);
        topSection.add(Box.createVerticalStrut(8));

        JPanel membersListPanel = new JPanel();
        membersListPanel.setLayout(new BoxLayout(membersListPanel, BoxLayout.Y_AXIS));
        membersListPanel.setBackground(COL_SURFACE);

        JPanel listAnchor = new JPanel(new BorderLayout());
        listAnchor.setBackground(COL_SURFACE);
        listAnchor.add(membersListPanel, BorderLayout.NORTH);

        JScrollPane scrollMembers = new JScrollPane(listAnchor);
        scrollMembers.setBorder(BorderFactory.createEmptyBorder());
        scrollMembers.getViewport().setBackground(COL_SURFACE);
        scrollMembers.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollMembers.getVerticalScrollBar().setUnitIncrement(14);
        scrollMembers.setPreferredSize(new Dimension(286, 220));

        Runnable renderMembers = () -> {
            membersListPanel.removeAll();
            List<String> filtered = MailUiLogicUtil.filterGroupMembers(allMembers, txtMemberSearch.getText());
            if (filtered.isEmpty()) {
                JLabel lblNone = new JLabel("Không tìm thấy thành viên phù hợp", SwingConstants.CENTER);
                lblNone.setFont(FONT_SMALL);
                lblNone.setForeground(COL_TEXT_MUTED);
                lblNone.setBorder(new EmptyBorder(26, 8, 26, 8));
                lblNone.setAlignmentX(Component.CENTER_ALIGNMENT);
                JPanel emptyWrap = new JPanel(new BorderLayout());
                emptyWrap.setOpaque(false);
                emptyWrap.add(lblNone, BorderLayout.CENTER);
                emptyWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
                membersListPanel.add(emptyWrap);
            } else {
                for (int i = 0; i < filtered.size(); i++) {
                    String memberEmail = filtered.get(i);
                    String normalized = ValidationUtil.normalizeEmail(memberEmail);
                    boolean isMe = !me.isEmpty() && normalized.equals(me);
                    boolean isCreator = !creator.isEmpty() && normalized.equals(creator);

                    RoundedPanel row = new RoundedPanel(10, COL_SURFACE_SUBTLE, null);
                    row.setLayout(new BorderLayout(8, 0));
                    row.setBorder(new EmptyBorder(6, 8, 6, 8));
                    row.setAlignmentX(Component.LEFT_ALIGNMENT);
                    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

                    AvatarBadge badge = new AvatarBadge(memberEmail, 26);
                    JLabel lblEmail = new JLabel(memberEmail);
                    lblEmail.setFont(FONT_SMALL);
                    lblEmail.setForeground(COL_TEXT_MAIN);
                    lblEmail.setToolTipText(memberEmail);

                    row.add(badge, BorderLayout.WEST);
                    row.add(lblEmail, BorderLayout.CENTER);

                    if (isMe || isCreator) {
                        JPanel tags = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 2));
                        tags.setOpaque(false);
                        if (isMe) {
                            tags.add(createTinyRoleTag("Bạn", COL_NAV_ACTIVE_BG, COL_PRIMARY));
                        }
                        if (isCreator) {
                            tags.add(createTinyRoleTag("Người tạo", new Color(220, 252, 231), COL_SUCCESS_HOVER));
                        }
                        row.add(tags, BorderLayout.EAST);
                    }

                    membersListPanel.add(row);
                    if (i < filtered.size() - 1) {
                        membersListPanel.add(Box.createVerticalStrut(4));
                    }
                }
            }
            membersListPanel.revalidate();
            membersListPanel.repaint();
        };

        txtMemberSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                renderMembers.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                renderMembers.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                renderMembers.run();
            }
        });

        renderMembers.run();

        card.add(topSection, BorderLayout.NORTH);
        card.add(scrollMembers, BorderLayout.CENTER);
        dialog.setContentPane(card);
        dialog.pack();

        JRootPane rootPane = dialog.getRootPane();
        rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeGroupPopup");
        rootPane.getActionMap().put("closeGroupPopup", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                closeGroupMembersDialog();
            }
        });

        dialog.addWindowFocusListener(new WindowFocusListener() {
            @Override
            public void windowGainedFocus(WindowEvent e) {
            }

            @Override
            public void windowLostFocus(WindowEvent e) {
                if (activeGroupMembersDialog == dialog) {
                    lastGroupDialogLostFocusAt = System.currentTimeMillis();
                    closeGroupMembersDialog();
                }
            }
        });

        if (anchor instanceof JComponent jc) {
            AncestorListener ancestorListener = new AncestorListener() {
                @Override
                public void ancestorAdded(AncestorEvent event) {
                }

                @Override
                public void ancestorRemoved(AncestorEvent event) {
                    if (activeGroupMembersDialog == dialog) {
                        closeGroupMembersDialog();
                    }
                    jc.removeAncestorListener(this);
                }

                @Override
                public void ancestorMoved(AncestorEvent event) {
                }
            };
            jc.addAncestorListener(ancestorListener);
        }

        Point anchorScreen = anchor.getLocationOnScreen();
        int dialogW = dialog.getWidth();
        int dialogH = dialog.getHeight();
        int posX = anchorScreen.x;
        int posY = anchorScreen.y + anchor.getHeight() + 6;
        Rectangle screen = anchor.getGraphicsConfiguration() != null
                ? anchor.getGraphicsConfiguration().getBounds()
                : new Rectangle(0, 0, Toolkit.getDefaultToolkit().getScreenSize().width, Toolkit.getDefaultToolkit().getScreenSize().height);
        if (posX + dialogW > screen.x + screen.width - 12) {
            posX = screen.x + screen.width - dialogW - 12;
        }
        if (posX < screen.x + 8) {
            posX = screen.x + 8;
        }
        if (posY + dialogH > screen.y + screen.height - 24) {
            int aboveY = anchorScreen.y - dialogH - 6;
            if (aboveY >= screen.y + 8) {
                posY = aboveY;
            }
        }

        dialog.setLocation(posX, posY);
        activeGroupMembersDialog = dialog;
        activeGroupMembersDialogGroupId = group.getGroupId();
        dialog.setVisible(true);
        SwingUtilities.invokeLater(txtMemberSearch::requestFocusInWindow);
    }

    private JLabel createTinyRoleTag(String text, Color bg, Color fg) {
        JLabel tag = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                applyQualityHints(g2);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        tag.setFont(new Font("Segoe UI", Font.BOLD, 10));
        tag.setForeground(fg);
        tag.setOpaque(false);
        tag.setBorder(new EmptyBorder(2, 6, 2, 6));
        return tag;
    }

    private JButton createCompactEllipsisButton() {
        JButton btn = new JButton("...") {
            private boolean hovered = false;
            {
                setFont(new Font("Segoe UI", Font.BOLD, 12));
                setForeground(COL_PRIMARY);
                setPreferredSize(new Dimension(30, 20));
                setMinimumSize(new Dimension(30, 20));
                setMaximumSize(new Dimension(30, 20));
                setMargin(new Insets(0, 4, 2, 4));
                setFocusPainted(false);
                setBorderPainted(false);
                setContentAreaFilled(false);
                setOpaque(false);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setToolTipText("Xem đầy đủ danh sách người nhận");
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hovered = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hovered = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                applyQualityHints(g2);
                g2.setColor(hovered ? COL_NAV_ACTIVE_BG : COL_SECONDARY_BG);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.setColor(hovered ? COL_BORDER_FOCUS : COL_BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        return btn;
    }

    private void updateReaderRecipientsDisplay() {
        if (lblReaderSender == null || btnReaderRecipientsMore == null) {
            return;
        }
        EmailMessage e = activeSelectedEmailDetail;
        if (e == null) {
            btnReaderRecipientsMore.setVisible(false);
            return;
        }
        if (viewingInbox) {
            lblReaderSender.setText(e.getSenderEmail() + "  →  " + e.getRecipientEmail());
            lblReaderSender.setToolTipText(null);
            btnReaderRecipientsMore.setVisible(false);
            return;
        }
        List<String> recs = e.getEffectiveRecipients();
        if (recs.isEmpty()) {
            lblReaderSender.setText(e.getSenderEmail() + "  →  " + e.getRecipientEmail());
            lblReaderSender.setToolTipText(null);
            btnReaderRecipientsMore.setVisible(false);
            return;
        }
        String prefix = e.getSenderEmail() + "  →  ";
        int availableWidth = readerSenderRow == null ? 0 : readerSenderRow.getWidth();
        FontMetrics fm = lblReaderSender.getFontMetrics(lblReaderSender.getFont());
        RecipientDisplayResult res = MailUiLogicUtil.formatRecipientsWithOverflow(
                recs, prefix, availableWidth, fm::stringWidth, 38
        );
        lblReaderSender.setText(res.displayText);
        if (res.overflowed) {
            lblReaderSender.setToolTipText(String.join(", ", recs));
            btnReaderRecipientsMore.setToolTipText("Xem đầy đủ " + recs.size() + " người nhận");
            btnReaderRecipientsMore.setVisible(true);
        } else {
            lblReaderSender.setToolTipText(null);
            btnReaderRecipientsMore.setVisible(false);
        }
        if (readerSenderRow != null) {
            readerSenderRow.revalidate();
            readerSenderRow.repaint();
        }
    }

    private void showAllRecipientsPopup(Component anchor, int x, int y, List<String> recipients) {
        if (activeRecipientsPopup != null && activeRecipientsPopup.isVisible()) {
            activeRecipientsPopup.setVisible(false);
        }
        List<String> cleanList = MailUiLogicUtil.filterGroupMembers(recipients, "");
        if (cleanList.isEmpty() || anchor == null || !anchor.isShowing()) {
            return;
        }

        JPopupMenu popup = new JPopupMenu();
        popup.setOpaque(false);
        popup.setBorder(BorderFactory.createEmptyBorder());

        RoundedPanel card = new RoundedPanel(14, COL_SURFACE, COL_BORDER);
        card.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        header.setBorder(new EmptyBorder(0, 0, 8, 0));

        JLabel lblHeader = new JLabel("Người nhận (" + cleanList.size() + ")");
        lblHeader.setFont(FONT_UI_BOLD);
        lblHeader.setForeground(COL_TEXT_MAIN);

        JButton btnCopyAll = createFlatButton("Sao chép tất cả", COL_SECONDARY_BG, COL_PRIMARY, COL_NAV_ACTIVE_BG, true, 10);
        btnCopyAll.setFont(FONT_SMALL);
        btnCopyAll.setMargin(new Insets(3, 8, 3, 8));
        btnCopyAll.addActionListener(ev -> {
            copyToClipboard(String.join(", ", cleanList));
            btnCopyAll.setText("Đã chép");
            Timer t = new Timer(1200, evt -> btnCopyAll.setText("Sao chép tất cả"));
            t.setRepeats(false);
            t.start();
        });

        header.add(lblHeader, BorderLayout.WEST);
        header.add(btnCopyAll, BorderLayout.EAST);

        JPanel rowsPanel = new JPanel();
        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        rowsPanel.setBackground(COL_SURFACE);

        for (int i = 0; i < cleanList.size(); i++) {
            String rec = cleanList.get(i);
            RoundedPanel row = new RoundedPanel(8, COL_SURFACE_SUBTLE, null);
            row.setLayout(new BorderLayout(8, 0));
            row.setBorder(new EmptyBorder(5, 8, 5, 6));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

            AvatarBadge badge = new AvatarBadge(rec, 22);
            JLabel lblEmail = new JLabel(rec);
            lblEmail.setFont(FONT_SMALL);
            lblEmail.setForeground(COL_TEXT_MAIN);
            lblEmail.setToolTipText(rec);

            JButton btnCopyOne = createFlatButton("Chép", Color.WHITE, COL_SECONDARY_FG, COL_NAV_HOVER_BG, false, 8);
            btnCopyOne.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            btnCopyOne.setMargin(new Insets(2, 7, 2, 7));
            btnCopyOne.addActionListener(ev -> {
                copyToClipboard(rec);
                btnCopyOne.setText("OK");
                Timer t = new Timer(1000, evt -> btnCopyOne.setText("Chép"));
                t.setRepeats(false);
                t.start();
            });

            row.add(badge, BorderLayout.WEST);
            row.add(lblEmail, BorderLayout.CENTER);
            row.add(btnCopyOne, BorderLayout.EAST);

            rowsPanel.add(row);
            if (i < cleanList.size() - 1) {
                rowsPanel.add(Box.createVerticalStrut(4));
            }
        }

        JPanel anchorList = new JPanel(new BorderLayout());
        anchorList.setBackground(COL_SURFACE);
        anchorList.add(rowsPanel, BorderLayout.NORTH);

        int height = Math.min(240, cleanList.size() * 38 + 4);
        JScrollPane scroll = new JScrollPane(anchorList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(COL_SURFACE);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        scroll.setPreferredSize(new Dimension(290, height));

        card.add(header, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        popup.add(card);
        popup.pack();

        activeRecipientsPopup = popup;
        popup.show(anchor, x, y);
    }

    private void copyToClipboard(String text) {
        if (text == null) {
            return;
        }
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        } catch (Exception ignored) {
        }
    }

    private class SentRecipientTableCellRenderer extends DefaultTableCellRenderer {
        private boolean showEllipsisPill = false;

        @Override
        public Component getTableCellRendererComponent(JTable tbl, Object val, boolean isSel, boolean hasFocus, int r, int c) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, val, isSel, false, r, c);
            lbl.setFont(FONT_UI_BOLD);
            lbl.setForeground(COL_TEXT_MAIN);
            lbl.setBackground(isSel ? new Color(224, 242, 254) : Color.WHITE);
            showEllipsisPill = false;

            if (!viewingInbox && r >= 0 && r < displayedMailboxEmails.size()) {
                EmailMessage email = displayedMailboxEmails.get(r);
                List<String> recs = email.getEffectiveRecipients();
                int colWidth = tbl.getColumnModel().getColumn(c).getWidth();
                int innerW = Math.max(0, colWidth - 24);
                FontMetrics fm = tbl.getFontMetrics(FONT_UI_BOLD);
                RecipientDisplayResult res = MailUiLogicUtil.formatRecipientsWithOverflow(
                        recs, "Đến: ", innerW, fm::stringWidth, 34
                );
                lbl.setText(res.displayText);
                showEllipsisPill = res.overflowed;
                lbl.setBorder(new EmptyBorder(0, 14, 0, res.overflowed ? 40 : 10));
                lbl.setToolTipText(res.overflowed
                        ? (String.join(", ", recs) + " (Nhấn '...' để xem đầy đủ)")
                        : null);
            } else {
                lbl.setBorder(new EmptyBorder(0, 14, 0, 10));
                lbl.setToolTipText(null);
            }
            return lbl;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (showEllipsisPill) {
                Graphics2D g2 = (Graphics2D) g.create();
                applyQualityHints(g2);
                int pillW = 26;
                int pillH = 18;
                int x = getWidth() - pillW - 8;
                int y = (getHeight() - pillH) / 2;
                g2.setColor(COL_SECONDARY_BG);
                g2.fillRoundRect(x, y, pillW, pillH, 9, 9);
                g2.setColor(COL_BORDER);
                g2.drawRoundRect(x, y, pillW, pillH, 9, 9);
                g2.setColor(COL_PRIMARY);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                FontMetrics fm = g2.getFontMetrics();
                String dots = "...";
                int tx = x + (pillW - fm.stringWidth(dots)) / 2;
                int ty = y + (pillH - fm.getHeight()) / 2 + fm.getAscent() - 2;
                g2.drawString(dots, tx, ty);
                g2.dispose();
            }
        }
    }

    private void handleLogout() {
        if (autoSyncTimer != null) {
            autoSyncTimer.stop();
        }
        if (chatSyncTimer != null) {
            chatSyncTimer.stop();
        }
        closeFloatingPopups();
        final String emailToLogout = (currentUser != null) ? currentUser.getEmail() : "";
        new Thread(() -> mailSyncService.logout(emailToLogout)).start();
        dispose();
        launch();
    }

    public static class AuthDialog extends JFrame {
        private final MailSyncClientService syncService;
        private UserAccount authenticatedAccount;
        private String authenticatedPlainPassword = "";
        private CardLayout authCardLayout;
        private JPanel formContainer;
        private JButton btnSwitchLogin;
        private JButton btnSwitchRegister;

        public AuthDialog(MailSyncClientService syncService) {
            super("Đăng nhập Mail Workspace");
            this.syncService = syncService;
            setSize(490, 460);
            setResizable(false);
            setLocationRelativeTo(null);
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            buildUi();
        }
        private void buildUi() {
            JPanel root = new JPanel(new BorderLayout(0, 0));
            root.setBackground(COL_BG_APP);
            root.setBorder(new EmptyBorder(24, 28, 24, 28));

            RoundedPanel card = new RoundedPanel(22, COL_SURFACE, COL_BORDER);
            card.setBorder(new EmptyBorder(8, 8, 8, 8));

            JPanel topHeader = new JPanel();
            topHeader.setLayout(new BoxLayout(topHeader, BoxLayout.Y_AXIS));
            topHeader.setOpaque(false);
            topHeader.setBorder(new EmptyBorder(16, 20, 12, 20));

            AvatarBadge logo = new AvatarBadge("M", 44);
            logo.setAlignmentX(Component.CENTER_ALIGNMENT);

            JLabel lblTitle = new JLabel("Mail Workspace");
            lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 22));
            lblTitle.setForeground(COL_TEXT_MAIN);
            lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

            JLabel lblSub = new JLabel("TCP/IP • SMTP • POP3 • IMAP");
            lblSub.setFont(FONT_SMALL);
            lblSub.setForeground(COL_TEXT_MUTED);
            lblSub.setAlignmentX(Component.CENTER_ALIGNMENT);

            topHeader.add(logo);
            topHeader.add(Box.createVerticalStrut(8));
            topHeader.add(lblTitle);
            topHeader.add(Box.createVerticalStrut(2));
            topHeader.add(lblSub);
            card.add(topHeader, BorderLayout.NORTH);

            JPanel centerWrap = new JPanel(new BorderLayout(0, 0));
            centerWrap.setOpaque(false);

            JPanel tabStrip = new JPanel(new GridLayout(1, 2, 8, 0));
            tabStrip.setOpaque(false);
            tabStrip.setBorder(new EmptyBorder(4, 24, 4, 24));

            btnSwitchLogin = createFlatButton("Đăng nhập", COL_NAV_ACTIVE_BG, COL_NAV_ACTIVE_FG, COL_NAV_HOVER_BG, true, 16);
            btnSwitchRegister = createFlatButton("Tạo tài khoản", COL_SECONDARY_BG, COL_TEXT_MUTED, COL_NAV_HOVER_BG, false, 16);

            btnSwitchLogin.addActionListener(e -> setAuthMode(true));
            btnSwitchRegister.addActionListener(e -> setAuthMode(false));

            tabStrip.add(btnSwitchLogin);
            tabStrip.add(btnSwitchRegister);
            centerWrap.add(tabStrip, BorderLayout.NORTH);

            authCardLayout = new CardLayout();
            formContainer = new JPanel(authCardLayout);
            formContainer.setOpaque(false);
            formContainer.add(buildLoginForm(), "LOGIN");
            formContainer.add(buildRegisterForm(), "REGISTER");

            centerWrap.add(formContainer, BorderLayout.CENTER);
            card.add(centerWrap, BorderLayout.CENTER);
            root.add(card, BorderLayout.CENTER);

            setAuthMode(true);
            setContentPane(root);
        }

        private void setAuthMode(boolean loginActive) {
            authCardLayout.show(formContainer, loginActive ? "LOGIN" : "REGISTER");
            if (loginActive) {
                btnSwitchLogin.setBackground(COL_NAV_ACTIVE_BG);
                btnSwitchLogin.setForeground(COL_NAV_ACTIVE_FG);
                btnSwitchLogin.setFont(FONT_UI_BOLD);
                btnSwitchRegister.setBackground(COL_SECONDARY_BG);
                btnSwitchRegister.setForeground(COL_TEXT_MUTED);
                btnSwitchRegister.setFont(FONT_UI);
            } else {
                btnSwitchRegister.setBackground(COL_NAV_ACTIVE_BG);
                btnSwitchRegister.setForeground(COL_NAV_ACTIVE_FG);
                btnSwitchRegister.setFont(FONT_UI_BOLD);
                btnSwitchLogin.setBackground(COL_SECONDARY_BG);
                btnSwitchLogin.setForeground(COL_TEXT_MUTED);
                btnSwitchLogin.setFont(FONT_UI);
            }
        }

        private JPanel buildLoginForm() {
            JPanel p = new JPanel(new GridBagLayout());
            p.setOpaque(false);
            p.setBorder(new EmptyBorder(14, 24, 18, 24));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(5, 4, 5, 4);
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;

            JTextField txtEmail = new JTextField("");
            JPasswordField txtPass = new JPasswordField("");
            styleTextField(txtEmail);
            styleTextField(txtPass);

            JLabel l1 = new JLabel("Email (vd: alice@gmail.com):");
            l1.setFont(FONT_UI_BOLD);
            gbc.gridx = 0;
            gbc.gridy = 0;
            p.add(l1, gbc);

            gbc.gridy = 1;
            p.add(txtEmail, gbc);

            JLabel l2 = new JLabel("Mật khẩu:");
            l2.setFont(FONT_UI_BOLD);
            gbc.gridy = 2;
            p.add(l2, gbc);

            gbc.gridy = 3;
            p.add(txtPass, gbc);

            JButton btnLogin = createFlatButton("Đăng nhập vào Workspace", COL_PRIMARY, Color.WHITE, COL_PRIMARY_HOVER, true, 18);
            btnLogin.setPreferredSize(new Dimension(280, 42));
            gbc.gridy = 4;
            gbc.insets = new Insets(14, 4, 4, 4);
            p.add(btnLogin, gbc);

            btnLogin.addActionListener(e -> {
                String email = ValidationUtil.normalizeEmail(txtEmail.getText());
                String pass = new String(txtPass.getPassword()).trim();
                if (!ValidationUtil.isValidEmailSyntax(email)) {
                    JOptionPane.showMessageDialog(this, "Vui lòng nhập đúng định dạng địa chỉ Email!", "Lỗi", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                btnLogin.setEnabled(false);
                new Thread(() -> {
                    UserAccount acc = syncService.loginOrRegister("AUTH_LOGIN", email, pass);
                    String err = syncService.getLastErrorMessage();
                    SwingUtilities.invokeLater(() -> {
                        btnLogin.setEnabled(true);
                        if (acc != null) {
                            MailClientGUI gui = new MailClientGUI(syncService, acc, pass);
                            gui.setVisible(true);
                            dispose();
                        } else {
                            JOptionPane.showMessageDialog(this, err, "Lỗi xác thực", JOptionPane.ERROR_MESSAGE);
                        }
                    });
                }).start();
            });

            return p;
        }

        private JPanel buildRegisterForm() {
            JPanel p = new JPanel(new GridBagLayout());
            p.setOpaque(false);
            p.setBorder(new EmptyBorder(14, 24, 18, 24));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(5, 4, 5, 4);
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;

            JTextField txtEmail = new JTextField("");
            JPasswordField txtPass = new JPasswordField("");
            styleTextField(txtEmail);
            styleTextField(txtPass);

            JLabel l1 = new JLabel("Địa chỉ Email mới:");
            l1.setFont(FONT_UI_BOLD);
            gbc.gridx = 0;
            gbc.gridy = 0;
            p.add(l1, gbc);

            gbc.gridy = 1;
            p.add(txtEmail, gbc);

            JLabel l2 = new JLabel("Mật khẩu (tối thiểu 8 ký tự):");
            l2.setFont(FONT_UI_BOLD);
            gbc.gridy = 2;
            p.add(l2, gbc);

            gbc.gridy = 3;
            p.add(txtPass, gbc);

            JButton btnReg = createFlatButton("Khởi tạo tài khoản mới", COL_SUCCESS, Color.WHITE, COL_SUCCESS_HOVER, true, 18);
            btnReg.setPreferredSize(new Dimension(280, 42));
            gbc.gridy = 4;
            gbc.insets = new Insets(14, 4, 4, 4);
            p.add(btnReg, gbc);

            btnReg.addActionListener(e -> {
                String email = ValidationUtil.normalizeEmail(txtEmail.getText());
                String pass = new String(txtPass.getPassword()).trim();
                if (!ValidationUtil.isValidEmailSyntax(email)) {
                    JOptionPane.showMessageDialog(this, "Địa chỉ Email không đúng cú pháp!", "Lỗi", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                if (!ValidationUtil.isValidNewPassword(pass)) {
                    JOptionPane.showMessageDialog(this, "Mật khẩu phải có ít nhất 8 ký tự!", "Lỗi", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                btnReg.setEnabled(false);
                new Thread(() -> {
                    UserAccount acc = syncService.loginOrRegister("AUTH_REGISTER", email, pass);
                    String err = syncService.getLastErrorMessage();
                    SwingUtilities.invokeLater(() -> {
                        btnReg.setEnabled(true);
                        if (acc != null) {
                            authenticatedAccount = acc;
                            authenticatedPlainPassword = pass;
                            MailClientGUI gui = new MailClientGUI(syncService, acc, pass);
                            gui.setVisible(true);
                            dispose();
                        } else {
                            JOptionPane.showMessageDialog(this, err, "Lỗi đăng ký", JOptionPane.WARNING_MESSAGE);
                        }
                    });
                }).start();
            });

            return p;
        }

        public UserAccount getAuthenticatedAccount() {
            return authenticatedAccount;
        }

        public String getAuthenticatedPlainPassword() {
            return authenticatedPlainPassword;
        }
    }

    public static void launch() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> {
            MailSyncClientService syncService = new MailSyncClientService();
            AuthDialog auth = new AuthDialog(syncService);
            auth.setVisible(true);
            auth.toFront();
        });
    }
}