package com.gmail.heagoo.common;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Shows explicitly reported, handled failures without interfering with fatal crash handling. */
public final class NonFatalErrorReporter implements Application.ActivityLifecycleCallbacks {
    private static volatile NonFatalErrorReporter instance;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ErrorLogQueue queue = new ErrorLogQueue(10);
    // All activity/dialog state is accessed only from the main thread.
    private Activity resumed;
    private Activity dialogOwner;
    private AlertDialog dialog;
    private String displayedLog;

    private NonFatalErrorReporter() { }

    public static synchronized void install(Application application) {
        if (instance == null) {
            instance = new NonFatalErrorReporter();
            application.registerActivityLifecycleCallbacks(instance);
        }
    }

    /** Call at an operation boundary after the error has actually been handled. */
    public static void report(String operation, Throwable error) {
        if (error == null) return;
        Log.e("NonFatalError", operation == null ? "Operation failed" : operation, error);
        enqueue(ErrorLogFormatter.format(operation, error));
    }

    /** For tools that report an error log rather than a Java exception. */
    public static void reportLog(String log) {
        if (log == null || log.trim().isEmpty()) return;
        enqueue(ErrorLogFormatter.limit(log));
    }

    private static void enqueue(String log) {
        NonFatalErrorReporter reporter = instance;
        if (reporter == null) {
            Log.w("NonFatalError", "Reporter not installed; handled error: " + log);
            return;
        }
        reporter.queue.add(log);
        reporter.main.post(reporter::showNext);
    }

    private void showNext() {
        Activity activity = resumed;
        if (dialog != null || activity == null || activity.isFinishing() || activity.isDestroyed()
                || EditorTheme.needsRecreate(activity)) return;
        String next = queue.poll();
        if (next == null) return;
        int omitted = queue.takeOmitted();
        if (omitted > 0) next += "\n\n" + activity.getString(R.string.nonfatal_errors_omitted, omitted);
        final String log = next;
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * activity.getResources().getDisplayMetrics().density + 0.5f);
        content.setPadding(pad, pad, pad, 0);
        TextView hint = new TextView(activity);
        hint.setText(R.string.nonfatal_error_privacy);
        content.addView(hint);
        TextView text = new TextView(activity);
        text.setText(log);
        text.setTextIsSelectable(true);
        text.setTypeface(Typeface.MONOSPACE);
        text.setPadding(0, pad, 0, pad);
        ScrollView scroll = new ScrollView(activity) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int maxHeight = (int) (360 * getResources().getDisplayMetrics().density + 0.5f);
                int mode = android.view.View.MeasureSpec.getMode(heightSpec);
                int available = android.view.View.MeasureSpec.getSize(heightSpec);
                int height = mode == android.view.View.MeasureSpec.UNSPECIFIED
                        ? maxHeight : Math.min(maxHeight, available);
                super.onMeasure(widthSpec, android.view.View.MeasureSpec.makeMeasureSpec(height,
                        android.view.View.MeasureSpec.AT_MOST));
            }
        };
        scroll.addView(text);
        content.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog created = new AlertDialog.Builder(activity, EditorTheme.dialogStyle(activity))
                .setTitle(R.string.nonfatal_error_title)
                .setView(content)
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.nonfatal_error_copy, null)
                .create();
        dialog = created;
        dialogOwner = activity;
        displayedLog = log;
        created.setOnDismissListener(ignored -> {
            if (dialog == created) {
                dialog = null;
                dialogOwner = null;
                displayedLog = null;
                main.post(this::showNext);
            }
        });
        try {
            created.show();
            created.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(v -> {
                try {
                    ClipboardUtil.copyToClipboard(activity, log);
                    Toast.makeText(activity, R.string.nonfatal_error_copied, Toast.LENGTH_SHORT).show();
                } catch (RuntimeException error) {
                    Log.e("NonFatalError", "Unable to copy error log", error);
                    Toast.makeText(activity, R.string.nonfatal_error_copy_failed, Toast.LENGTH_LONG).show();
                }
            });
        } catch (android.view.WindowManager.BadTokenException | IllegalStateException error) {
            // The activity may have stopped between lifecycle callbacks and show().
            dialog = null;
            dialogOwner = null;
            displayedLog = null;
            queue.restore(log);
            Log.w("NonFatalError", "Unable to show error dialog", error);
        }
    }

    @Override public void onActivityResumed(Activity activity) {
        resumed = activity;
        main.post(this::showNext);
    }

    @Override public void onActivityPaused(Activity activity) {
        if (resumed == activity) resumed = null;
        if (dialogOwner == activity && dialog != null) {
            AlertDialog old = dialog;
            String log = displayedLog;
            dialog = null;
            dialogOwner = null;
            displayedLog = null;
            queue.restore(log);
            old.dismiss();
            main.post(this::showNext);
        }
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) { }
    @Override public void onActivityStarted(Activity activity) { }
    @Override public void onActivityStopped(Activity activity) { }
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
    @Override public void onActivityDestroyed(Activity activity) { onActivityPaused(activity); }
}
