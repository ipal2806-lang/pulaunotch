package com.pulaunotch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;

/** Slime kecil yang mengintip dari balik kamera, berkedip, lalu sembunyi lagi. */
final class SlimeView extends View {
    static final int PEEK_DOWN = 0;
    static final int PEEK_LEFT = 1;
    static final int PEEK_RIGHT = 2;
    static final int BOUNCE = 3;
    static final int[] COLORS = {0xFF34D399, 0xFF38BDF8, 0xFFF472B6, 0xFFFBBF24};

    private static final float IN = 0.7f;   // detik keluar
    private static final float OUT = 4.4f;  // mulai masuk lagi
    private static final float END = 5f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body = new Path();
    private final Path goo = new Path();
    private final int coverWidth;
    private final int coverHeight;
    private final int coverTop;
    private final int style;
    private final int color;
    private final float density;
    private final float r;
    private final Runnable done;
    private long start;
    private boolean finished;

    /** cover = bentuk hitam (pulau atau lubang kamera) tempat slime bersembunyi. */
    SlimeView(Context c, int coverWidth, int coverHeight, int coverTop, int style, int color,
              float density, Runnable done) {
        super(c);
        this.coverWidth = coverWidth;
        this.coverHeight = coverHeight;
        this.coverTop = coverTop;
        this.style = style;
        this.color = color;
        this.density = density;
        this.done = done;
        r = Math.min(11 * density, coverHeight * 0.42f);

        body.moveTo(-r, r * 0.3f);
        body.cubicTo(-r, -r * 0.75f, -r * 0.55f, -r, 0, -r);
        body.cubicTo(r * 0.55f, -r, r, -r * 0.75f, r, r * 0.3f);
        body.cubicTo(r, r * 0.85f, r * 0.55f, r, 0, r);
        body.cubicTo(-r * 0.55f, r, -r, r * 0.85f, -r, r * 0.3f);
        body.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (start == 0) start = SystemClock.uptimeMillis();
        float t = (SystemClock.uptimeMillis() - start) / 1000f;
        float middle = getWidth() / 2f;
        if (t >= END) {
            drawCover(canvas, middle);
            if (!finished) {
                finished = true;
                post(done);
            }
            return;
        }

        float out = t < IN ? easeOutBack(t / IN)
                : t < OUT ? 1f : 1f - square((t - OUT) / (END - OUT));
        float cx = middle;
        float cy = coverTop + coverHeight / 2f;
        boolean sideways = style == PEEK_LEFT || style == PEEK_RIGHT;
        if (sideways) {
            float side = style == PEEK_LEFT ? -1 : 1;
            float hidden = Math.max(0, coverWidth / 2f - r - 2 * density);
            float shown = coverWidth / 2f + r * 0.65f;
            cx += side * (hidden + (shown - hidden) * out);
        } else {
            float hidden = coverTop + coverHeight - r - 2 * density;
            float shown = coverTop + coverHeight + r * 0.55f;
            cy = hidden + (shown - hidden) * out;
        }

        // Melar saat bergerak, "bernapas" saat diam.
        float move = t < IN ? wave(t / IN) : t > OUT ? wave((t - OUT) / (END - OUT)) : 0;
        float breathe = (float) Math.sin(t * 6) * 0.045f;
        float along = 1 + 0.22f * move + breathe;
        float across = 1 - 0.12f * move - breathe;

        if (style == BOUNCE && t > IN && t < 3.1f) { // memantul seperti karet
            float jump = wave((t - IN) / 0.8f % 1f);
            cy += jump * r * 1.3f;
            along += 0.18f * jump;
            across -= 0.1f * jump;
        }

        paint.setColor(color);
        float coverBottom = coverTop + coverHeight;
        float top = cy - r * along;
        if (!sideways && top > coverBottom - 3 * density) drawGoo(canvas, cx, coverBottom, top);

        canvas.save();
        canvas.translate(cx, cy);
        canvas.scale(sideways ? along : across, sideways ? across : along);
        canvas.drawPath(body, paint);
        drawFace(canvas, t);
        canvas.restore();

        drawCover(canvas, middle);
        postInvalidateDelayed(16);
    }

    private void drawFace(Canvas canvas, float t) {
        float blink = Math.max(blink(t, 1.3f), Math.max(blink(t, 1.6f), blink(t, 3.8f)));
        float look = t > 2f && t < 3.4f ? -wave2((t - 2f) / 1.4f) : 0; // lirik kiri lalu kanan
        float open = 1 - 0.88f * blink;

        paint.setColor(0x66FFFFFF); // kilap
        canvas.drawOval(-r * 0.68f, -r * 0.72f, -r * 0.3f, -r * 0.48f, paint);

        float eye = r * 0.27f;
        float eyeY = -r * 0.05f;
        for (int side = -1; side <= 1; side += 2) {
            float x = side * r * 0.38f;
            paint.setColor(0xFFFFFFFF);
            canvas.drawOval(x - eye, eyeY - eye * open, x + eye, eyeY + eye * open, paint);
            if (open > 0.4f) {
                float pupil = r * 0.15f;
                float px = x + look * r * 0.11f;
                paint.setColor(0xFF111827);
                canvas.drawOval(px - pupil, eyeY - pupil * open, px + pupil, eyeY + pupil * open,
                        paint);
            }
        }
        paint.setColor(0xFF111827); // senyum
        canvas.drawArc(-r * 0.2f, r * 0.2f, r * 0.2f, r * 0.5f, 0, 180, false, paint);
    }

    /** Lendir tipis yang menghubungkan slime dengan kamera saat ia turun jauh. */
    private void drawGoo(Canvas canvas, float cx, float from, float to) {
        float wide = r * 0.5f;
        float thin = r * 0.1f;
        float mid = (from + to) / 2;
        float a = from - 2 * density;
        float b = to + 4 * density;
        goo.reset();
        goo.moveTo(cx - wide, a);
        goo.cubicTo(cx - thin, mid, cx - thin, mid, cx - wide, b);
        goo.lineTo(cx + wide, b);
        goo.cubicTo(cx + thin, mid, cx + thin, mid, cx + wide, a);
        goo.close();
        canvas.drawPath(goo, paint);
    }

    private void drawCover(Canvas canvas, float middle) {
        paint.setColor(0xFF000000);
        canvas.drawRoundRect(middle - coverWidth / 2f, coverTop, middle + coverWidth / 2f,
                coverTop + coverHeight, coverHeight / 2f, coverHeight / 2f, paint);
    }

    private static float blink(float t, float at) {
        return Math.max(0, 1 - Math.abs(t - at) / 0.11f);
    }

    private static float wave(float x) {
        return (float) Math.sin(Math.PI * x);
    }

    private static float wave2(float x) {
        return (float) Math.sin(2 * Math.PI * x);
    }

    private static float square(float x) {
        return x * x;
    }

    private static float easeOutBack(float x) {
        float y = x - 1;
        return 1 + 2.7f * y * y * y + 1.7f * y * y;
    }
}
