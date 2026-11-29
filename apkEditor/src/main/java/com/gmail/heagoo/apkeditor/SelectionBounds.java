package com.gmail.heagoo.apkeditor;

/** Keeps a remembered cursor within the current (possibly edited) row. */
final class SelectionBounds {
    private SelectionBounds() {
    }

    static int clamp(int offset, int length) {
        return Math.max(0, Math.min(offset, length));
    }
}
