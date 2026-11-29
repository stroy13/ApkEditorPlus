package com.gmail.heagoo.common;

import static org.junit.Assert.*;
import org.junit.Test;

public class ErrorReportingTest {
    @Test public void formatterIncludesCausesAndSuppressedExceptions() {
        Exception root = new IllegalArgumentException("first");
        Exception error = new IllegalStateException("second", root);
        error.addSuppressed(new java.io.IOException("cleanup"));
        String log = ErrorLogFormatter.format("opening file", error);
        assertTrue(log.contains("opening file"));
        assertTrue(log.contains("IllegalStateException: second"));
        assertTrue(log.contains("Caused by: java.lang.IllegalArgumentException: first"));
        assertTrue(log.contains("Suppressed: java.io.IOException: cleanup"));
    }

    @Test public void longLogsAreBoundedAndMarked() {
        String log = ErrorLogFormatter.limit("x".repeat(ErrorLogFormatter.MAX_CHARS + 100));
        assertEquals(ErrorLogFormatter.MAX_CHARS, log.length());
        assertTrue(log.endsWith("[log truncated]"));
        String formatted = ErrorLogFormatter.format(null,
                new IllegalStateException("x".repeat(ErrorLogFormatter.MAX_CHARS + 100)));
        assertEquals(ErrorLogFormatter.MAX_CHARS, formatted.length());
        assertTrue(formatted.endsWith("[log truncated]"));
    }

    @Test public void queueRemainsBoundedAndRestoresVisibleReportFirst() {
        ErrorLogQueue queue = new ErrorLogQueue(2);
        queue.add("first");
        queue.add("second");
        queue.add("omitted");
        assertEquals("first", queue.poll());
        queue.add("third");
        queue.restore("first");
        assertEquals(2, queue.takeOmitted());
        assertEquals("first", queue.poll());
        assertEquals("second", queue.poll());
        assertNull(queue.poll());
        assertEquals(0, queue.takeOmitted());
    }
}
