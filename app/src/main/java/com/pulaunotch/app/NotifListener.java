package com.pulaunotch.app;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Map;

/** Menerima notifikasi dan meneruskan yang dipilih ke pulau. */
public class NotifListener extends NotificationListenerService {
    private final Map<String, String> lastShown = new HashMap<>();

    @Override
    public void onListenerConnected() {
        IslandService island = IslandService.instance;
        if (island != null) island.startMedia();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        IslandService island = IslandService.instance;
        if (island == null || !Prefs.apps(this).contains(sbn.getPackageName())) return;

        Notification n = sbn.getNotification();
        if (sbn.isOngoing() || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        if (title == null && text == null) return;

        // Banyak aplikasi memperbarui notifikasi yang sama; jangan muncul dua kali.
        String content = title + "|" + text;
        if (content.equals(lastShown.put(sbn.getKey(), content))) return;

        island.showNotification(sbn.getPackageName(), title, text, n.contentIntent);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        lastShown.remove(sbn.getKey());
    }
}
