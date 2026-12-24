package com.pulaunotch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Lima batang visualizer. */
final class BarsView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] shown = new float[5];
    private boolean playing;

    BarsView(Context c) {
        super(c);
        paint.setColor(0xFF34D399);
    }

    void setPlaying(boolean value) {
        playing = value;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        float slot = width / shown.length;
        float bar = slot * 0.6f;
        float[] real = AudioReader.levels();
        double t = SystemClock.uptimeMillis() / 1000.0;
        boolean moving = false;

        for (int i = 0; i < shown.length; i++) {
            float target;
            if (!playing) {
                target = 0.12f;
            } else if (real != null) {
                target = real[i];
            } else {
                target = 0.2f + 0.75f * (float) Math.abs(
                        Math.sin(t * (4.1 + i * 0.9) + i * 1.7) * Math.sin(t * 1.9 + i));
            }
            shown[i] += (target - shown[i]) * 0.4f;
            if (Math.abs(target - shown[i]) > 0.01f) moving = true;

            float h = Math.max(bar, shown[i] * height);
            float left = i * slot + (slot - bar) / 2;
            canvas.drawRoundRect(left, (height - h) / 2, left + bar, (height + h) / 2,
                    bar / 2, bar / 2, paint);
        }
        if (playing || moving) postInvalidateDelayed(33);
    }
}
