package com.pulaunotch.app;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** Memantau pemutar musik (Spotify, YouTube Music, pemutar bawaan, dll.). */
final class MediaWatcher {
    interface Listener {
        void onMusicChanged(MediaController controller, boolean playing);
    }

    private final Listener listener;
    private final MediaSessionManager manager;
    private final ComponentName component;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<MediaController> controllers = new ArrayList<>();
    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsListener =
            this::watch;
    private MediaController last;
    private boolean listening;

    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            publish();
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            publish();
        }
    };

    MediaWatcher(Context context, Listener listener) {
        this.listener = listener;
        manager = (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
        component = new ComponentName(context, NotifListener.class);
    }

    /** Aman dipanggil berkali-kali; gagal diam-diam kalau akses notifikasi belum diberikan. */
    void start() {
        if (listening) return;
        try {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component, handler);
            listening = true;
            watch(manager.getActiveSessions(component));
        } catch (SecurityException ignored) {
        }
    }

    void stop() {
        if (listening) manager.removeOnActiveSessionsChangedListener(sessionsListener);
        listening = false;
        for (MediaController c : controllers) c.unregisterCallback(callback);
        controllers.clear();
        last = null;
    }

    private void watch(List<MediaController> list) {
        for (MediaController c : controllers) c.unregisterCallback(callback);
        controllers.clear();
        if (list != null) {
            for (MediaController c : list) {
                controllers.add(c);
                c.registerCallback(callback, handler);
            }
        }
        publish();
    }

    private void publish() {
        MediaController active = null;
        for (MediaController c : controllers) {
            if (isPlaying(c)) {
                active = c;
                break;
            }
        }
        if (active != null) {
            last = active;
        } else if (last != null) {
            boolean stillThere = false;
            for (MediaController c : controllers) {
                if (c.getSessionToken().equals(last.getSessionToken())) stillThere = true;
            }
            if (!stillThere) last = null;
        }
        listener.onMusicChanged(last, active != null);
    }

    private static boolean isPlaying(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }
}
