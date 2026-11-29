package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.gmail.heagoo.neweditor.TextFileLoader;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import org.junit.Test;

public class BigFileLoadingTest {
    @Test
    public void bigEditorAcceptsFilesOverOldLimitAndRejectsOverNewLimit() throws Exception {
        File file = Files.createTempFile("big-editor", ".txt").toFile();
        try {
            try (RandomAccessFile out = new RandomAccessFile(file, "rw")) {
                out.setLength(TextFileLoader.NORMAL_LIMIT_BYTES + 1L);
            }
            assertThrows(TextFileLoader.FileTooLargeException.class,
                    () -> TextFileLoader.read(file, TextFileLoader.NORMAL_LIMIT_BYTES));
            assertEquals(TextFileLoader.NORMAL_LIMIT_BYTES + 1,
                    TextFileLoader.read(file, TextFileLoader.BIG_LIMIT_BYTES).length());
            try (RandomAccessFile out = new RandomAccessFile(file, "rw")) {
                out.setLength(TextFileLoader.BIG_LIMIT_BYTES);
            }
            assertEquals(TextFileLoader.BIG_LIMIT_BYTES,
                    TextFileLoader.read(file, TextFileLoader.BIG_LIMIT_BYTES).length());
            try (RandomAccessFile out = new RandomAccessFile(file, "rw")) {
                out.setLength(TextFileLoader.BIG_LIMIT_BYTES + 1L);
            }
            assertThrows(TextFileLoader.FileTooLargeException.class,
                    () -> TextFileLoader.read(file, TextFileLoader.BIG_LIMIT_BYTES));
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }

    @Test
    public void exactLimitAndUtf8AreReadWithoutTruncation() throws Exception {
        File file = Files.createTempFile("editor-utf8", ".txt").toFile();
        try {
            byte[] bytes = "тест\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            Files.write(file.toPath(), bytes);
            assertEquals("тест\n", TextFileLoader.read(file, bytes.length));
            assertThrows(TextFileLoader.FileTooLargeException.class,
                    () -> TextFileLoader.read(file, bytes.length - 1));
            Files.write(file.toPath(), new byte[0]);
            assertEquals("", TextFileLoader.read(file, 0));
            assertTrue(TextFileLoader.BIG_LIMIT_BYTES > TextFileLoader.NORMAL_LIMIT_BYTES);
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }
}
