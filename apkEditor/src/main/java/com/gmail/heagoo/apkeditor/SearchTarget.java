package com.gmail.heagoo.apkeditor;

import java.util.List;
import java.util.regex.Pattern;

/** Resolves a search result without duplicating the potentially large editor buffer. */
final class SearchTarget {
    private SearchTarget() { }

    private static Pattern pattern(String keyword, boolean caseSensitive) {
        if (keyword == null || keyword.isEmpty() || keyword.indexOf('\n') >= 0) return null;
        int flags = Pattern.LITERAL;
        if (!caseSensitive) flags |= Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        return Pattern.compile(keyword, flags);
    }

    static int firstLine(CharSequence text, String keyword, boolean caseSensitive) {
        Pattern pattern = pattern(keyword, caseSensitive);
        if (text == null || pattern == null) return -1;
        java.util.regex.Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) return -1;
        int line = 1;
        for (int i = 0; i < matcher.start(); i++) if (text.charAt(i) == '\n') line++;
        return line;
    }

    static int firstLine(List<String> lines, String keyword, boolean caseSensitive) {
        Pattern pattern = pattern(keyword, caseSensitive);
        if (lines == null || pattern == null) return -1;
        java.util.regex.Matcher matcher = pattern.matcher("");
        for (int i = 0; i < lines.size(); i++) {
            if (matcher.reset(lines.get(i)).find()) return i + 1;
        }
        return -1;
    }
}
