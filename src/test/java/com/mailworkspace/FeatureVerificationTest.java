package com.mailworkspace;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import com.mailworkspace.client.network.ChatClientService;
import com.mailworkspace.client.network.LocalSmtpClientService;
import com.mailworkspace.client.network.MailSyncClientService;
import com.mailworkspace.client.ui.MailClientGUI;
import com.mailworkspace.model.ChatGroup;
import com.mailworkspace.model.ChatMessage;
import com.mailworkspace.model.EmailAttachment;
import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.model.UserAccount;
import com.mailworkspace.repository.AttachmentRepository;
import com.mailworkspace.repository.ChatRepository;
import com.mailworkspace.repository.EmailRepository;
import com.mailworkspace.repository.UserRepository;
import com.mailworkspace.server.handler.ImapSessionHandler;
import com.mailworkspace.server.handler.SmtpSessionHandler;
import com.mailworkspace.util.JsonUtil;
import com.mailworkspace.util.ValidationUtil;

public final class FeatureVerificationTest {
    private static int passedCount = 0;

    private FeatureVerificationTest() {
    }

    public static void main(String[] args) throws Exception {
        testParseEmailList();
        testSingleLineSignatureCodec();
        testSignaturePolicy();
        testModelJsonRoundTrip();
        testImapHandlerForwardAndSignatureAndGroupAndBroadcast();
        testClientServicesOverLoopbackSockets();
        testLocalSmtpMultipleAttachmentsLoopback();
        System.out.println("ALL_TESTS_PASSED=" + passedCount);
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("FAILED: " + message);
        }
        passedCount++;
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FAILED: " + message + " | expected=" + expected + " | actual=" + actual);
        }
        passedCount++;
    }

    private static void testParseEmailList() {
        assertEquals(Collections.emptyList(), ValidationUtil.parseEmailList(null), "null input");
        assertEquals(Collections.emptyList(), ValidationUtil.parseEmailList(""), "empty input");
        assertEquals(Collections.emptyList(), ValidationUtil.parseEmailList("  , ; \t \n  "), "delimiters only");

        List<String> single = ValidationUtil.parseEmailList("  Alice@Gmail.COM ");
        assertEquals(List.of("alice@gmail.com"), single, "single email normalization");

        String mixed = "Alice@Gmail.com, bob@hotmail.com; alice@gmail.com\tcarol@vku.udn.vn\nBOB@hotmail.com , , ; bad_email";
        List<String> parsed = ValidationUtil.parseEmailList(mixed);
        assertEquals(
                List.of("alice@gmail.com", "bob@hotmail.com", "carol@vku.udn.vn", "bad_email"),
                parsed,
                "mixed separators and dedup preserving order"
        );
        assertTrue(ValidationUtil.isValidEmailSyntax(parsed.get(0)), "valid email 0");
        assertTrue(!ValidationUtil.isValidEmailSyntax(parsed.get(3)), "invalid token flagged");
    }

    private static void testSingleLineSignatureCodec() {
        assertEquals("", ValidationUtil.encodeSingleLine(null), "encode null");
        assertEquals("", ValidationUtil.decodeSingleLine(null), "decode null");
        assertEquals("", ValidationUtil.encodeSingleLine(""), "encode empty");
        assertEquals("", ValidationUtil.decodeSingleLine(""), "decode empty");

        String sig = "Trân trọng,\r\nNguyễn Văn A | Kỹ sư\nĐường dẫn: C:\\Mail\\Docs\rLiteral:\\nEnd";
        String encoded = ValidationUtil.encodeSingleLine(sig);
        assertTrue(!encoded.contains("\n") && !encoded.contains("\r"), "encoded must be single line");
        String expectedDecoded = "Trân trọng,\nNguyễn Văn A | Kỹ sư\nĐường dẫn: C:\\Mail\\Docs\nLiteral:\\nEnd";
        assertEquals(expectedDecoded, ValidationUtil.decodeSingleLine(encoded), "round trip multiline signature");
    }

    private static void testSignaturePolicy() {
        String sig = "Trân trọng,\nAlice";
        assertEquals("Xin chào", MailClientGUI.applySignaturePolicy("Xin chào", "", true), "empty sig untouched");
        assertEquals("\n\n--\nTrân trọng,\nAlice", MailClientGUI.applySignaturePolicy("", sig, true), "auto insert blank");
        String withSig = MailClientGUI.applySignaturePolicy("Xin chào", sig, true);
        assertEquals("Xin chào\n\n--\nTrân trọng,\nAlice", withSig, "append signature");
        assertEquals(withSig, MailClientGUI.applySignaturePolicy(withSig, sig, true), "no duplicate signature");
        assertEquals("Xin chào", MailClientGUI.applySignaturePolicy(withSig, sig, false), "strip signature on disable");

        String fwdWithSig = "Nhờ bạn xem nhé\n\n--\nTrân trọng,\nAlice\n\n---------- Thư chuyển tiếp ----------\nNội dung gốc";
        assertEquals(
                fwdWithSig,
                MailClientGUI.applySignaturePolicy(fwdWithSig, sig, true),
                "forward with signature preserved without duplicate"
        );
        assertEquals(
                "Nhờ bạn xem nhé\n\n---------- Thư chuyển tiếp ----------\nNội dung gốc",
                MailClientGUI.applySignaturePolicy(fwdWithSig, sig, false),
                "forward signature stripped cleanly keeping quote"
        );
    }

    private static void testModelJsonRoundTrip() {
        UserAccount u = new UserAccount();
        u.setEmail("alice@gmail.com");
        u.setEmailSignature("Line 1\nLine 2");
        UserAccount u2 = JsonUtil.fromJson(JsonUtil.toJson(u), UserAccount.class);
        assertEquals("Line 1\nLine 2", u2.getEmailSignature(), "UserAccount signature json");

        ChatGroup g = new ChatGroup(7, "Dự án | A", "alice@gmail.com", List.of("alice@gmail.com", "bob@hotmail.com"));
        g.setCreatedAt(LocalDateTime.of(2026, 12, 19, 10, 30, 0));
        ChatGroup g2 = JsonUtil.fromJson(JsonUtil.toJson(g), ChatGroup.class);
        assertEquals(7, g2.getGroupId(), "ChatGroup id json");
        assertEquals("Dự án | A", g2.getGroupName(), "ChatGroup name json");
        assertEquals(2, g2.getMembers().size(), "ChatGroup members json");

        ChatMessage gm = new ChatMessage(7, "alice@gmail.com", "Xin chào nhóm");
        gm.setMessageId(99);
        ChatMessage gm2 = JsonUtil.fromJson(JsonUtil.toJson(gm), ChatMessage.class);
        assertEquals(7, gm2.getGroupId(), "ChatMessage groupId json");
        assertEquals(99, gm2.getMessageId(), "ChatMessage id json");
    }

    private static String runHandlerCmd(ImapSessionHandler handler, String command) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw, true);
        handler.handleCommandLine(command, pw);
        return sw.toString().replace("\r\n", "").replace("\n", "");
    }

    private static void testImapHandlerForwardAndSignatureAndGroupAndBroadcast() {
        InMemoryUserRepo userRepo = new InMemoryUserRepo();
        InMemoryAttachmentRepo attRepo = new InMemoryAttachmentRepo();
        InMemoryEmailRepo emailRepo = new InMemoryEmailRepo(attRepo);
        InMemoryChatRepo chatRepo = new InMemoryChatRepo();

        EmailMessage withAtt = new EmailMessage();
        withAtt.setEmailId(10);
        withAtt.setSenderEmail("alice@gmail.com");
        withAtt.setRecipientEmail("bob@hotmail.com");
        withAtt.setSubject("Báo cáo tuần");
        withAtt.setBody("Đính kèm 2 tệp.");
        withAtt.setHasAttachment(true);
        withAtt.setAttachmentSummary("a.txt, b.bin");
        withAtt.setSentAt(LocalDateTime.now());
        EmailAttachment att1 = new EmailAttachment();
        att1.setAttachmentId(1);
        att1.setEmailId(10);
        att1.setFileName("a.txt");
        att1.setFileType("text/plain");
        att1.setFileSize(5);
        att1.setBase64Data(Base64.getEncoder().encodeToString("hello".getBytes(StandardCharsets.UTF_8)));
        EmailAttachment att2 = new EmailAttachment();
        att2.setAttachmentId(2);
        att2.setEmailId(10);
        att2.setFileName("b.bin");
        att2.setFileType("application/octet-stream");
        att2.setFileSize(3);
        att2.setBase64Data(Base64.getEncoder().encodeToString(new byte[]{1, 2, 3}));
        emailRepo.seed(withAtt, List.of(att1, att2));

        EmailMessage noAtt = new EmailMessage();
        noAtt.setEmailId(11);
        noAtt.setSenderEmail("bob@hotmail.com");
        noAtt.setRecipientEmail("alice@gmail.com");
        noAtt.setSubject("Không tệp");
        noAtt.setBody("Chỉ văn bản.");
        noAtt.setSentAt(LocalDateTime.now());
        emailRepo.seed(noAtt, Collections.emptyList());

        ImapSessionHandler handler = new ImapSessionHandler(null, userRepo, emailRepo, attRepo, chatRepo);

        String fwdResp = runHandlerCmd(handler, "MAIL_FWD_DATA|10");
        assertTrue(fwdResp.startsWith("RES_FWD|"), "MAIL_FWD_DATA found");
        EmailMessage fwdMsg = JsonUtil.fromJson(fwdResp.substring("RES_FWD|".length()), EmailMessage.class);
        assertEquals(2, fwdMsg.getAttachments().size(), "MAIL_FWD_DATA returns all attachments");
        assertEquals(att1.getBase64Data(), fwdMsg.getAttachments().get(0).getBase64Data(), "base64 att1 preserved");
        assertEquals(att2.getBase64Data(), fwdMsg.getAttachments().get(1).getBase64Data(), "base64 att2 preserved");

        String fwdNoAtt = runHandlerCmd(handler, "MAIL_FWD_DATA|11");
        assertTrue(fwdNoAtt.startsWith("RES_FWD|"), "MAIL_FWD_DATA without attachment");
        EmailMessage fwdNoAttMsg = JsonUtil.fromJson(fwdNoAtt.substring("RES_FWD|".length()), EmailMessage.class);
        assertEquals(0, fwdNoAttMsg.getAttachments().size(), "no attachments list empty");

        assertTrue(runHandlerCmd(handler, "MAIL_FWD_DATA|999").startsWith("FWD_ERR|"), "missing email FWD_ERR");
        assertTrue(runHandlerCmd(handler, "MAIL_FWD_DATA|abc").startsWith("FWD_ERR|"), "invalid emailId FWD_ERR");

        String sigInput = "Trân trọng,\nAlice | Dev\nVKU";
        String sigResp = runHandlerCmd(handler, "CFG_SIGNATURE|alice@gmail.com|" + ValidationUtil.encodeSingleLine(sigInput));
        assertEquals("CFG_OK", sigResp, "CFG_SIGNATURE ok");
        assertEquals(sigInput, userRepo.signatures.get("alice@gmail.com"), "signature stored decoded with pipe");
        assertTrue(runHandlerCmd(handler, "CFG_SIGNATURE|bad-email|abc").startsWith("CFG_ERR|"), "bad email signature rejected");

        String multiResp = runHandlerCmd(
                handler,
                "CHAT_MULTI_SEND|alice@gmail.com|bob@hotmail.com, alice@gmail.com; carol@vku.udn.vn  invalid|Chào|mọi người\\nLine2"
        );
        assertTrue(multiResp.startsWith("CHAT_MULTI_OK|2|1|"), "broadcast sent 2 failed 1: " + multiResp);
        assertEquals(2, chatRepo.directMessages.size(), "broadcast saved 2 rows");
        assertEquals("Chào|mọi người\nLine2", chatRepo.directMessages.get(0).getMessageText(), "broadcast decoded pipe and newline");

        String grpCreateResp = runHandlerCmd(handler, "GROUP_CREATE|alice@gmail.com|bob@hotmail.com, carol@vku.udn.vn|Nhóm | Dự án 1");
        assertTrue(grpCreateResp.startsWith("GROUP_OK|"), "GROUP_CREATE ok: " + grpCreateResp);
        ChatGroup createdGroup = JsonUtil.fromJson(grpCreateResp.substring("GROUP_OK|".length()), ChatGroup.class);
        assertEquals("Nhóm | Dự án 1", createdGroup.getGroupName(), "group name preserves pipe");
        assertEquals(3, createdGroup.getMembers().size(), "creator auto-included");

        assertTrue(
                runHandlerCmd(handler, "GROUP_CREATE|alice@gmail.com|bob@hotmail.com, bad|Nhóm Lỗi").startsWith("GROUP_ERR|"),
                "GROUP_CREATE rejects invalid member"
        );

        String listResp = runHandlerCmd(handler, "GROUP_LIST|bob@hotmail.com");
        assertTrue(listResp.startsWith("RES_GROUPS|"), "GROUP_LIST ok");
        assertTrue(listResp.contains("Nhóm | Dự án 1"), "member sees group");
        assertEquals("RES_GROUPS|[]", runHandlerCmd(handler, "GROUP_LIST|outsider@gmail.com"), "non-member sees empty list");

        assertTrue(
                runHandlerCmd(handler, "GROUP_SEND|" + createdGroup.getGroupId() + "|outsider@gmail.com|Hack").startsWith("GROUP_ERR|"),
                "non-member blocked from GROUP_SEND"
        );
        assertTrue(
                runHandlerCmd(handler, "GROUP_HISTORY|" + createdGroup.getGroupId() + "|outsider@gmail.com|0").startsWith("GROUP_ERR|"),
                "non-member blocked from GROUP_HISTORY"
        );

        String grpSend1 = runHandlerCmd(handler, "GROUP_SEND|" + createdGroup.getGroupId() + "|alice@gmail.com|Hello\\nGroup|1");
        assertTrue(grpSend1.startsWith("GROUP_MSG_OK|"), "member GROUP_SEND 1 ok");
        ChatMessage m1 = JsonUtil.fromJson(grpSend1.substring("GROUP_MSG_OK|".length()), ChatMessage.class);
        assertEquals("Hello\nGroup|1", m1.getMessageText(), "group message preserves newline and pipe");

        String grpSend2 = runHandlerCmd(handler, "GROUP_SEND|" + createdGroup.getGroupId() + "|bob@hotmail.com|Hi Alice");
        assertTrue(grpSend2.startsWith("GROUP_MSG_OK|"), "member GROUP_SEND 2 ok");

        String histAll = runHandlerCmd(handler, "GROUP_HISTORY|" + createdGroup.getGroupId() + "|carol@vku.udn.vn|0");
        assertTrue(histAll.startsWith("RES_GROUP_HIST|"), "GROUP_HISTORY all ok");
        List<?> allList = JsonUtil.fromJson(histAll.substring("RES_GROUP_HIST|".length()), List.class);
        assertEquals(2, allList.size(), "all history has 2 messages");

        String histInc = runHandlerCmd(handler, "GROUP_HISTORY|" + createdGroup.getGroupId() + "|carol@vku.udn.vn|" + m1.getMessageId());
        List<?> incList = JsonUtil.fromJson(histInc.substring("RES_GROUP_HIST|".length()), List.class);
        assertEquals(1, incList.size(), "incremental history returns only newer message");
    }

    private static void testClientServicesOverLoopbackSockets() throws Exception {
        InMemoryUserRepo userRepo = new InMemoryUserRepo();
        InMemoryAttachmentRepo attRepo = new InMemoryAttachmentRepo();
        InMemoryEmailRepo emailRepo = new InMemoryEmailRepo(attRepo);
        InMemoryChatRepo chatRepo = new InMemoryChatRepo();

        EmailMessage seeded = new EmailMessage();
        seeded.setEmailId(5);
        seeded.setSenderEmail("alice@gmail.com");
        seeded.setRecipientEmail("bob@hotmail.com");
        seeded.setSubject("Tài liệu");
        seeded.setBody("Nội dung gốc");
        seeded.setHasAttachment(true);
        seeded.setAttachmentSummary("doc.txt");
        EmailAttachment att = new EmailAttachment();
        att.setAttachmentId(50);
        att.setEmailId(5);
        att.setFileName("doc.txt");
        att.setFileSize(4);
        att.setBase64Data(Base64.getEncoder().encodeToString("data".getBytes(StandardCharsets.UTF_8)));
        emailRepo.seed(seeded, List.of(att));

        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            Thread acceptThread = new Thread(() -> {
                while (!server.isClosed()) {
                    try {
                        Socket s = server.accept();
                        new ImapSessionHandler(s, userRepo, emailRepo, attRepo, chatRepo).run();
                    } catch (Exception ignored) {
                    }
                }
            });
            acceptThread.setDaemon(true);
            acceptThread.start();

            MailSyncClientService syncClient = new MailSyncClientService("127.0.0.1", port, port);
            EmailMessage fwd = syncClient.fetchEmailForForward(5);
            assertTrue(fwd != null, "fetchEmailForForward non-null");
            assertEquals(1, fwd.getAttachments().size(), "fetchEmailForForward attachment count");
            assertEquals(att.getBase64Data(), fwd.getAttachments().get(0).getBase64Data(), "fetchEmailForForward base64");

            assertTrue(syncClient.updateSignature("alice@gmail.com", "Best,\nAlice | QA"), "updateSignature loopback");
            assertEquals("Best,\nAlice | QA", userRepo.signatures.get("alice@gmail.com"), "signature saved via socket");

            ChatClientService chatClient = new ChatClientService("127.0.0.1", port);
            ChatClientService.BroadcastResult br = chatClient.sendBroadcastMessage(
                    "alice@gmail.com",
                    List.of("bob@hotmail.com", "carol@vku.udn.vn"),
                    "Thông báo\nMới"
            );
            assertTrue(br.success, "broadcast loopback ok");
            assertEquals(2, br.sentCount, "broadcast loopback sent 2");

            ChatGroup grp = chatClient.createGroup("alice@gmail.com", "Team Dev", List.of("bob@hotmail.com"));
            assertTrue(grp != null && grp.getGroupId() > 0, "createGroup loopback ok");
            assertEquals(1, chatClient.getGroups("bob@hotmail.com").size(), "getGroups loopback ok");

            ChatMessage sent = chatClient.sendGroupMessage(grp.getGroupId(), "alice@gmail.com", "Ping!");
            assertTrue(sent != null && sent.getMessageId() > 0, "sendGroupMessage loopback ok");
            assertEquals(1, chatClient.getGroupHistory(grp.getGroupId(), "bob@hotmail.com").size(), "getGroupHistory full");
            assertEquals(0, chatClient.getGroupHistory(grp.getGroupId(), "bob@hotmail.com", sent.getMessageId()).size(), "getGroupHistory incremental");
        }
    }

    private static void testLocalSmtpMultipleAttachmentsLoopback() throws Exception {
        InMemoryAttachmentRepo attRepo = new InMemoryAttachmentRepo();
        InMemoryEmailRepo emailRepo = new InMemoryEmailRepo(attRepo);
        File temp1 = Files.createTempFile("mail_fwd_test1_", ".txt").toFile();
        File temp2 = Files.createTempFile("mail_fwd_test2_", ".txt").toFile();
        Files.writeString(temp1.toPath(), "file one", StandardCharsets.UTF_8);
        Files.writeString(temp2.toPath(), "file two", StandardCharsets.UTF_8);

        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            Thread acceptThread = new Thread(() -> {
                try {
                    Socket s = server.accept();
                    new SmtpSessionHandler(s, emailRepo).run();
                } catch (Exception ignored) {
                }
            });
            acceptThread.setDaemon(true);
            acceptThread.start();

            LocalSmtpClientService smtp = new LocalSmtpClientService("127.0.0.1", port);
            EmailMessage msg = new EmailMessage();
            msg.setSenderEmail("alice@gmail.com");
            msg.setRecipientEmail("bob@hotmail.com");
            msg.setSubject("Fwd: Test");
            msg.setBody("Body");
            assertTrue(smtp.sendMailViaLocalTcp(msg, List.of(temp1, temp2)), "local smtp multi attachments ok");
            assertEquals(1, emailRepo.savedEmails.size(), "one email saved");
            EmailMessage saved = emailRepo.savedEmails.get(0);
            assertEquals(2, saved.getAttachments().size(), "both attachments sent via SMTP");
            assertTrue(saved.isHasAttachment(), "hasAttachment flag true");
            assertTrue(saved.getAttachmentSummary().contains(temp1.getName()) && saved.getAttachmentSummary().contains(temp2.getName()), "attachment summary has both names");
        } finally {
            Files.deleteIfExists(temp1.toPath());
            Files.deleteIfExists(temp2.toPath());
        }
    }

    private static final class InMemoryUserRepo extends UserRepository {
        final Map<String, String> signatures = new LinkedHashMap<>();

        @Override
        public boolean updateSignature(String email, String signature) {
            String n = ValidationUtil.normalizeEmail(email);
            if (!ValidationUtil.isValidEmailSyntax(n)) {
                return false;
            }
            signatures.put(n, signature == null ? "" : signature);
            return true;
        }
    }

    private static final class InMemoryAttachmentRepo extends AttachmentRepository {
        final Map<Integer, List<EmailAttachment>> byEmail = new LinkedHashMap<>();

        @Override
        public List<EmailAttachment> findByEmailIdWithData(int emailId) {
            return byEmail.getOrDefault(emailId, Collections.emptyList());
        }
    }

    private static final class InMemoryEmailRepo extends EmailRepository {
        final Map<Integer, EmailMessage> emails = new LinkedHashMap<>();
        final List<EmailMessage> savedEmails = new ArrayList<>();
        final InMemoryAttachmentRepo attRepo;
        final AtomicInteger idGen = new AtomicInteger(100);

        InMemoryEmailRepo(InMemoryAttachmentRepo attRepo) {
            super(attRepo);
            this.attRepo = attRepo;
        }

        void seed(EmailMessage msg, List<EmailAttachment> atts) {
            emails.put(msg.getEmailId(), msg);
            attRepo.byEmail.put(msg.getEmailId(), atts);
        }

        @Override
        public Optional<EmailMessage> findByIdWithFullAttachments(int emailId) {
            EmailMessage base = emails.get(emailId);
            if (base == null) {
                return Optional.empty();
            }
            EmailMessage copy = JsonUtil.fromJson(JsonUtil.toJson(base), EmailMessage.class);
            copy.setAttachments(new ArrayList<>(attRepo.findByEmailIdWithData(emailId)));
            return Optional.of(copy);
        }

        @Override
        public int saveEmail(EmailMessage email) {
            int id = idGen.incrementAndGet();
            email.setEmailId(id);
            savedEmails.add(email);
            return id;
        }
    }

    private static final class InMemoryChatRepo extends ChatRepository {
        final List<ChatMessage> directMessages = new ArrayList<>();
        final Map<Integer, ChatGroup> groups = new LinkedHashMap<>();
        final Map<Integer, List<ChatMessage>> groupMessages = new LinkedHashMap<>();
        final AtomicInteger msgIdGen = new AtomicInteger(1);
        final AtomicInteger groupIdGen = new AtomicInteger(1);

        @Override
        public List<ChatMessage> saveBroadcastMessages(String senderEmail, List<String> receivers, String messageText) {
            List<ChatMessage> saved = new ArrayList<>();
            for (String r : receivers) {
                ChatMessage m = new ChatMessage(senderEmail, r, messageText);
                m.setMessageId(msgIdGen.getAndIncrement());
                m.setSentAt(LocalDateTime.now());
                directMessages.add(m);
                saved.add(m);
            }
            return saved;
        }

        @Override
        public ChatGroup createGroup(String groupName, String createdBy, List<String> memberEmails) {
            int id = groupIdGen.getAndIncrement();
            Set<String> members = new LinkedHashSet<>();
            members.add(ValidationUtil.normalizeEmail(createdBy));
            for (String e : memberEmails) {
                members.add(ValidationUtil.normalizeEmail(e));
            }
            ChatGroup g = new ChatGroup(id, groupName, createdBy, new ArrayList<>(members));
            g.setCreatedAt(LocalDateTime.now());
            groups.put(id, g);
            groupMessages.put(id, new ArrayList<>());
            return g;
        }

        @Override
        public List<ChatGroup> findGroupsByUser(String userEmail) {
            String n = ValidationUtil.normalizeEmail(userEmail);
            List<ChatGroup> out = new ArrayList<>();
            for (ChatGroup g : groups.values()) {
                if (g.getMembers().contains(n)) {
                    out.add(g);
                }
            }
            return out;
        }

        @Override
        public boolean isGroupMember(int groupId, String userEmail) {
            ChatGroup g = groups.get(groupId);
            return g != null && g.getMembers().contains(ValidationUtil.normalizeEmail(userEmail));
        }

        @Override
        public ChatMessage saveGroupMessage(int groupId, String senderEmail, String messageText) throws SQLException {
            if (!isGroupMember(groupId, senderEmail)) {
                throw new SecurityException("Bạn không phải thành viên của nhóm chat này");
            }
            ChatMessage m = new ChatMessage(groupId, senderEmail, messageText);
            m.setMessageId(msgIdGen.getAndIncrement());
            m.setSentAt(LocalDateTime.now());
            groupMessages.computeIfAbsent(groupId, k -> new ArrayList<>()).add(m);
            return m;
        }

        @Override
        public List<ChatMessage> findGroupMessages(int groupId, int afterMessageId) {
            List<ChatMessage> list = groupMessages.getOrDefault(groupId, Collections.emptyList());
            List<ChatMessage> out = new ArrayList<>();
            for (ChatMessage m : list) {
                if (m.getMessageId() > afterMessageId) {
                    out.add(m);
                }
            }
            return out;
        }
    }
}
