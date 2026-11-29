package com.gmail.heagoo.httpserver;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FileComparatorTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private static final class CountingFile extends File {
        final boolean directory;
        int checks;
        CountingFile(String name, boolean directory) { super(name); this.directory = directory; }
        @Override public boolean isDirectory() { checks++; return directory; }
    }

    @Test public void looksUpEachEntryTypeOnlyOncePerListing() {
        List<CountingFile> files = new ArrayList<>();
        for (int i = 99; i >= 0; i--) files.add(new CountingFile("item" + i, (i % 3) == 0));
        FileComparator order = new FileComparator();
        files.sort(order);
        for (CountingFile file : files) {
            order.isDirectory(file); // Rendering uses the same cached information.
            assertEquals(file.getName(), 1, file.checks);
        }
    }

    @Test
    public void directoriesFirstThenNaturalFileNames() throws Exception {
        File dir = folder.newFolder("dir");
        File file10 = folder.newFile("file10");
        File file2 = folder.newFile("file2");
        List<File> files = new ArrayList<>(Arrays.asList(file10, file2, dir));
        files.sort(new FileComparator());
        assertEquals(Arrays.asList(dir, file2, file10), files);
    }
}
