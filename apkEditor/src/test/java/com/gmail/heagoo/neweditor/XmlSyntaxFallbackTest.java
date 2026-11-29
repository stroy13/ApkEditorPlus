package com.gmail.heagoo.neweditor;

import static org.junit.Assert.*;
import java.util.List;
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
        assertSpan(snapshot, 0, line, "&amp;", Token.LITERAL2);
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

    @Test public void longLinesAreBoundedAndCancellationIsRespected() {
        String text = "<tag " + "a=\"x\" ".repeat(5000) + ">";
        SyntaxSnapshot snapshot = parse(text);
        assertTrue(snapshot.lines.get(0).spans.size() <= 2048);
        assertNull(XmlSyntaxFallback.parse(text, token -> token.id, () -> true));
    }
}
