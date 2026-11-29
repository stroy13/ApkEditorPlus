package com.gmail.heagoo.httpserver;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Map;
import java.util.zip.ZipFile;
import static org.junit.Assert.*;

public class HttpServerSecurityTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private HttpServer server;
    private File project;
    private File web;
    private String origin, token, cookie;

    @Before public void start() throws Exception {
        web = folder.newFolder("web");
        project = folder.newFolder("project");
        File archive = new File("apkEditorPlus/src/main/assets/http.zip");
        if (!archive.isFile()) archive = new File("../apkEditorPlus/src/main/assets/http.zip");
        try (ZipFile zip = new ZipFile(archive)) {
            for (String name : new String[]{"index.htm", "filetree.htm", "editor.htm"}) {
                try (InputStream in = zip.getInputStream(zip.getEntry(name))) {
                    Files.copy(in, new File(web, name).toPath());
                }
            }
        }
        File mobileAssets = new File("httpServer/src/main/assets/web");
        if (!mobileAssets.isDirectory()) mobileAssets = new File("src/main/assets/web");
        for (String name : new String[]{"index.htm", "filetree.htm", "editor.htm", "right.htm", "touch-scroll.js"}) {
            Files.copy(new File(mobileAssets, name).toPath(), new File(web, name).toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        server = new HttpServer(web.getPath(), project.getPath(), 0);
        server.start();
        String url = server.getServiceURL();
        origin = url.substring(0, url.indexOf("/?"));
        token = url.substring(url.indexOf("token=") + 6);
        HttpURLConnection login = request("/?token=" + token, "GET", null);
        assertEquals(303, login.getResponseCode());
        assertEquals("no-referrer", login.getHeaderField("Referrer-Policy"));
        assertEquals("/", login.getHeaderField("Location"));
        assertTrue(login.getHeaderField("Set-Cookie").contains("HttpOnly"));
        assertTrue(login.getHeaderField("Cache-Control").contains("no-store"));
        cookie = login.getHeaderField("Set-Cookie").split(";")[0];
        try (InputStream in = login.getInputStream()) { while (in.read() != -1) { } }
        login.disconnect();
    }

    @After public void stop() { if (server != null) server.stop(); }

    private HttpURLConnection request(String path, String method, String auth) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(origin + path).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        connection.setRequestMethod(method);
        if (auth != null) connection.setRequestProperty("Cookie", auth);
        return connection;
    }

    private int save(String path, String content, String auth, String requestOrigin, String csrf) throws Exception {
        byte[] body = ("path=" + enc(path) + "&content=" + enc(content)).getBytes(StandardCharsets.UTF_8);
        String headers = "POST /saveFile HTTP/1.1\r\nHost: 127.0.0.1:" + server.getListeningPort()
                + "\r\nContent-Type: application/x-www-form-urlencoded; charset=UTF-8\r\nContent-Length: " + body.length
                + (auth == null ? "" : "\r\nCookie: " + auth)
                + (requestOrigin == null ? "" : "\r\nOrigin: " + requestOrigin)
                + (csrf == null ? "" : "\r\nX-Apkeditor-Csrf: " + csrf) + "\r\nConnection: close\r\n\r\n";
        try (java.net.Socket socket = new java.net.Socket("127.0.0.1", server.getListeningPort())) {
            socket.setSoTimeout(3000);
            OutputStream out = socket.getOutputStream();
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            out.write(body);
            out.flush();
            java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            int status = Integer.parseInt(reader.readLine().split(" ")[1]);
            while (reader.readLine() != null) { }
            return status;
        }
    }

    private static int status(HttpURLConnection connection) throws Exception {
        int code = connection.getResponseCode();
        InputStream in = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
        if (in != null) try (InputStream body = in) { while (body.read() != -1) { } }
        connection.disconnect();
        return code;
    }

    private static String enc(String s) throws Exception { return URLEncoder.encode(s, "UTF-8"); }
    private static String body(HttpURLConnection c) throws Exception {
        try (InputStream in = c.getInputStream()) { return new String(in.readAllBytes(), StandardCharsets.UTF_8); }
    }

    @Test public void requiresCookieAndRejectsCrossOriginAndGetWrites() throws Exception {
        File file = new File(project, "hello.txt");
        Files.write(file.toPath(), "old".getBytes(StandardCharsets.UTF_8));
        assertEquals(403, status(request("/readFile?path=hello.txt", "GET", null)));
        assertEquals(403, status(request("/filetree.htm", "GET", null)));
        assertEquals(403, save("hello.txt", "bad", null, origin, token));
        assertEquals(405, status(request("/saveFile?path=hello.txt&content=bad", "GET", cookie)));
        assertEquals(403, save("hello.txt", "bad", cookie, "https://evil.example", token));
        assertEquals(403, save("hello.txt", "bad", cookie, null, token));
        assertEquals(403, save("hello.txt", "bad", cookie, origin, "wrong"));
        assertEquals("old", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        assertEquals(200, save("hello.txt", "Привет &amp;", cookie, origin, token));
        assertEquals("Привет &amp;", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        server.setProjectDirectory(project.getPath());
        assertEquals(200, status(request("/listFiles", "GET", cookie)));
        server.setProjectDirectory(folder.newFolder("another-project").getPath());
        assertEquals(403, status(request("/listFiles", "GET", cookie)));
    }

    private String loginWithForm(String value, String requestOrigin) throws Exception {
        byte[] data = ("token=" + enc(value)).getBytes(StandardCharsets.UTF_8);
        String headers = "POST /login HTTP/1.1\r\nHost: 127.0.0.1:" + server.getListeningPort()
                + "\r\nContent-Type: application/x-www-form-urlencoded\r\nContent-Length: " + data.length
                + (requestOrigin == null ? "" : "\r\nOrigin: " + requestOrigin)
                + "\r\nConnection: close\r\n\r\n";
        try (java.net.Socket socket = new java.net.Socket("127.0.0.1", server.getListeningPort())) {
            socket.setSoTimeout(3000);
            OutputStream out = socket.getOutputStream();
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            out.write(data);
            out.flush();
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test public void bareAddressShowsLoginWithoutExposingProjectOrToken() throws Exception {
        Files.write(new File(project, "secret.txt").toPath(), "secret".getBytes(StandardCharsets.UTF_8));
        HttpURLConnection page = request("/", "GET", null);
        assertEquals(200, page.getResponseCode());
        assertNull(page.getHeaderField("Set-Cookie"));
        assertTrue(page.getHeaderField("Cache-Control").contains("no-store"));
        assertEquals("same-origin", page.getHeaderField("Referrer-Policy"));
        assertTrue(page.getHeaderField("Content-Security-Policy").contains("frame-ancestors 'none'"));
        String html = body(page);
        assertTrue(html.contains("action=\"/login\""));
        assertTrue(html.contains("name=\"token\""));
        assertFalse(html.contains(token));
        assertFalse(html.contains("secret.txt"));
        page.disconnect();
        assertEquals(403, status(request("/listFiles", "GET", null)));
        assertEquals(403, status(request("/?token=incorrect", "GET", null)));
    }

    @Test public void privateLinkRedirectsToEditorWithSession() throws Exception {
        HttpURLConnection redirect = request("/?token=" + token, "GET", null);
        assertEquals(303, redirect.getResponseCode());
        assertEquals("/", redirect.getHeaderField("Location"));
        assertEquals("no-referrer", redirect.getHeaderField("Referrer-Policy"));
        String session = redirect.getHeaderField("Set-Cookie").split(";")[0];
        redirect.getInputStream().close();
        redirect.disconnect();
        HttpURLConnection editor = request("/", "GET", session);
        assertEquals(200, editor.getResponseCode());
        assertEquals("same-origin", editor.getHeaderField("Referrer-Policy"));
        assertFalse(body(editor).contains("action=\"/login\""));
        editor.disconnect();
    }

    @Test public void loginAcceptsKeyOrFullLinkAndProtectsOtherRequests() throws Exception {
        for (String input : new String[]{token, "  " + origin + "/?token=" + token + "  "}) {
            String response = loginWithForm(input, origin);
            assertTrue(response, response.startsWith("HTTP/1.1 303"));
            assertTrue(response, response.toLowerCase().contains("location: /"));
            assertTrue(response, response.contains("apkeditor_session=" + token));
            assertTrue(response, response.contains("HttpOnly"));
            assertTrue(response, response.contains("SameSite=Lax"));
            assertEquals(200, status(request("/listFiles", "GET", "apkeditor_session=" + token)));
        }
        String invalid = loginWithForm("wrong", origin);
        assertTrue(invalid, invalid.startsWith("HTTP/1.1 403"));
        assertFalse(invalid, invalid.toLowerCase().contains("set-cookie:"));
        assertFalse(invalid, invalid.contains("wrong"));
        assertTrue(loginWithForm(token, "http://evil.example").startsWith("HTTP/1.1 403"));
        assertTrue(loginWithForm(token, null).startsWith("HTTP/1.1 403"));
        assertTrue(loginWithForm(token, "null").startsWith("HTTP/1.1 403"));
    }

    @Test public void rejectsOversizedSaveBeforeReadingBody() throws Exception {
        try (java.net.Socket socket = new java.net.Socket("127.0.0.1", server.getListeningPort())) {
            socket.setSoTimeout(3000);
            String request = "POST /saveFile HTTP/1.1\r\nHost: 127.0.0.1:" + server.getListeningPort()
                    + "\r\nCookie: " + cookie + "\r\nOrigin: " + origin + "\r\nX-Apkeditor-Csrf: " + token
                    + "\r\nContent-Type: application/x-www-form-urlencoded\r\nContent-Length: 9000000\r\nConnection: close\r\n\r\n";
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            assertTrue(in.readLine().contains("400"));
            while (in.readLine() != null) { }
        }
    }

    @Test public void delayedRequestDoesNotBlockFolderNavigation() throws Exception {
        assertTrue(new File(project, "kotlin").mkdir());
        java.util.concurrent.CountDownLatch parsingStarted = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch finishParsing = new java.util.concurrent.CountDownLatch(1);
        Map<String, String> headers = new java.util.HashMap<>();
        headers.put("host", "127.0.0.1:" + server.getListeningPort());
        headers.put("cookie", cookie);
        headers.put("origin", origin);
        headers.put("x-apkeditor-csrf", token);
        headers.put("content-type", "application/x-www-form-urlencoded");
        headers.put("content-length", "16");
        fi.iki.elonen.NanoHTTPD.IHTTPSession delayed = (fi.iki.elonen.NanoHTTPD.IHTTPSession)
                java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class<?>[]{fi.iki.elonen.NanoHTTPD.IHTTPSession.class}, (proxy, method, args) -> {
                            switch (method.getName()) {
                                case "getUri": return "/saveFile";
                                case "getMethod": return fi.iki.elonen.NanoHTTPD.Method.POST;
                                case "getHeaders": return headers;
                                case "getParms": return new java.util.HashMap<String, String>();
                                case "parseBody": parsingStarted.countDown(); finishParsing.await(); return null;
                                default: return null;
                            }
                        });
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<?> blocked = pool.submit(() -> server.serve(delayed));
            assertTrue("delayed request did not reach parseBody", parsingStarted.await(3, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(503, server.serve(delayed).getStatus().getRequestStatus());
            // This uses a real HTTP connection while the other request has not finished.
            HttpURLConnection folderResponse = request("/filetree.htm?node=kotlin", "GET", cookie);
            folderResponse.setReadTimeout(1200);
            assertEquals(200, folderResponse.getResponseCode());
            assertTrue(body(folderResponse).contains("kotlin"));
            folderResponse.disconnect();
            finishParsing.countDown();
            blocked.get(3, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            finishParsing.countDown();
            pool.shutdownNow();
        }
    }

    @Test public void slowFolderDoesNotBlockOtherFolderOrRootRequests() throws Exception {
        assertTrue(new File(project, "slow-folder").mkdir());
        assertTrue(new File(project, "kotlin").mkdir());
        java.util.concurrent.CountDownLatch listingStarted = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch finishListing = new java.util.concurrent.CountDownLatch(1);
        HttpServer slowServer = new HttpServer(web.getPath(), project.getPath(), 0) {
            @Override String renderFileNavigation(String node) throws java.io.IOException {
                if ("slow-folder".equals(node)) {
                    listingStarted.countDown();
                    try { finishListing.await(); }
                    catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new java.io.IOException(e); }
                }
                return super.renderFileNavigation(node);
            }
        };
        slowServer.start();
        String base = "http://127.0.0.1:" + slowServer.getListeningPort();
        String localToken = slowServer.getServiceURL().split("token=")[1];
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<Integer> delayed = pool.submit(() -> {
                HttpURLConnection c = (HttpURLConnection) new URL(base + "/filetree.htm?node=slow-folder").openConnection();
                c.setRequestProperty("Cookie", "apkeditor_session=" + localToken);
                c.setReadTimeout(5000);
                return status(c);
            });
            assertTrue(listingStarted.await(3, java.util.concurrent.TimeUnit.SECONDS));
            for (String path : new String[]{"/filetree.htm?node=kotlin", "/"}) {
                HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
                c.setRequestProperty("Cookie", "apkeditor_session=" + localToken);
                c.setReadTimeout(1200);
                assertEquals(path, 200, status(c));
            }
            finishListing.countDown();
            assertEquals(200, delayed.get(3, java.util.concurrent.TimeUnit.SECONDS).intValue());
        } finally {
            finishListing.countDown();
            pool.shutdownNow();
            slowServer.stop();
        }
    }

    @Test public void limitsConcurrentLargeReadsWithoutBlockingNavigation() throws Exception {
        Files.write(new File(project, "large.txt").toPath(), "data".getBytes(StandardCharsets.UTF_8));
        assertTrue(new File(project, "kotlin").mkdir());
        java.util.concurrent.CountDownLatch readStarted = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch finishRead = new java.util.concurrent.CountDownLatch(1);
        HttpServer slowServer = new HttpServer(web.getPath(), project.getPath(), 0) {
            @Override String readEditableText(File file) throws java.io.IOException {
                readStarted.countDown();
                try { finishRead.await(); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new java.io.IOException(e); }
                return super.readEditableText(file);
            }
        };
        slowServer.start();
        String base = "http://127.0.0.1:" + slowServer.getListeningPort();
        String localToken = slowServer.getServiceURL().split("token=")[1];
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<Integer> first = pool.submit(() -> {
                HttpURLConnection c = (HttpURLConnection) new URL(base + "/fileData?path=large.txt").openConnection();
                c.setRequestProperty("Cookie", "apkeditor_session=" + localToken);
                c.setReadTimeout(5000);
                return status(c);
            });
            assertTrue(readStarted.await(3, java.util.concurrent.TimeUnit.SECONDS));
            HttpURLConnection nav = (HttpURLConnection) new URL(base + "/filetree.htm?node=kotlin").openConnection();
            nav.setRequestProperty("Cookie", "apkeditor_session=" + localToken);
            nav.setReadTimeout(1200);
            assertEquals(200, status(nav));
            HttpURLConnection second = (HttpURLConnection) new URL(base + "/fileData?path=large.txt").openConnection();
            second.setRequestProperty("Cookie", "apkeditor_session=" + localToken);
            second.setReadTimeout(4000);
            assertEquals(503, status(second));
            finishRead.countDown();
            assertEquals(200, first.get(3, java.util.concurrent.TimeUnit.SECONDS).intValue());
        } finally {
            finishRead.countDown();
            pool.shutdownNow();
            slowServer.stop();
        }
    }

    @Test public void projectChangeRevokesRequestWhoseBodyIsStillArriving() throws Exception {
        File oldFile = new File(project, "same.txt");
        Files.write(oldFile.toPath(), "old-project".getBytes(StandardCharsets.UTF_8));
        File nextProject = folder.newFolder("next-project");
        File nextFile = new File(nextProject, "same.txt");
        Files.write(nextFile.toPath(), "new-project".getBytes(StandardCharsets.UTF_8));
        java.util.concurrent.CountDownLatch parsingStarted = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch finishParsing = new java.util.concurrent.CountDownLatch(1);
        Map<String, String> headers = new java.util.HashMap<>();
        headers.put("host", "127.0.0.1:" + server.getListeningPort());
        headers.put("cookie", cookie);
        headers.put("origin", origin);
        headers.put("x-apkeditor-csrf", token);
        headers.put("content-type", "application/x-www-form-urlencoded");
        headers.put("content-length", "40");
        Map<String, String> params = new java.util.HashMap<>();
        params.put("path", "same.txt");
        params.put("content", "unauthorized change");
        fi.iki.elonen.NanoHTTPD.IHTTPSession delayed = (fi.iki.elonen.NanoHTTPD.IHTTPSession)
                java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class<?>[]{fi.iki.elonen.NanoHTTPD.IHTTPSession.class}, (proxy, method, args) -> {
                            switch (method.getName()) {
                                case "getUri": return "/saveFile";
                                case "getMethod": return fi.iki.elonen.NanoHTTPD.Method.POST;
                                case "getHeaders": return headers;
                                case "getParms": return params;
                                case "parseBody": parsingStarted.countDown(); finishParsing.await(); return null;
                                default: return null;
                            }
                        });
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Future<fi.iki.elonen.NanoHTTPD.Response> delayedResponse = pool.submit(() -> server.serve(delayed));
            assertTrue(parsingStarted.await(3, java.util.concurrent.TimeUnit.SECONDS));
            java.util.concurrent.Future<?> switchProject = pool.submit(() -> server.setProjectDirectory(nextProject.getPath()));
            switchProject.get(2, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(403, status(request("/filetree.htm", "GET", cookie)));
            finishParsing.countDown();
            assertEquals(403, delayedResponse.get(3, java.util.concurrent.TimeUnit.SECONDS).getStatus().getRequestStatus());
            assertEquals("old-project", new String(Files.readAllBytes(oldFile.toPath()), StandardCharsets.UTF_8));
            assertEquals("new-project", new String(Files.readAllBytes(nextFile.toPath()), StandardCharsets.UTF_8));
        } finally {
            finishParsing.countDown();
            pool.shutdownNow();
        }
    }

    @Test public void rejectsReboundHostHeader() throws Exception {
        try (java.net.Socket socket = new java.net.Socket("127.0.0.1", server.getListeningPort())) {
            socket.setSoTimeout(3000);
            String request = "GET /listFiles HTTP/1.1\r\nHost: attacker.example:" + server.getListeningPort()
                    + "\r\nCookie: " + cookie + "\r\nConnection: close\r\n\r\n";
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            assertTrue(in.readLine().contains("403"));
            while (in.readLine() != null) { }
        }
    }

    @Test public void mobileInterfaceIsServedAndUnsupportedBinaryHasAnExplanation() throws Exception {
        String index = body(request("/", "GET", cookie));
        assertTrue(index.contains("width=device-width"));
        assertTrue(index.contains("showTree()"));
        assertTrue(index.contains("showEditor()"));
        assertTrue(index.contains("data-tree-url"));
        assertTrue(index.contains("id=\"sidebar\""));
        assertTrue(index.contains("id=\"back\""));
        assertTrue(index.contains("id=\"folder-status\""));
        assertTrue(index.contains("function ensureAce()"));
        assertFalse(index.contains("<script src=\"/src-min-noconflict/ace.js\""));
        assertFalse(index.contains("<iframe"));
        String tree = body(request("/filetree.htm", "GET", cookie));
        assertTrue(index.contains("min-height: 48px"));
        assertFalse(tree.contains("tree.jquery.js"));
        assertTrue(new File(project, "empty-folder").mkdir());
        JsonArray entries = JsonParser.parseString(body(request("/listFiles", "GET", cookie))).getAsJsonArray();
        assertTrue(entries.get(0).getAsJsonObject().get("is_directory").getAsBoolean());
        assertEquals("empty-folder", entries.get(0).getAsJsonObject().get("name").getAsString());
        Files.write(new File(project, "classes.dex").toPath(), new byte[]{0x64, 0x65, 0x78});
        String unsupported = body(request("/readFile?path=classes.dex", "GET", cookie));
        assertTrue(unsupported.contains("classes.dex"));
        assertTrue(unsupported.contains("нельзя открыть как текст"));
    }

    @Test public void diagnosticsChecksRealServerWithoutLeakingCredentialsOrFiles() throws Exception {
        String filename = "private-project-file.txt";
        Files.write(new File(project, filename).toPath(), "secret-file-content".getBytes(StandardCharsets.UTF_8));
        String report = WebServerDiagnostics.collect(server.getServiceURL());
        assertTrue(report, report.contains("Sign-in: HTTP 303"));
        assertTrue(report, report.contains("Root: HTTP 200"));
        assertTrue(report, report.contains("Folder: HTTP 200"));
        assertTrue(report, report.contains("NanoHttpd Main Listener"));
        assertFalse(report.contains(token));
        assertFalse(report.contains(origin));
        assertFalse(report.contains(filename));
        assertFalse(report.contains("secret-file-content"));
        assertFalse(report.contains(project.getAbsolutePath()));
    }

    @Test public void diagnosticsReportsSlowFolderAndNeverIncludesPrivateLink() throws Exception {
        java.util.concurrent.CountDownLatch unblock = new java.util.concurrent.CountDownLatch(1);
        HttpServer blockedServer = new HttpServer(web.getPath(), project.getPath(), 0) {
            @Override String renderFileNavigation(String node) throws java.io.IOException {
                try { unblock.await(); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new java.io.IOException(e); }
                return null;
            }
        };
        blockedServer.start();
        try {
            String url = blockedServer.getServiceURL();
            String report = WebServerDiagnostics.collect(url);
            assertTrue(report, report.contains("Sign-in: HTTP 303"));
            assertTrue(report, report.contains("Root: headers / SocketTimeoutException"));
            assertTrue(report, report.contains("Folder: headers / SocketTimeoutException"));
            assertTrue(report, report.contains("renderFileNavigation"));
            assertFalse(report.contains(url));
            assertFalse(report.contains(url.substring(url.indexOf("token=") + 6)));
        } finally {
            unblock.countDown();
            blockedServer.stop();
        }
    }

    @Test public void webServiceIsForegroundAndCanBeStoppedWithoutOpeningBrowser() throws Exception {
        File root = new File("httpServer/src/main/java/com/gmail/heagoo/httpserver");
        if (!root.isDirectory()) root = new File("src/main/java/com/gmail/heagoo/httpserver");
        String service = new String(Files.readAllBytes(new File(root, "HttpService.java").toPath()), StandardCharsets.UTF_8);
        String manager = new String(Files.readAllBytes(new File(root, "HttpServiceManager.java").toPath()), StandardCharsets.UTF_8);
        File manifestFile = new File("apkEditorPlus/src/main/AndroidManifest.xml");
        if (!manifestFile.isFile()) manifestFile = new File("../apkEditorPlus/src/main/AndroidManifest.xml");
        String manifest = new String(Files.readAllBytes(manifestFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(manager.contains("activity.startForegroundService(intent)"));
        assertTrue(service.contains("startInForeground();"));
        assertTrue(service.contains("FOREGROUND_SERVICE_TYPE_DATA_SYNC"));
        assertTrue(service.contains("public void onTimeout(int startId, int foregroundServiceType)"));
        assertTrue(service.contains("stopForeground(true)"));
        assertTrue(service.contains("PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE"));
        assertTrue(service.contains("new Intent(this, HttpService.class).setAction(ACTION_STOP)"));
        assertTrue(service.contains(".addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.web_server_stop), stopAction)"));
        assertTrue(service.contains("if (ACTION_STOP.equals(intent.getAction()))"));
        assertTrue(service.contains("stopRunningServer();"));
        assertTrue(manager.contains("if (binder.getURL() == null)"));
        assertTrue(manifest.contains("android:name=\"com.gmail.heagoo.httpserver.HttpService\" android:exported=\"false\" android:foregroundServiceType=\"dataSync\""));
    }

    @Test public void touchScrollAssetRequiresAuthorizationAndIsBundled() throws Exception {
        assertEquals(403, status(request("/touch-scroll.js", "GET", null)));
        String script = body(request("/touch-scroll.js", "GET", cookie));
        assertTrue(script.contains("installAceTouchInertia"));
        File managerFile = new File("httpServer/src/main/java/com/gmail/heagoo/httpserver/HttpServiceManager.java");
        if (!managerFile.isFile()) managerFile = new File("src/main/java/com/gmail/heagoo/httpserver/HttpServiceManager.java");
        String manager = new String(Files.readAllBytes(managerFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(manager.contains("http_server_mobile_v9"));
        assertTrue(manager.contains("\"touch-scroll.js\""));
    }

    @Test public void dialogOpensBrowserOnlyAfterButtonPress() throws Exception {
        File sourceFile = new File("httpServer/src/main/java/com/gmail/heagoo/httpserver/HttpServiceManager.java");
        if (!sourceFile.isFile()) sourceFile = new File("src/main/java/com/gmail/heagoo/httpserver/HttpServiceManager.java");
        String source = new String(Files.readAllBytes(sourceFile.toPath()), StandardCharsets.UTF_8);
        int start = source.indexOf("private void showDialog(");
        int end = source.indexOf("private void openInBrowser(", start);
        assertTrue(start >= 0 && end > start);
        String dialog = source.substring(start, end);
        assertTrue(dialog.contains(".setPositiveButton(R.string.web_server_open_local, (dialog, which) -> openInBrowser(activity, strURL))"));
        assertEquals(dialog.indexOf("openInBrowser("), dialog.lastIndexOf("openInBrowser("));
    }

    @Test public void fileBrowserEscapesNamesAndKeepsNavigationInsideProject() throws Exception {
        String dirName = "__ENTRIES__ & <folder>";
        File dir = new File(project, dirName);
        assertTrue(dir.mkdir());
        String fileName = "__LOCATION__ & \"test\".txt";
        Files.write(new File(dir, fileName).toPath(), "test".getBytes(StandardCharsets.UTF_8));
        String root = body(request("/filetree.htm", "GET", cookie));
        assertTrue(root.contains("/filetree.htm?node=" + enc(dirName)));
        assertTrue(root.contains("__ENTRIES__ &amp; &lt;folder&gt;"));
        String nested = body(request("/filetree.htm?node=" + enc(dirName), "GET", cookie));
        assertTrue(nested.contains("__ENTRIES__ &amp; &lt;folder&gt;"));
        assertTrue(nested.contains("/readFile?path=" + enc(dirName + "/" + fileName)));
        assertTrue(nested.contains("__LOCATION__ &amp; &quot;test&quot;.txt"));
        assertTrue(nested.contains("data-parent=\"true\" data-tree-url=\"/filetree.htm\" href=\"/\""));
        String index = body(request("/?node=" + enc(dirName), "GET", cookie));
        assertTrue(index.contains("__ENTRIES__ &amp; &lt;folder&gt;"));
        assertTrue(index.contains("__LOCATION__ &amp; &quot;test&quot;.txt"));
        assertFalse(index.contains("__FILE_NAV__"));
        assertEquals(404, status(request("/?node=" + enc("../"), "GET", cookie)));
        assertFalse(nested.contains("<folder>"));
        assertEquals(404, status(request("/filetree.htm?node=" + enc("../"), "GET", cookie)));
    }

    @Test public void fileDataIsAuthenticatedBoundedAndKeepsUtf8Content() throws Exception {
        String name = "тест & file.smali";
        String text = ".class public Ltest;\r\n# Привет <script>\n";
        Files.write(new File(project, name).toPath(), text.getBytes(StandardCharsets.UTF_8));
        assertEquals(403, status(request("/fileData?path=" + enc(name), "GET", null)));
        assertEquals(404, status(request("/fileData?path=" + enc("../outside.txt"), "GET", cookie)));
        com.google.gson.JsonObject data = JsonParser.parseString(body(request("/fileData?path=" + enc(name), "GET", cookie))).getAsJsonObject();
        assertEquals(name, data.get("path").getAsString());
        assertEquals("text", data.get("kind").getAsString());
        assertEquals("smali", data.get("mode").getAsString());
        assertEquals(text, data.get("content").getAsString());
        File huge = new File(project, "large.smali");
        try (java.io.RandomAccessFile output = new java.io.RandomAccessFile(huge, "rw")) {
            output.setLength(HttpServer.MAX_EDIT_BYTES + 1L);
        }
        assertEquals(400, status(request("/fileData?path=large.smali", "GET", cookie)));
        assertEquals(400, status(request("/readFile?path=large.smali", "GET", cookie)));
        assertEquals(200, status(request("/listFiles", "GET", cookie)));
    }

    @Test public void additionalSyntaxModesAreBundledOffline() throws Exception {
        File assets = new File("httpServer/src/main/assets/web");
        if (!assets.isDirectory()) assets = new File("src/main/assets/web");
        assertTrue(new File(assets, "ACE-LICENSE.txt").isFile());
        assertTrue(new File(assets, "mode-smali.js").isFile());
        try (ZipFile modes = new ZipFile(new File(assets, "ace-extra-modes.zip"))) {
            for (String name : new String[]{"ext-modelist.js", "mode-json.js", "mode-yaml.js", "mode-groovy.js",
                    "mode-markdown.js", "mode-xml.js", "mode-java.js", "mode-kotlin.js"}) {
                assertNotNull(name, modes.getEntry(name));
            }
            java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = modes.entries();
            int count = 0;
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                assertFalse(name.contains("/"));
                assertFalse(name.contains("\\"));
                assertTrue(name, name.equals("ext-modelist.js") || name.startsWith("mode-"));
                count++;
            }
            assertTrue(count > 100);
        }
    }

    @Test public void recognizesTextBeyondOriginalExtensionsWithoutDecodingBinary() throws Exception {
        Files.write(new File(project, "build.gradle").toPath(), "plugins { id 'test' }\n".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(project, "strings.json").toPath(), "{\"key\":\"value\"}\n".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(project, "custom.unknown").toPath(), "текст\r\n".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(project, "bad.unknown").toPath(), new byte[]{(byte) 0xff, 0});
        Files.write(new File(project, "bin.unknown").toPath(), new byte[]{'a', 0, 'b'});
        Files.write(new File(project, "classes.dex").toPath(), "dex\n".getBytes(StandardCharsets.UTF_8));
        for (String name : new String[]{"build.gradle", "strings.json", "custom.unknown"}) {
            com.google.gson.JsonObject data = JsonParser.parseString(body(request("/fileData?path=" + name, "GET", cookie))).getAsJsonObject();
            assertEquals(name, "text", data.get("kind").getAsString());
            assertEquals(name, "auto", data.get("mode").getAsString());
        }
        for (String name : new String[]{"bad.unknown", "bin.unknown", "classes.dex"}) {
            com.google.gson.JsonObject data = JsonParser.parseString(body(request("/fileData?path=" + name, "GET", cookie))).getAsJsonObject();
            assertEquals(name, "unsupported", data.get("kind").getAsString());
        }
        assertTrue(body(request("/readFile?path=bin.unknown", "GET", cookie)).contains("нельзя открыть как текст"));
    }

    @Test public void preservesContentAndEscapesFilenames() throws Exception {
        String name = "файл & \"quote\".txt";
        String text = "\n&amp; <script>привет</script>\r\n";
        Files.write(new File(project, name).toPath(), text.getBytes(StandardCharsets.UTF_8));
        JsonArray entries = JsonParser.parseString(body(request("/listFiles", "GET", cookie))).getAsJsonArray();
        assertEquals(name, entries.get(0).getAsJsonObject().get("id").getAsString());
        HttpURLConnection editorResponse = request("/readFile?path=" + enc(name), "GET", cookie);
        assertEquals("same-origin", editorResponse.getHeaderField("Referrer-Policy"));
        String editor = body(editorResponse);
        editorResponse.disconnect();
        assertTrue(editor.contains(Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8))));
        assertTrue(editor.contains("&amp; &quot;quote&quot;.txt"));
        assertFalse(editor.contains("<script>привет</script>"));
        assertTrue(editor.contains("X-Apkeditor-Csrf"));
        assertTrue(editor.contains("Your edits are still open"));
        String listing = body(request("/filetree.htm", "GET", cookie));
        assertTrue(listing.contains("/readFile?path=" + enc(name)));
        assertTrue(listing.contains("data-file-url=\"/fileData?path=" + enc(name) + "\""));
        assertTrue(listing.contains("&amp; &quot;quote&quot;.txt"));
        assertEquals(404, status(request("/filetree.htm?node=..", "GET", cookie)));
        assertTrue(body(request("/", "GET", cookie)).contains("data-tree-url"));
    }
}
