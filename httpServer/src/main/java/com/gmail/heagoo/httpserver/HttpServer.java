package com.gmail.heagoo.httpserver;

import com.gmail.heagoo.common.FileUtil;
import com.gmail.heagoo.common.TextFileReader;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fi.iki.elonen.NanoHTTPD;

public class HttpServer extends NanoHTTPD {
    public static final int DEFAULT_PORT = 8000;
    private static final String TAG = "HttpServer";
    private static final String[] customizedUris = new String[]{
            "/listFiles",
            "/readFile",
            "/fileData",
            "/readImage",
            "/saveFile"
    };
    private final String bindAddress;
    private String httpDirectory;
    private String projectDirectory;
    private volatile String editorTemplate = null;
    private final java.util.concurrent.locks.ReentrantReadWriteLock stateLock = new java.util.concurrent.locks.ReentrantReadWriteLock();
    private final Object saveLock = new Object();
    private final java.util.concurrent.Semaphore loginBodySlot = new java.util.concurrent.Semaphore(1);
    private final java.util.concurrent.Semaphore saveBodySlot = new java.util.concurrent.Semaphore(1);
    private final java.util.concurrent.Semaphore fileReadSlot = new java.util.concurrent.Semaphore(1);
    private volatile String sessionToken = randomToken();
    private static final Gson JSON = new Gson();
    private static final long MAX_REQUEST_BYTES = 8 * 1024 * 1024;
    static final int MAX_EDIT_BYTES = 4 * 1024 * 1024;
    private static final Response.IStatus SERVICE_UNAVAILABLE = new Response.IStatus() {
        @Override public int getRequestStatus() { return 503; }
        @Override public String getDescription() { return "503 Service Unavailable"; }
    };
    private static final Response.IStatus SEE_OTHER = new Response.IStatus() {
        @Override public int getRequestStatus() { return 303; }
        @Override public String getDescription() { return "303 See Other"; }
    };

    private static String randomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) out.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        return out.toString();
    }

    private boolean tokenEquals(String candidate) {
        return candidate != null && MessageDigest.isEqual(sessionToken.getBytes(StandardCharsets.UTF_8),
                candidate.getBytes(StandardCharsets.UTF_8));
    }

    private boolean authorized(Map<String, String> headers) {
        String cookie = headers.get("cookie");
        if (cookie == null) return false;
        for (String part : cookie.split(";")) {
            String value = part.trim();
            if (value.startsWith("apkeditor_session=") && tokenEquals(value.substring(18))) return true;
        }
        return false;
    }

    private boolean validHost(String host) {
        return (bindAddress + ":" + getListeningPort()).equals(host);
    }

    private Response reject(Response.IStatus status, String message) {
        Response response = newFixedLengthResponse(status, "text/plain; charset=utf-8", message);
        response.addHeader("Cache-Control", "no-store");
        return response;
    }

    public HttpServer(String httpDirectory, String projectDirectory) {
        this(httpDirectory, projectDirectory, DEFAULT_PORT);
    }

    HttpServer(String httpDirectory, String projectDirectory, int port) {
        this(httpDirectory, projectDirectory, port, "127.0.0.1");
    }

    HttpServer(String httpDirectory, String projectDirectory, int port, String bindAddress) {
        super(bindAddress, port);
        this.bindAddress = bindAddress;
        this.httpDirectory = httpDirectory;
        this.projectDirectory = projectDirectory;
    }

    @Override
    public Response serve(IHTTPSession session) {
        boolean hasBody = session.getMethod() == Method.POST
                && ("/login".equals(session.getUri()) || "/saveFile".equals(session.getUri()));
        java.util.concurrent.Semaphore bodySlot = null;
        if (hasBody) {
            // Never hold the project lock while waiting for an untrusted body.
            Response failure;
            stateLock.readLock().lock();
            try { failure = validatePostHeaders(session); }
            finally { stateLock.readLock().unlock(); }
            if (failure != null) return addResponseHeaders(session, failure);
            bodySlot = "/login".equals(session.getUri()) ? loginBodySlot : saveBodySlot;
            if (!bodySlot.tryAcquire()) {
                return addResponseHeaders(session, reject(SERVICE_UNAVAILABLE,
                        "Сервер занят обработкой другого запроса. Повторите попытку. / Server busy; please retry."));
            }
        }
        try {
            if (hasBody) {
                try { session.parseBody(new HashMap<String, String>()); }
                catch (Exception e) {
                    return addResponseHeaders(session, reject(Response.Status.BAD_REQUEST, "Invalid request body"));
                }
            }
            // Reauthorize after reading, so an old request cannot write a new project.
            stateLock.readLock().lock();
            try { return addResponseHeaders(session, handle(session)); }
            finally { stateLock.readLock().unlock(); }
        } finally {
            if (bodySlot != null) bodySlot.release();
        }
    }

    private Response addResponseHeaders(IHTTPSession session, Response response) {
        response.addHeader("Cache-Control", "no-store");
        // no-referrer can make browsers send Origin: null on form submissions.
        // Permit same-origin referrers on pages, but never forward the
        // token-bearing URL from the sign-in redirect.
        boolean tokenRedirect = session.getMethod() == Method.GET && "/".equals(session.getUri())
                && tokenEquals(session.getParms().get("token"));
        response.addHeader("Referrer-Policy", tokenRedirect ? "no-referrer" : "same-origin");
        response.addHeader("X-Content-Type-Options", "nosniff");
        return response;
    }

    /** Called before and after parsing to prevent stale sessions writing after a project change. */
    private Response validatePostHeaders(IHTTPSession session) {
        Map<String, String> headers = session.getHeaders();
        String host = headers.get("host");
        if (!validHost(host)) return reject(Response.Status.FORBIDDEN, "Invalid host");
        boolean login = "/login".equals(session.getUri());
        if (!login && !authorized(headers)) return reject(Response.Status.FORBIDDEN, "Authorization required");
        if (!("http://" + host).equals(headers.get("origin"))
                || (!login && !tokenEquals(headers.get("x-apkeditor-csrf")))) {
            return reject(Response.Status.FORBIDDEN, login ? "Invalid request origin" : "Invalid request origin or token");
        }
        String contentType = headers.get("content-type");
        if (headers.containsKey("transfer-encoding") || contentType == null
                || !contentType.toLowerCase(java.util.Locale.ROOT).split(";", 2)[0].trim()
                        .equals("application/x-www-form-urlencoded")) {
            return reject(Response.Status.BAD_REQUEST, "Invalid content type");
        }
        try {
            long length = Long.parseLong(headers.get("content-length"));
            if (length < 0 || length > (login ? 4096 : MAX_REQUEST_BYTES)) {
                return reject(Response.Status.BAD_REQUEST, "Request too large");
            }
        } catch (RuntimeException e) {
            return reject(Response.Status.BAD_REQUEST, "Invalid request body");
        }
        return null;
    }

    private Response handle(IHTTPSession session) {
        String uri = session.getUri();
        Map<String, String> headers = session.getHeaders();
        String host = headers.get("host");
        if (!validHost(host)) return reject(Response.Status.FORBIDDEN, "Invalid host");
        if (session.getMethod() == Method.GET && "/".equals(uri)
                && tokenEquals(session.getParms().get("token"))) {
            return openSession();
        }
        if (session.getMethod() == Method.POST && "/login".equals(uri)) {
            Response failure = validatePostHeaders(session);
            return failure != null ? failure : login(session, host);
        }
        if (!authorized(headers)) {
            if (session.getMethod() == Method.GET && "/".equals(uri)) {
                boolean invalid = session.getParms().containsKey("token");
                return loginPage(invalid);
            }
            return reject(Response.Status.FORBIDDEN, "Authorization required");
        }
        if ("/saveFile".equals(uri)) {
            if (session.getMethod() != Method.POST) return reject(Response.Status.METHOD_NOT_ALLOWED, "POST required");
            Response failure = validatePostHeaders(session);
            if (failure != null) return failure;
        } else if (session.getMethod() != Method.GET) {
            return reject(Response.Status.METHOD_NOT_ALLOWED, "GET required");
        }
        Map<String, String> parms = session.getParms();
        try {
            if (isDynamicUri(uri)) {
                switch (uri) {
                    case "/listFiles":
                        return listFiles(parms);
                    case "/readFile":
                        return readTextWithLimit(parms, false);
                    case "/fileData":
                        return readTextWithLimit(parms, true);
                    case "/readImage":
                        return readImage(parms);
                    case "/saveFile":
                        synchronized (saveLock) { return saveTextFile(parms); }
                }
            } else {
                // Static resources
                String filePath = getFilePath(uri); // 根据url获取文件路径

                if (filePath == null) {
                    return notFound();
                }

                File file = new File(filePath);
                if ("/".equals(uri) && file.isFile()) {
                    return showIndex(file, parms);
                }
                if ("/filetree.htm".equals(uri) && file.isFile()) {
                    return browseFiles(file, parms);
                }
                if (file.isFile()) {
                    LogUtil.d(TAG, "file path = " + file.getAbsolutePath());

                    //Mine Type: image/jpg, video/mp4, etc
                    String mimeType = getMimeType(filePath);

                    Response res = null;
                    InputStream is = new FileInputStream(file);
                    res = newFixedLengthResponse(Response.Status.OK, mimeType, is, is.available());
                    return res;
                } else {
                    LogUtil.d(TAG, "Cannot find" + file.getAbsolutePath());
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return notFound();
    }

    private Response openSession() {
        Response response = newFixedLengthResponse(SEE_OTHER, "text/plain", "Opening editor");
        response.addHeader("Location", "/");
        // Lax permits the top-level GET after a browser opens the link from an
        // external app. Strict suppresses the cookie on that redirect. Writes
        // remain POST-only and require both the same Origin and CSRF token.
        response.addHeader("Set-Cookie", "apkeditor_session=" + sessionToken + "; HttpOnly; SameSite=Lax; Path=/");
        return response;
    }

    private Response login(IHTTPSession session, String host) {
        String value = session.getParms().get("token");
        if (value != null) {
            value = value.trim();
            String prefix = "http://" + host + "/?token=";
            if (value.startsWith(prefix)) value = value.substring(prefix.length());
        }
        return tokenEquals(value) ? openSession() : loginPage(true);
    }

    private Response loginPage(boolean invalid) {
        String error = invalid ? "<p class=\"error\">Неверная ссылка или ключ. / Invalid link or key.</p>" : "";
        String html = "<!doctype html><html lang=\"ru\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>APK Editor — вход / sign in</title>"
                + "<style>body{font:16px system-ui,sans-serif;background:#101923;color:#e8eff9;margin:0;padding:24px}"
                + "main{max-width:520px;margin:6vh auto;background:#1b2736;padding:24px;border-radius:14px}"
                + "h1{font-size:1.35em}p{line-height:1.5}input{box-sizing:border-box;width:100%;padding:12px;"
                + "font:inherit;border:1px solid #8da7d5;border-radius:8px;background:#101923;color:#fff}"
                + "button{margin-top:14px;padding:10px 24px;font:inherit;border:0;border-radius:8px;"
                + "background:#9bb8ff;color:#101923}.error{color:#ffb4ab}.hint{color:#c5d0df}</style></head>"
                + "<body><main><h1>Веб-редактор / Web editor</h1>"
                + "<p>Для входа вставьте полную личную ссылку или ключ из приложения APK Editor Plus.</p>"
                + "<p class=\"hint\">Paste the private link or access key shown in APK Editor Plus.</p>"
                + error + "<form method=\"post\" action=\"/login\">"
                + "<label for=\"token\">Ссылка или ключ / Link or key</label>"
                + "<input id=\"token\" name=\"token\" type=\"password\" required maxlength=\"1024\" "
                + "autocomplete=\"off\" autocapitalize=\"none\" spellcheck=\"false\">"
                + "<button type=\"submit\">Войти / Sign in</button></form>"
                + "<p class=\"hint\">HTTP не шифруется. Используйте только доверенную сеть. "
                + "HTTP is not encrypted; use a trusted network.</p></main></body></html>";
        Response response = newFixedLengthResponse(invalid ? Response.Status.FORBIDDEN : Response.Status.OK,
                "text/html; charset=utf-8", html);
        response.addHeader("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'");
        response.addHeader("X-Frame-Options", "DENY");
        return response;
    }

    private Response saveTextFile(Map<String, String> params) {
        String relativePath = params.get("path");
        String content = params.get("content");

        if (relativePath != null && content != null) {
            File file;
            try {
                file = resolveProjectFile(relativePath);
            } catch (IOException e) {
                return notFound();
            }
            if (file.isFile() && file.exists()) {
                try {
                    FileUtil.writeToFile(file.getPath(), content.getBytes(StandardCharsets.UTF_8));
                    return newFixedLengthResponse(Response.Status.OK, "text/plain; charset=utf-8", "OK");
                } catch (IOException e) {
                    return reject(Response.Status.INTERNAL_ERROR, "Save failed");
                }
            }
        }

        // TODO
        return notFound();
    }

    private Response readImage(Map<String, String> params) {
        String relativePath = params.get("path");

        File file;
        try {
            file = resolveProjectFile(relativePath);
        } catch (IOException e) {
            return notFound();
        }
        if (!file.exists() || !file.isFile()) {
            return notFound();
        }

        try {
            FileInputStream fis = new FileInputStream(file);
            int size = fis.available();
            return newFixedLengthResponse(Response.Status.OK, getMimeType(relativePath), fis, size);
        } catch (IOException e) {
            return notFound();
        }
    }

    /** Bound simultaneous large-file allocations without blocking folder requests. */
    private Response readTextWithLimit(Map<String, String> params, boolean dataOnly) {
        boolean acquired = false;
        try {
            acquired = fileReadSlot.tryAcquire(2, java.util.concurrent.TimeUnit.SECONDS);
            if (!acquired) return reject(SERVICE_UNAVAILABLE,
                    "Другой файл ещё загружается. Повторите попытку. / Another file is loading; please retry.");
            return dataOnly ? fileData(params) : readFile(params);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return reject(SERVICE_UNAVAILABLE, "Загрузка прервана. / Loading interrupted.");
        } finally {
            if (acquired) fileReadSlot.release();
        }
    }

    private Response readFile(Map<String, String> params) {
        String relativePath = params.get("path");

        File file;
        try {
            file = resolveProjectFile(relativePath);
        } catch (IOException e) {
            return notFound();
        }
        if (!file.exists() || !file.isFile()) {
            return notFound();
        }

        if (isImage(relativePath)) return showImage(relativePath);
        // Detect edit mode
        String editMode = getEditMode(relativePath);
        if (editMode == null) {
            return cannotOpen(relativePath);
        } else { // Show editor
            if (editorTemplate == null) {
                initEditorTemplate();
            }
            try {
                String content = readEditableText(file);
                // Base64 avoids HTML parser entity/newline transformations and script injection.
                String encoded = Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8));
                String html = editorTemplate.replace("__MODE__", editMode)
                        .replace("__CONTENT__", "")
                        .replace("var editor = ace.edit(\"editor\");", "var editor = ace.edit(\"editor\");\n"
                                + "editor.session.setValue(new TextDecoder('utf-8').decode(Uint8Array.from(atob('" + encoded + "'), c => c.charCodeAt(0))));")
                        .replace("type: \"POST\",", "type: \"POST\", headers: {'X-Apkeditor-Csrf': '" + sessionToken + "'},")
                        .replace("error: function(result)\n          {\n            window.location.href = location.href;\n          }",
                                "error: function(result) { alert('Save failed. Your edits are still open.'); }")
                        .replace("__BACK__", escapeHtml(parentDirectoryUrl(relativePath)))
                        .replace("__PATH__", escapeHtml(relativePath));
                return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html);
            } catch (TextFileTooLargeException e) {
                return reject(Response.Status.BAD_REQUEST, "Файл слишком большой для веб-редактора (максимум 4 МиБ). / File exceeds 4 MiB.");
            } catch (NotTextException e) {
                return cannotOpen(relativePath);
            } catch (IOException e) {
                return notFound();
            }
        }
    }

    /** Limit both the size check and the read, even if a file grows during reading. */
    String readEditableText(File file) throws IOException {
        if (file.length() > MAX_EDIT_BYTES) throw new TextFileTooLargeException();
        try (InputStream in = new FileInputStream(file);
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            int total = 0;
            while ((count = in.read(buffer)) != -1) {
                total += count;
                if (total > MAX_EDIT_BYTES) throw new TextFileTooLargeException();
                out.write(buffer, 0, count);
            }
            String text;
            try {
                text = StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                        .decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString();
            } catch (java.nio.charset.CharacterCodingException e) {
                throw new NotTextException();
            }
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c < 32 && c != '\n' && c != '\r' && c != '\t' && c != '\f') throw new NotTextException();
            }
            return text;
        }
    }

    private static class TextFileTooLargeException extends IOException { }
    private static class NotTextException extends IOException { }

    private Response fileData(Map<String, String> params) {
        String path = params.get("path");
        File file;
        try { file = resolveProjectFile(path); }
        catch (IOException e) { return notFound(); }
        if (!file.isFile()) return notFound();
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("path", path);
        String mode = isImage(path) ? null : getEditMode(path);
        if (mode != null) {
            try {
                data.put("kind", "text");
                data.put("mode", mode);
                data.put("content", readEditableText(file));
            } catch (TextFileTooLargeException tooLarge) {
                return reject(Response.Status.BAD_REQUEST, "Файл слишком большой для веб-редактора (максимум 4 МиБ). / File exceeds 4 MiB.");
            } catch (NotTextException nonText) {
                data.clear();
                data.put("path", path);
                data.put("kind", "unsupported");
            } catch (IOException error) {
                return reject(Response.Status.INTERNAL_ERROR, "Не удалось прочитать файл. / Cannot read file.");
            }
        } else {
            data.put("kind", isImage(path) ? "image" : "unsupported");
        }
        return newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", JSON.toJson(data));
    }

    private static String parentDirectoryUrl(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? "/" : "/?node=" + urlEncode(path.substring(0, slash)).replace("_", "%5F");
    }

    private Response cannotOpen(String relativePath) {
        String html = "<html>\n" +
                "<head>\n" +
                "<style type=\"text/css\">\n" +
                "#tip {\n" +
                "    position: absolute;\n" +
                "    margin: auto;\n" +
                "    top: 50%;\n" +
                "    width: 100%;\n" +
                "    height: 100px;\n" +
                "    margin-top: -50px;\n" +
                "}\n" +
                "</style>\n" +
                "</head>\n" +
                "<body>\n" +
                "<a href=\"" + escapeHtml(parentDirectoryUrl(relativePath)) + "\">← Файлы / Files</a>" +
                "<div id=\"tip\"><center>Этот формат нельзя открыть как текст: " + escapeHtml(relativePath) +
                "<br>Cannot open this format as text.</center></div>\n" +
                "</body>\n" +
                "</html>";
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html);
    }

    private Response showImage(String relativePath) {
        String html = "<html>\n" +
                "<head>\n" +
                "<style type=\"text/css\">\n" +
                "img {\n" +
                "    position: absolute;\n" +
                "    margin: auto;\n" +
                "    top: 0;\n" +
                "    left: 0;\n" +
                "    right: 0;\n" +
                "    bottom: 0;\n" +
                "}\n" +
                "</style>\n" +
                "</head>\n" +
                "<body>\n" +
                "<a href=\"" + escapeHtml(parentDirectoryUrl(relativePath)) + "\">← Файлы / Files</a>" +
                "<img src=\"readImage?path=" + urlEncode(relativePath) + "\">\n" +
                "</body>\n" +
                "</html>";
        return newFixedLengthResponse(Response.Status.OK, "text/html", html);
    }

    private boolean isImage(String relativePath) {
        relativePath = relativePath.toLowerCase(java.util.Locale.ROOT);
        return relativePath.endsWith(".png") || relativePath.endsWith(".jpg")
                || relativePath.endsWith(".jpeg")
                || relativePath.endsWith(".gif")
                || relativePath.endsWith(".bmp");
    }

    // ACE editor template
    private void initEditorTemplate() {
        try {
            TextFileReader reader = new TextFileReader(httpDirectory + "/editor.htm");
            editorTemplate = reader.getContents();
        } catch (IOException ignored) {
            editorTemplate =
                    "<html lang=\"en\">\n" +
                            "<head>\n" +
                            "  <meta charset=\"UTF-8\">\n" +
                            "  <meta http-equiv=\"X-UA-Compatible\" content=\"IE=edge,chrome=1\">\n" +
                            "  <title>Editor</title>\n" +
                            "  <style type=\"text/css\" media=\"screen\">\n" +
                            "    body {\n" +
                            "        overflow: hidden;\n" +
                            "    }\n" +
                            "    #editor {\n" +
                            "        margin: 0;\n" +
                            "        position: absolute;\n" +
                            "        top: 0;\n" +
                            "        bottom: 0;\n" +
                            "        left: 0;\n" +
                            "        right: 0;\n" +
                            "    }\n" +
                            "  </style>\n" +
                            "</head>\n" +
                            "<body>\n" +
                            "<pre id=\"editor\">__CONTENT__</pre>\n" +
                            "<script src=\"src-min-noconflict/ace.js\" type=\"text/javascript\" charset=\"utf-8\"></script>\n" +
                            "<script>\n" +
                            "    var editor = ace.edit(\"editor\");\n" +
                            "    editor.session.setUseWrapMode(true);\n" +
                            "    var touchScript = document.createElement('script');\n" +
                            "    touchScript.src = '/touch-scroll.js';\n" +
                            "    touchScript.onload = function() { if (window.installAceTouchInertia) window.installAceTouchInertia(editor); };\n" +
                            "    document.head.appendChild(touchScript);\n" +
                            "    editor.setTheme(\"ace/theme/dreamweaver\");\n" +
                            "    editor.session.setMode(\"ace/mode/__MODE__\");\n" +
                            "</script>\n" +
                            "</body>\n" +
                            "</html>";
        }
    }

    // Known binary extensions are never decoded as text, even if their bytes happen
    // to form UTF-8. Other files are strictly validated before they can be edited.
    private String getEditMode(String relativePath) {
        String lower = relativePath.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".smali")) return "smali";
        String[] binary = {".apk", ".apks", ".aab", ".dex", ".odex", ".vdex", ".oat", ".arsc",
                ".so", ".jar", ".zip", ".class", ".exe", ".dll", ".pdf", ".db", ".sqlite",
                ".sqlite3", ".webp", ".mp3", ".mp4", ".ogg", ".wav", ".ttf", ".otf"};
        for (String suffix : binary) if (lower.endsWith(suffix)) return null;
        return "auto";
    }

    private Response notFound() {
        return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/html", "Not Found!");
    }

    private Response showIndex(File template, Map<String, String> params) throws IOException {
        String node = params.get("node");
        if (node == null) node = "";
        String navigation = renderFileNavigation(node);
        if (navigation == null) return notFound();
        String source = new String(Files.readAllBytes(template.toPath()), StandardCharsets.UTF_8);
        source = source.replace("__CSRF_TOKEN__", sessionToken);
        int slot = source.indexOf("__FILE_NAV__");
        if (slot < 0) return reject(Response.Status.INTERNAL_ERROR, "Invalid browser template");
        String html = source.substring(0, slot) + navigation + source.substring(slot + "__FILE_NAV__".length());
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html);
    }

    private Response browseFiles(File template, Map<String, String> params) throws IOException {
        String node = params.get("node");
        if (node == null) node = "";
        String navigation = renderFileNavigation(node);
        if (navigation == null) return notFound();
        String source = new String(Files.readAllBytes(template.toPath()), StandardCharsets.UTF_8);
        int slot = source.indexOf("__FILE_NAV__");
        if (slot < 0) return reject(Response.Status.INTERNAL_ERROR, "Invalid file browser template");
        String html = source.substring(0, slot) + navigation + source.substring(slot + "__FILE_NAV__".length());
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html);
    }

    /** Server-rendered native links are usable even without JavaScript. */
    String renderFileNavigation(String node) throws IOException {
        File dir;
        try {
            dir = resolveProjectFile(node);
        } catch (IOException e) {
            return null;
        }
        if (!dir.isDirectory()) return null;
        File[] files = dir.listFiles();
        if (files == null) throw new IOException("Cannot list directory");
        List<File> sorted = Arrays.asList(files);
        FileComparator order = new FileComparator();
        Collections.sort(sorted, order);
        StringBuilder entries = new StringBuilder();
        entries.append("<nav aria-label=\"Файлы / Files\"><div class=\"location\">")
                .append(escapeHtml(node.isEmpty() ? "Проект / Project" : node)).append("</div>");
        if (!node.isEmpty()) {
            int slash = node.lastIndexOf('/');
            String parent = slash < 0 ? "" : node.substring(0, slash);
            appendFolderLink(entries, parent, "Назад / Up", "←", true);
        }
        for (File child : sorted) {
            String path = node.isEmpty() ? child.getName() : node + "/" + child.getName();
            if (order.isDirectory(child)) {
                appendFolderLink(entries, path, child.getName(), "▸", false);
            } else {
                entries.append("<a class=\"entry\" data-file-url=\"/fileData?path=")
                        .append(escapeHtml(urlEncode(path)))
                        .append("\" href=\"/readFile?path=")
                        .append(escapeHtml(urlEncode(path)))
                        .append("\">")
                        .append("<span class=\"icon file-icon\" aria-hidden=\"true\">")
                        .append("<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.6\" stroke-linejoin=\"round\"><path d=\"M6 3.5h8l4 4V20H6z\"/><path d=\"M14 3.5V8h4M9 12h6M9 15h6\"/></svg></span><span class=\"name\">")
                        .append(escapeHtml(child.getName())).append("</span></a>");
            }
        }
        if (sorted.isEmpty()) entries.append("<p class=\"empty\">Папка пуста / Empty folder</p>");
        return entries.append("</nav>").toString();
    }

    private void appendFolderLink(StringBuilder entries, String path, String label, String icon, boolean parent) {
        String encoded = urlEncode(path);
        String href = path.isEmpty() ? "/" : "/?node=" + encoded;
        String fragment = path.isEmpty() ? "/filetree.htm" : "/filetree.htm?node=" + encoded;
        entries.append("<a class=\"entry\"");
        if (parent) entries.append(" data-parent=\"true\"");
        entries.append(" data-tree-url=\"").append(escapeHtml(fragment))
                .append("\" href=\"").append(escapeHtml(href))
                .append("\"><span class=\"icon\" aria-hidden=\"true\">");
        if (parent) entries.append(icon);
        else entries.append("<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.6\" stroke-linejoin=\"round\"><path d=\"M3 5.5h6l2 2h10v11H3z\"/><path d=\"M3 9h18\"/></svg>");
        entries.append("</span><span class=\"name\">").append(escapeHtml(label)).append("</span></a>");
    }

    private Response listFiles(Map<String, String> params) {
        String subPath = params.get("node");
        if (subPath == null) {
            subPath = "";
        } else {
            subPath += "/";
        }

        File dir;
        try {
            dir = resolveProjectFile(subPath);
        } catch (IOException e) {
            return notFound();
        }
        if (!dir.exists() || !dir.isDirectory()) {
            return notFound();
        }

        File[] files = dir.listFiles();
        if (files == null) return reject(Response.Status.INTERNAL_ERROR, "Cannot list directory");
        List<File> fileList = Arrays.asList(files);
        FileComparator order = new FileComparator();
        Collections.sort(fileList, order);
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        for (int i = 0; i < fileList.size(); ++i) {
            File f = fileList.get(i);
            appendFileNode(sb, f, subPath, order.isDirectory(f));
            if (i != fileList.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("]");

        String mimeType = "application/json";
        return newFixedLengthResponse(Response.Status.OK, mimeType, sb.toString());
    }

    private void appendFileNode(StringBuilder sb, File f, String subPath, boolean directory) {
        Map<String, Object> node = new java.util.LinkedHashMap<>();
        node.put("name", f.getName());
        node.put("id", subPath + f.getName());
        node.put("load_on_demand", directory);
        node.put("is_directory", directory);
        sb.append(JSON.toJson(node));
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String urlEncode(String value) {
        try { return java.net.URLEncoder.encode(value, "UTF-8"); }
        catch (java.io.UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }

    private String getFilePath(String uri) {
        String relativePath = "/".equals(uri) ? "index.htm"
                : (uri.startsWith("/") ? uri.substring(1) : uri);
        try {
            File root = new File(httpDirectory).getCanonicalFile();
            File file = new File(root, relativePath).getCanonicalFile();
            String rootPath = root.getPath();
            if (!file.getPath().startsWith(rootPath + File.separator)) return null;
            return file.getPath();
        } catch (IOException e) {
            return null;
        }
    }

    File resolveProjectFile(String relativePath) throws IOException {
        if (relativePath == null) throw new IOException("Missing project path");
        File root = new File(projectDirectory).getCanonicalFile();
        File file = new File(root, relativePath).getCanonicalFile();
        String rootPath = root.getPath();
        if (!file.equals(root) && !file.getPath().startsWith(rootPath + File.separator)) {
            throw new IOException("Path escapes project directory");
        }
        return file;
    }

    private String getMimeType(String filePath) {
        if (filePath.endsWith(".jpg") || filePath.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (filePath.endsWith(".png")) {
            return "image/png";
        }
        if (filePath.endsWith(".gif")) {
            return "image/gif";
        }
        if (filePath.endsWith(".bmp")) {
            return "image/bmp";
        }
        if (filePath.endsWith(".htm") || filePath.endsWith(".html")) {
            return "text/html";
        }
        if (filePath.endsWith(".css")) {
            return "text/css";
        }
        if (filePath.endsWith(".js")) {
            return "text/javascript";
        }
        return "text/plain";
    }

    private boolean isDynamicUri(String uri) {
        for (String str : customizedUris) {
            if (str.equals(uri)) {
                return true;
            }
        }
        return false;
    }

    public String getServiceURL() {
        stateLock.readLock().lock();
        try { return "http://" + bindAddress + ":" + getListeningPort() + "/?token=" + sessionToken; }
        finally { stateLock.readLock().unlock(); }
    }

    String getBindAddress() {
        return bindAddress;
    }

    public void setProjectDirectory(String projectDirectory) {
        stateLock.writeLock().lock();
        try {
            if (!java.util.Objects.equals(this.projectDirectory, projectDirectory)) {
                this.projectDirectory = projectDirectory;
                this.sessionToken = randomToken();
            }
        } finally { stateLock.writeLock().unlock(); }
    }

    public void setHttpDirectory(String httpDirectory) {
        stateLock.writeLock().lock();
        try {
            if (!java.util.Objects.equals(this.httpDirectory, httpDirectory)) {
                this.httpDirectory = httpDirectory;
                this.editorTemplate = null;
            }
        } finally { stateLock.writeLock().unlock(); }
    }
}