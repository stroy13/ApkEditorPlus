package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

public class AutoCompleteLayoutTest {
    @Test
    public void textAppearanceUsesAnAndroidFrameworkAttributeInBothLayouts() throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        assertNotNull(root);
        for (String module : new String[]{"apkEditor", "apkEditorPlus"}) {
            String xml = new String(Files.readAllBytes(root.resolve(
                    module + "/src/main/res/layout/item_autocomplete.xml")),
                    StandardCharsets.UTF_8);
            assertTrue(xml.contains("?android:attr/textAppearanceMedium"));
            assertFalse(xml.contains("?android:textAppearanceMedium"));
        }
    }
}
