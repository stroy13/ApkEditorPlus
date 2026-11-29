package com.gmail.heagoo.common;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.StringTokenizer;
import java.util.concurrent.TimeUnit;

public class CommandRunner implements CommandInterface {
    private String stdout = "";
    private String stderr = "";
    private static final int MAX_OUTPUT_CHARS = 4 * 1024 * 1024;

    // String commands retain Runtime.exec's whitespace tokenization, not shell syntax.
    private static String[] arguments(Object command) {
        String[] args;
        if (command instanceof String[]) {
            args = ((String[]) command).clone();
        } else if (command instanceof String) {
            StringTokenizer tokens = new StringTokenizer((String) command);
            args = new String[tokens.countTokens()];
            for (int i = 0; i < args.length; i++) args[i] = tokens.nextToken();
        } else {
            throw new IllegalArgumentException("Invalid command");
        }
        if (args.length == 0 || args[0] == null || args[0].isEmpty())
            throw new IllegalArgumentException("Empty command");
        for (String arg : args) if (arg == null) throw new IllegalArgumentException("Null command argument");
        return args;
    }

    private static ProcessBuilder builder(Object command, String[] env, String directory) {
        ProcessBuilder builder = new ProcessBuilder(Arrays.asList(arguments(command)));
        if (directory != null) builder.directory(new File(directory));
        if (env != null) {
            for (String entry : env) {
                int separator = entry.indexOf('=');
                if (separator <= 0) throw new IllegalArgumentException("Invalid environment entry");
                builder.environment().put(entry.substring(0, separator), entry.substring(separator + 1));
            }
        }
        return builder;
    }

    public static Process runWithEnv(String command, String[] env, String directory) throws IOException {
        return builder(command, env, directory).start();
    }

    public static boolean isProcessAlive(Process p) {
        try { p.exitValue(); return false; } catch (IllegalThreadStateException e) { return true; }
    }

    static String readStream(InputStream stream) throws IOException {
        StringBuilder result = new StringBuilder();
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            char[] buffer = new char[8192];
            int count;
            boolean truncated = false;
            while ((count = reader.read(buffer)) != -1) {
                int remaining = MAX_OUTPUT_CHARS - result.length();
                if (remaining > 0) result.append(buffer, 0, Math.min(remaining, count));
                if (count > remaining) truncated = true;
            }
            if (truncated) result.append("\n[output truncated]");
        }
        return result.toString();
    }

    public boolean runCommand(String[] commands, String[] env, Integer timeout) {
        return runCommand(commands, env, null, timeout, false);
    }

    @Override public boolean runCommand(String command, String[] env, Integer timeout) {
        return runCommand(command, env, null, timeout, false);
    }

    @Override public boolean runCommand(String command, String[] env, Integer timeout, boolean readWhileExec) {
        return runCommand(command, env, null, timeout, readWhileExec);
    }

    public boolean runCommand(Object command, String[] env, String currentDir, Integer timeout, boolean readWhileExec) {
        stdout = "";
        stderr = "";
        Process process = null;
        Collector out = null, err = null;
        try {
            process = builder(command, env, currentDir).start();
            process.getOutputStream().close();
            out = new Collector(process.getInputStream());
            err = new Collector(process.getErrorStream());
            out.start();
            err.start();
            boolean completed;
            if (timeout == null) {
                process.waitFor();
                completed = true;
            } else {
                completed = process.waitFor(Math.max(0, timeout), TimeUnit.MILLISECONDS);
            }
            if (!completed) {
                process.destroy();
                if (!process.waitFor(1, TimeUnit.SECONDS)) process.destroyForcibly();
                process.waitFor(1, TimeUnit.SECONDS);
            }
            // Normally EOF is immediate. A child inheriting a pipe must not block us forever.
            out.join(2000);
            err.join(2000);
            // Closing a pipe while a reader is blocked can itself block when a
            // descendant inherited the descriptor. Daemon collectors close it
            // once that descendant exits; do not hang the caller here.
            stdout = out.result;
            stderr = err.result;
            if (!completed) {
                stderr = stderr + "\nTimeout!";
                return false;
            }
            if (out.error != null || err.error != null || out.isAlive() || err.isAlive()) {
                stderr += "\nFailed to read process output";
                return false;
            }
            return process.exitValue() == 0;
        } catch (IOException | IllegalArgumentException e) {
            stderr = e.toString();
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stderr = "Interrupted";
            return false;
        } finally {
            if (process != null && isProcessAlive(process)) process.destroyForcibly();
        }
    }

    @Override public String getStdOut() { return stdout; }
    @Override public String getStdError() { return stderr; }

    private static final class Collector extends Thread {
        private final InputStream input;
        volatile String result = "";
        volatile IOException error;
        Collector(InputStream input) { this.input = input; setDaemon(true); }
        @Override public void run() {
            try { result = readStream(input); } catch (IOException e) { error = e; }
        }
    }
}
