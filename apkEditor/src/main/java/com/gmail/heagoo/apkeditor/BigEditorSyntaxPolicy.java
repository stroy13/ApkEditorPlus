package com.gmail.heagoo.apkeditor;

/** Budgets for optional highlighting, not limits on editable content. */
final class BigEditorSyntaxPolicy {
    static final int MAX_LINE_CHARS = 8192;
    static final int MAX_TOKENS_PER_LINE = 2048;
    static final int MAX_PENDING = 32;
    static final int MAX_CACHED_LINES = 32;

    private BigEditorSyntaxPolicy() { }

    static boolean shouldHighlight(String line) {
        return line != null && line.length() <= MAX_LINE_CHARS;
    }
}
