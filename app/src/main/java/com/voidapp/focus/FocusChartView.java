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
    private final long[] values = new long[7];
    private final float density;

    FocusChartView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setContentDescription("Bar chart of focused study time for the last seven days");
    }

    void setValues(long[] dailyValues) {
        for (int i = 0; i < 7; i++) values[i] = Math.max(0L, dailyValues[i]);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth(), height = getHeight();
        if (width <= 0 || height <= 0) return;

        float left = 34 * density, right = width - 8 * density;
        float top = 15 * density, bottom = height - 30 * density;
        float chartHeight = bottom - top;
        long maxMs = 6L * 60L * 60L * 1000L;
        for (long value : values) maxMs = Math.max(maxMs, value);
        maxMs = Math.max(maxMs, 60L * 60L * 1000L);

        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1 * density);
        paint.setColor(0x332E3852);
        paint.setTextSize(9 * density);
        paint.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i <= 3; i++) {
            float y = top + chartHeight * i / 3f;
            canvas.drawLine(left, y, right, y, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF71809A);
            canvas.drawText(String.valueOf(6 - i * 2) + "h", 27 * density, y + 3 * density, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0x332E3852);
        }

        Calendar day = Calendar.getInstance();
        day.add(Calendar.DAY_OF_YEAR, -6);
        float slot = (right - left) / 7f;
        float barWidth = Math.min(25 * density, slot * 0.56f);
        for (int i = 0; i < 7; i++) {
            float center = left + slot * (i + 0.5f);
            float barHeight = chartHeight * (values[i] / (float) maxMs);
            float topY = bottom - barHeight;
            if (barHeight < 2 * density) topY = bottom - 2 * density;
            RectF bar = new RectF(center - barWidth / 2f, topY, center + barWidth / 2f, bottom);
            int[] colors = i == 6
                    ? new int[]{0xFF22D3EE, 0xFF3B82F6}
                    : new int[]{0xFF7779F8, 0xFF3B82F6};
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, topY, 0, bottom, colors, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(bar, 6 * density, 6 * density, paint);
            paint.setShader(null);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(9 * density);
            paint.setColor(0xFF94A3B8);
            canvas.drawText(String.format(Locale.US, "%1$ta", day), center, height - 7 * density, paint);
            day.add(Calendar.DAY_OF_YEAR, 1);
        }
    }
}
