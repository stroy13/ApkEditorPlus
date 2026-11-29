package com.gmail.heagoo.apkeditor;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** A single worker with a bounded queue that prefers the latest visible rows. */
final class SyntaxTaskQueue extends ThreadPoolExecutor {
    SyntaxTaskQueue(int capacity, ThreadFactory factory) {
        super(1, 1, 0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<Runnable>(capacity), factory);
    }

    // Called from the UI thread; the worker may concurrently take queued jobs.
    void executeLatest(Runnable task, Consumer<Runnable> onDiscard) {
        try {
            execute(task);
            return;
        } catch (RejectedExecutionException fullOrClosed) {
            if (isShutdown()) {
                onDiscard.accept(task);
                return;
            }
        }
        Runnable old = getQueue().poll();
        if (old != null) onDiscard.accept(old);
        try {
            execute(task);
        } catch (RejectedExecutionException closed) {
            onDiscard.accept(task);
        }
    }
}
