package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import org.junit.Test;

/** Pins the visually verified PNGs: off differs from on only by its absent underline. */
public class ResourceSearchIconTest {
    @Test
    public void verifiedIconsAreIdenticalInBothResourceModules() throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        assertTrue(root != null);
        String[][] files = {
                {"ic_case_sensitive.png", "dcef3aad1ccd357724acd91ececce19198c90ec9b5f170f535662c9f808a1298"},
                {"ic_case_sensitive_white.png", "7b3da173eab64f3069ed0d03e89dfa934ae9884145e5ee25440a3c5c02b540ff"},
                {"ic_case_insensitive.png", "a812607f8e2be3894b670e73031d0e1ab5496180ad32616c1db0ccfe42e1fe56"},
                {"ic_case_insensitive_white.png", "836b7cdf3a0d42c1a89b6318505954f05f6653da2569a8217eb84632b5167822"},
                {"searchtxt_checked.png", "afbb66b70a6d2b1cea0b8d93c53ad5e19e30d8919977ceb8c8be3bacba52ed68"},
                {"searchtxt_checked_white.png", "4b977b75c013c5ed14807fe40614bfa4387ca9b3dfca6f2a629e3733e364c267"},
                {"searchtxt_unchecked.png", "4e4d529619cbdc837b1e70e6f3060f14fafe2e0a322ee3f07826dd8d47776e90"},
                {"searchtxt_unchecked_white.png", "802597bbf4a353eb1d7d1e5ead1bc7cede92e11749112f10965a68e04715f9ae"}
        };
        for (String[] file : files) {
            Path base = root.resolve("apkEditor/src/main/res/drawable-hdpi").resolve(file[0]);
            Path plus = root.resolve("apkEditorPlus/src/main/res/drawable-hdpi").resolve(file[0]);
            byte[] data = Files.readAllBytes(base);
            assertArrayEquals(file[0], data, Files.readAllBytes(plus));
            StringBuilder hash = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) {
                hash.append(String.format("%02x", b & 0xff));
            }
            assertEquals(file[0], file[1], hash.toString());
        }
    }
}
