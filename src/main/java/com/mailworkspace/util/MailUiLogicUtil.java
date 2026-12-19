package com.mailworkspace.util;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

import com.mailworkspace.model.EmailMessage;

public final class MailUiLogicUtil {

    private MailUiLogicUtil() {
    }

    public static final class EmailTokenContext {
        public final int replaceStart;
        public final int replaceEnd;
        public final String activeToken;
        public final Set<String> existingEmails;

        public EmailTokenContext(int replaceStart, int replaceEnd, String activeToken, Set<String> existingEmails) {
            this.replaceStart = replaceStart;
            this.replaceEnd = replaceEnd;
            this.activeToken = activeToken == null ? "" : activeToken;
            this.existingEmails = existingEmails == null ? new LinkedHashSet<>() : existingEmails;
        }
    }

    public static final class EmailSuggestionApplyResult {
        public final String updatedText;
        public final int caretPosition;
        public final boolean duplicateSkipped;

        public EmailSuggestionApplyResult(String updatedText, int caretPosition, boolean duplicateSkipped) {
            this.updatedText = updatedText == null ? "" : updatedText;
            this.caretPosition = Math.max(0, caretPosition);
            this.duplicateSkipped = duplicateSkipped;
        }
    }

    public static final class RecipientDisplayResult {
        public final String displayText;
        public final boolean overflowed;
        public final List<String> allRecipients;
        public final int hiddenCount;

        public RecipientDisplayResult(String displayText, boolean overflowed, List<String> allRecipients, int hiddenCount) {
            this.displayText = displayText == null ? "" : displayText;
            this.overflowed = overflowed;
            this.allRecipients = allRecipients == null ? new ArrayList<>() : new ArrayList<>(allRecipients);
            this.hiddenCount = Math.max(0, hiddenCount);
        }
    }

    public static List<String> filterGroupMembers(List<String> members, String query) {
        List<String> result = new ArrayList<>();
        if (members == null || members.isEmpty()) {
            return result;
        }
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Set<String> seen = new LinkedHashSet<>();
        for (String member : members) {
            if (member == null) {
                continue;
            }
            String trimmed = member.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (!seen.add(lower)) {
                continue;
            }
            if (needle.isEmpty() || lower.contains(needle)) {
                result.add(trimmed);
            }
        }
        return result;
    }

    public static EmailTokenContext extractEmailTokenContext(String rawText, int caretPos) {
        String text = rawText == null ? "" : rawText;
        int safeCaret = Math.max(0, Math.min(caretPos, text.length()));

        int leftDelim = -1;
        for (int i = safeCaret - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (c == ',' || c == ';') {
                leftDelim = i;
                break;
            }
        }

        int rightDelim = text.length();
        for (int i = safeCaret; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ',' || c == ';') {
                rightDelim = i;
                break;
            }
        }

        int tokenStart = leftDelim + 1;
        while (tokenStart < rightDelim && Character.isWhitespace(text.charAt(tokenStart))) {
            tokenStart++;
        }
        int tokenEnd = rightDelim;
        while (tokenEnd > tokenStart && Character.isWhitespace(text.charAt(tokenEnd - 1))) {
            tokenEnd--;
        }

        String activeToken = text.substring(tokenStart, tokenEnd).trim();
        Set<String> existing = new LinkedHashSet<>();
        String before = leftDelim >= 0 ? text.substring(0, leftDelim) : "";
        String after = rightDelim < text.length() ? text.substring(rightDelim + 1) : "";
        for (String email : ValidationUtil.parseEmailList(before)) {
            existing.add(email);
        }
        for (String email : ValidationUtil.parseEmailList(after)) {
            existing.add(email);
        }

        return new EmailTokenContext(tokenStart, rightDelim, activeToken, existing);
    }

    public static List<String> filterEmailSuggestions(List<String> contacts,
                                                      String rawText,
                                                      int caretPos,
                                                      String excludeEmail,
                                                      int maxResults) {
        List<String> result = new ArrayList<>();
        if (contacts == null || contacts.isEmpty() || maxResults <= 0) {
            return result;
        }
        EmailTokenContext ctx = extractEmailTokenContext(rawText, caretPos);
        String needle = ctx.activeToken.toLowerCase(Locale.ROOT);
        String self = ValidationUtil.normalizeEmail(excludeEmail);

        List<String> prefixMatches = new ArrayList<>();
        List<String> containsMatches = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        for (String rawContact : contacts) {
            String normalized = ValidationUtil.normalizeEmail(rawContact);
            if (normalized.isEmpty() || !seen.add(normalized)) {
                continue;
            }
            if (!self.isEmpty() && normalized.equals(self)) {
                continue;
            }
            if (ctx.existingEmails.contains(normalized)) {
                continue;
            }
            if (needle.isEmpty()) {
                prefixMatches.add(normalized);
            } else if (normalized.equals(needle) && needle.contains("@")) {
                continue;
            } else if (normalized.startsWith(needle)) {
                prefixMatches.add(normalized);
            } else if (normalized.contains(needle)) {
                containsMatches.add(normalized);
            }
        }

        prefixMatches.sort(String.CASE_INSENSITIVE_ORDER);
        containsMatches.sort(String.CASE_INSENSITIVE_ORDER);

        for (String email : prefixMatches) {
            if (result.size() >= maxResults) {
                return result;
            }
            result.add(email);
        }
        for (String email : containsMatches) {
            if (result.size() >= maxResults) {
                return result;
            }
            result.add(email);
        }
        return result;
    }

    public static EmailSuggestionApplyResult applyEmailSuggestion(String rawText, int caretPos, String selectedEmail) {
        String text = rawText == null ? "" : rawText;
        String chosen = ValidationUtil.normalizeEmail(selectedEmail);
        int safeCaret = Math.max(0, Math.min(caretPos, text.length()));
        if (chosen.isEmpty()) {
            return new EmailSuggestionApplyResult(text, safeCaret, false);
        }

        EmailTokenContext ctx = extractEmailTokenContext(text, safeCaret);
        boolean isDuplicate = ctx.existingEmails.contains(chosen);

        String beforeRaw = text.substring(0, ctx.replaceStart);
        String afterRaw = ctx.replaceEnd < text.length() ? text.substring(ctx.replaceEnd) : "";

        if (!isDuplicate && !beforeRaw.isEmpty()) {
            char lastChar = beforeRaw.charAt(beforeRaw.length() - 1);
            if (lastChar == ',' || lastChar == ';') {
                beforeRaw = beforeRaw + " ";
            }
        }

        if (isDuplicate) {
            String rebuilt;
            int newCaret;
            if (afterRaw.isEmpty()) {
                String trimmedBefore = beforeRaw.stripTrailing();
                if (trimmedBefore.isEmpty()) {
                    rebuilt = "";
                } else if (trimmedBefore.endsWith(",") || trimmedBefore.endsWith(";")) {
                    rebuilt = trimmedBefore + " ";
                } else {
                    rebuilt = trimmedBefore + ", ";
                }
                newCaret = rebuilt.length();
            } else {
                String strippedAfter = afterRaw;
                if (strippedAfter.startsWith(",") || strippedAfter.startsWith(";")) {
                    strippedAfter = strippedAfter.substring(1).stripLeading();
                }
                String trimmedBefore = beforeRaw.stripTrailing();
                if (trimmedBefore.isEmpty()) {
                    rebuilt = strippedAfter;
                    newCaret = 0;
                } else {
                    rebuilt = trimmedBefore + " " + strippedAfter;
                    newCaret = Math.min(trimmedBefore.length() + 1, rebuilt.length());
                }
            }
            return new EmailSuggestionApplyResult(rebuilt, newCaret, true);
        }

        String insertion;
        int newCaret;
        if (afterRaw.isEmpty()) {
            insertion = chosen + ", ";
            String updated = beforeRaw + insertion;
            newCaret = updated.length();
            return new EmailSuggestionApplyResult(updated, newCaret, false);
        }

        String tail = afterRaw.stripLeading();
        if (tail.startsWith(",") || tail.startsWith(";")) {
            String rest = tail.substring(1).stripLeading();
            insertion = chosen + ", ";
            String updated = beforeRaw + insertion + rest;
            newCaret = (beforeRaw + insertion).length();
            return new EmailSuggestionApplyResult(updated, newCaret, false);
        }
        insertion = chosen + ", ";
        String updated = beforeRaw + insertion + tail;
        newCaret = (beforeRaw + insertion).length();
        return new EmailSuggestionApplyResult(updated, newCaret, false);
    }

    public static List<EmailMessage> groupSentEmails(List<EmailMessage> rawSent) {
        List<EmailMessage> result = new ArrayList<>();
        if (rawSent == null || rawSent.isEmpty()) {
            return result;
        }

        Map<String, List<EmailMessage>> batchBuckets = new LinkedHashMap<>();
        List<Object> orderedSlots = new ArrayList<>();

        for (EmailMessage msg : rawSent) {
            if (msg == null) {
                continue;
            }
            String batchId = msg.getBatchId().trim();
            if (batchId.isEmpty()) {
                orderedSlots.add(copySingleEmail(msg));
            } else {
                String key = ValidationUtil.normalizeEmail(msg.getSenderEmail()) + "\u0000" + batchId;
                List<EmailMessage> bucket = batchBuckets.get(key);
                if (bucket == null) {
                    bucket = new ArrayList<>();
                    batchBuckets.put(key, bucket);
                    orderedSlots.add(key);
                }
                bucket.add(msg);
            }
        }

        for (Object slot : orderedSlots) {
            if (slot instanceof EmailMessage standalone) {
                result.add(standalone);
            } else if (slot instanceof String key) {
                List<EmailMessage> bucket = batchBuckets.get(key);
                if (bucket != null && !bucket.isEmpty()) {
                    result.add(mergeBatchBucket(bucket));
                }
            }
        }
        return result;
    }

    private static EmailMessage copySingleEmail(EmailMessage src) {
        EmailMessage copy = new EmailMessage();
        copy.setEmailId(src.getEmailId());
        copy.setSenderEmail(src.getSenderEmail());
        copy.setRecipientEmail(src.getRecipientEmail());
        copy.setSubject(src.getSubject());
        copy.setBody(src.getBody());
        copy.setSendMethod(src.getSendMethod());
        copy.setRead(src.isRead());
        copy.setStarred(src.isStarred());
        copy.setDeletedBySender(src.isDeletedBySender());
        copy.setDeletedByRecipient(src.isDeletedByRecipient());
        copy.setHasAttachment(src.isHasAttachment());
        copy.setAttachmentSummary(src.getAttachmentSummary());
        copy.setBatchId(src.getBatchId());
        copy.setSentAt(src.getSentAt());
        copy.setAttachments(new ArrayList<>(src.getAttachments()));

        List<String> recs = src.getEffectiveRecipients();
        copy.setRecipients(recs);
        List<Integer> ids = new ArrayList<>();
        if (src.getGroupedEmailIds() != null && !src.getGroupedEmailIds().isEmpty()) {
            ids.addAll(src.getGroupedEmailIds());
        } else if (src.getEmailId() > 0) {
            ids.add(src.getEmailId());
        }
        copy.setGroupedEmailIds(ids);
        return copy;
    }

    private static EmailMessage mergeBatchBucket(List<EmailMessage> bucket) {
        List<EmailMessage> asc = new ArrayList<>(bucket);
        asc.sort(Comparator.comparingInt(EmailMessage::getEmailId));

        EmailMessage representative = null;
        LocalDateTime latestSentAt = null;
        Set<String> mergedRecipients = new LinkedHashSet<>();
        Set<Integer> mergedIds = new LinkedHashSet<>();
        boolean anyHasAttachment = false;
        String bestAttachmentSummary = "";

        for (EmailMessage item : asc) {
            for (String r : item.getEffectiveRecipients()) {
                mergedRecipients.add(r);
            }
            if (item.getGroupedEmailIds() != null && !item.getGroupedEmailIds().isEmpty()) {
                mergedIds.addAll(item.getGroupedEmailIds());
            } else if (item.getEmailId() > 0) {
                mergedIds.add(item.getEmailId());
            }
            if (item.isHasAttachment()) {
                anyHasAttachment = true;
                if (bestAttachmentSummary.isBlank() && !item.getAttachmentSummary().isBlank()) {
                    bestAttachmentSummary = item.getAttachmentSummary();
                }
            }
            if (item.getSentAt() != null && (latestSentAt == null || item.getSentAt().isAfter(latestSentAt))) {
                latestSentAt = item.getSentAt();
            }
            if (representative == null) {
                representative = item;
            } else if (!representative.isHasAttachment() && item.isHasAttachment()) {
                representative = item;
            } else if (representative.isHasAttachment() == item.isHasAttachment()
                    && item.getEmailId() >= representative.getEmailId()) {
                representative = item;
            }
        }

        EmailMessage merged = copySingleEmail(representative);
        List<String> recipientList = new ArrayList<>(mergedRecipients);
        merged.setRecipients(recipientList);
        if (!recipientList.isEmpty()) {
            merged.setRecipientEmail(recipientList.get(0));
        }
        merged.setGroupedEmailIds(new ArrayList<>(mergedIds));
        merged.setHasAttachment(anyHasAttachment);
        if (anyHasAttachment && merged.getAttachmentSummary().isBlank()) {
            merged.setAttachmentSummary(bestAttachmentSummary);
        }
        if (latestSentAt != null) {
            merged.setSentAt(latestSentAt);
        }
        return merged;
    }

    public static boolean matchesEmailQuery(EmailMessage email, String rawQuery) {
        if (email == null) {
            return false;
        }
        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return true;
        }
        if (email.getSenderEmail().toLowerCase(Locale.ROOT).contains(query)
                || email.getRecipientEmail().toLowerCase(Locale.ROOT).contains(query)
                || email.getSubject().toLowerCase(Locale.ROOT).contains(query)
                || email.getBody().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        for (String rec : email.getEffectiveRecipients()) {
            if (rec.toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
        }
        return false;
    }

    public static RecipientDisplayResult formatRecipientsWithOverflow(List<String> recipients,
                                                                      String prefix,
                                                                      int availableWidthPx,
                                                                      ToIntFunction<String> widthMeasurer,
                                                                      int ellipsisReservePx) {
        String safePrefix = prefix == null ? "" : prefix;
        List<String> clean = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (recipients != null) {
            for (String r : recipients) {
                if (r == null) {
                    continue;
                }
                String trimmed = r.trim();
                if (!trimmed.isEmpty() && seen.add(trimmed.toLowerCase(Locale.ROOT))) {
                    clean.add(trimmed);
                }
            }
        }

        if (clean.isEmpty()) {
            return new RecipientDisplayResult(safePrefix, false, clean, 0);
        }

        String fullText = safePrefix + String.join(", ", clean);
        if (availableWidthPx <= 0 || widthMeasurer == null) {
            return new RecipientDisplayResult(fullText, false, clean, 0);
        }

        if (widthMeasurer.applyAsInt(fullText) <= availableWidthPx) {
            return new RecipientDisplayResult(fullText, false, clean, 0);
        }

        int budget = Math.max(0, availableWidthPx - Math.max(0, ellipsisReservePx));
        int shownCount = 0;
        StringBuilder builder = new StringBuilder(safePrefix);
        for (int i = 0; i < clean.size(); i++) {
            String addition = (i == 0 ? "" : ", ") + clean.get(i);
            String candidate = builder.toString() + addition;
            if (widthMeasurer.applyAsInt(candidate) <= budget) {
                builder.append(addition);
                shownCount = i + 1;
            } else {
                break;
            }
        }

        if (shownCount >= clean.size()) {
            return new RecipientDisplayResult(builder.toString(), true, clean, 0);
        }

        if (shownCount == 0) {
            String ellipsis = "…";
            String candidate = safePrefix + clean.get(0);
            int maxLen = candidate.length();
            while (maxLen > 0 && widthMeasurer.applyAsInt(candidate.substring(0, maxLen) + ellipsis) > budget) {
                maxLen--;
            }
            String truncated = maxLen > 0 ? (candidate.substring(0, maxLen).stripTrailing() + ellipsis) : "";
            return new RecipientDisplayResult(truncated, true, clean, clean.size());
        }

        int hidden = clean.size() - shownCount;
        return new RecipientDisplayResult(builder.toString(), true, clean, hidden);
    }

    public static List<String> mergeContacts(List<String> primary, List<String> secondary, String excludeSelf) {
        String self = ValidationUtil.normalizeEmail(excludeSelf);
        Set<String> unique = new LinkedHashSet<>();
        if (primary != null) {
            for (String s : primary) {
                String n = ValidationUtil.normalizeEmail(s);
                if (!n.isEmpty() && !n.equals(self)) {
                    unique.add(n);
                }
            }
        }
        if (secondary != null) {
            for (String s : secondary) {
                String n = ValidationUtil.normalizeEmail(s);
                if (!n.isEmpty() && !n.equals(self)) {
                    unique.add(n);
                }
            }
        }
        List<String> sorted = new ArrayList<>(unique);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        return sorted;
    }
}
