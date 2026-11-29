package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

public class BigEditorRegressionTest {
    private static String source(String relative) throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        return new String(Files.readAllBytes(root.resolve(relative)), StandardCharsets.UTF_8);
    }

    @Test
    public void cursorOffsetsRemainInsideEditedRow() {
        assertEquals(0, SelectionBounds.clamp(-1, 10));
        assertEquals(0, SelectionBounds.clamp(5, 0));
        assertEquals(3, SelectionBounds.clamp(3, 10));
        assertEquals(10, SelectionBounds.clamp(100, 10));
    }

    @Test
    public void recycledRowsDetachOldPositionBeforeReplacingText() throws Exception {
        String adapter = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigListAdapter.java");
        int detach = adapter.indexOf("viewHolder.et.setTag(R.id.text, null)");
        int text = adapter.indexOf("viewHolder.et.setText(source)");
        int watcher = adapter.indexOf("viewHolder.et.addTextChangedListener(watcher)");
        int rebind = adapter.indexOf("viewHolder.et.setTag(R.id.text, Integer.valueOf(position))");
        assertTrue(detach >= 0 && detach < text && text < watcher && watcher < rebind);
        assertTrue(adapter.contains("TextEditBigListHelper.setSafeSelection(viewHolder.et"));
        assertFalse(adapter.contains("isSetInitialText"));
        String helper = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigListHelper.java");
        assertFalse(helper.contains("getAdapter().getView(pos, null"));
        assertTrue(helper.contains("TextEditBigListHelper.setSafeSelection(et, this.selStart, this.selEnd)"));
        assertTrue(helper.contains("this.myHandler.removeCallbacksAndMessages(null)"));
    }

    @Test
    public void bothRowLayoutsSupplyTheDivider() throws Exception {
        for (String module : new String[]{"apkEditor", "apkEditorPlus"}) {
            String layout = source(module + "/src/main/res/layout/item_lined_text.xml");
            assertTrue(module, layout.contains("android:id=\"@id/line_divider\""));
        }
    }

    @Test
    public void largeFileHighlightingHasMemoryFallbackAndReleasesDuplicateText() throws Exception {
        String adapter = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigListAdapter.java");
        assertTrue(adapter.contains("BigEditorSyntaxPolicy.shouldHighlight(source)"));
        assertTrue(adapter.contains("BigEditorSyntaxPolicy.MAX_TOKENS_PER_LINE"));
        assertTrue(adapter.contains("catch (OutOfMemoryError exhausted)"));
        assertTrue(adapter.contains("this.syntaxWorker.getQueue().clear()"));
        assertTrue(adapter.contains("this.highlightedLines.clear()"));
        assertTrue(adapter.contains("this.syntaxDisabled = true"));
        assertTrue(adapter.contains("requestSyntaxHighlight(position, source, viewHolder.et)"));
        assertTrue(adapter.contains("doc.applySyntaxSnapshot(boundRow.getText(), cached)"));
        String document = source("_AndroidEditor/src/main/java/com/gmail/heagoo/neweditor/Document.java");
        assertTrue(document.contains("maxTokensPerLine != Integer.MAX_VALUE"));
        assertTrue(document.contains("this.mTokenMarker == null"));
        assertTrue(document.contains("XmlSyntaxFallback.parse(text, colors, cancelled)"));
        String activity = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigActivity.java");
        assertTrue(activity.contains("document.discardLoadedText()"));
        assertTrue(activity.contains("return this.textEditor.getText().toString()"));
    }

    @Test
    public void openingSearchResultsTemporarilyMarksTheTargetInBothEditors() throws Exception {
        String search = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/SearchTextDialog.java");
        String adapter = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/MatchedTextListAdapter.java");
        assertTrue(search.contains("\"highlightSearchResult\", true"));
        assertTrue(adapter.contains("\"highlightSearchResult\", true"));
        assertTrue(search.contains("\"searchCaseSensitive\", this.caseSensitive"));
        assertTrue(adapter.contains("\"searchCaseSensitive\", this.caseSensitive"));
        String big = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigActivity.java");
        String normal = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditNormalActivity.java");
        assertTrue(big.contains("SearchTarget.firstLine(this.loadedLines"));
        assertTrue(normal.contains("SearchTarget.firstLine(document.getText()"));
        assertTrue(big.contains("showSearchHighlight(this.curStartLine - 1)"));
        assertTrue(normal.contains("buffer.setSpan(this.searchLineHighlight"));
        assertTrue(normal.contains("removeCallbacks(this.clearSearchLineHighlight)"));
        String rows = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigListAdapter.java");
        assertTrue(rows.contains("position == this.searchHighlightedLine"));
        assertTrue(rows.contains("postDelayed(this.clearSearchHighlight, SearchLineHighlight.DURATION_MS)"));
        assertTrue(rows.contains("this.searchHighlightedLine = -1"));
    }

    @Test
    public void bigEditorToastIsShortInEachAvailableLocale() throws Exception {
        for (String locale : new String[]{"values", "values-ru", "values-zh", "values-vi", "values-hu", "values-es", "values-de"}) {
            String xml = source("apkEditor/src/main/res/" + locale + "/strings.xml");
            String prefix = "<string name=\"use_bfe_tip\">";
            int start = xml.indexOf(prefix);
            assertTrue(locale, start >= 0);
            int end = xml.indexOf("</string>", start);
            assertTrue(locale, end > start);
            String value = xml.substring(start + prefix.length(), end);
            assertTrue(locale + ": " + value, value.length() <= 30);
        }
    }

    @Test
    public void editorKeepsSearchLineAndSavesCurrentBufferOnRecreation() throws Exception {
        String search = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/SearchTextDialog.java");
        assertTrue(search.contains("ActivityUtil.attachParam(intent, \"startLine\", \"\" + item.lineIndex)"));
        assertTrue(search.contains("ActivityUtil.attachParam2(intent, \"startLineList\", startLineList)"));
        String editor = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditBigActivity.java");
        assertTrue(editor.contains("this.textEditor.selectItem(this.curStartLine - 1)"));
        assertTrue(editor.contains("FileUtil.writeTextLines(unsavedFilePath, this.textEditor.getTextLines())"));
        assertTrue(editor.contains("this.loadError = e.getMessage()"));
        assertTrue(editor.contains("TextFileLoader.BIG_LIMIT_BYTES"));
        assertTrue(editor.contains("error_big_editor_not_enough_memory"));
        assertTrue(editor.contains("FileUtil.writeTextLines(TextEditBigActivity.this.getCurrentFilePath()"));
        assertTrue(editor.contains("TextEditBigActivity.this.curDocument = this.loadedDocument"));
        String chooser = source("apkEditor/src/main/java/com/gmail/heagoo/apkeditor/TextEditor.java");
        assertTrue(chooser.contains("TextFileLoader.NORMAL_LIMIT_BYTES"));
        assertTrue(chooser.contains("(long) SettingEditorActivity.getBigFileThreshold(ctx)"));
    }
}
