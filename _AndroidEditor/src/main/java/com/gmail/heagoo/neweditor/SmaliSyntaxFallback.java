package com.gmail.heagoo.neweditor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Bounded, line-oriented smali lexer used by both editor modes. */
final class SmaliSyntaxFallback {
    private static final int MAX_SPANS_PER_LINE = 2048;
    private static final int MAX_TOTAL_SPANS = 600000;
    private static final int MAX_LINES = 600000;
    private static final Set<String> MODIFIERS = new HashSet<>(Arrays.asList(
            "public", "private", "protected", "static", "final", "abstract", "native",
            "interface", "synthetic", "bridge", "constructor", "declared-synchronized",
            "synchronized", "strictfp", "transient", "volatile", "varargs", "enum",
            "annotation", "runtime", "system", "build", "method", "field", "local",
            "param", "parameter", "prologue", "epilogue", "restart", "packed-switch",
            "sparse-switch", "array-data", "true", "false", "null"));

    private SmaliSyntaxFallback() { }

    static SyntaxSnapshot parse(String text, SyntaxSnapshot.Color colors, BooleanSupplier cancelled) {
        return parse(text, colors, cancelled, MAX_SPANS_PER_LINE);
    }

    static SyntaxSnapshot parse(String text, SyntaxSnapshot.Color colors,
                                BooleanSupplier cancelled, int maxTokensPerLine) {
        if (maxTokensPerLine <= 0) throw new IllegalArgumentException("maxTokensPerLine");
        int limit = Math.min(maxTokensPerLine, MAX_SPANS_PER_LINE);
        ArrayList<SyntaxSnapshot.Line> lines = new ArrayList<>();
        int start = 0;
        int totalSpans = 0;
        while (true) {
            if (cancelled.getAsBoolean()) return null;
            if (lines.size() >= MAX_LINES) throw new IllegalStateException("Слишком много строк");
            int newline = text.indexOf('\n', start);
            int end = newline < 0 ? text.length() : newline;
            ArrayList<SyntaxSnapshot.Span> spans = new ArrayList<>();
            if (!tokenize(text, start, end, spans, colors, cancelled, limit)
                    || cancelled.getAsBoolean()) return null;
            totalSpans += spans.size();
            if (totalSpans > MAX_TOTAL_SPANS) throw new IllegalStateException("Слишком много элементов подсветки");
            lines.add(new SyntaxSnapshot.Line(start, end, spans));
            if (newline < 0) break;
            start = newline + 1;
        }
        return SyntaxSnapshot.create(lines, text.length());
    }

    private static boolean tokenize(String text, int start, int end,
                                    List<SyntaxSnapshot.Span> spans, SyntaxSnapshot.Color colors,
                                    BooleanSupplier cancelled, int limit) {
        int i = start;
        boolean first = true;
        boolean inSignature = false;
        int previousTypeEnd = -1;
        while (i < end) {
            if (cancelled.getAsBoolean()) return false;
            // Once the span budget is exhausted, keep the rest editable as
            // plain text rather than allocating more syntax objects.
            if (spans.size() >= limit) return true;
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if (c == '#') { add(spans, i, end, Token.COMMENT1, colors); break; }
            if (c == '\'' || c == '"') {
                int next = quotedEnd(text, i, end, c);
                add(spans, i, next, Token.LITERAL1, colors);
                i = next;
                first = false;
                continue;
            }
            if (first && c == '.' && i + 1 < end && Character.isLetter(text.charAt(i + 1))) {
                int next = wordEnd(text, i + 1, end);
                add(spans, i, next, Token.MARKUP, colors);
                i = next;
                first = false;
                continue;
            }
            if (c == ':' && boundary(text, start, i) && i + 1 < end && nameChar(text.charAt(i + 1))) {
                int next = wordEnd(text, i + 1, end);
                add(spans, i, next, Token.LABEL, colors);
                i = next;
                first = false;
                continue;
            }
            if (c == 'L' && descriptorBoundary(text, start, i)) {
                int next = descriptorEnd(text, i, end);
                if (next > i) {
                    add(spans, i, next, Token.LITERAL2, colors);
                    i = next;
                    first = false;
                    continue;
                }
            }
            if ((c == 'v' || c == 'p') && boundary(text, start, i)) {
                int next = i + 1;
                while (next < end && Character.isDigit(text.charAt(next))) next++;
                if (next > i + 1 && (next == end || !nameChar(text.charAt(next)))) {
                    add(spans, i, next, Token.LITERAL3, colors);
                    i = next;
                    first = false;
                    continue;
                }
            }
            if (isType(c) && typeBoundary(text, start, end, i, inSignature && previousTypeEnd == i, inSignature)) {
                add(spans, i, i + 1, Token.KEYWORD3, colors);
                i++;
                previousTypeEnd = i;
                first = false;
                continue;
            }
            if ((Character.isDigit(c) && boundary(text, start, i))
                    || ((c == '-' || c == '+') && boundary(text, start, i)
                    && i + 1 < end && Character.isDigit(text.charAt(i + 1)))) {
                int next = numberEnd(text, i, end);
                add(spans, i, next, Token.DIGIT, colors);
                i = next;
                first = false;
                continue;
            }
            if (c == '-' && i + 1 < end && text.charAt(i + 1) == '>') {
                add(spans, i, i + 2, Token.OPERATOR, colors);
                i += 2;
                first = false;
                continue;
            }
            if (c == '<' && (text.startsWith("<init>", i) || text.startsWith("<clinit>", i))) {
                int next = i + (text.startsWith("<init>", i) ? 6 : 8);
                if (next <= end) {
                    add(spans, i, next, Token.FUNCTION, colors);
                    i = next;
                    first = false;
                    continue;
                }
            }
            if (Character.isLetter(c) || c == '_' || c == '$') {
                int next = wordEnd(text, i, end);
                int after = next;
                while (after < end && Character.isWhitespace(text.charAt(after))) after++;
                byte id;
                if (next - i <= 32 && MODIFIERS.contains(text.substring(i, next))) id = Token.KEYWORD2;
                else if (after < end && text.charAt(after) == '(') id = Token.FUNCTION;
                else if (first && !(after < end && (text.charAt(after) == '=' || text.charAt(after) == ':'))) id = Token.KEYWORD1;
                else id = Token.LABEL;
                add(spans, i, next, id, colors);
                i = next;
                first = false;
                continue;
            }
            if ("{}[](),:=;".indexOf(c) >= 0) {
                if (c == '(') inSignature = true;
                else if (c == ')') inSignature = false;
                add(spans, i, i + 1, Token.OPERATOR, colors);
            }
            i++;
            // Leading punctuation (for example an annotation's '{') is not
            // an opcode and must not hide the following descriptors.
        }
        return true;
    }

    private static void add(List<SyntaxSnapshot.Span> spans, int start, int end, byte id,
                            SyntaxSnapshot.Color colors) {
        if (end > start) spans.add(new SyntaxSnapshot.Span(start, end,
                colors.color(new Token(id, start, end - start, null))));
    }

    private static int quotedEnd(String text, int start, int end, char quote) {
        int i = start + 1;
        while (i < end) {
            char c = text.charAt(i);
            if (c == '\\') i += Math.min(2, end - i);
            else if (c == quote) return i + 1;
            else i++;
        }
        return end;
    }

    private static int wordEnd(String text, int start, int end) {
        int i = start;
        while (i < end && nameChar(text.charAt(i))) i++;
        return i;
    }

    private static int numberEnd(String text, int start, int end) {
        int i = start;
        while (i < end) {
            char c = text.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_' || c == '.' || c == '+' || c == '-')) break;
            i++;
        }
        return i;
    }

    private static int descriptorEnd(String text, int start, int end) {
        int i = start + 1;
        while (i < end && descriptorChar(text.charAt(i))) i++;
        return i > start + 1 && i < end && text.charAt(i) == ';' ? i + 1 : start;
    }

    private static boolean boundary(String text, int start, int index) {
        return index == start || Character.isWhitespace(text.charAt(index - 1))
                || "{[(,=;:)]>".indexOf(text.charAt(index - 1)) >= 0;
    }

    private static boolean typeBoundary(String text, int start, int end, int index, boolean followsType, boolean inSignature) {
        if (!followsType && !boundary(text, start, index)) return false;
        if (index + 1 == end) return true;
        char next = text.charAt(index + 1);
        return Character.isWhitespace(next) || "[]();{},:".indexOf(next) >= 0
                || (inSignature && (next == 'L' || isType(next)));
    }

    private static boolean descriptorBoundary(String text, int start, int index) {
        return boundary(text, start, index) || (index > start && isType(text.charAt(index - 1)));
    }

    private static boolean descriptorChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '/' || c == '$' || c == '-';
    }

    private static boolean nameChar(char c) {
        return descriptorChar(c) || c == '.';
    }

    private static boolean isType(char c) {
        return "ZBSCIJFDV".indexOf(c) >= 0;
    }
}
