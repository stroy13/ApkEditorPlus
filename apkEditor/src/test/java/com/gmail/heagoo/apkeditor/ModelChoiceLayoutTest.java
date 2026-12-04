package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/** Both model dialogs use the same spaced, recyclable row adapter. */
public class ModelChoiceLayoutTest {
    @Test public void modelRowsHaveSpacingOutsideTheCardAndKeepTheirActions() throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        assertTrue(root != null);
        String code = new String(Files.readAllBytes(root.resolve(
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/SettingActivity.java")), StandardCharsets.UTF_8);
        assertTrue(code.contains("cardChoices(getString(R.string.ai_models), labels"));
        assertTrue(code.contains("cardChoices(getString(R.string.ai_select_model), names"));
        assertTrue(code.contains("container.setPadding(horizontalGap, verticalGap, horizontalGap, verticalGap)"));
        assertTrue(code.contains("row.setBackgroundResource(card.resourceId)"));
        assertTrue(code.contains("container.addView(row"));
        assertTrue(code.contains("return container;"));
        assertTrue(code.contains(".setAdapter(adapter, listener)"));
        assertTrue(code.contains("models[which].getName()"));
    }
}
