package com.gmail.heagoo.neweditor;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Bounded, complete UTF-8 reads shared by the text editors. */
public final class TextFileLoader {
    public static final int NORMAL_LIMIT_BYTES = 4 * 1024 * 1024;
    public static final int BIG_LIMIT_BYTES = 32 * 1024 * 1024;

    private TextFileLoader() {
    }

    public static final class FileTooLargeException extends IOException {
        private static final long serialVersionUID = 1L;
    }

    public static String read(File file, int limitBytes) throws IOException {
        if (limitBytes < 0) {
            throw new IllegalArgumentException("Negative file size limit");
        }
        try (FileInputStream input = new FileInputStream(file)) {
            long size = input.getChannel().size();
            if (size > limitBytes) {
                throw new FileTooLargeException();
            }
            byte[] bytes = new byte[(int) size];
            int offset = 0;
            while (offset < bytes.length) {
                int read = input.read(bytes, offset, bytes.length - offset);
                if (read < 0) {
                    throw new IOException("File changed while reading: " + file);
                }
                offset += read;
            }
            if (input.read() != -1) {
                throw new IOException("File changed while reading: " + file);
            }
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }
}
