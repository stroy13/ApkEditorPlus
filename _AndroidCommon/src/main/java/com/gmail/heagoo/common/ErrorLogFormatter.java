package com.gmail.heagoo.common;

import java.io.PrintWriter;
import java.io.Writer;

final class ErrorLogFormatter {
    static final int MAX_CHARS = 128 * 1024;
    private static final String TRUNCATED = "\n... [log truncated]";

    private ErrorLogFormatter() { }

    static String format(String operation, Throwable error) {
        BoundedWriter writer = new BoundedWriter();
        PrintWriter printer = new PrintWriter(writer);
        if (operation != null && !operation.isEmpty()) printer.println(operation);
        if (error != null) error.printStackTrace(printer);
        printer.flush();
        return writer.result();
    }

    static String limit(String log) {
        if (log.length() <= MAX_CHARS) return log;
        return log.substring(0, MAX_CHARS - TRUNCATED.length()) + TRUNCATED;
    }

    private static final class BoundedWriter extends Writer {
        private final StringBuilder buffer = new StringBuilder();
        private boolean truncated;

        @Override public void write(char[] chars, int offset, int length) {
            int remaining = MAX_CHARS - buffer.length();
            if (length > remaining) truncated = true;
            if (remaining > 0) buffer.append(chars, offset, Math.min(length, remaining));
        }
        @Override public void write(String text, int offset, int length) {
            int remaining = MAX_CHARS - buffer.length();
            if (length > remaining) truncated = true;
            if (remaining > 0) buffer.append(text, offset, offset + Math.min(length, remaining));
        }
        @Override public void write(int character) {
            if (buffer.length() < MAX_CHARS) buffer.append((char) character);
            else truncated = true;
        }
        @Override public void flush() { }
        @Override public void close() { }

        String result() {
            if (!truncated) return buffer.toString();
            return buffer.substring(0, MAX_CHARS - TRUNCATED.length()) + TRUNCATED;
        }
    }
}
