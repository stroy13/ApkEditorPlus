package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import org.junit.Test;

public class ResourceLocalesTest {
    @Test
    public void showsDefaultAndNamedLocalesWithFolder() {
        assertEquals("По умолчанию", ResourceLocales.label(""));
        assertEquals("res/values", ResourceLocales.folder(""));
        assertEquals("res/values-af", ResourceLocales.folder("-af"));
        String af = ResourceLocales.label("-af");
        assertTrue(af, af.contains("Африкаанс") || af.contains("Afrikaans"));
        assertTrue(af.contains("(-af)"));
        assertTrue(ResourceLocales.choice("-zh-rCN").contains("res/values-zh-rCN"));
        assertTrue(ResourceLocales.label("-b+en+US").contains("(-b+en+US)"));
    }

    @Test
    public void sourceNamesFollowInterfaceLanguageAndKeepQualifiers() {
        Locale ru = Locale.forLanguageTag("ru");
        assertEquals("Английский (-en)", ResourceLocales.label("-en", ru));
        assertEquals("Французский (-fr)", ResourceLocales.label("-fr", ru));
        assertTrue(ResourceLocales.label("-en-rGB", ru).startsWith("Английский"));
        assertTrue(ResourceLocales.label("-en-rGB", ru).contains("(-en-rGB)"));
        assertTrue(ResourceLocales.label("-en-rXC", ru).contains("(-en-rXC)"));
        assertTrue(ResourceLocales.label("-b+en+US", ru).contains("(-b+en+US)"));
        assertTrue(ResourceLocales.label("-zz", ru).contains("(-zz)"));
        assertEquals("-night", ResourceLocales.label("-night", ru));
        assertEquals("English (-en)", ResourceLocales.label("-en", Locale.ENGLISH));
        assertEquals("French (-fr)", ResourceLocales.label("-fr", Locale.ENGLISH));
    }

    @Test
    public void sourceNamesAreSortedInInterfaceLanguageWithDefaultFirst() {
        ArrayList<String> configs = new ArrayList<>(Arrays.asList("-es", "-fr", "-en", "", "-az", "-de"));
        configs.sort(ResourceLocales.comparator(Locale.forLanguageTag("ru")));
        assertEquals(Arrays.asList("", "-az", "-en", "-es", "-de", "-fr"), configs);
        configs.sort(ResourceLocales.comparator(Locale.ENGLISH));
        assertEquals(Arrays.asList("", "-az", "-en", "-fr", "-de", "-es"), configs);
    }

    @Test
    public void translationPickerKeepsRealQualifierAndUsesAppLocale() throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        assertTrue(root != null);
        String activity = new String(Files.readAllBytes(root.resolve(
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkInfoActivity.java")), StandardCharsets.UTF_8);
        assertTrue(activity.contains("configs.sort(ResourceLocales.comparator(getResources().getConfiguration().getLocales().get(0)))"));
        assertTrue(activity.contains("ResourceLocales.label(qualifier, getResources().getConfiguration().getLocales().get(0))"));
        assertTrue(activity.contains("localTranslationSource = configs.get(which)"));
        assertTrue(activity.contains("localSourceName(config) + \"\\n\" + ResourceLocales.folder(config)"));
        assertTrue(activity.contains("return getString(R.string.ai_default_source)"));
    }

    @Test
    public void unknownQualifiersRemainVisible() {
        assertTrue(ResourceLocales.label("-zz").contains("(-zz)"));
        assertEquals("", ResourceLocales.sortKey(""));
    }
}
