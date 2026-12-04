package com.gmail.heagoo.apkeditor;

import java.util.Locale;
import java.util.Comparator;
import java.text.Collator;

/** Human-readable names for Android string-resource qualifiers such as {@code -af} or {@code -zh-rCN}. */
public final class ResourceLocales {
    private static final Locale DISPLAY_LOCALE = Locale.forLanguageTag("ru");

    private ResourceLocales() {
    }

    public static String folder(String qualifier) {
        return "res/values" + (qualifier == null ? "" : qualifier);
    }

    public static String label(String qualifier) {
        if (qualifier == null || qualifier.isEmpty()) return "По умолчанию";
        if (languageTag(qualifier).isEmpty()) return "Конфигурация " + qualifier;
        return label(qualifier, DISPLAY_LOCALE);
    }

    /** Display a resource locale in the interface language; default resources need a separate label. */
    public static String label(String qualifier, Locale displayLocale) {
        if (displayLocale == null) displayLocale = Locale.getDefault();
        if (qualifier == null || qualifier.isEmpty()) return "";
        String tag = languageTag(qualifier);
        if (tag.isEmpty()) {
            return qualifier;
        }
        Locale locale = Locale.forLanguageTag(tag);
        String name = locale.getDisplayName(displayLocale);
        if (name == null || name.isEmpty() || name.equalsIgnoreCase(tag)) {
            name = tag;
        } else {
            name = name.substring(0, 1).toUpperCase(displayLocale) + name.substring(1);
        }
        return name + " (" + qualifier + ")";
    }

    public static String choice(String qualifier) {
        return label(qualifier) + "\n" + folder(qualifier);
    }

    public static String sortKey(String qualifier) {
        if (qualifier == null || qualifier.isEmpty()) {
            return "";
        }
        return label(qualifier).toLowerCase(Locale.ROOT) + "\u0000" + qualifier;
    }

    /** Sort default resources first, then displayed names using the interface locale. */
    public static Comparator<String> comparator(Locale displayLocale) {
        final Locale locale = displayLocale == null ? Locale.getDefault() : displayLocale;
        final Collator collator = Collator.getInstance(locale);
        return (left, right) -> {
            if (left == null || left.isEmpty()) return right == null || right.isEmpty() ? 0 : -1;
            if (right == null || right.isEmpty()) return 1;
            int compared = collator.compare(label(left, locale), label(right, locale));
            return compared != 0 ? compared : left.compareTo(right);
        };
    }

    private static String languageTag(String qualifier) {
        String value = qualifier.startsWith("-") ? qualifier.substring(1) : qualifier;
        if (value.startsWith("b+")) {
            return value.substring(2).replace('+', '-');
        }
        String[] parts = value.split("-");
        if (parts.length == 0 || !parts[0].matches("[A-Za-z]{2,3}")) {
            return "";
        }
        StringBuilder tag = new StringBuilder(parts[0].toLowerCase(Locale.ROOT));
        for (int i = 1; i < parts.length; i++) {
            String part = parts[i];
            if (part.matches("r[A-Za-z]{2}|r[A-Za-z]{3}")) {
                tag.append('-').append(part.substring(1).toUpperCase(Locale.ROOT));
            } else if (part.matches("[A-Za-z]{4}")) {
                tag.append('-').append(part.substring(0, 1).toUpperCase(Locale.ROOT))
                        .append(part.substring(1).toLowerCase(Locale.ROOT));
            } else if (part.matches("[A-Za-z]{2,3}|[A-Za-z0-9]{5,8}")) {
                tag.append('-').append(part);
            } else {
                break;
            }
        }
        return tag.toString();
    }
}
