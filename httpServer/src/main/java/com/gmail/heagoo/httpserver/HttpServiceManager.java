package com.gmail.heagoo.httpserver;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.widget.Toast;

import com.gmail.heagoo.common.ActivityUtil;
import com.gmail.heagoo.common.IOUtils;
import com.gmail.heagoo.common.ZipUtil;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

//import android.support.v7.app.AlertDialog;

public class HttpServiceManager {
    private static HttpServiceManager manager = null;

    private final List<MyServiceConnection> connections = new ArrayList<>();

    private HttpServiceManager() {
    }

    public static HttpServiceManager instance() {
        if (manager == null) {
            manager = new HttpServiceManager();
        }
        return manager;
    }

    public void startWebService(Activity activity, String projectDirectory) {
        new AlertDialog.Builder(activity)
                .setTitle(R.string.web_server)
                .setMessage(R.string.web_server_warning)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> startConfirmed(activity, projectDirectory))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void startConfirmed(Activity activity, String projectDirectory) {
        HttpService.HttpServiceBinder binder = findBinder(activity);
        if (binder == null) {
            InputStream input = null;
            OutputStream output = null;
            // A new directory ensures upgraded installations do not keep the old web UI.
            File httpDir = new File(activity.getFilesDir(), "http_server_mobile_v9");
            File ready = new File(httpDir, ".ready");
            if (!ready.isFile()) {
                try {
                    // Retry a previous interrupted extraction instead of serving partial assets.
                    com.gmail.heagoo.common.FileUtil.deleteAll(httpDir);
                    input = activity.getAssets().open("http.zip");
                    File tmpFile = new File(activity.getFilesDir(), "http.zip");
                    output = new FileOutputStream(tmpFile);
                    IOUtils.copy(input, output);
                    output.close();
                    output = null;
                    if (!httpDir.mkdir()) throw new java.io.IOException("Cannot create web assets directory");
                    ZipUtil.unzip(tmpFile.getPath(), httpDir.getPath());
                    tmpFile.delete();
                    for (String name : new String[]{"index.htm", "filetree.htm", "editor.htm", "right.htm", "touch-scroll.js"}) {
                        try (InputStream asset = activity.getAssets().open("web/" + name);
                             OutputStream target = new FileOutputStream(new File(httpDir, name))) {
                            IOUtils.copy(asset, target);
                        }
                    }
                    // Additional Ace 1.4.1 syntax modes are bundled locally, not downloaded by the browser.
                    File modesDir = new File(httpDir, "src-min-noconflict");
                    if (!modesDir.isDirectory()) throw new java.io.IOException("Missing Ace directory");
                    File modesZip = new File(activity.getFilesDir(), "http_ace_modes.zip");
                    try {
                        try (InputStream modes = activity.getAssets().open("web/ace-extra-modes.zip");
                             OutputStream target = new FileOutputStream(modesZip)) {
                            IOUtils.copy(modes, target);
                        }
                        ZipUtil.unzip(modesZip.getPath(), modesDir.getPath());
                    } finally {
                        modesZip.delete();
                    }
                    try (InputStream mode = activity.getAssets().open("web/mode-smali.js");
                         OutputStream target = new FileOutputStream(new File(modesDir, "mode-smali.js"))) {
                        IOUtils.copy(mode, target);
                    }
                    if (!ready.createNewFile()) throw new java.io.IOException("Cannot mark web assets ready");
                } catch (Exception e) {
                    try { com.gmail.heagoo.common.FileUtil.deleteAll(httpDir); } catch (Exception ignored) { }
                    Toast.makeText(activity, "Init Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    return;
                } finally {
                    IOUtils.closeQuietly(input);
                    IOUtils.closeQuietly(output);
                }
            }

            Intent intent = new Intent(activity, HttpService.class);
            ActivityUtil.attachParam(intent, "httpDirectory", httpDir.getPath());
            ActivityUtil.attachParam(intent, "projectDirectory", projectDirectory);
            try {
                activity.startForegroundService(intent);
                activity.bindService(intent, new MyServiceConnection(activity), Context.BIND_AUTO_CREATE);
            } catch (RuntimeException failure) {
                activity.stopService(intent);
                showDialog(activity, null);
            }
        } else {
            if (binder.getURL() == null) {
                // A foreground-service timeout or a stopped listener leaves a
                // bound service object behind; start a fresh service on demand.
                stopWebService(activity);
                startConfirmed(activity, projectDirectory);
                return;
            }
            binder.setProjectDirectory(projectDirectory);
            String strURL = binder.getURL();
            showDialog(activity, strURL);
        }
    }

    public void unbindService(Activity activity) {
        MyServiceConnection existConn = null;
        synchronized (connections) {
            for (MyServiceConnection conn : connections) {
                if (conn.activityRef.get() == activity) {
                    existConn = conn;
                    break;
                }
            }
        }
        if (existConn != null) {
            activity.unbindService(existConn);
            synchronized (connections) {
                connections.remove(existConn);
            }
        }
    }

    public void stopWebService(Activity activity) {
        synchronized (connections) {
            for (MyServiceConnection conn : connections) {
                if (conn.binder != null) { conn.binder.stopServer(); break; }
            }
            for (MyServiceConnection conn : connections) {
                Activity owner = conn.activityRef.get();
                if (owner != null) {
                    try { owner.unbindService(conn); } catch (IllegalArgumentException ignored) { }
                }
            }
            connections.clear();
        }
        Intent intent = new Intent(activity, HttpService.class);
        activity.stopService(intent);
    }

    private void showDialog(Activity activity, String strURL) {
        if (activity == null || activity.isFinishing()) return;
        String message = strURL == null ? activity.getString(R.string.web_server_failed)
                : String.format(activity.getString(strURL.startsWith("http://127.0.0.1:")
                        ? R.string.web_server_local_only : R.string.web_server_started), strURL);
        android.widget.Button diagnostics = new android.widget.Button(activity);
        diagnostics.setText(R.string.web_server_diagnostics);
        diagnostics.setEnabled(strURL != null);
        diagnostics.setOnClickListener(view -> {
            diagnostics.setEnabled(false);
            diagnostics.setText(R.string.web_server_diagnostics_running);
            new Thread(() -> {
                String report = WebServerDiagnostics.collect(strURL);
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    diagnostics.setEnabled(true);
                    diagnostics.setText(R.string.web_server_diagnostics);
                    new AlertDialog.Builder(activity)
                            .setTitle(R.string.web_server_diagnostics)
                            .setMessage(report)
                            .setPositiveButton(android.R.string.ok, null)
                            .setNeutralButton(R.string.web_server_copy_report, (dialog, which) -> {
                                android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                                        activity.getSystemService(Context.CLIPBOARD_SERVICE);
                                if (clipboard != null) clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Web diagnostics", report));
                            }).show();
                });
            }, "Web diagnostics").start();
        });
        new AlertDialog.Builder(activity)
                .setTitle(R.string.web_server)
                .setMessage(message)
                .setView(diagnostics)
                .setPositiveButton(R.string.web_server_open_local, (dialog, which) -> openInBrowser(activity, strURL))
                .setNeutralButton(R.string.web_server_copy, (dialog, which) -> {
                    if (strURL != null) {
                        android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                                activity.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (clipboard != null) clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Web editor", strURL));
                    }
                })
                .setNegativeButton(R.string.web_server_stop, (dialog, which) -> stopWebService(activity))
                .show();
    }

    private void openInBrowser(Activity activity, String url) {
        if (url == null) return;
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(activity, R.string.web_server_failed, Toast.LENGTH_LONG).show();
        }
    }

    // Try to finder binder from existing connections
    private HttpService.HttpServiceBinder findBinder(Activity activity) {
        synchronized (connections) {
            for (MyServiceConnection conn : connections) {
                if (conn.activityRef.get() == activity) {
                    return conn.binder;
                }
            }
        }
        return null;
    }

    private class MyServiceConnection implements ServiceConnection {
        private WeakReference<Activity> activityRef;
        private HttpService.HttpServiceBinder binder;

        MyServiceConnection(Activity activity) {
            this.activityRef = new WeakReference<>(activity);
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            binder = (HttpService.HttpServiceBinder) service;
            synchronized (connections) {
                connections.add(this);
            }
            String strURL = binder.getURL();
            showDialog(activityRef.get(), strURL);
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
        }
    }
}
