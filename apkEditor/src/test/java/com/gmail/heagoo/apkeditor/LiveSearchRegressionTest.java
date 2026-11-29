package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/**
 * Source/resource regression checks for the live-search entry points.
 *
 * These checks intentionally avoid an Android device or an instrumented
 * activity: they catch the easy-to-miss wiring regressions in the same fast
 * unit-test gate that validates the resource overlays.
 */
public class LiveSearchRegressionTest {
    private static Path repositoryRoot() {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        return root;
    }

    private static String source(String relativePath) throws Exception {
        return new String(Files.readAllBytes(repositoryRoot().resolve(relativePath)),
                StandardCharsets.UTF_8);
    }

    @Test
    public void apkInfoSearchFieldsTriggerWithoutButtons() throws Exception {
        String activity = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkInfoActivity.java");
        assertTrue(activity.contains("findViewById(R.id.keyword_edit)"));
        assertTrue(activity.contains("findViewById(R.id.et_res_keyword)"));
        assertTrue(activity.contains("findViewById(R.id.mf_keyword)"));
        assertTrue(activity.contains("addTextChangedListener(new TextWatcher()"));
        assertTrue(activity.contains("startResourceSearch(keyword, false)"));
        assertTrue(activity.contains("searchManifestKeyword(keyword, false, false)"));

        String extended = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkInfoExActivity.java");
        assertTrue(extended.contains("input.addTextChangedListener(new TextWatcher()"));
        assertTrue(extended.contains("doSearchInSelectedItems"));
    }

    @Test
    public void recursiveAndEditorSearchesAreLiveAndGenerationSafe() throws Exception {
        String fileList = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/FileListActivity.java");
        assertTrue(fileList.contains("startRecursiveSearch()"));
        assertTrue(fileList.contains("recursiveSearchStarted"));

        String recursive = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkSearchActivity.java");
        assertTrue(recursive.contains("addTextChangedListener(new TextWatcher()"));
        assertTrue(recursive.contains("ExecutorService searchExecutor"));
        assertTrue(recursive.contains("searchGeneration"));
        assertTrue(recursive.contains("generation != ApkSearchActivity.this.searchGeneration"));

        for (String path : new String[]{
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/SearchTextDialog.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/SearchFilenameDialog.java"}) {
            String dialog = source(path);
            assertTrue(path, dialog.contains("addTextChangedListener(new TextWatcher()"));
            assertTrue(path, dialog.contains("searchGeneration"));
            assertTrue(path, dialog.contains("executeOnExecutor(AsyncTask.SERIAL_EXECUTOR"));
            assertTrue(path, dialog.contains("isCancelled()"));
            assertTrue(path, dialog.contains("matchesSearch"));
        }

        for (String path : new String[]{
                "_AndroidEditor/src/main/java/com/gmail/heagoo/neweditor/EditorActivity.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigActivity.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditNormalActivity.java"}) {
            String editor = source(path);
            assertTrue(path, editor.contains("findText.addTextChangedListener(new TextWatcher()"));
            assertTrue(path, editor.contains("executeFindWrapAction(false)"));
        }
    }

    @Test
    public void searchResultLayoutsExposeTheLiveKeywordFieldInBothResourceVariants() throws Exception {
        for (String path : new String[]{
                "apkEditor/src/main/res/layout/dialog_txt_searchresult.xml",
                "apkEditorPlus/src/main/res/layout/dialog_txt_searchresult.xml",
                "apkEditor/src/main/res/layout/dlg_filename_searchret.xml",
                "apkEditorPlus/src/main/res/layout/dlg_filename_searchret.xml",
                "apkEditor/src/main/res/layout/activity_apksearch.xml",
                "apkEditorPlus/src/main/res/layout/activity_apksearch.xml"}) {
            String xml = source(path);
            assertTrue(path, xml.contains("et_search") || xml.contains("keyword_edit"));
        }
        assertFalse(source("apkEditor/src/main/res/layout/dialog_txt_searchresult.xml")
                .contains("?android:textAppearanceMedium\""));
        assertFalse(source("apkEditorPlus/src/main/res/layout/dialog_txt_searchresult.xml")
                .contains("?android:textAppearanceMedium\""));
    }
}
