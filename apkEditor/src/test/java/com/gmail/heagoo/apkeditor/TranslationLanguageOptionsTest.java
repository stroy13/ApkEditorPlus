package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.*;

import com.gmail.heagoo.apkeditor.translate.PossibleLanguages;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class TranslationLanguageOptionsTest {
    @Test public void targetNamesAndCodesStayPairedWhenSorted() {
        Locale ru = Locale.forLanguageTag("ru");
        String[] codes = PossibleLanguages.codes.clone();
        String[] names = PossibleLanguages.languages.clone();
        List<TranslationLanguageOptions.Option> options = TranslationLanguageOptions.sorted(codes, names, ru);
        assertEquals(codes.length, options.size());
        Map<String, String> labels = new HashMap<>();
        for (TranslationLanguageOptions.Option option : options) labels.put(option.code, option.name);
        assertEquals(codes.length, labels.size());
        assertEquals("Русский", labels.get("-ru"));
        assertEquals("Английский", labels.get("-en"));
        assertEquals("Французский", labels.get("-fr"));
        assertTrue(labels.get("-zh-rCN"), labels.get("-zh-rCN").startsWith("Китайский"));
        assertTrue(labels.get("-zh-rTW"), labels.get("-zh-rTW").startsWith("Китайский"));
        assertNotEquals(labels.get("-zh-rCN"), labels.get("-zh-rTW"));
        assertTrue(labels.get("-tl"), labels.get("-tl").startsWith("Филиппин"));
        for (int i = 0; i < codes.length; i++) {
            assertTrue(labels.containsKey(codes[i]));
            assertEquals(TranslationLanguageOptions.displayName(codes[i], names[i], ru), labels.get(codes[i]));
        }
        assertArrayEquals(PossibleLanguages.codes, codes);
        assertArrayEquals(PossibleLanguages.languages, names);
        assertTrue(index(options, "-en") < index(options, "-ru"));
        assertTrue(index(options, "-ru") < index(options, "-fr"));
    }

    @Test public void defaultSelectionKeepsOriginalCodeAfterSorting() {
        assertEquals("-ru", TranslationLanguageOptions.preferredCode(PossibleLanguages.codes, Locale.forLanguageTag("ru")));
        assertEquals("-zh-rCN", TranslationLanguageOptions.preferredCode(PossibleLanguages.codes, Locale.CHINESE));
        List<TranslationLanguageOptions.Option> sorted = TranslationLanguageOptions.sorted(
                PossibleLanguages.codes, PossibleLanguages.languages, Locale.forLanguageTag("ru"));
        assertEquals("-zh-rCN", sorted.get(index(sorted, "-zh-rCN")).code);
    }

    @Test public void dialogPassesSelectedCodeNotLocalizedName() throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        assertNotNull(root);
        String dialog = new String(Files.readAllBytes(root.resolve(
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/LanguageSelectDialog.java")), StandardCharsets.UTF_8);
        assertTrue(dialog.contains("TranslationLanguageOptions.sorted(this.codes, this.languages, locale)"));
        assertTrue(dialog.contains("this.codes[i] = options.get(i).code"));
        assertTrue(dialog.contains("this.languages[i] = options.get(i).name"));
        assertTrue(dialog.contains("this.codeEt.setText(this.codes[position])"));
        assertTrue(dialog.contains("translateLanguage(strCode)"));
    }

    @Test public void otherInterfaceLanguagesAndUnknownCodesHaveSafeLabels() {
        assertEquals("Russian", TranslationLanguageOptions.displayName("-ru", "fallback", Locale.ENGLISH));
        assertEquals("Custom", TranslationLanguageOptions.displayName("-not-a-locale", "Custom", Locale.ENGLISH));
        assertEquals("Custom", TranslationLanguageOptions.displayName("-zz", "Custom", Locale.ENGLISH));
    }

    private static int index(List<TranslationLanguageOptions.Option> list, String code) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).code.equals(code)) return i;
        throw new AssertionError("Missing " + code);
    }
}
