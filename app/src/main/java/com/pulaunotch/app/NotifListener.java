package com.pulaunotch.app;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Locale;
import java.util.Map;

/** Menerima notifikasi dan meneruskan yang dipilih ke pulau. */
public class NotifListener extends NotificationListenerService {
    static boolean connected;
    /** Riwayat singkat untuk layar pengaturan: nama aplikasi dan hasilnya, tanpa isi pesan. */
    static final LinkedList<String> LOG = new LinkedList<>();
    private static long lastReconnect;
    private final Map<String, String> lastShown = new HashMap<>();

    @Override
    public void onListenerConnected() {
        connected = true;
        IslandService island = IslandService.instance;
        if (island != null) island.startMedia();
    }

    @Override
    public void onListenerDisconnected() {
        connected = false;
        requestRebind(new ComponentName(this, NotifListener.class));
    }

    @Override
    public void onDestroy() {
        connected = false;
        super.onDestroy();
    }

    /**
     * Izin sudah diberikan tapi sistem tidak menyambungkan layanan ini (sering terjadi
     * setelah update): matikan lalu hidupkan komponennya supaya disambungkan ulang.
     */
    static void reconnect(Context c) {
        String allowed = Settings.Secure.getString(c.getContentResolver(),
                "enabled_notification_listeners");
        long now = System.currentTimeMillis();
        if (connected || allowed == null || !allowed.contains(c.getPackageName() + "/")
                || now - lastReconnect < 60000) return;
        lastReconnect = now;
        ComponentName name = new ComponentName(c, NotifListener.class);
        PackageManager pm = c.getPackageManager();
        pm.setComponentEnabledSetting(name, PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
        pm.setComponentEnabledSetting(name, PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP);
        requestRebind(name);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        String app = sbn.getPackageName();
        if (app.equals(getPackageName()) || sbn.isOngoing()) return;

        if (!Prefs.apps(this).contains(app)) {
            note(app, "tidak dipilih");
            return;
        }
        Notification n = sbn.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return; // hanya ringkasan

        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        if (text == null) text = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (title == null && text == null) {
            note(app, "kosong");
            return;
        }

        // Aplikasi sering memperbarui notifikasi yang sama; jangan muncul dua kali.
        // Waktu pesan ikut dibandingkan supaya pesan kembar ("ok", "ok") tetap muncul.
        String content = title + "|" + text + "|" + n.when;
        if (content.equals(lastShown.put(sbn.getKey(), content))) return;

        IslandService island = IslandService.instance;
        if (island == null) {
            note(app, "pulau belum aktif");
            return;
        }
        note(app, "ditampilkan");
        island.showNotification(app, title, text, n.contentIntent);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        lastShown.remove(sbn.getKey());
    }

    private void note(String app, String result) {
        String name = app;
        try {
            PackageManager pm = getPackageManager();
            name = pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString();
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        LOG.addFirst(time + "  " + name + ": " + result);
        while (LOG.size() > 6) LOG.removeLast();
    }
}
