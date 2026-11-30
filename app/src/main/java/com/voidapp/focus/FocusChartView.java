package com.voidapp.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.util.Calendar;
import java.util.Locale;

final class FocusChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long[] values = new long[7];
    private final float density;

    FocusChartView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
    }

    void setValues(long[] dailyValues) {
        for (int i = 0; i < 7; i++) values[i] = dailyValues[i];
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float left = 8 * density, right = w - 8 * density;
        float top = 12 * density, bottom = h - 25 * density;
        float chartHeight = bottom - top;
        long max = 3600000L;
        for (long value : values) max = Math.max(max, value);
        max = (long) (Math.ceil(max / 3600000.0) * 3600000L);

        paint.setColor(0xFF23283B);
        paint.setStrokeWidth(1 * density);
        for (int i = 0; i < 3; i++) {
            float y = top + chartHeight * i / 2f;
            canvas.drawLine(left, y, right, y, paint);
        }

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -6);
        float slot = (right - left) / 7f;
        float barWidth = Math.min(22 * density, slot * 0.48f);
        for (int i = 0; i < 7; i++) {
            float x = left + slot * i + slot / 2f;
            float barHeight = chartHeight * Math.min(1f, values[i] / (float) max);
            RectF bar = new RectF(x - barWidth / 2f, bottom - barHeight,
                    x + barWidth / 2f, bottom);
            paint.setColor(i == 6 ? 0xFF22D3EE : 0xFF6366F1);
            canvas.drawRoundRect(bar, 5 * density, 5 * density, paint);
            paint.setColor(0xFF94A3B8);
            paint.setTextSize(10 * density);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(String.format(Locale.getDefault(), "%1$ta", cal),
                    x, h - 7 * density, paint);
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
    }
}
