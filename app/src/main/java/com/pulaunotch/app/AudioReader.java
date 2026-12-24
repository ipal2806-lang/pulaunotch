package com.pulaunotch.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.audiofx.Visualizer;
import android.os.SystemClock;

/**
 * Membaca spektrum suara yang sedang diputar HP. Tidak merekam atau menyimpan apa pun.
 * Sebagian HP tidak mengizinkannya; dalam kasus itu BarsView memakai animasi biasa.
 */
final class AudioReader {
    private static final int[] EDGES = {1, 4, 10, 24, 60, 160};
    private static final float[] LEVELS = new float[5];
    private static Visualizer visualizer;
    private static long lastSound;

    static void start(Context c) {
        if (visualizer != null) return;
        if (c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) return;
        Visualizer v = null;
        try {
            v = new Visualizer(0); // 0 = campuran semua suara keluaran
            v.setEnabled(false);
            v.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            v.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override
                public void onWaveFormDataCapture(Visualizer source, byte[] wave, int rate) {
                }

                @Override
                public void onFftDataCapture(Visualizer source, byte[] fft, int rate) {
                    read(fft);
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true);
            v.setEnabled(true);
            visualizer = v;
        } catch (RuntimeException e) {
            if (v != null) v.release();
        }
    }

    static void stop() {
        if (visualizer == null) return;
        try {
            visualizer.setEnabled(false);
        } catch (RuntimeException ignored) {
        }
        visualizer.release();
        visualizer = null;
        lastSound = 0;
    }

    /** null kalau tidak ada data suara asli yang baru. */
    static float[] levels() {
        boolean fresh = lastSound != 0 && SystemClock.uptimeMillis() - lastSound < 600;
        return fresh ? LEVELS : null;
    }

    private static void read(byte[] fft) {
        boolean sound = false;
        for (int band = 0; band < LEVELS.length; band++) {
            float sum = 0;
            int count = 0;
            for (int k = EDGES[band]; k < EDGES[band + 1] && 2 * k + 1 < fft.length; k++) {
                sum += (float) Math.hypot(fft[2 * k], fft[2 * k + 1]);
                count++;
            }
            float average = count == 0 ? 0 : sum / count;
            if (average > 1.5f) sound = true;
            LEVELS[band] = Math.min(1f, (float) Math.sqrt(average) / 8f);
        }
        if (sound) lastSound = SystemClock.uptimeMillis();
    }
}
