package com.pulaunotch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** Tujuh batang visualizer berwarna: naik cepat, turun halus. */
final class BarsView extends View {
    private static final int[] ORDER = {5, 3, 1, 0, 2, 4, 6}; // bass di tengah
    private static final int[] COLORS = {0xFF22D3EE, 0xFF818CF8, 0xFFF472B6};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] shown = new float[ORDER.length];
    private boolean playing;

    BarsView(Context c) {
        super(c);
    }

    void setPlaying(boolean value) {
        playing = value;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        paint.setShader(new LinearGradient(0, 0, w, 0, COLORS, null, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        float slot = width / shown.length;
        float bar = slot * 0.62f;
        float[] real = AudioReader.levels();
        double t = SystemClock.uptimeMillis() / 1000.0;
        boolean moving = false;

        for (int i = 0; i < shown.length; i++) {
            float target = 0.1f;
            if (playing) {
                float wave = (float) Math.abs(Math.sin(t * (7.3 + i * 1.3) + i * 2.1)
                        * Math.sin(t * (2.9 + i * 0.4) + i));
                // Suara asli kalau ada, ditambah sedikit gelombang supaya tidak pernah diam.
                target = real != null
                        ? 0.1f + 0.75f * real[ORDER[i]] + 0.15f * wave
                        : 0.15f + 0.85f * wave;
            }
            shown[i] += (target - shown[i]) * (target > shown[i] ? 0.6f : 0.25f);
            if (Math.abs(target - shown[i]) > 0.01f) moving = true;

            float h = Math.max(bar, Math.min(1f, shown[i]) * height);
            float left = i * slot + (slot - bar) / 2;
            canvas.drawRoundRect(left, (height - h) / 2, left + bar, (height + h) / 2,
                    bar / 2, bar / 2, paint);
        }
        if (playing || moving) postInvalidateDelayed(16);
    }
}
