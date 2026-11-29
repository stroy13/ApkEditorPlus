package com.gmail.heagoo.httpserver;

import java.io.InputStream;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Local, opt-in diagnostics. Do not include URLs, tokens, paths or response bodies in the report. */
final class WebServerDiagnostics {
    private static final int TIMEOUT_MS = 2500;
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;

    static String collect(String privateUrl) {
        StringBuilder report = new StringBuilder("Диагностика веб-сервера / Web server diagnostics v2\n");
        threadSnapshot(report, "До проверки / Before probes");
        try {
            URI uri = new URI(privateUrl);
            String query = uri.getRawQuery();
            if (!"http".equals(uri.getScheme()) || uri.getHost() == null || uri.getPort() < 1
                    || query == null || !query.matches("token=[0-9a-f]{64}")) {
                report.append("Неверные параметры сервера / Invalid server parameters\n");
            } else {
                String cookie = "apkeditor_session=" + query.substring(6);
                probe(report, "Вход / Sign-in", uri, "/?" + query, null);
                probe(report, "Корень / Root", uri, "/", cookie);
                probe(report, "Список / Folder", uri, "/filetree.htm", cookie);
            }
        } catch (Exception error) {
            report.append("Проверка не запущена / Probe failed: ").append(error.getClass().getSimpleName()).append('\n');
        }
        threadSnapshot(report, "После проверки / After probes");
        report.append("Отчёт не содержит ссылку, ключ, имена файлов или содержимое проекта.\n");
        return report.toString();
    }

    // Android's cleartext policy can reject HttpURLConnection before a local
    // server is contacted. A raw socket tests the same HTTP listener without
    // changing the application's global network-security policy.
    private static void probe(StringBuilder report, String label, URI uri, String path, String cookie) {
        long start = System.nanoTime();
        String stage = "connect";
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(uri.getHost(), uri.getPort()), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);
            stage = "write";
            String request = "GET " + path + " HTTP/1.1\r\nHost: " + uri.getHost() + ":" + uri.getPort()
                    + "\r\nConnection: close\r\n" + (cookie == null ? "" : "Cookie: " + cookie + "\r\n") + "\r\n";
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            socket.getOutputStream().flush();
            stage = "headers";
            BufferedInputStream input = new BufferedInputStream(socket.getInputStream());
            String first = readHeaderLine(input);
            String[] parts = first.split(" ", 3);
            if (parts.length < 2 || !parts[0].startsWith("HTTP/")) throw new java.io.IOException();
            int status = Integer.parseInt(parts[1]);
            long contentLength = -1;
            int headerBytes = first.length();
            while (true) {
                String header = readHeaderLine(input);
                headerBytes += header.length();
                if (headerBytes > 16384) throw new java.io.IOException();
                if (header.isEmpty()) break;
                if (header.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                    contentLength = Long.parseLong(header.substring(15).trim());
                }
            }
            stage = "body";
            int total = 0;
            byte[] buffer = new byte[4096];
            int limit = (int) Math.min(MAX_RESPONSE_BYTES, contentLength < 0 ? MAX_RESPONSE_BYTES : contentLength);
            while (total < limit) {
                int count = input.read(buffer, 0, Math.min(buffer.length, limit - total));
                if (count == -1) {
                    if (contentLength >= 0 && total < limit) throw new java.io.EOFException();
                    break;
                }
                total += count;
            }
            report.append(label).append(": HTTP ").append(status).append(", ").append(total).append(" bytes")
                    .append(total == MAX_RESPONSE_BYTES ? " (limit)" : "");
        } catch (Exception error) {
            report.append(label).append(": ").append(stage).append(" / ").append(error.getClass().getSimpleName());
        } finally {
            report.append(", ").append((System.nanoTime() - start) / 1000000).append(" ms\n");
        }
    }

    private static String readHeaderLine(BufferedInputStream input) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int c;
        while ((c = input.read()) != -1 && c != '\n') {
            if (out.size() >= 8192) throw new java.io.IOException();
            if (c != '\r') out.write(c);
        }
        if (c == -1) throw new java.io.EOFException();
        return new String(out.toByteArray(), StandardCharsets.US_ASCII);
    }

    private static void threadSnapshot(StringBuilder report, String title) {
        report.append(title).append(":\n");
        int shown = 0;
        int count = 0;
        for (Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
            Thread thread = entry.getKey();
            if (!thread.getName().startsWith("NanoHttpd ")) continue;
            count++;
            if (shown++ >= 12) continue;
            report.append(thread.getName()).append(" [").append(thread.getState()).append("]\n");
            StackTraceElement[] stack = entry.getValue();
            for (int i = 0; i < Math.min(stack.length, 12); i++) {
                // Only class and method names; never include request values or filesystem paths.
                report.append("  ").append(stack[i].getClassName()).append('.').append(stack[i].getMethodName()).append('\n');
            }
        }
        report.append("Threads: ").append(count).append('\n');
    }

    private WebServerDiagnostics() { }
}
