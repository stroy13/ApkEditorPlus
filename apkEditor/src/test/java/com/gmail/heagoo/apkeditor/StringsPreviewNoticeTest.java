package com.gmail.heagoo.apkeditor;

import org.junit.Test;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static org.junit.Assert.*;

public class StringsPreviewNoticeTest {
    private Path root() {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        assertNotNull(root);
        return root;
    }

    private String read(String relative) throws Exception {
        return new String(Files.readAllBytes(root().resolve(relative)), StandardCharsets.UTF_8);
    }

    @Test public void previewNoticeUsesTwoShortLinesAndIsStillShown() throws Exception {
        for (String language : new String[]{"values", "values-ru"}) {
            String xml = read("apkEditor/src/main/res/" + language + "/strings.xml");
            Matcher match = Pattern.compile("<string name=\"lab_strings_preview\">([^<]+)</string>").matcher(xml);
            assertTrue(language, match.find());
            String[] lines = match.group(1).split("\\\\n", -1);
            assertEquals(language, 2, lines.length);
            for (String line : lines) assertTrue(language, line.length() <= 18);
        }
        String source = read("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkInfoActivity.java");
        int start = source.indexOf("void m70x99392872()");
        int end = source.indexOf("public void resourceDecoded(", start);
        assertTrue(start >= 0 && end > start);
        String method = source.substring(start, end);
        assertTrue(method.contains("Toast.makeText"));
        assertTrue(method.contains("R.string.lab_strings_preview"));
        assertTrue(method.contains("Toast.LENGTH_LONG"));
    }
}
