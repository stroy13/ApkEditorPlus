package com.gmail.heagoo.neweditor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Bounded XML coloring for visible rows and for unavailable SAX syntax modes. */
final class XmlSyntaxFallback {
    private static final int MAX_SPANS_PER_LINE = 2048;
    private static final int MAX_TOTAL_SPANS = 600000;
    private static final int MAX_LINES = 600000;

    private XmlSyntaxFallback() { }

    static SyntaxSnapshot parse(String text, SyntaxSnapshot.Color colors, BooleanSupplier cancelled) {
        List<SyntaxSnapshot.Line> lines = new ArrayList<>();
        boolean inTag = false;
        boolean expectTag = false;
        boolean comment = false;
        char quote = 0;
        int start = 0;
        int totalSpans = 0;
        while (true) {
            if (cancelled.getAsBoolean()) return null;
            if (lines.size() >= MAX_LINES) throw new IllegalStateException("Слишком много строк");
            int newline = text.indexOf('\n', start);
            int end = newline < 0 ? text.length() : newline;
            List<SyntaxSnapshot.Span> spans = new ArrayList<>();
            int i = start;
            while (i < end) {
                if (cancelled.getAsBoolean()) return null;
                if (comment) {
                    int close = findCommentEnd(text, i, end);
                    int next = close < 0 ? end : close + 3;
                    add(spans, i, next, Token.COMMENT1, colors);
                    i = next;
                    if (close >= 0) comment = false;
                } else if (quote != 0) {
                    int close = findChar(text, quote, i, end);
                    int next = close < 0 ? end : close + 1;
                    add(spans, i, next, Token.LITERAL1, colors);
                    i = next;
                    if (close >= 0) quote = 0;
                } else if (text.startsWith("<!--", i) && i + 4 <= end) {
                    comment = true;
                } else {
                    char ch = text.charAt(i);
                    if (ch == '<') {
                        add(spans, i, ++i, Token.MARKUP, colors);
                        inTag = true;
                        expectTag = true;
                    } else if (inTag && (ch == '"' || ch == '\'')) {
                        int begin = i++;
                        quote = ch;
                        int close = findChar(text, quote, i, end);
                        i = close < 0 ? end : close + 1;
                        add(spans, begin, i, Token.LITERAL1, colors);
                        if (close >= 0) quote = 0;
                    } else if (inTag && ch == '>') {
                        add(spans, i, ++i, Token.MARKUP, colors);
                        inTag = false;
                        expectTag = false;
                    } else if (inTag && nameChar(ch)) {
                        int begin = i++;
                        while (i < end && nameChar(text.charAt(i))) i++;
                        add(spans, begin, i, expectTag ? Token.MARKUP : Token.LABEL, colors);
                        expectTag = false;
                    } else if (inTag && (ch == '/' || ch == '=' || ch == '?' || ch == '!')) {
                        add(spans, i, ++i, Token.MARKUP, colors);
                    } else if (!inTag) {
                        // Text between elements is a value too. Parsing each
                        // visible row independently also colors continuation
                        // rows of multi-line Android string resources.
                        int specialEnd = valueSpecialEnd(text, i, end);
                        if (specialEnd > i) {
                            add(spans, i, specialEnd, Token.LITERAL2, colors);
                            i = specialEnd;
                        } else {
                            int begin = i++;
                            boolean hasText = !Character.isWhitespace(ch);
                            while (i < end && text.charAt(i) != '<'
                                    && valueSpecialEnd(text, i, end) == i) {
                                hasText |= !Character.isWhitespace(text.charAt(i));
                                i++;
                            }
                            if (hasText) add(spans, begin, i, Token.LITERAL1, colors);
                        }
                    } else {
                        i++;
                    }
                }
            }
            totalSpans += spans.size();
            if (totalSpans > MAX_TOTAL_SPANS) throw new IllegalStateException("Слишком много элементов подсветки");
            lines.add(new SyntaxSnapshot.Line(start, end, spans));
            if (newline < 0) break;
            start = newline + 1;
        }
        return SyntaxSnapshot.create(lines, text.length());
    }

    // Entities, Android string escapes and printf-style substitutions stand
    // out from the surrounding value. Invalid/incomplete sequences remain text.
    private static int valueSpecialEnd(String text, int start, int end) {
        char ch = text.charAt(start);
        int limit = Math.min(end, start + 64);
        if (ch == '&') {
            int i = start + 1;
            while (i < limit && (nameChar(text.charAt(i)) || text.charAt(i) == '#')) i++;
            return i > start + 1 && i < limit && text.charAt(i) == ';' ? i + 1 : start;
        }
        if (ch == '\\' && start + 1 < end) {
            char escaped = text.charAt(start + 1);
            if ("nt@?\\\"'".indexOf(escaped) >= 0) return start + 2;
            if (escaped == 'u' && start + 6 <= end) {
                for (int i = start + 2; i < start + 6; i++) {
                    if (Character.digit(text.charAt(i), 16) < 0) return start;
                }
                return start + 6;
            }
            return start;
        }
        if (ch != '%' || start + 1 >= end) return start;
        int i = start + 1;
        if (text.charAt(i) == '%' || text.charAt(i) == 'n') return i + 1;
        int digits = i;
        while (i < limit && Character.isDigit(text.charAt(i))) i++;
        if (i < limit && i > digits && text.charAt(i) == '$') i++;
        else i = digits;
        while (i < limit && "-#+ 0,(<".indexOf(text.charAt(i)) >= 0) i++;
        while (i < limit && Character.isDigit(text.charAt(i))) i++;
        if (i < limit && text.charAt(i) == '.') {
            i++;
            int precision = i;
            while (i < limit && Character.isDigit(text.charAt(i))) i++;
            if (precision == i) return start;
        }
        if (i < limit && (text.charAt(i) == 't' || text.charAt(i) == 'T')) {
            i++;
            return i < limit && Character.isLetter(text.charAt(i)) ? i + 1 : start;
        }
        return i < limit && "bBhHsScCdoxXeEfgGaA".indexOf(text.charAt(i)) >= 0 ? i + 1 : start;
    }

    private static int findChar(String text, char target, int start, int end) {
        for (int i = start; i < end; i++) if (text.charAt(i) == target) return i;
        return -1;
    }

    private static int findCommentEnd(String text, int start, int end) {
        for (int i = start; i + 2 < end; i++) {
            if (text.charAt(i) == '-' && text.charAt(i + 1) == '-' && text.charAt(i + 2) == '>') return i;
        }
        return -1;
    }

    private static boolean nameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == ':' || c == '-' || c == '.';
    }

    private static void add(List<SyntaxSnapshot.Span> spans, int from, int to, byte id,
                            SyntaxSnapshot.Color colors) {
        if (to > from && spans.size() < MAX_SPANS_PER_LINE) {
            spans.add(new SyntaxSnapshot.Span(from, to, colors.color(new Token(id, from, to - from, null))));
        }
    }
}
