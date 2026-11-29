package com.gmail.heagoo.httpserver;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;

import com.gmail.heagoo.common.ActivityUtil;

public class HttpService extends Service {

    private String httpDirectory;
    private String projectDirectory;

    private static final String CHANNEL = "web_editor_server";
    private static final String ACTION_STOP = "com.gmail.heagoo.httpserver.STOP_WEB_SERVER";
    private static final int NOTIFICATION_ID = 42031;
    private boolean foregroundStarted;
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
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (ACTION_STOP.equals(intent.getAction())) {
            stopRunningServer();
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            startInForeground();
        } catch (RuntimeException failure) {
            android.util.Log.e("HttpService", "Unable to start foreground service", failure);
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        this.projectDirectory = ActivityUtil.getParam(intent, "projectDirectory");
        this.httpDirectory = ActivityUtil.getParam(intent, "httpDirectory");

        updateServer();
        if (httpServer == null) {
            stopForeground(true);
            foregroundStarted = false;
            stopSelf(startId);
        }
        return START_NOT_STICKY;
    }

    private void startInForeground() {
        if (foregroundStarted) return;
        NotificationManager notifications = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (notifications == null) throw new IllegalStateException("Notification manager unavailable");
        NotificationChannel channel = new NotificationChannel(CHANNEL,
                getString(R.string.web_server_notification_channel), NotificationManager.IMPORTANCE_LOW);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        notifications.createNotificationChannel(channel);
        Intent stopIntent = new Intent(this, HttpService.class).setAction(ACTION_STOP);
        PendingIntent stopAction = PendingIntent.getService(this, 0, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_web_server_notification)
                .setContentTitle(getString(R.string.web_server_notification_title))
                .setContentText(getString(R.string.web_server_notification_text))
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.web_server_stop), stopAction)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        foregroundStarted = true;
    }

    // Android 15+ may limit data-sync services running in the background.
    @Override
    public void onTimeout(int startId, int foregroundServiceType) {
        stopRunningServer();
        stopSelf(startId);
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

    private void stopRunningServer() {
        HttpServer server = httpServer;
        httpServer = null;
        if (server != null) server.stop();
        if (foregroundStarted) stopForeground(true);
        foregroundStarted = false;
    }

    @Override
    public void onDestroy() {
        stopRunningServer();
        super.onDestroy();
    }

    public class HttpServiceBinder extends Binder {
        public void stopServer() {
            stopRunningServer();
            stopSelf();
        }

        public void setProjectDirectory(String projectDirectory) {
            HttpService.this.projectDirectory = projectDirectory;
            if (foregroundStarted) updateServer();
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
