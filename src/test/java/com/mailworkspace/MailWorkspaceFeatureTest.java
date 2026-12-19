package com.mailworkspace;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.ToIntFunction;

import com.mailworkspace.model.EmailMessage;
import com.mailworkspace.util.MailUiLogicUtil;
import com.mailworkspace.util.MailUiLogicUtil.EmailSuggestionApplyResult;
import com.mailworkspace.util.MailUiLogicUtil.EmailTokenContext;
import com.mailworkspace.util.MailUiLogicUtil.RecipientDisplayResult;

public class MailWorkspaceFeatureTest {
    private static int passedCount = 0;

    public static void main(String[] args) {
        testFilterGroupMembers();
        testEmailAutocompleteTokensAndFiltering();
        testEmailAutocompleteApplyAndDedup();
        testGroupSentEmails();
        testMatchesEmailQueryOnGroupedSent();
        testRecipientOverflowTruncation();
        testMergeContacts();
        System.out.println("ALL TESTS PASSED (" + passedCount + " assertions)");
    }

    private static void testFilterGroupMembers() {
        List<String> members = Arrays.asList(
                "Alice@Mail.com",
                "bob@work.vn",
                "CHARLIE@DOMAIN.ORG",
                "alice@mail.com",
                "  ",
                null,
                "mail4@mail.com"
        );

        List<String> all = MailUiLogicUtil.filterGroupMembers(members, "");
        assertEquals(4, all.size(), "Empty query should return deduplicated non-blank members");
        assertEquals("Alice@Mail.com", all.get(0), "First member order should be preserved");

        List<String> allNullQuery = MailUiLogicUtil.filterGroupMembers(members, null);
        assertEquals(4, allNullQuery.size(), "Null query should behave like empty query");

        List<String> partial = MailUiLogicUtil.filterGroupMembers(members, "mail");
        assertEquals(2, partial.size(), "Partial match 'mail' should match Alice and mail4");
        assertTrue(partial.contains("Alice@Mail.com"), "Should match Alice@Mail.com");
        assertTrue(partial.contains("mail4@mail.com"), "Should match mail4@mail.com");

        List<String> ignoreCase = MailUiLogicUtil.filterGroupMembers(members, "ChArLiE");
        assertEquals(1, ignoreCase.size(), "Case-insensitive filter should match CHARLIE");
        assertEquals("CHARLIE@DOMAIN.ORG", ignoreCase.get(0), "Should preserve original email casing");

        List<String> none = MailUiLogicUtil.filterGroupMembers(members, "zzzz_not_found");
        assertTrue(none.isEmpty(), "Non-matching query should return empty list");

        List<String> emptySource = MailUiLogicUtil.filterGroupMembers(Collections.emptyList(), "a");
        assertTrue(emptySource.isEmpty(), "Empty member list should return empty list");
    }

    private static void testEmailAutocompleteTokensAndFiltering() {
        List<String> contacts = Arrays.asList(
                "me@mail.com",
                "alice@mail.com",
                "alberto@work.vn",
                "bob@mail.com",
                "carol@gmail.com",
                "mail.al@test.org"
        );

        EmailTokenContext ctx1 = MailUiLogicUtil.extractEmailTokenContext("al", 2);
        assertEquals("al", ctx1.activeToken, "First token should be 'al'");
        assertEquals(0, ctx1.replaceStart, "First token starts at 0");
        assertTrue(ctx1.existingEmails.isEmpty(), "No existing emails for first token");

        List<String> sugg1 = MailUiLogicUtil.filterEmailSuggestions(contacts, "al", 2, "me@mail.com", 8);
        assertEquals(3, sugg1.size(), "Should match prefix and contains for 'al'");
        assertEquals("alberto@work.vn", sugg1.get(0), "Prefix match sorted alphabetically first");
        assertEquals("alice@mail.com", sugg1.get(1), "Prefix match second");
        assertEquals("mail.al@test.org", sugg1.get(2), "Contains match after prefix matches");

        String commaInput = "alice@mail.com, bo";
        EmailTokenContext ctx2 = MailUiLogicUtil.extractEmailTokenContext(commaInput, commaInput.length());
        assertEquals("bo", ctx2.activeToken, "Token after comma should be 'bo'");
        assertTrue(ctx2.existingEmails.contains("alice@mail.com"), "Existing emails must include alice@mail.com");

        List<String> sugg2 = MailUiLogicUtil.filterEmailSuggestions(contacts, commaInput, commaInput.length(), "me@mail.com", 8);
        assertEquals(1, sugg2.size(), "Should suggest only bob@mail.com");
        assertEquals("bob@mail.com", sugg2.get(0), "Suggested email should be bob@mail.com");

        String semiInput = "ALICE@MAIL.COM; bob@mail.com; ";
        List<String> sugg3 = MailUiLogicUtil.filterEmailSuggestions(contacts, semiInput, semiInput.length(), "me@mail.com", 8);
        assertEquals(2, sugg3.size(), "Should exclude self, alice (case-insensitive), and bob");
        assertTrue(!sugg3.contains("me@mail.com"), "Must exclude self email");
        assertTrue(!sugg3.contains("alice@mail.com"), "Must exclude duplicate alice email");
        assertTrue(!sugg3.contains("bob@mail.com"), "Must exclude duplicate bob email");
    }

    private static void testEmailAutocompleteApplyAndDedup() {
        EmailSuggestionApplyResult first = MailUiLogicUtil.applyEmailSuggestion("al", 2, "alice@mail.com");
        assertEquals("alice@mail.com, ", first.updatedText, "First token replaced with trailing ', '");
        assertEquals(first.updatedText.length(), first.caretPosition, "Caret should sit after ', '");
        assertTrue(!first.duplicateSkipped, "First insert is not a duplicate");

        String commaText = "bob@mail.com, al";
        EmailSuggestionApplyResult afterComma = MailUiLogicUtil.applyEmailSuggestion(
                commaText, commaText.length(), "alice@mail.com"
        );
        assertEquals("bob@mail.com, alice@mail.com, ", afterComma.updatedText, "Comma token replaced cleanly");
        assertTrue(!afterComma.duplicateSkipped, "Should not mark as duplicate");

        String semiNoSpace = "bob@mail.com;al";
        EmailSuggestionApplyResult afterSemi = MailUiLogicUtil.applyEmailSuggestion(
                semiNoSpace, semiNoSpace.length(), "alice@mail.com"
        );
        assertEquals("bob@mail.com; alice@mail.com, ", afterSemi.updatedText, "Semicolon token gets space and trailing ', '");

        String dupText = "alice@mail.com, al";
        EmailSuggestionApplyResult dupResult = MailUiLogicUtil.applyEmailSuggestion(
                dupText, dupText.length(), "ALICE@mail.com"
        );
        assertEquals("alice@mail.com, ", dupResult.updatedText, "Duplicate selection must not be added twice");
        assertTrue(dupResult.duplicateSkipped, "Duplicate flag must be true");

        String midText = "bob@mail.com, al, carol@mail.com";
        EmailSuggestionApplyResult midResult = MailUiLogicUtil.applyEmailSuggestion(midText, 16, "alice@mail.com");
        assertEquals("bob@mail.com, alice@mail.com, carol@mail.com", midResult.updatedText, "Middle token replaced while keeping tail");
    }

    private static void testGroupSentEmails() {
        LocalDateTime t1 = LocalDateTime.of(2026, 12, 19, 10, 0, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 12, 19, 11, 0, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 12, 19, 12, 0, 0);

        EmailMessage legacy1 = buildEmail(1, "me@mail.com", "old1@mail.com", "Legacy 1", "Body 1", "", false, "", t1);
        EmailMessage legacy2 = buildEmail(2, "me@mail.com", "old2@mail.com", "Legacy 2", "Body 2", "", false, "", t1.plusMinutes(5));
        EmailMessage singleWithBatch = buildEmail(3, "me@mail.com", "solo@mail.com", "Solo", "Body solo", "batch-solo", false, "", t2);

        EmailMessage batchA = buildEmail(10, "me@mail.com", "r1@mail.com", "Fwd: Doc", "Content", "batch-abc", true, "doc.pdf", t3);
        EmailMessage batchB = buildEmail(11, "me@mail.com", "r2@mail.com", "Fwd: Doc", "Content", "batch-abc", false, "", t3.plusSeconds(1));
        EmailMessage batchC = buildEmail(12, "me@mail.com", "r3@mail.com", "Fwd: Doc", "Content", "batch-abc", false, "", t3.plusSeconds(2));

        List<EmailMessage> rawNewestFirst = Arrays.asList(batchC, batchB, batchA, singleWithBatch, legacy2, legacy1);
        List<EmailMessage> grouped = MailUiLogicUtil.groupSentEmails(rawNewestFirst);

        assertEquals(4, grouped.size(), "3 batch rows should merge into 1, leaving 4 Sent entries total");

        EmailMessage merged = grouped.get(0);
        assertEquals("batch-abc", merged.getBatchId(), "Merged entry preserves batch_id");
        assertEquals(10, merged.getEmailId(), "Representative row should prefer record with attachment");
        assertTrue(merged.isHasAttachment(), "Merged entry keeps hasAttachment=true");
        assertEquals("doc.pdf", merged.getAttachmentSummary(), "Merged entry keeps attachment summary");
        assertEquals(Arrays.asList("r1@mail.com", "r2@mail.com", "r3@mail.com"), merged.getEffectiveRecipients(), "All N recipients preserved in order");
        assertEquals(Arrays.asList(10, 11, 12), merged.getGroupedEmailIds(), "All grouped email IDs preserved");
        assertEquals(t3.plusSeconds(2), merged.getSentAt(), "Merged entry uses latest sentAt");
        assertTrue(merged.isGroupedBatch(), "Multi-recipient batch should report isGroupedBatch=true");

        EmailMessage solo = grouped.get(1);
        assertEquals(3, solo.getEmailId(), "Single batch email stays standalone");
        assertEquals(1, solo.getEffectiveRecipients().size(), "Single batch has 1 recipient");
        assertTrue(!solo.isGroupedBatch(), "Single recipient is not a multi-recipient batch");

        assertEquals(2, grouped.get(2).getEmailId(), "Legacy email 2 remains separate");
        assertEquals(1, grouped.get(3).getEmailId(), "Legacy email 1 remains separate");

        List<EmailMessage> regrouped = MailUiLogicUtil.groupSentEmails(grouped);
        assertEquals(4, regrouped.size(), "Grouping must be idempotent");
        assertEquals(Arrays.asList("r1@mail.com", "r2@mail.com", "r3@mail.com"), regrouped.get(0).getEffectiveRecipients(), "Idempotent grouping preserves recipients");
    }

    private static void testMatchesEmailQueryOnGroupedSent() {
        EmailMessage b1 = buildEmail(20, "me@mail.com", "alpha@mail.com", "Weekly Report", "Summary text", "batch-q", false, "", LocalDateTime.now());
        EmailMessage b2 = buildEmail(21, "me@mail.com", "target-recipient@company.vn", "Weekly Report", "Summary text", "batch-q", false, "", LocalDateTime.now());
        List<EmailMessage> grouped = MailUiLogicUtil.groupSentEmails(Arrays.asList(b2, b1));

        assertTrue(MailUiLogicUtil.matchesEmailQuery(grouped.get(0), "target-recipient"), "Search must match non-primary recipient in grouped batch");
        assertTrue(MailUiLogicUtil.matchesEmailQuery(grouped.get(0), "weekly"), "Search must match subject");
        assertTrue(!MailUiLogicUtil.matchesEmailQuery(grouped.get(0), "missing-keyword"), "Search must reject unrelated query");
    }

    private static void testRecipientOverflowTruncation() {
        ToIntFunction<String> fixedWidth = s -> s == null ? 0 : s.length() * 8;
        List<String> recipients = Arrays.asList("a@mail.com", "b@mail.com", "c@mail.com");

        RecipientDisplayResult fits = MailUiLogicUtil.formatRecipientsWithOverflow(
                recipients, "Đến: ", 400, fixedWidth, 32
        );
        assertTrue(!fits.overflowed, "Wide container should not overflow");
        assertEquals("Đến: a@mail.com, b@mail.com, c@mail.com", fits.displayText, "Full text shown when fitting");
        assertEquals(0, fits.hiddenCount, "No recipients hidden when fitting");

        RecipientDisplayResult partial = MailUiLogicUtil.formatRecipientsWithOverflow(
                recipients, "Đến: ", 250, fixedWidth, 32
        );
        assertTrue(partial.overflowed, "Narrow container should trigger overflow");
        assertEquals("Đến: a@mail.com, b@mail.com", partial.displayText, "Should cut cleanly at email boundary");
        assertEquals(1, partial.hiddenCount, "1 recipient should be hidden");
        assertEquals(3, partial.allRecipients.size(), "All recipients remain available for dropdown");

        RecipientDisplayResult veryNarrow = MailUiLogicUtil.formatRecipientsWithOverflow(
                recipients, "Đến: ", 110, fixedWidth, 32
        );
        assertTrue(veryNarrow.overflowed, "Very narrow container should overflow");
        assertTrue(veryNarrow.displayText.endsWith("…"), "Very narrow container truncates with ellipsis char");
        assertTrue(fixedWidth.applyAsInt(veryNarrow.displayText) <= 78, "Truncated string must fit within budget");
        assertEquals(3, veryNarrow.allRecipients.size(), "Dropdown keeps all 3 recipients");

        RecipientDisplayResult empty = MailUiLogicUtil.formatRecipientsWithOverflow(
                Collections.emptyList(), "Đến: ", 120, fixedWidth, 32
        );
        assertTrue(!empty.overflowed, "Empty recipient list does not overflow");
        assertEquals("Đến: ", empty.displayText, "Empty list shows prefix only");
    }

    private static void testMergeContacts() {
        List<String> merged = MailUiLogicUtil.mergeContacts(
                Arrays.asList("Bob@Mail.com", "me@mail.com", "alice@mail.com"),
                Arrays.asList("bob@mail.com", "carol@mail.com", "  "),
                "ME@mail.com"
        );
        assertEquals(Arrays.asList("alice@mail.com", "bob@mail.com", "carol@mail.com"), merged, "Contacts merged, deduplicated, sorted, self excluded");
    }

    private static EmailMessage buildEmail(int id,
                                           String sender,
                                           String recipient,
                                           String subject,
                                           String body,
                                           String batchId,
                                           boolean hasAttachment,
                                           String attachmentSummary,
                                           LocalDateTime sentAt) {
        EmailMessage m = new EmailMessage();
        m.setEmailId(id);
        m.setSenderEmail(sender);
        m.setRecipientEmail(recipient);
        m.setSubject(subject);
        m.setBody(body);
        m.setBatchId(batchId);
        m.setHasAttachment(hasAttachment);
        m.setAttachmentSummary(attachmentSummary);
        m.setSentAt(sentAt);
        return m;
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("FAIL: " + message);
        }
        passedCount++;
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        boolean eq = (expected == null) ? (actual == null) : expected.equals(actual);
        if (!eq) {
            throw new AssertionError("FAIL: " + message + " | expected=" + expected + " | actual=" + actual);
        }
        passedCount++;
    }
}
