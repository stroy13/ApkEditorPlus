package com.gmail.heagoo.apkeditor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.style.LineBackgroundSpan;
import com.gmail.heagoo.common.ThemeColors;

/** Temporary, theme-aware background that leaves syntax foreground spans intact. */
final class SearchLineHighlight implements LineBackgroundSpan {
    static final long DURATION_MS = 3500L;
    private final int color;

    SearchLineHighlight(Context context) {
        color = color(context);
    }

    static int color(Context context) {
        int background = ThemeColors.color(context, com.gmail.heagoo.common.R.attr.labSurface);
        int accent = ThemeColors.color(context, com.gmail.heagoo.common.R.attr.labAccent);
        return Color.rgb((Color.red(background) * 2 + Color.red(accent)) / 3,
                (Color.green(background) * 2 + Color.green(accent)) / 3,
                (Color.blue(background) * 2 + Color.blue(accent)) / 3);
    }

    @Override public void drawBackground(Canvas canvas, Paint paint, int left, int right,
            int top, int baseline, int bottom, CharSequence text, int start, int end, int lineNumber) {
        int previous = paint.getColor();
        paint.setColor(color);
        canvas.drawRect(left, top, right, bottom, paint);
        paint.setColor(previous);
    }
}
