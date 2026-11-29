package com.gmail.heagoo.httpserver;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;

import com.gmail.heagoo.common.ActivityUtil;

public class HttpService extends Service {

    private String httpDirectory;
    private String projectDirectory;

    private HttpServer httpServer = null;
    private HttpServiceBinder binder = new HttpServiceBinder();

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // When the service is restarted, intent = null
        if (intent == null) {
            return super.onStartCommand(intent, flags, startId);
        }

        this.projectDirectory = ActivityUtil.getParam(intent, "projectDirectory");
        this.httpDirectory = ActivityUtil.getParam(intent, "httpDirectory");

        updateServer();
        return START_NOT_STICKY;
    }

    private void updateServer() {
        if (httpDirectory == null || projectDirectory == null) return;
        String address = null;
        try {
            address = LanAddress.find();
        } catch (java.net.SocketException ignored) { }
        // Keep the on-device editor usable when there is no suitable network.
        if (address == null) address = "127.0.0.1";
        if (httpServer != null && httpServer.isAlive()
                && address.equals(httpServer.getBindAddress())) {
            httpServer.setProjectDirectory(projectDirectory);
            httpServer.setHttpDirectory(httpDirectory);
            return;
        }
        if (httpServer != null) httpServer.stop();
        httpServer = null;
        for (int i = 0; i < 5; i++) {
            HttpServer candidate = new HttpServer(httpDirectory, projectDirectory,
                    HttpServer.DEFAULT_PORT + i, address);
            try {
                candidate.start();
                httpServer = candidate;
                return;
            } catch (java.io.IOException e) {
                candidate.stop();
            }
        }
    }

    @Override
    public void onDestroy() {
        if (httpServer != null) {
            if (httpServer.isAlive()) {
                httpServer.stop();
            }
        }
        super.onDestroy();
    }

    public class HttpServiceBinder extends Binder {
        public void stopServer() {
            if (httpServer != null) { httpServer.stop(); httpServer = null; }
            stopSelf();
        }

        public void setProjectDirectory(String projectDirectory) {
            HttpService.this.projectDirectory = projectDirectory;
            updateServer();
        }

        public void setHttpDirectory(String httpDirectory) {
            HttpService.this.httpDirectory = httpDirectory;
            if (httpServer != null) {
                httpServer.setHttpDirectory(httpDirectory);
            }
        }

        public String getURL() {
            if (httpServer != null && httpServer.isAlive()) {
                return httpServer.getServiceURL();
            }
            return null;
        }
    }
}
