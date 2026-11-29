package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class SearchTargetTest {
    @Test public void findsFirstMatchWithCorrectOneBasedLineAndCase() {
        String text = "header\nno match\n<string name=\"Telegram_group\">hi</string>\ntelegram";
        assertEquals(3, SearchTarget.firstLine(text, "telegram", false));
        assertEquals(4, SearchTarget.firstLine(text, "telegram", true));
        assertEquals(3, SearchTarget.firstLine(Arrays.asList(text.split("\\n")), "telegram", false));
        assertEquals(4, SearchTarget.firstLine(Arrays.asList(text.split("\\n")), "telegram", true));
    }

    @Test public void usesLiteralSearchAndHandlesNoMatches() {
        assertEquals(2, SearchTarget.firstLine("x\na.b\naxb", "a.b", true));
        assertEquals(2, SearchTarget.firstLine(Arrays.asList("axb", "a.b"), "a.b", true));
        assertEquals(-1, SearchTarget.firstLine("text", "", false));
        assertEquals(-1, SearchTarget.firstLine("text", null, false));
        assertEquals(-1, SearchTarget.firstLine("abc", "abc\ndef", true));
        assertEquals(-1, SearchTarget.firstLine(Collections.singletonList("abc"), "other", true));
    }

    @Test public void unicodeCaseSearchAndEndOfFileWork() {
        assertEquals(3, SearchTarget.firstLine("one\n\nПрИвЕт", "привет", false));
        assertEquals(3, SearchTarget.firstLine(Arrays.asList("one", "", "ПрИвЕт"), "привет", false));
        assertEquals(1, SearchTarget.firstLine("Telegram", "Telegram", true));
    }
}
