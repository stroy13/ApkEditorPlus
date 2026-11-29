package com.gmail.heagoo.common;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import static org.junit.Assert.*;

public class CommandRunnerTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test public void drainsBothStreamsAndUsesEnvironmentAndWorkingDirectory() throws Exception {
        Assume.assumeTrue(new File("/bin/sh").canExecute());
        File cwd = folder.newFolder("path with spaces");
        CommandRunner runner = new CommandRunner();
        String script = "i=0; while [ $i -lt 5000 ]; do echo 12345678901234567890; echo abcdefghijklmnopqrst >&2; i=$((i+1)); done; printf '%s\\n%s' \"$TEST_VALUE\" \"$PWD\"";
        assertTrue(runner.runCommand(new String[]{"/bin/sh", "-c", script},
                new String[]{"TEST_VALUE=value with spaces"}, cwd.getPath(), 15000, false));
        assertTrue(runner.getStdOut().contains("value with spaces"));
        assertTrue(runner.getStdOut().contains(cwd.getPath()));
        assertTrue(runner.getStdOut().length() > 100000);
        assertTrue(runner.getStdError().length() > 100000);
    }

    @Test public void reportsExitAndTimeoutAndResetsOutput() {
        Assume.assumeTrue(new File("/bin/sh").canExecute());
        CommandRunner runner = new CommandRunner();
        assertFalse(runner.runCommand(new String[]{"/bin/sh", "-c", "echo failed >&2; exit 7"}, null, null, 3000, true));
        assertTrue(runner.getStdError().contains("failed"));
        assertFalse(runner.runCommand(new String[]{"/bin/sh", "-c", "exec sleep 10"}, null, null, 100, false));
        assertTrue(runner.getStdError().contains("Timeout"));
        assertFalse(runner.getStdError().contains("failed"));
    }
}
