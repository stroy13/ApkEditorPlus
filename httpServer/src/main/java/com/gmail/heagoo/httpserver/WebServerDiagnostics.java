package com.gmail.heagoo.httpserver;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.util.Map;

/** Local, opt-in diagnostics. Do not include URLs, tokens, paths or response bodies in the report. */
final class WebServerDiagnostics {
    private static final int TIMEOUT_MS = 2500;
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;

    static String collect(String privateUrl) {
        StringBuilder report = new StringBuilder("Диагностика веб-сервера / Web server diagnostics v1\n");
        threadSnapshot(report, "До проверки / Before probes");
        try {
            URI uri = new URI(privateUrl);
            String query = uri.getRawQuery();
            if (!"http".equals(uri.getScheme()) || uri.getHost() == null || uri.getPort() < 1
                    || query == null || !query.matches("token=[0-9a-f]{64}")) {
                report.append("Неверные параметры сервера / Invalid server parameters\n");
            } else {
                String origin = "http://" + uri.getHost() + ":" + uri.getPort();
                String cookie = "apkeditor_session=" + query.substring(6);
                probe(report, "Вход / Sign-in", origin + "/?" + query, null);
                probe(report, "Корень / Root", origin + "/", cookie);
                probe(report, "Список / Folder", origin + "/filetree.htm", cookie);
            }
        } catch (Exception error) {
            report.append("Проверка не запущена / Probe failed: ").append(error.getClass().getSimpleName()).append('\n');
        }
        threadSnapshot(report, "После проверки / After probes");
        report.append("Отчёт не содержит ссылку, ключ, имена файлов или содержимое проекта.\n");
        return report.toString();
    }

    private static void probe(StringBuilder report, String label, String url, String cookie) {
        HttpURLConnection connection = null;
        long start = System.nanoTime();
        String stage = "connect/headers";
        try {
            connection = (HttpURLConnection) new URL(url).openConnection(Proxy.NO_PROXY);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Connection", "close");
            if (cookie != null) connection.setRequestProperty("Cookie", cookie);
            int status = connection.getResponseCode();
            stage = "body";
            InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            int total = 0;
            if (input != null) try (InputStream in = input) {
                byte[] buffer = new byte[4096];
                int count;
                while (total < MAX_RESPONSE_BYTES && (count = in.read(buffer, 0, Math.min(buffer.length, MAX_RESPONSE_BYTES - total))) != -1) {
                    total += count;
                }
            }
            report.append(label).append(": HTTP ").append(status).append(", ").append(total).append(" bytes")
                    .append(total == MAX_RESPONSE_BYTES ? " (limit)" : "");
        } catch (Exception error) {
            report.append(label).append(": ").append(stage).append(" / ").append(error.getClass().getSimpleName());
        } finally {
            if (connection != null) connection.disconnect();
            report.append(", ").append((System.nanoTime() - start) / 1000000).append(" ms\n");
        }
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
