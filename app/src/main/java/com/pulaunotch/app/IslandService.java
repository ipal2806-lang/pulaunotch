package com.pulaunotch.app;

import android.accessibilityservice.AccessibilityService;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.util.Random;

/**
 * Menggambar "dynamic island" di atas notch. Dipakai AccessibilityService karena hanya
 * jenis jendela ini yang boleh tampil di atas status bar. Isi layar tidak dibaca.
 */
public class IslandService extends AccessibilityService
        implements MediaWatcher.Listener, SharedPreferences.OnSharedPreferenceChangeListener {

    static final int SAMPLE_NONE = 0;
    static final int SAMPLE_NOTCH = 1;
    static final int SAMPLE_MUSIC = 2;

    static IslandService instance;
    private static boolean settingsOpen;
    private static int sample;

    private static final int IDLE = 0;
    private static final int MUSIC = 1;
    private static final int MUSIC_BIG = 2;
    private static final int NOTICE = 3;

    private static final class Notice {
        String app;
        CharSequence title;
        CharSequence text;
        PendingIntent open;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager windows;
    private WindowManager.LayoutParams params;
    private FrameLayout root;
    private FrameLayout pill;
    private GradientDrawable background;
    private ValueAnimator animator;
    private MediaWatcher media;
    private MediaController controller;
    private Notice notice;
    private boolean playing;
    private boolean musicVisible;
    private boolean expanded;
    private int state = IDLE;
    private boolean screenOn = true;
    private String signature = "";
    private int shownState = -1;
    private final Random random = new Random();
    private SlimeView slime;
    private boolean slimeQueued;

    private final Runnable hideNotice = () -> {
        notice = null;
        render();
    };
    private final Runnable hideMusic = () -> {
        musicVisible = false;
        expanded = false;
        render();
    };
    private final Runnable slimeShow = () -> {
        slimeQueued = false;
        playSlime();
    };
    private final Runnable collapse = () -> {
        expanded = false;
        render();
    };

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            screenOn = !Intent.ACTION_SCREEN_OFF.equals(intent.getAction());
            signature = "";
            render(); // saat layar mati, pembacaan suara ikut berhenti (hemat baterai)
        }
    };

    @Override
    protected void onServiceConnected() {
        if (root != null) return;
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);

        background = new GradientDrawable();
        background.setColor(Color.BLACK);
        pill = new FrameLayout(this);
        pill.setBackground(background);
        pill.setClipToOutline(true);
        pill.setOnTouchListener(new View.OnTouchListener() {
            private float downY;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    downY = e.getRawY();
                } else if (e.getAction() == MotionEvent.ACTION_UP) {
                    if (downY - e.getRawY() > dp(16)) swipeUp();
                    else tap();
                }
                return true;
            }
        });

        root = new FrameLayout(this);
        root.setOnTouchListener((v, e) -> {
            if (e.getAction() != MotionEvent.ACTION_OUTSIDE) return false;
            tapOutside();
            return true;
        });
        int w = dp(Prefs.DEFAULT_WIDTH);
        int h = dp(Prefs.DEFAULT_HEIGHT);
        root.addView(pill, new FrameLayout.LayoutParams(w, h,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL));

        params = overlay(w, h);
        windows.addView(root, params);

        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen, filter);
        Prefs.get(this).registerOnSharedPreferenceChangeListener(this);

        instance = this;
        media = new MediaWatcher(this, this);
        media.start();
        render();
        handler.postDelayed(() -> NotifListener.reconnect(this), 3000);
    }

    /** Layar pengaturan terbuka (open) dan contoh tampilan yang sedang diatur (what). */
    static void preview(boolean open, int what) {
        settingsOpen = open;
        sample = what;
        if (instance != null) instance.render();
    }

    void startMedia() {
        if (media != null) media.start();
    }

    @Override
    public void onMusicChanged(MediaController newController, boolean isPlaying) {
        controller = newController;
        playing = isPlaying;
        handler.removeCallbacks(hideMusic);
        if (controller == null) {
            musicVisible = false;
            expanded = false;
        } else if (playing) {
            musicVisible = true;
        } else if (musicVisible) {
            handler.postDelayed(hideMusic, 10000); // dijeda: tunggu sebentar lalu sembunyikan
        }
        render();
    }

    void showNotification(String app, CharSequence title, CharSequence text, PendingIntent open) {
        if (root == null) return;
        Notice n = new Notice();
        n.app = app;
        n.title = title;
        n.text = text;
        n.open = open;
        KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (keyguard.isKeyguardLocked()) { // jangan bocorkan isi pesan di layar kunci
            n.title = appName(app);
            n.text = "Notifikasi baru";
        }
        notice = n;
        signature = "";
        shownState = -1; // animasikan lagi untuk notifikasi baru
        handler.removeCallbacks(hideNotice);
        handler.postDelayed(hideNotice, 5000);
        render();
    }

    private void tap() {
        if (state == NOTICE) {
            PendingIntent open = notice.open;
            handler.removeCallbacks(hideNotice);
            notice = null;
            send(open);
            render();
        } else if (state == MUSIC) {
            expanded = true;
            keepExpanded();
            render();
        } else if (state == MUSIC_BIG) {
            openPlayer();
            expanded = false;
            render();
        }
    }

    /** Ketukan di luar pulau yang sedang melebar; sentuhannya tetap diterima aplikasi di bawah. */
    private void tapOutside() {
        if (state == MUSIC_BIG) {
            handler.removeCallbacks(collapse);
            expanded = false;
        } else if (state == NOTICE) {
            handler.removeCallbacks(hideNotice);
            notice = null;
        } else {
            return;
        }
        render();
    }

    private void swipeUp() {
        if (state == NOTICE) {
            handler.removeCallbacks(hideNotice);
            notice = null;
        } else if (state == MUSIC_BIG) {
            expanded = false;
        }
        render();
    }

    private void keepExpanded() {
        handler.removeCallbacks(collapse);
        handler.postDelayed(collapse, 6000);
    }

    private void openPlayer() {
        if (controller == null) return;
        if (controller.getSessionActivity() != null) {
            send(controller.getSessionActivity());
            return;
        }
        Intent i = getPackageManager().getLaunchIntentForPackage(controller.getPackageName());
        if (i != null) startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void send(PendingIntent intent) {
        if (intent == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions options = ActivityOptions.makeBasic();
                options.setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                intent.send(this, 0, null, null, null, null, options.toBundle());
            } else {
                intent.send();
            }
        } catch (PendingIntent.CanceledException ignored) {
        }
    }

    /** Membangun ulang tampilan hanya kalau ada yang benar-benar berubah. */
    private void render() {
        if (root == null) return;
        SharedPreferences prefs = Prefs.get(this);
        int notchW = dp(prefs.getInt(Prefs.WIDTH, Prefs.DEFAULT_WIDTH));
        int notchH = dp(prefs.getInt(Prefs.HEIGHT, Prefs.DEFAULT_HEIGHT));
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;

        if (sample == SAMPLE_NOTCH) state = IDLE; // saat diatur, tampilkan contohnya
        else if (sample == SAMPLE_MUSIC) state = MUSIC;
        else if (notice != null) state = NOTICE;
        else if (musicVisible && controller != null) state = expanded ? MUSIC_BIG : MUSIC;
        else state = IDLE;

        boolean hidden = landscape
                || (state == IDLE && !settingsOpen && !prefs.getBoolean(Prefs.IDLE, true));
        boolean music = state == MUSIC || state == MUSIC_BIG;
        if (music && playing && !hidden && screenOn) AudioReader.start(this);
        else AudioReader.stop();
        updateSlime(state == IDLE && !landscape && screenOn && sample == SAMPLE_NONE
                && prefs.getBoolean(Prefs.SLIME, true));

        String title = "";
        String artist = "";
        long duration = 0;
        Bitmap art = null;
        if (music && controller != null) {
            MediaMetadata m = controller.getMetadata();
            if (m != null) {
                title = str(m.getText(MediaMetadata.METADATA_KEY_TITLE));
                artist = str(m.getText(MediaMetadata.METADATA_KEY_ARTIST));
                duration = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            }
        }

        String next = state + "|" + hidden + "|" + playing + "|" + title + "|" + artist + "|"
                + (art != null) + "|" + notchW + "|" + notchH + "|"
                + prefs.getInt(Prefs.X, 0) + "|" + prefs.getInt(Prefs.Y, 0) + "|"
                + settingsOpen + "|" + sample + "|"
                + prefs.getInt(Prefs.MUSIC_WIDTH, Prefs.DEFAULT_MUSIC_WIDTH) + "|"
                + (controller == null ? "" : controller.getPackageName()) + "|" + duration;
        if (next.equals(signature)) return;
        signature = next;

        boolean big = state == MUSIC_BIG || state == NOTICE;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int width = notchW;
        int height = notchH;
        View content = null;
        int top = topSpace(notchH);
        if (state == MUSIC) {
            width = dp(prefs.getInt(Prefs.MUSIC_WIDTH, Prefs.DEFAULT_MUSIC_WIDTH));
            content = compactMusic(art, notchH);
        } else if (state == MUSIC_BIG) {
            width = screenW - dp(16);
            height = top + dp(60) + (duration > 0 ? dp(40) : 0) + dp(58) + dp(10);
            String subtitle = artist.isEmpty() ? appName(controller.getPackageName()) : artist;
            content = bigMusic(art, title, subtitle, duration, top);
        } else if (state == NOTICE) {
            width = screenW - dp(16);
            height = top + dp(74) + dp(10);
            content = noticeView(top);
        }

        root.setVisibility(hidden ? View.GONE : View.VISIBLE);
        // Animasi muncul hanya saat jenis tampilan berganti, bukan tiap jeda/putar.
        boolean fresh = state != shownState;
        shownState = hidden ? -1 : state;
        // Saat diam, sentuhan diteruskan ke status bar.
        if (state == IDLE) params.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        else params.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        // Selama melebar, ikut diberi tahu kalau ada ketukan di luar pulau.
        if (big) params.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        else params.flags &= ~WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        int offset = big ? 0 : dp(prefs.getInt(Prefs.X, 0));
        params.y = dp(prefs.getInt(Prefs.Y, 0));

        pill.removeAllViews();
        if (content != null) {
            // Ukuran isi tetap, pulau yang membuka menutupinya: teks tidak ikut gepeng.
            pill.addView(content, new FrameLayout.LayoutParams(width, height,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            if (fresh) {
                content.setAlpha(0f);
                content.setScaleX(0.94f);
                content.setScaleY(0.94f);
                content.animate().alpha(1f).scaleX(1f).scaleY(1f)
                        .setStartDelay(90).setDuration(240);
            }
        }
        // Garis tepi ungu selama diatur, supaya batas pulau jelas.
        if (state == IDLE && settingsOpen) background.setStroke(dp(2), 0xFF818CF8);
        else background.setStroke(big ? dp(1) : 0, 0x26FFFFFF); // tepi tipis saat besar
        resize(width, height, big ? dp(40) : height / 2f, offset);
    }

    private void resize(int width, int height, float radius, int offset) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pill.getLayoutParams();
        int fromW = lp.width;
        int fromH = lp.height;
        float fromX = params.x + pill.getTranslationX(); // posisi pulau yang terlihat sekarang
        if (animator != null) animator.cancel();
        background.setCornerRadius(radius);
        if (sample != SAMPLE_NONE || (fromW == width && fromH == height && fromX == offset)) {
            settle(width, height, offset); // langsung, supaya mengikuti jari
            return;
        }

        // Selama animasi jendela diam di tengah dan cukup lebar; yang bergerak pulaunya.
        params.x = 0;
        params.width = Math.max(fromW + 2 * Math.round(Math.abs(fromX)),
                width + 2 * Math.abs(offset));
        params.height = Math.max(fromH, height);
        pill.setTranslationX(fromX);
        windows.updateViewLayout(root, params);

        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(360);
        animator.setInterpolator(new PathInterpolator(0.2f, 0.9f, 0.2f, 1f));
        animator.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            lp.width = fromW + Math.round((width - fromW) * f);
            lp.height = fromH + Math.round((height - fromH) * f);
            pill.setLayoutParams(lp);
            pill.setTranslationX(fromX + (offset - fromX) * f);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator a) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator a) {
                if (!cancelled) settle(width, height, offset);
            }
        });
        animator.start();
    }

    /** Ukuran dan posisi akhir: jendela pas seukuran pulau. */
    private void settle(int width, int height, int offset) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pill.getLayoutParams();
        lp.width = width;
        lp.height = height;
        pill.setLayoutParams(lp);
        pill.setTranslationX(0);
        params.x = offset;
        params.width = width;
        params.height = height;
        windows.updateViewLayout(root, params);
    }

    private WindowManager.LayoutParams overlay(int width, int height) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(width, height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= 30) p.setFitInsetsTypes(0);
        noMoveAnimation(p);
        return p;
    }

    /** Tanpa ini Android menggeser jendela dengan animasinya sendiri saat ukurannya berubah. */
    private static void noMoveAnimation(WindowManager.LayoutParams p) {
        if (Build.VERSION.SDK_INT >= 34) {
            p.setCanPlayMoveAnimation(false);
            return;
        }
        try {
            Field flags = WindowManager.LayoutParams.class.getField("privateFlags");
            flags.setInt(p, flags.getInt(p) | 0x40); // PRIVATE_FLAG_NO_MOVE_ANIMATION
        } catch (ReflectiveOperationException ignored) {
        }
    }

    static boolean demoSlime() {
        return instance != null && instance.playSlime();
    }

    private void updateSlime(boolean allowed) {
        if (!allowed) {
            handler.removeCallbacks(slimeShow);
            slimeQueued = false;
            removeSlime();
        } else if (!slimeQueued && slime == null) {
            slimeQueued = true;
            handler.postDelayed(slimeShow, 8000 + random.nextInt(17000));
        }
    }

    private boolean playSlime() {
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        if (root == null || slime != null || state != IDLE || !screenOn || landscape) return false;
        SharedPreferences prefs = Prefs.get(this);
        int notchW = dp(prefs.getInt(Prefs.WIDTH, Prefs.DEFAULT_WIDTH));
        int notchH = dp(prefs.getInt(Prefs.HEIGHT, Prefs.DEFAULT_HEIGHT));
        // Kalau pulau diam disembunyikan, slime muncul dari lingkaran sebesar kamera.
        boolean pillShown = root.getVisibility() == View.VISIBLE;
        int coverH = pillShown ? notchH : Math.round(notchH * 0.8f);
        int coverW = pillShown ? notchW : coverH;
        int coverTop = (notchH - coverH) / 2;

        slime = new SlimeView(this, coverW, coverH, coverTop, random.nextInt(4),
                SlimeView.COLORS[random.nextInt(SlimeView.COLORS.length)],
                getResources().getDisplayMetrics().density, () -> {
            removeSlime();
            slimeQueued = false;
            render(); // menjadwalkan kemunculan berikutnya
        });
        WindowManager.LayoutParams p = overlay(coverW + dp(64), coverTop + coverH + dp(40));
        p.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        p.x = dp(prefs.getInt(Prefs.X, 0));
        p.y = dp(prefs.getInt(Prefs.Y, 0));
        windows.addView(slime, p);
        return true;
    }

    private void removeSlime() {
        if (slime == null) return;
        windows.removeView(slime);
        slime = null;
    }

    private View compactMusic(Bitmap art, int notchH) {
        LinearLayout row = row();
        int size = notchH - dp(10);
        LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(size, size);
        artLp.leftMargin = dp(6);
        row.addView(artView(art, size), artLp);
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f)); // ruang kamera
        BarsView bars = new BarsView(this);
        bars.setPlaying(playing || sample == SAMPLE_MUSIC);
        LinearLayout.LayoutParams barsLp =
                new LinearLayout.LayoutParams(dp(28), Math.max(dp(14), notchH - dp(12)));
        barsLp.rightMargin = dp(8);
        row.addView(bars, barsLp);
        return row;
    }

    /** Jarak dari atas pulau supaya isi tidak tertutup kamera. */
    private int topSpace(int notchH) {
        return Math.max(dp(18), notchH - dp(6));
    }

    private View bigMusic(Bitmap art, String title, String subtitle, long duration, int top) {
        LinearLayout column = column();
        column.setPadding(dp(22), top, dp(22), dp(10));

        LinearLayout header = row();
        header.addView(artView(art, dp(60)), new LinearLayout.LayoutParams(dp(60), dp(60)));
        LinearLayout texts = column();
        texts.setPadding(dp(14), 0, dp(14), 0);
        TextView name = text(title.isEmpty() ? subtitle : title, 17, Color.WHITE, 1);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MARQUEE); // judul panjang berjalan
        name.setSelected(true);
        texts.addView(name);
        texts.addView(text(subtitle, 14, 0xFFA1A1AA, 1));
        header.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        BarsView bars = new BarsView(this);
        bars.setPlaying(playing);
        header.addView(bars, new LinearLayout.LayoutParams(dp(36), dp(30)));
        column.addView(header, new LinearLayout.LayoutParams(-1, dp(60)));

        if (duration > 0) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(32));
            lp.topMargin = dp(8);
            column.addView(new ProgressView(this, controller, duration, this::keepExpanded), lp);
        }

        LinearLayout controls = row();
        controls.setGravity(Gravity.CENTER);
        controls.addView(button(R.drawable.ic_previous, 34,
                () -> controller.getTransportControls().skipToPrevious()));
        controls.addView(button(playing ? R.drawable.ic_pause : R.drawable.ic_play, 40, () -> {
            if (playing) controller.getTransportControls().pause();
            else controller.getTransportControls().play();
        }));
        controls.addView(button(R.drawable.ic_next, 34,
                () -> controller.getTransportControls().skipToNext()));
        column.addView(controls, new LinearLayout.LayoutParams(-1, dp(58)));
        return column;
    }

    private View noticeView(int top) {
        LinearLayout row = row();
        row.setPadding(dp(22), top, dp(22), dp(10));
        ImageView icon = new ImageView(this);
        try {
            icon.setImageDrawable(getPackageManager().getApplicationIcon(notice.app));
        } catch (PackageManager.NameNotFoundException e) {
            icon.setImageResource(android.R.drawable.ic_dialog_info);
        }
        row.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout texts = column();
        texts.setPadding(dp(14), 0, 0, 0);
        texts.addView(text(appName(notice.app) + "  •  sekarang", 12, 0xFFA1A1AA, 1));
        TextView title = text(str(notice.title), 15, Color.WHITE, 1);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        texts.addView(title);
        texts.addView(text(str(notice.text), 13, 0xFFD4D4D8, 2));
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        return row;
    }

    private ImageView artView(Bitmap art, int size) {
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (art != null) {
            view.setImageBitmap(art);
        } else {
            // Tanpa sampul lagu: pakai ikon aplikasi pemutarnya, tanpa bingkai.
            if (controller != null) {
                try {
                    view.setImageDrawable(getPackageManager()
                            .getApplicationIcon(controller.getPackageName()));
                    return view;
                } catch (PackageManager.NameNotFoundException ignored) {
                }
            }
            view.setImageResource(R.drawable.ic_play);
            view.setPadding(size / 4, size / 4, size / 4, size / 4);
        }
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0xFF27272A);
        shape.setCornerRadius(size / 4f);
        view.setBackground(shape);
        view.setClipToOutline(true);
        return view;
    }

    private ImageView button(int icon, int size, Runnable action) {
        ImageView view = new ImageView(this);
        view.setImageResource(icon);
        int sidePad = (dp(84) - dp(size)) / 2;
        int topPad = (dp(52) - dp(size)) / 2;
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), null, null));
        view.setPadding(sidePad, topPad, sidePad, topPad); // setelah latar, agar tidak tertimpa
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(84), dp(52)));
        view.setOnClickListener(v -> {
            if (controller == null) return;
            keepExpanded();
            action.run();
        });
        return view;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String value, int sp, int color, int lines) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setMaxLines(lines);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private String appName(String app) {
        PackageManager pm = getPackageManager();
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return app;
        }
    }

    private static String str(CharSequence value) {
        return value == null ? "" : value.toString();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        render();
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        signature = "";
        render();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Sengaja kosong: aplikasi ini tidak membaca isi layar.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        shutdown();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        shutdown();
        super.onDestroy();
    }

    private void shutdown() {
        if (root == null) return;
        instance = null;
        handler.removeCallbacksAndMessages(null);
        if (animator != null) animator.cancel();
        media.stop();
        AudioReader.stop();
        removeSlime();
        unregisterReceiver(screen);
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(this);
        windows.removeView(root);
        root = null;
        signature = "";
    }
}
