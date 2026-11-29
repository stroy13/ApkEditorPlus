package com.gmail.heagoo.apkeditor;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Display-only labels for translation targets; codes remain unchanged for the engines. */
final class TranslationLanguageOptions {
    static final class Option {
        final String code;
        final String name;
        Option(String code, String name) {
            this.code = code;
            this.name = name;
        }
    }

    private TranslationLanguageOptions() {}

    static String displayName(String code, String fallback, Locale displayLocale) {
        Locale locale = displayLocale == null ? Locale.getDefault() : displayLocale;
        String tag;
        if ("-zh-rCN".equals(code)) tag = "zh-Hans";
        else if ("-zh-rTW".equals(code)) tag = "zh-Hant";
        else if ("-tl".equals(code)) tag = "fil";
        else if (code != null && code.matches("-[a-z]{2,3}(?:-r[A-Z]{2})?"))
            tag = code.substring(1).replace("-r", "-");
        else return fallback;
        String name = Locale.forLanguageTag(tag).getDisplayName(locale);
        if (name == null || name.isEmpty() || name.equalsIgnoreCase(tag)) return fallback;
        return name.substring(0, 1).toUpperCase(locale) + name.substring(1);
    }

    /** Retain the original first language match when sorting changes display order. */
    static String preferredCode(String[] codes, Locale locale) {
        String prefix = "-" + locale.getLanguage();
        for (String code : codes) if (code.startsWith(prefix)) return code;
        return null;
    }

    static List<Option> sorted(String[] codes, String[] names, Locale displayLocale) {
        if (codes.length != names.length) throw new IllegalArgumentException("Language codes and names must correspond");
        List<Option> options = new ArrayList<>(codes.length);
        for (int i = 0; i < codes.length; i++) {
            options.add(new Option(codes[i], displayName(codes[i], names[i], displayLocale)));
        }
        Collator collator = Collator.getInstance(displayLocale == null ? Locale.getDefault() : displayLocale);
        options.sort((a, b) -> {
            int result = collator.compare(a.name, b.name);
            return result != 0 ? result : a.code.compareTo(b.code);
        });
        return options;
    }
}
