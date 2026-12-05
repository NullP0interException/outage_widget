package ua.outage.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.DisplayMetrics;

/** Draws the 24-hour timeline: 48 half-hour cells, hour labels and a "now" marker. */
final class BarRenderer {
    private BarRenderer() {}

    static final int COLOR_ON = 0xFF43A047;
    static final int COLOR_OFF = 0xFFE53935;
    static final int COLOR_MAYBE = 0xFFFBC02D;
    static final int COLOR_UNKNOWN = 0xFF757575;

    /**
     * @param halves      48 states, or null for "not published" (drawn grey)
     * @param nowFraction position of the "now" marker in 0..1, or negative for none
     */
    static Bitmap draw(Context context, Schedule.State[] halves, int width, float nowFraction, int labelColor) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        float dp = metrics.density;

        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(labelColor);
        text.setTextSize(10 * metrics.scaledDensity);
        text.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics font = text.getFontMetrics();

        int barHeight = Math.round(12 * dp);
        int labelTop = barHeight + Math.round(2 * dp);
        int height = labelTop + (int) Math.ceil(font.descent - font.ascent);

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint fill = new Paint(); // No anti-aliasing: avoids seams between cells.
        float cell = width / 48f;

        canvas.save();
        Path rounded = new Path();
        rounded.addRoundRect(new RectF(0, 0, width, barHeight), 4 * dp, 4 * dp, Path.Direction.CW);
        canvas.clipPath(rounded);
        for (int i = 0; i < 48; i++) {
            fill.setColor(color(halves == null ? Schedule.State.UNKNOWN : halves[i]));
            canvas.drawRect(i * cell, 0, (i + 1) * cell, barHeight, fill);
        }
        fill.setColor(0x40000000);
        for (int hour = 3; hour < 24; hour += 3) {
            float x = hour * 2 * cell;
            canvas.drawRect(x - dp / 2, 0, x + dp / 2, barHeight, fill);
        }
        canvas.restore();

        if (nowFraction >= 0) {
            float x = Math.max(2 * dp, Math.min(width - 2 * dp, nowFraction * width));
            fill.setColor(0xFF000000);
            canvas.drawRect(x - 2 * dp, 0, x + 2 * dp, barHeight, fill);
            fill.setColor(0xFFFFFFFF);
            canvas.drawRect(x - dp, 0, x + dp, barHeight, fill);
        }

        float baseline = labelTop - font.ascent;
        for (int hour = 0; hour <= 24; hour += 6) {
            String label = String.valueOf(hour);
            float half = text.measureText(label) / 2;
            float x = Math.max(half, Math.min(width - half, hour * 2 * cell));
            canvas.drawText(label, x, baseline, text);
        }
        return bitmap;
    }

    private static int color(Schedule.State state) {
        switch (state) {
            case ON: return COLOR_ON;
            case OFF: return COLOR_OFF;
            case MAYBE: return COLOR_MAYBE;
            default: return COLOR_UNKNOWN;
        }
    }
}
