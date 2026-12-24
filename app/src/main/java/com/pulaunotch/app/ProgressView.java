package com.pulaunotch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Waktu berjalan, bar progres yang bisa digeser, dan sisa waktu. */
final class ProgressView extends View {
    private final MediaController controller;
    private final long duration;
    private final Runnable touched;
    private final float density;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float dragging = -1; // 0..1 selama jari menempel

    ProgressView(Context c, MediaController controller, long duration, Runnable touched) {
        super(c);
        this.controller = controller;
        this.duration = duration;
        this.touched = touched;
        density = c.getResources().getDisplayMetrics().density;
        text.setColor(0xFFA1A1AA);
        text.setTextSize(12 * density);
        text.setFontFeatureSettings("tnum"); // angka selebar sama, tidak goyang
        track.setColor(0xFF3A3A3C);
        fill.setColor(0xFFFFFFFF);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long position = dragging >= 0 ? (long) (dragging * duration) : position();
        float width = getWidth();
        float middle = getHeight() / 2f;
        float side = 46 * density;
        float thick = (dragging >= 0 ? 10 : 6) * density;
        float baseline = middle - (text.ascent() + text.descent()) / 2;

        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(time(position), 0, baseline, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("-" + time(duration - position), width, baseline, text);

        float left = side;
        float right = width - side;
        float end = left + (right - left) * position / duration;
        canvas.drawRoundRect(left, middle - thick / 2, right, middle + thick / 2,
                thick / 2, thick / 2, track);
        canvas.drawRoundRect(left, middle - thick / 2, Math.max(end, left + thick),
                middle + thick / 2, thick / 2, thick / 2, fill);
        postInvalidateDelayed(250);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float side = 46 * density;
        float fraction = (e.getX() - side) / Math.max(1f, getWidth() - 2 * side);
        fraction = Math.max(0f, Math.min(1f, fraction));
        int action = e.getAction();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            dragging = fraction;
        } else if (action == MotionEvent.ACTION_UP) {
            controller.getTransportControls().seekTo((long) (fraction * duration));
            dragging = -1;
        } else {
            dragging = -1;
        }
        touched.run(); // jangan mengecil selagi dipakai
        invalidate();
        return true;
    }

    private long position() {
        PlaybackState s = controller.getPlaybackState();
        if (s == null) return 0;
        long position = s.getPosition();
        if (s.getState() == PlaybackState.STATE_PLAYING) {
            position += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime())
                    * s.getPlaybackSpeed());
        }
        return Math.max(0, Math.min(duration, position));
    }

    private static String time(long millis) {
        long seconds = Math.max(0, millis / 1000);
        long hours = seconds / 3600;
        long minutes = seconds / 60 % 60;
        String tail = (seconds % 60 < 10 ? "0" : "") + seconds % 60;
        if (hours == 0) return minutes + ":" + tail;
        return hours + ":" + (minutes < 10 ? "0" : "") + minutes + ":" + tail;
    }
}
