package com.gmail.heagoo.common;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.List;

public class FileUtil {

    private static final char[] notAllowedChars = new char[]{'\"', '/', '\\', ':', '*', '?', '<', '>', '|'};

    interface AtomicWriter { void write(OutputStream out) throws IOException; }

    /** Write beside the destination and publish only after all bytes have reached disk. */
    static void writeAtomically(String fileName, AtomicWriter writer) throws IOException {
        File target = new File(fileName).getCanonicalFile();
        File parent = target.getParentFile();
        if (parent == null || !parent.isDirectory()) throw new IOException("Missing destination directory");
        File temporary = File.createTempFile(".apkeditor-", ".tmp", parent);
        try {
            if (target.exists()) {
                try {
                    java.util.Set<java.nio.file.attribute.PosixFilePermission> permissions =
                            java.nio.file.Files.getPosixFilePermissions(target.toPath());
                    if (!permissions.equals(java.nio.file.Files.getPosixFilePermissions(temporary.toPath()))) {
                        java.nio.file.Files.setPosixFilePermissions(temporary.toPath(), permissions);
                    }
                } catch (UnsupportedOperationException ignored) {
                    // External storage may not expose POSIX permissions.
                }
            }
            try (FileOutputStream out = new FileOutputStream(temporary)) {
                writer.write(out);
                out.getFD().sync();
            }
            java.nio.file.Files.move(temporary.toPath(), target.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            java.nio.file.Files.deleteIfExists(temporary.toPath());
        }
    }

    public static void writeToFile(String fileName, byte[] data) throws IOException {
        writeAtomically(fileName, out -> out.write(data));
    }

    public static void writeToFile(String fileName, List<String> lines) throws IOException {
        writeAtomically(fileName, out -> {
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
            for (String line : lines) { writer.write(line); writer.write("\n"); }
            writer.flush();
        });
    }

    /** Write a line buffer exactly, including an empty final line only when present. */
    public static void writeTextLines(String fileName, List<String> lines) throws IOException {
        writeAtomically(fileName, out -> {
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) writer.write("\n");
                writer.write(lines.get(i));
            }
            writer.flush();
        });
    }

    public static void copyFile(String srcFilePath, String dstFilePath)
            throws IOException {
        FileInputStream fis = null;
        FileOutputStream fos = null;
        try {
            fis = new FileInputStream(srcFilePath);
            fos = new FileOutputStream(dstFilePath);
            IOUtils.copy(fis, fos);
        } finally {
            if (fis != null) {
                fis.close();
            }
            if (fos != null) {
                fos.close();
            }
        }
    }

    public static void copyFile(File srcFile, File dstFile)
            throws IOException {
        BufferedInputStream fis = null;
        BufferedOutputStream fos = null;
        try {
            fis = new BufferedInputStream(new FileInputStream(srcFile));
            fos = new BufferedOutputStream(new FileOutputStream(dstFile));
            IOUtils.copy(fis, fos);
        } finally {
            if (fis != null) {
                fis.close();
            }
            if (fos != null) {
                fos.close();
            }
        }
    }

    /** Deletes a tree without following symbolic links. Missing paths are harmless. */
    public static void deleteAll(File f) throws IOException {
        java.nio.file.Path path = f.toPath();
        try {
            java.nio.file.Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes.class,
                    java.nio.file.LinkOption.NOFOLLOW_LINKS);
        } catch (java.nio.file.NoSuchFileException missing) { return; }
        java.nio.file.Files.walkFileTree(path, new java.nio.file.SimpleFileVisitor<java.nio.file.Path>() {
            @Override public java.nio.file.FileVisitResult visitFile(java.nio.file.Path file,
                    java.nio.file.attribute.BasicFileAttributes attrs) throws IOException {
                java.nio.file.Files.delete(file);
                return java.nio.file.FileVisitResult.CONTINUE;
            }
            @Override public java.nio.file.FileVisitResult postVisitDirectory(java.nio.file.Path dir,
                    IOException error) throws IOException {
                if (error != null) throw error;
                java.nio.file.Files.delete(dir);
                return java.nio.file.FileVisitResult.CONTINUE;
            }
        });
    }

    /** Delete a relative child only; reject traversal and symlinked intermediate directories. */
    public static void deleteWithin(File root, String relative) throws IOException {
        java.nio.file.Path base = root.getCanonicalFile().toPath();
        java.nio.file.Path child = java.nio.file.Paths.get(relative);
        if (child.isAbsolute() || child.getNameCount() == 0) throw new IOException("Invalid deletion path");
        for (java.nio.file.Path part : child) {
            if (part.toString().equals("..") || part.toString().equals("."))
                throw new IOException("Invalid deletion path");
        }
        java.nio.file.Path target = base.resolve(child).normalize();
        if (target.equals(base) || !target.startsWith(base)) throw new IOException("Deletion outside root");
        java.nio.file.Path current = base;
        for (int i = 0; i < child.getNameCount() - 1; i++) {
            current = current.resolve(child.getName(i));
            if (java.nio.file.Files.isSymbolicLink(current)) throw new IOException("Symlink in deletion path");
        }
        deleteAll(target.toFile());
    }

    public static void copyAll(File srcFolder, File dstFolder) throws IOException {
        if (!dstFolder.isDirectory() && !dstFolder.mkdirs()) {
            throw new IOException("Cannot create directory: " + dstFolder);
        }

        File[] files = srcFolder.listFiles();
        if (files != null)
            for (File f : files) {
                if (f.isFile()) { // Copy a single file
                    copyFile(f, new File(dstFolder, f.getName()));
                } else { // Copy the sub folder
                    copyAll(f, new File(dstFolder, f.getName()));
                }
            }
    }

    private static boolean isNotAllowed(char c) {
        for (char nc : notAllowedChars) {
            if (c == nc) {
                return true;
            }
        }
        return false;
    }

    public static String reviseFileName(String filename) {
        if (filename == null) {
            return "";
        }

        boolean modified = false;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < filename.length(); ++i) {
            char c = filename.charAt(i);
            if (isNotAllowed(c)) {
                sb.append('_');
                modified = true;
            } else {
                sb.append(c);
            }
        }

        if (modified) {
            return sb.toString();
        } else {
            return filename;
        }
    }

    public static long recursiveModifiedTime(File[] files) {
        long modified = 0;
        for (int i = 0; i < files.length; i++) {
            long submodified = recursiveModifiedTime(files[i]);
            if (submodified > modified) {
                modified = submodified;
            }
        }
        return modified;
    }

    public static long recursiveModifiedTime(File file) {
        long modified = file.lastModified();
        if (file.isDirectory()) {
            File[] subfiles = file.listFiles();
            for (int i = 0; i < subfiles.length; i++) {
                long submodified = recursiveModifiedTime(subfiles[i]);
                if (submodified > modified) {
                    modified = submodified;
                }
            }
        }
        return modified;
    }
}
