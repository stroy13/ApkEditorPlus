package com.gmail.heagoo.common;

import java.util.ArrayDeque;

/** Bounded queue of reports; safe to use from worker and main threads. */
final class ErrorLogQueue {
    private final ArrayDeque<String> pending = new ArrayDeque<>();
    private final int capacity;
    private int omitted;

    ErrorLogQueue(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity");
        this.capacity = capacity;
    }

    synchronized void add(String log) {
        if (pending.size() == capacity) {
            omitted++;
            return;
        }
        pending.addLast(log);
    }

    synchronized void restore(String log) {
        if (pending.size() == capacity) {
            pending.removeLast();
            omitted++;
        }
        pending.addFirst(log);
    }

    synchronized String poll() {
        return pending.pollFirst();
    }

    synchronized int takeOmitted() {
        int count = omitted;
        omitted = 0;
        return count;
    }
}
