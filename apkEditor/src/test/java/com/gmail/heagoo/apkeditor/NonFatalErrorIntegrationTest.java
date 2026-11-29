package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

public class NonFatalErrorIntegrationTest {
    private static String source(String path) throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        return new String(Files.readAllBytes(root.resolve(path)), StandardCharsets.UTF_8);
    }

    @Test public void reporterIsInstalledAndRespectsLifecycleAndClipboard() throws Exception {
        String app = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkEditorApplication.java");
        assertTrue(app.contains("NonFatalErrorReporter.install(this)"));
        String reporter = source("_AndroidCommon/src/main/java/com/gmail/heagoo/common/NonFatalErrorReporter.java");
        assertTrue(reporter.contains("registerActivityLifecycleCallbacks"));
        assertTrue(reporter.contains("onActivityResumed(Activity activity)"));
        assertTrue(reporter.contains("onActivityPaused(Activity activity)"));
        assertTrue(reporter.contains("queue.restore(log)"));
        assertTrue(reporter.contains("ClipboardUtil.copyToClipboard(activity, log)"));
        assertTrue(reporter.contains("text.setTextIsSelectable(true)"));
        assertFalse(reporter.contains("setDefaultUncaughtExceptionHandler"));
    }

    @Test public void operationalFailuresAreForwarded() throws Exception {
        for (String path : new String[] {
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ProcessingDialog.java",
                "_AndroidCommon/src/main/java/com/gmail/heagoo/common/ProcessingDialog.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigActivity.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditNormalActivity.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/SearchTextDialog.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkInfoActivity.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkComposeService.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/AxmlEditActivity.java"}) {
            assertTrue(path, source(path).contains("NonFatalErrorReporter.report"));
        }
    }
}
