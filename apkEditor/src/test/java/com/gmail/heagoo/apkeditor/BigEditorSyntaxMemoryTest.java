package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.*;
import com.gmail.heagoo.neweditor.ParserRuleSet;
import com.gmail.heagoo.neweditor.SyntaxSnapshot;
import com.gmail.heagoo.neweditor.TokenMarker;
import com.gmail.heagoo.neweditor.XmlSyntaxParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.xml.parsers.SAXParserFactory;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

public class BigEditorSyntaxMemoryTest {
    private TokenMarker marker() {
        TokenMarker result = new TokenMarker();
        result.addRuleSet(new ParserRuleSet("test", "MAIN"));
        return result;
    }

    @Test(timeout = 3000)
    public void tokenizerAdvancesAfterUnmatchedTextAndWhitespace() {
        String text = "ordinary text\n    another line";
        SyntaxSnapshot snapshot = SyntaxSnapshot.parse(text, marker(), token -> 0, () -> false, 64);
        assertNotNull(snapshot);
        assertEquals(2, snapshot.lines.size());
        assertEquals(text.length(), snapshot.length);
    }

    @Test(timeout = 5000)
    public void realXmlModeHighlightsManyStringLinesWithoutStalling() throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        assertNotNull(root);
        XmlSyntaxParser handler = new XmlSyntaxParser();
        javax.xml.parsers.SAXParser parser = SAXParserFactory.newInstance().newSAXParser();
        parser.parse(root.resolve("apkEditorPlus/src/main/assets/syntax/xml.xml").toFile(), handler);
        TokenMarker marker = handler.getTokenMarker();
        String line = "    <string name=\"hello\">Hello world</string>";
        for (int i = 0; i < 5000; i++) {
            SyntaxSnapshot snapshot = SyntaxSnapshot.parse(line, marker, token -> token.id,
                    () -> false, BigEditorSyntaxPolicy.MAX_TOKENS_PER_LINE);
            assertNotNull(snapshot);
            assertFalse("XML tags should still be highlighted", snapshot.lines.get(0).spans.isEmpty());
            if (i == 0) {
                boolean tag = false, attribute = false, value = false;
                for (SyntaxSnapshot.Span span : snapshot.lines.get(0).spans) {
                    tag |= span.color == 17 && line.substring(span.start, span.end).contains("string");
                    attribute |= span.color == 12 && line.substring(span.start, span.end).equals("name");
                    value |= span.color == 13 && line.substring(span.start, span.end).contains("hello");
                }
                assertTrue("tag, attribute and value need distinct token colors", tag && attribute && value);
            }
        }
    }

    @Test(timeout = 3000)
    public void tokenBudgetAbortsAndReleasesRetainedBuffers() throws Exception {
        TokenMarker marker = marker();
        assertThrows(IllegalStateException.class, () ->
                SyntaxSnapshot.parse(" ".repeat(4096), marker, token -> 0, () -> false, 100));
        for (String fieldName : new String[]{"line", "tokenHandler"}) {
            Field field = TokenMarker.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            assertNull(fieldName, field.get(marker));
        }
        assertNotNull(SyntaxSnapshot.parse("ok", marker, token -> 0, () -> false, 100));
    }

    @Test public void exceptionallyLongLineStaysPlainWithoutChangingItsContent() {
        String normal = "x".repeat(BigEditorSyntaxPolicy.MAX_LINE_CHARS);
        String longLine = normal + "x";
        assertTrue(BigEditorSyntaxPolicy.shouldHighlight(normal));
        assertFalse(BigEditorSyntaxPolicy.shouldHighlight(longLine));
        assertEquals(BigEditorSyntaxPolicy.MAX_LINE_CHARS + 1, longLine.length());
    }

    @Test(timeout = 5000)
    public void queueIsBoundedAndPrefersTheLatestRequests() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch unblock = new CountDownLatch(1);
        List<Integer> executed = java.util.Collections.synchronizedList(new ArrayList<>());
        List<Integer> discarded = new ArrayList<>();
        SyntaxTaskQueue queue = new SyntaxTaskQueue(3, Thread::new);
        try {
            queue.execute(() -> {
                started.countDown();
                try { unblock.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
            assertTrue(started.await(2, TimeUnit.SECONDS));
            class Task implements Runnable {
                final int id;
                Task(int id) { this.id = id; }
                public void run() { executed.add(id); }
            }
            for (int i = 0; i < 100; i++) {
                queue.executeLatest(new Task(i), r -> discarded.add(((Task) r).id));
                assertTrue(queue.getQueue().size() <= 3);
            }
            assertEquals(97, discarded.size());
            unblock.countDown();
            queue.shutdown();
            assertTrue(queue.awaitTermination(2, TimeUnit.SECONDS));
            assertEquals(java.util.Arrays.asList(97, 98, 99), executed);
        } finally {
            unblock.countDown();
            queue.shutdownNow();
        }
    }
}
