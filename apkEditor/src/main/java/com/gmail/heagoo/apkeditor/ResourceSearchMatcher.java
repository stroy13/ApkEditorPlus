package com.gmail.heagoo.apkeditor;

/** Literal substring matching shared by resource filename and content searches. */
final class ResourceSearchMatcher {
    private final String keyword;
    private final String lowerCaseKeyword;
    private final boolean caseSensitive;

    ResourceSearchMatcher(String keyword, boolean caseSensitive) {
        this.keyword = keyword;
        this.caseSensitive = caseSensitive;
        this.lowerCaseKeyword = caseSensitive ? null : keyword.toLowerCase();
    }

    boolean matches(String text) {
        return caseSensitive ? text.contains(keyword) : text.toLowerCase().contains(lowerCaseKeyword);
    }
}
