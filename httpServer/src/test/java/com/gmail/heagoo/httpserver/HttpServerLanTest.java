package com.gmail.heagoo.httpserver;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class HttpServerLanTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test public void servesAuthenticatedReadAndSaveOnNonLoopbackAddress() throws Exception {
        String address = LanAddress.find();
        Assume.assumeNotNull(address);
        File web = folder.newFolder("web");
        File project = folder.newFolder("project");
        File file = new File(project, "test.txt");
        Files.write(file.toPath(), "before".getBytes(StandardCharsets.UTF_8));
        HttpServer server = new HttpServer(web.getPath(), project.getPath(), 0, address);
        try {
            server.start();
            String url = server.getServiceURL();
            String origin = "http://" + address + ":" + server.getListeningPort();
            assertTrue(url.startsWith(origin + "/?token="));
            String token = url.substring(url.indexOf("token=") + 6);

            HttpURLConnection landing = open(origin + "/");
            assertEquals(200, landing.getResponseCode());
            String landingHtml = new String(landing.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(landingHtml.contains("action=\"/login\""));
            assertFalse(landingHtml.contains(token));
            landing.disconnect();
            byte[] loginBody = ("token=" + token).getBytes(StandardCharsets.UTF_8);
            try (Socket socket = new Socket(address, server.getListeningPort())) {
                socket.setSoTimeout(3000);
                String loginHeaders = "POST /login HTTP/1.1\r\nHost: " + address + ":" + server.getListeningPort()
                        + "\r\nOrigin: " + origin + "\r\nContent-Type: application/x-www-form-urlencoded"
                        + "\r\nContent-Length: " + loginBody.length + "\r\nConnection: close\r\n\r\n";
                OutputStream output = socket.getOutputStream();
                output.write(loginHeaders.getBytes(StandardCharsets.US_ASCII));
                output.write(loginBody);
                output.flush();
                String response = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                assertTrue(response, response.startsWith("HTTP/1.1 303"));
                assertTrue(response, response.contains("apkeditor_session=" + token));
            }

            HttpURLConnection unauthenticated = open(origin + "/listFiles");
            assertEquals(403, unauthenticated.getResponseCode());
            unauthenticated.getErrorStream().close();
            unauthenticated.disconnect();

            HttpURLConnection login = open(url);
            assertEquals(301, login.getResponseCode());
            String cookie = login.getHeaderField("Set-Cookie").split(";")[0];
            login.getInputStream().close();
            login.disconnect();

            HttpURLConnection list = open(origin + "/listFiles");
            list.setRequestProperty("Cookie", cookie);
            assertEquals(200, list.getResponseCode());
            assertTrue(new String(list.getInputStream().readAllBytes(), StandardCharsets.UTF_8).contains("test.txt"));
            list.disconnect();

            byte[] body = "path=test.txt&content=after".getBytes(StandardCharsets.UTF_8);
            try (Socket socket = new Socket(address, server.getListeningPort())) {
                socket.setSoTimeout(3000);
                String headers = "POST /saveFile HTTP/1.1\r\nHost: " + address + ":" + server.getListeningPort()
                        + "\r\nOrigin: " + origin + "\r\nCookie: " + cookie
                        + "\r\nX-Apkeditor-Csrf: " + token
                        + "\r\nContent-Type: application/x-www-form-urlencoded\r\nContent-Length: " + body.length
                        + "\r\nConnection: close\r\n\r\n";
                OutputStream output = socket.getOutputStream();
                output.write(headers.getBytes(StandardCharsets.US_ASCII));
                output.write(body);
                output.flush();
                BufferedReader response = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                assertTrue(response.readLine().contains("200"));
                while (response.readLine() != null) { }
            }
            assertEquals("after", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } finally {
            server.stop();
        }
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection(Proxy.NO_PROXY);
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        return connection;
    }
}
