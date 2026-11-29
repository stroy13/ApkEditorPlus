package com.gmail.heagoo.httpserver;

import com.gmail.heagoo.common.NaturalOrderComparator;
import java.io.File;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/** Same natural file order in the HTTP file browser as in the editor. */
public class FileComparator implements Comparator<File> {
    private final NaturalOrderComparator names = new NaturalOrderComparator();
    // A comparator is created per listing. Avoid repeated filesystem stat calls
    // during sorting and keep each entry's type consistent for that listing.
    private final Map<File, Boolean> directoryCache = new HashMap<>();

    boolean isDirectory(File file) {
        Boolean value = directoryCache.get(file);
        if (value == null) {
            value = file.isDirectory();
            directoryCache.put(file, value);
        }
        return value;
    }

    @Override
    public int compare(File a, File b) {
        boolean dirA = isDirectory(a);
        boolean dirB = isDirectory(b);
        if (dirA != dirB) return dirA ? -1 : 1;
        return names.compare(a.getName(), b.getName());
    }
}
