package com.gmail.heagoo.common;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.Assert.*;

public class FileUtilSafetyTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test public void atomicSaveReplacesContentsAndSupportsUnicode() throws Exception {
        File target = folder.newFile("resource.xml");
        Files.write(target.toPath(), "old".getBytes(StandardCharsets.UTF_8));
        FileUtil.writeToFile(target.getPath(), "&amp; Привет".getBytes(StandardCharsets.UTF_8));
        assertEquals("&amp; Привет", new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8));
        assertEquals(1, folder.getRoot().list().length);
    }

    @Test public void textLineSavePreservesEmptyAndTrailingLines() throws Exception {
        File target = folder.newFile("lines.txt");
        for (String text : new String[] { "", "abc", "abc\n", "abc\n\n", "Привет\nмир" }) {
            java.util.List<String> lines = java.util.Arrays.asList(text.split("\n", -1));
            FileUtil.writeTextLines(target.getPath(), lines);
            assertEquals(text, new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8));
        }
    }

    @Test public void failedPublishKeepsDestinationAndRemovesTemporaryFile() throws Exception {
        File directory = folder.newFolder("destination");
        File marker = new File(directory, "marker");
        Files.write(marker.toPath(), new byte[] { 42 });
        try {
            FileUtil.writeToFile(directory.getPath(), new byte[] { 1 });
            fail("must not replace a nonempty directory");
        } catch (IOException expected) { }
        assertArrayEquals(new byte[] { 42 }, Files.readAllBytes(marker.toPath()));
        assertEquals(1, folder.getRoot().list().length);
    }

    @Test public void failedWriteDoesNotPublishPartialContents() throws Exception {
        File target = folder.newFile("original");
        Files.write(target.toPath(), new byte[] { 9, 8 });
        try {
            FileUtil.writeAtomically(target.getPath(), out -> {
                out.write(1);
                throw new IOException("simulated write failure");
            });
            fail("expected failure");
        } catch (IOException expected) { }
        assertArrayEquals(new byte[] { 9, 8 }, Files.readAllBytes(target.toPath()));
        assertEquals(1, folder.getRoot().list().length);
    }

    @Test public void deleteDoesNotFollowSymlinks() throws Exception {
        File tree = folder.newFolder("tree");
        File outside = folder.newFolder("outside");
        File marker = new File(outside, "keep");
        Files.write(marker.toPath(), new byte[] { 7 });
        Files.createSymbolicLink(new File(tree, "link").toPath(), outside.toPath());
        FileUtil.deleteAll(tree);
        assertFalse(tree.exists());
        assertTrue(marker.exists());
    }

    @Test public void boundedDeleteRejectsTraversalAndIntermediateSymlinks() throws Exception {
        File root = folder.newFolder("root");
        File outside = folder.newFolder("elsewhere");
        Path marker = new File(outside, "keep").toPath();
        Files.write(marker, new byte[] { 7 });
        Files.createSymbolicLink(new File(root, "link").toPath(), outside.toPath());
        for (String path : new String[] { "../elsewhere", "link/keep", "/tmp/elsewhere" }) {
            try { FileUtil.deleteWithin(root, path); fail("Accepted " + path); }
            catch (IOException expected) { }
        }
        assertTrue(Files.exists(marker));
        FileUtil.deleteWithin(root, "link");
        assertTrue(Files.exists(marker));
    }
}
