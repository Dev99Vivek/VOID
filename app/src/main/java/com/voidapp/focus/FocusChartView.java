package com.voidapp.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.util.Calendar;
import java.util.Locale;

final class FocusChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long[] values = new long[24];
    private final float density;
    private boolean weeklyMode;
    private boolean screenTimeMode;

    FocusChartView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    void setWeeklyMode(boolean weekly) {
        weeklyMode = weekly;
        values = new long[weekly ? 7 : 25];
        setContentDescription(weekly ? "Activity time over the last seven days" : "Hourly activity time today");
        invalidate();
    }

    void setScreenTimeMode(boolean screenTime) {
        screenTimeMode = screenTime;
        invalidate();
    }

    void setValues(long[] input) {
        values = new long[input.length];
        for (int i = 0; i < input.length; i++) values[i] = Math.max(0L, input[i]);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth(), height = getHeight();
        if (width <= 0 || height <= 0 || values.length == 0) return;
        float left = 37 * density, right = width - 7 * density;
        float top = 17 * density, bottom = height - 29 * density;
        float chartHeight = bottom - top;
        long maxMs = weeklyMode ? 6L * 60L * 60L * 1000L : 60L * 60L * 1000L;
        for (long value : values) maxMs = Math.max(maxMs, value);
        maxMs = Math.max(maxMs, weeklyMode ? 60L * 60L * 1000L : 15L * 60L * 1000L);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1 * density);
        paint.setTextSize(9 * density);
        paint.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i <= 3; i++) {
            float y = top + chartHeight * i / 3f;
            paint.setColor(0x223A4963);
            canvas.drawLine(left, y, right, y, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF8290A8);
            String label = weeklyMode ? (6 - i * 2) + "h" : String.format(Locale.US, "%dm", (int)((maxMs / 60000L) * (3 - i) / 3f));
            canvas.drawText(label, 29 * density, y + 3 * density, paint);
            paint.setStyle(Paint.Style.STROKE);
        }
        int count = values.length;
        float slot = (right - left) / count;
        float barWidth = Math.max(2 * density, Math.min(weeklyMode ? 25 : 11, slot * 0.62f) * density);
        Calendar day = Calendar.getInstance();
        day.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < count; i++) {
            float center = left + slot * (i + 0.5f);
            float barHeight = chartHeight * Math.min(1f, values[i] / (float) maxMs);
            float topY = bottom - Math.max(2 * density, barHeight);
            RectF bar = new RectF(center - barWidth / 2f, topY, center + barWidth / 2f, bottom);
            int base = screenTimeMode ? 0xFF10B981 : (i == count - 1 ? 0xFF25D9E8 : 0xFF7779F8);\n            int[] colors = new int[]{base, screenTimeMode ? 0xFF0D9488 : 0xFF3978E8};
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, topY, 0, bottom, colors, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(bar, 4 * density, 4 * density, paint);
            paint.setShader(null);
            if (weeklyMode || i == 0 || (i - 1) % 3 == 0 || i == count - 1) {
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(9 * density);
                paint.setColor(0xFF94A3B8);
                String label = weeklyMode ? String.format(Locale.US, "%1$ta", day)
                        : (i == 0 ? "Earlier" : String.format(Locale.US, "%02d", i - 1));
                canvas.drawText(label, center, height - 7 * density, paint);
            }
            if (weeklyMode) day.add(Calendar.DAY_OF_YEAR, 1);
        }
    }
}
