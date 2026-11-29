package com.gmail.heagoo.neweditor;

import static org.junit.Assert.*;
import org.junit.Test;

public class XmlSyntaxFallbackTest {
    private static SyntaxSnapshot parse(String text) {
        return XmlSyntaxFallback.parse(text, token -> token.id, () -> false);
    }

    private static void assertSpan(SyntaxSnapshot result, int line, String text, String part, int type) {
        int offset = text.indexOf(part, result.lines.get(line).start);
        assertTrue("missing text " + part, offset >= 0);
        for (SyntaxSnapshot.Span span : result.lines.get(line).spans) {
            if (span.start <= offset && span.end >= offset + part.length() && span.color == type) return;
        }
        fail("missing color " + type + " for " + part);
    }

    @Test public void xmlTagsAttributesValuesAndEntitiesGetDistinctColors() {
        String line = "    <string name=\"telegram_group\">Hello &amp; world</string>";
        SyntaxSnapshot snapshot = parse(line);
        assertEquals(1, snapshot.lines.size());
        assertSpan(snapshot, 0, line, "string", Token.MARKUP);
        assertSpan(snapshot, 0, line, "name", Token.LABEL);
        assertSpan(snapshot, 0, line, "\"telegram_group\"", Token.LITERAL1);
        assertSpan(snapshot, 0, line, "Hello ", Token.LITERAL1);
        assertSpan(snapshot, 0, line, "&amp;", Token.LITERAL2);
        assertSpan(snapshot, 0, line, " world", Token.LITERAL1);
    }

    @Test public void multilineCommentsAndAttributesMaintainState() {
        String text = "<!-- begin\ncomment -->\n<tag name=\"multi\nline\">value</tag>\n";
        SyntaxSnapshot snapshot = parse(text);
        assertEquals(5, snapshot.lines.size());
        assertSpan(snapshot, 0, text, "<!-- begin", Token.COMMENT1);
        assertSpan(snapshot, 1, text, "comment -->", Token.COMMENT1);
        assertSpan(snapshot, 2, text, "name", Token.LABEL);
        assertSpan(snapshot, 2, text, "\"multi", Token.LITERAL1);
        assertSpan(snapshot, 3, text, "line\"", Token.LITERAL1);
        assertTrue(snapshot.lines.get(4).spans.isEmpty());
    }

    @Test public void androidStringValuesAndContinuationRowsAreColored() {
        String first = "<string name=\"uploads_agreement\">1. Khi sử dụng dịch vụ";
        String continuation = "2. Khi sử dụng Dịch vụ, Người dùng cam kết";
        String last = "pháp lý khác của cư dân sử dụng Nội dung này.</string>";
        assertSpan(parse(first), 0, first, "1. Khi sử dụng dịch vụ", Token.LITERAL1);
        assertSpan(parse(continuation), 0, continuation, continuation, Token.LITERAL1);
        assertSpan(parse(last), 0, last, "pháp lý khác của cư dân sử dụng Nội dung này.", Token.LITERAL1);
        assertSpan(parse(last), 0, last, "string", Token.MARKUP);
    }

    @Test public void formattedValuesHaveSeparateSpansWithoutLosingPlainText() {
        String line = "<string name=\"x\">Hello %1$s, %02d%% &amp; \\n end 100% &bad</string>";
        SyntaxSnapshot snapshot = parse(line);
        assertSpan(snapshot, 0, line, "Hello ", Token.LITERAL1);
        assertSpan(snapshot, 0, line, "%1$s", Token.LITERAL2);
        assertSpan(snapshot, 0, line, "%02d", Token.LITERAL2);
        assertSpan(snapshot, 0, line, "%%", Token.LITERAL2);
        assertSpan(snapshot, 0, line, "&amp;", Token.LITERAL2);
        assertSpan(snapshot, 0, line, "\\n", Token.LITERAL2);
        assertSpan(snapshot, 0, line, " end 100% &bad", Token.LITERAL1);
    }

    @Test public void indentationDoesNotCreateValueSpans() {
        SyntaxSnapshot snapshot = parse("   <tag>  </tag>  ");
        for (SyntaxSnapshot.Span span : snapshot.lines.get(0).spans) {
            assertNotEquals(Token.LITERAL1, span.color);
        }
    }

    @Test public void longLinesAreBoundedAndCancellationIsRespected() {
        String text = "<tag " + "a=\"x\" ".repeat(5000) + ">";
        SyntaxSnapshot snapshot = parse(text);
        assertTrue(snapshot.lines.get(0).spans.size() <= 2048);
        assertNull(XmlSyntaxFallback.parse(text, token -> token.id, () -> true));
    }
}
