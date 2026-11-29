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
    @Test
    public void redundantSearchButtonsAreAbsentFromAllResourceVariants() throws Exception {
        String[][] layouts = {
                {"apkEditor/src/main/res/layout/included_find_panel.xml", "findBtn"},
                {"apkEditor/src/main/res/layout/item_find_view.xml", "findBtn"},
                {"apkEditorPlus/src/main/res/layout/included_find_panel.xml", "findBtn"},
                {"apkEditorPlus/src/main/res/layout/item_find_view.xml", "findBtn"},
                {"_AndroidEditor/src/main/res/layout/editorutil_main.xml", "findBtn"},
                {"apkEditorPlus/src/main/res/layout/editorutil_main.xml", "findBtn"},
                {"apkEditor/src/main/res/layout/activity_listfile.xml", "search_button"},
                {"apkEditorPlus/src/main/res/layout/activity_listfile.xml", "search_button"},
                {"apkEditor/src/main/res/layout/activity_applist.xml", "btn_search"},
                {"apkEditorPlus/src/main/res/layout/activity_applist.xml", "btn_search"},
                {"appListUtil/src/main/res/layout/applistutil_activity_app_list.xml", "btn_search"},
                {"apkEditorPlus/src/main/res/layout/applistutil_activity_app_list.xml", "btn_search"},
                {"appDataEditor/src/main/res/layout/appdm_activity_prefdetail.xml", "button_search"},
                {"apkEditorPlus/src/main/res/layout/appdm_activity_prefdetail.xml", "button_search"},
        };
        for (String[] entry : layouts) {
            String xml = source(entry[0]);
            assertFalse(entry[0], xml.contains("id/" + entry[1] + "\""));
        }
        for (String module : new String[]{"apkEditor", "apkEditorPlus"}) {
            for (String layout : new String[]{"layout/activity_apkinfo.xml", "layout/activity_apkinfo_copy.xml", "layout-land/activity_apkinfo.xml"}) {
                String path = module + "/src/main/res/" + layout;
                String xml = source(path);
                for (String id : new String[]{"search_button", "btn_search_mf", "menu_search_res"}) {
                    assertFalse(path + ": " + id, xml.contains("id/" + id + "\""));
                }
                assertTrue(path, xml.contains("id/keyword_edit\""));
                assertTrue(path, xml.contains("id/et_res_keyword\""));
                assertTrue(path, xml.contains("id/mf_keyword\""));
            }
        }
    }

    @Test
    public void resourceSearchOptionsAreWiredInBaseActivityAndVisiblyReflectTheState() throws Exception {
        String base = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkInfoActivity.java");
        String extended = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkInfoExActivity.java");
        assertTrue(base.contains("findViewById(R.id.menu_searchoptions).setOnClickListener(v -> reverseSearchOption())"));
        assertTrue(base.contains("findViewById(R.id.menu_caseinsensitive).setOnClickListener(v -> reverseSearchCaseSensitive())"));
        assertTrue(base.contains("this.searchTextContent = !this.searchTextContent"));
        assertTrue(base.contains("this.searchResSensitive = !this.searchResSensitive"));
        assertTrue(base.contains("this.searchResSensitive ? R.drawable.ic_case_sensitive : R.drawable.ic_case_insensitive"));
        assertTrue(base.contains("this.searchResSensitive ? R.drawable.ic_case_sensitive_white : R.drawable.ic_case_insensitive_white"));
        assertTrue(base.contains("this.searchTextContent ? R.drawable.searchtxt_checked : R.drawable.searchtxt_unchecked"));
        assertTrue(base.contains("this.searchTextContent ? R.drawable.searchtxt_checked_white : R.drawable.searchtxt_unchecked_white"));
        assertTrue(base.contains("boolean bSearchFilename = !this.searchTextContent"));
        assertTrue(base.contains("this.searchResSensitive, saveHistory"));
        for (String dialog : new String[]{"SearchTextDialog.java", "SearchFilenameDialog.java"}) {
            String impl = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/" + dialog);
            assertTrue(impl.contains("new ResourceSearchMatcher(keyword,"));
            assertTrue(impl.contains("this.matcher.matches("));
        }
        assertTrue(base.contains("startResourceSearch(keyword, false)"));
        assertTrue(base.contains("updateSearchOption();"));
        assertTrue(base.contains("button.setActivated(selected)"));
        assertTrue(base.contains("button.setContentDescription(label)"));
        assertTrue(base.contains("button.setTooltipText(label)"));
        assertFalse(base.contains("setImageTintList("));
        assertTrue(base.contains("R.string.resource_search_contents"));
        assertTrue(base.contains("R.string.resource_search_filenames"));
        assertTrue(base.contains("R.string.resource_case_sensitive"));
        assertTrue(base.contains("R.string.resource_case_insensitive"));
        assertFalse(extended.contains("menuItem_searchOptions.setOnClickListener"));
        assertFalse(extended.contains("menuItem_searchCaseS.setOnClickListener"));
        for (String module : new String[]{"apkEditor", "apkEditorPlus"}) {
            for (String layout : new String[]{"layout/activity_apkinfo.xml", "layout/activity_apkinfo_copy.xml", "layout-land/activity_apkinfo.xml"}) {
                String xml = source(module + "/src/main/res/" + layout);
                assertFalse(xml, xml.contains("@drawable/resource_search_toggle"));
                for (String id : new String[]{"menu_caseinsensitive", "menu_searchoptions"}) {
                    int buttonStart = xml.indexOf("id/" + id + "\"");
                    assertTrue(xml, buttonStart >= 0);
                    int buttonEnd = xml.indexOf(">", buttonStart);
                    assertTrue(xml, xml.substring(buttonStart, buttonEnd).contains("@android:color/transparent"));
                }
            }
        }
    }

    @Test
    public void searchEntryAndNextMatchRemainAccessible() throws Exception {
        for (String path : new String[]{
                "_AndroidEditor/src/main/java/com/gmail/heagoo/neweditor/EditorActivity.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigActivity.java",
                "apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditNormalActivity.java"}) {
            String editor = source(path);
            assertTrue(path, editor.contains("R.id.openFindBtn"));
            assertTrue(path, editor.contains("IME_ACTION_SEARCH"));
            assertTrue(path, editor.contains("executeFindWrapAction(true)"));
            assertTrue(path, editor.contains("setOnCheckedChangeListener(updateSearchOptions)"));
            assertFalse(path, editor.contains("R.id.findBtn"));
        }
        String apkInfo = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/ApkInfoActivity.java");
        assertTrue(apkInfo.contains("manifestKeyword.setOnEditorActionListener"));
        assertTrue(apkInfo.contains("searchManifestKeyword(keyword, true, true)"));
        String fileList = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/FileListActivity.java");
        assertTrue(fileList.contains("search.setOnEditorActionListener"));
        assertTrue(fileList.contains("startRecursiveSearch()"));
        assertTrue(apkInfo.contains("refreshResourceSearchOptions()"));
    }

}
