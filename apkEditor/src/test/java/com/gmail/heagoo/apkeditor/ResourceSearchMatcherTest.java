package com.gmail.heagoo.apkeditor;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ResourceSearchMatcherTest {
    @Test
    public void literalMatchesRespectCaseForFilenamesAndContents() {
        ResourceSearchMatcher sensitive = new ResourceSearchMatcher("Test", true);
        ResourceSearchMatcher insensitive = new ResourceSearchMatcher("Test", false);
        for (String value : new String[]{"res/Test.xml", "content: Test inside"}) {
            assertTrue(sensitive.matches(value));
            assertTrue(insensitive.matches(value));
        }
        for (String value : new String[]{"res/test.xml", "content: TEST inside"}) {
            assertFalse(sensitive.matches(value));
            assertTrue(insensitive.matches(value));
        }
        assertFalse(insensitive.matches("no match"));
        assertFalse(new ResourceSearchMatcher("a.b", false).matches("axb"));
        assertTrue(new ResourceSearchMatcher("a.b", false).matches("A.B"));
    }
}
