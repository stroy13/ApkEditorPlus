package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.imageio.ImageIO;
import org.junit.Test;

public class ResourceSearchIconTest {
    @Test
    public void disabledIconsOnlyLoseTheUnderlineInBothThemesAndModules() throws Exception {
        Path root = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        assertTrue(root != null);
        for (String module : new String[]{"apkEditor", "apkEditorPlus"}) {
            for (String suffix : new String[]{"", "_white"}) {
                for (String[] pair : new String[][]{
                        {"ic_case_sensitive", "ic_case_insensitive"},
                        {"searchtxt_checked", "searchtxt_unchecked"}}) {
                    Path dir = root.resolve(module + "/src/main/res/drawable-hdpi");
                    BufferedImage on = ImageIO.read(dir.resolve(pair[0] + suffix + ".png").toFile());
                    BufferedImage off = ImageIO.read(dir.resolve(pair[1] + suffix + ".png").toFile());
                    assertEquals(128, on.getWidth());
                    assertEquals(128, on.getHeight());
                    assertEquals(on.getWidth(), off.getWidth());
                    assertEquals(on.getHeight(), off.getHeight());
                    int underlinePixels = 0;
                    for (int y = 0; y < on.getHeight(); y++) {
                        for (int x = 0; x < on.getWidth(); x++) {
                            int onAlpha = on.getRGB(x, y) >>> 24;
                            int offAlpha = off.getRGB(x, y) >>> 24;
                            if (y >= 110 && y <= 116) {
                                assertEquals(0, offAlpha);
                                if (onAlpha > 0) underlinePixels++;
                            } else {
                                assertEquals(onAlpha, offAlpha);
                            }
                        }
                    }
                    assertTrue(underlinePixels > 0);
                }
            }
        }
    }
}
