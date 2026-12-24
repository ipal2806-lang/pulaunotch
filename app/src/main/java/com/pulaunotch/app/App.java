package com.pulaunotch.app;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

/** Mencatat error terakhir di HP (tidak dikirim ke mana pun). */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            store(this).edit().putString("last", Log.getStackTraceString(error)).commit();
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    static String crashReport(Context c) {
        return store(c).getString("last", null);
    }

    static void clearCrashReport(Context c) {
        store(c).edit().remove("last").apply();
    }

    private static SharedPreferences store(Context c) {
        return c.getSharedPreferences("crash", Context.MODE_PRIVATE);
    }
}
