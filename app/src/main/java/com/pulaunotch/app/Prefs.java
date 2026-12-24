package com.pulaunotch.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Semua pengaturan aplikasi. */
final class Prefs {
    static final String WIDTH = "width";
    static final String HEIGHT = "height";
    static final String X = "x";
    static final String Y = "y";
    static final String IDLE = "idle";
    static final String APPS = "apps";
    static final String SLIME = "slime";
    static final String MUSIC_WIDTH = "music_width";

    static final int DEFAULT_WIDTH = 110;
    static final int DEFAULT_HEIGHT = 32;
    static final int DEFAULT_MUSIC_WIDTH = 130;

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("pulau", Context.MODE_PRIVATE);
    }

    /** Aplikasi yang notifikasinya boleh muncul di pulau. */
    static Set<String> apps(Context c) {
        Set<String> defaults = new HashSet<>(Arrays.asList(
                "com.whatsapp",
                "com.whatsapp.w4b",
                "org.telegram.messenger",
                "com.instagram.android",
                "com.google.android.gm",
                "com.google.android.apps.messaging"));
        return new HashSet<>(get(c).getStringSet(APPS, defaults));
    }
}
