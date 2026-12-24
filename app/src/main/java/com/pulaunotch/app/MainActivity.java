package com.pulaunotch.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Layar pengaturan: status, izin, posisi pulau, dan pilihan aplikasi. */
public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Runnable> sliderSync = new ArrayList<>();
    private final Runnable refresher = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    private final Runnable endSample =
            () -> IslandService.preview(true, IslandService.SAMPLE_NONE);

    private final Runnable reconnect = () -> NotifListener.reconnect(this);

    private TextView status;
    private TextView stoppedHint;
    private TextView appCount;
    private TextView listenerInfo;
    private LinearLayout restrictedHelp;
    private Button accessibility;
    private Button notifications;
    private Button microphone;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout page = Ui.column(this);
        page.setPadding(dp(16), dp(20), dp(16), dp(32));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);

        page.addView(Ui.text(this, "Pulau Notch", 28, Ui.INK, true));
        page.addView(Ui.text(this, "Dynamic island untuk HP-mu", 14, Ui.MUTED, false));
        status = Ui.text(this, "", 14, Ui.WARN, true);
        status.setPadding(dp(14), dp(12), dp(14), dp(12));
        Ui.add(page, status, 14);

        permissionCard(page);
        positionCard(page);
        slimeCard(page);
        notificationCard(page);
        crashCard(page);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Pulau selalu tampil selama layar ini terbuka.
        IslandService.preview(true, IslandService.SAMPLE_NONE);
        handler.post(refresher);
        handler.postDelayed(reconnect, 2000);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresher);
        handler.removeCallbacks(endSample);
        handler.removeCallbacks(reconnect);
        IslandService.preview(false, IslandService.SAMPLE_NONE);
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        refresh();
    }

    private void permissionCard(LinearLayout page) {
        LinearLayout card = Ui.card(page, "Izin");
        accessibility = permission(card, "Aksesibilitas", "Menampilkan pulau di notch",
                () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        stoppedHint = Ui.text(this, "Sakelarnya menyala tapi layanannya berhenti. Matikan "
                + "lalu nyalakan lagi.", 13, Ui.WARN, false);
        Ui.add(card, stoppedHint, 6);
        notifications = permission(card, "Notifikasi dan musik",
                "Menampilkan notifikasi pilihan dan lagu",
                () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        microphone = permission(card, "Mikrofon (opsional)", "Visualizer mengikuti suara asli",
                () -> requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1));

        restrictedHelp = Ui.column(this);
        restrictedHelp.addView(Ui.text(this, "Muncul peringatan \"setelan terbatas\"? Buka Info "
                + "aplikasi, ketuk menu titik tiga, pilih \"Izinkan setelan terbatas\".",
                13, Ui.MUTED, false));
        Ui.add(restrictedHelp, Ui.button(this, "Buka Info aplikasi", Ui.ACCENT_SOFT, Ui.ACCENT,
                () -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())))), 10);
        Ui.add(card, restrictedHelp, 16);
    }

    private Button permission(LinearLayout card, String title, String subtitle, Runnable action) {
        LinearLayout row = Ui.row(this);
        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.text(this, title, 15, Ui.INK, true));
        texts.addView(Ui.text(this, subtitle, 13, Ui.MUTED, false));
        row.addView(texts, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button chip = Ui.button(this, "Izinkan", Ui.ACCENT, Ui.CARD, action);
        row.addView(chip);
        Ui.add(card, row, 16);
        return chip;
    }

    private void positionCard(LinearLayout page) {
        LinearLayout card = Ui.card(page, "Posisi dan ukuran");
        Ui.add(card, Ui.text(this, "Atur sambil melihat pulau di bagian atas layar. Garis ungu "
                + "menandai tepinya.", 13, Ui.MUTED, false), 4);
        slider(card, "Lebar saat musik", Prefs.MUSIC_WIDTH, 90, 240, Prefs.DEFAULT_MUSIC_WIDTH);
        slider(card, "Lebar", Prefs.WIDTH, 40, 240, Prefs.DEFAULT_WIDTH);
        slider(card, "Tinggi", Prefs.HEIGHT, 20, 60, Prefs.DEFAULT_HEIGHT);
        slider(card, "Kiri / kanan", Prefs.X, -180, 180, 0);
        slider(card, "Atas / bawah", Prefs.Y, 0, 60, 0);

        Ui.add(card, Ui.button(this, "Kembalikan ke standar", Ui.ACCENT_SOFT, Ui.ACCENT, () -> {
            Prefs.get(this).edit().remove(Prefs.WIDTH).remove(Prefs.HEIGHT)
                    .remove(Prefs.X).remove(Prefs.Y).remove(Prefs.MUSIC_WIDTH).apply();
            for (Runnable sync : sliderSync) sync.run();
        }), 14);

        Switch idle = new Switch(this);
        idle.setText("Tetap tampil saat tidak ada musik");
        idle.setTextSize(14);
        idle.setTextColor(Ui.INK);
        idle.setChecked(Prefs.get(this).getBoolean(Prefs.IDLE, true));
        idle.setOnCheckedChangeListener((v, on) ->
                Prefs.get(this).edit().putBoolean(Prefs.IDLE, on).apply());
        Ui.add(card, idle, 16);
    }

    private void slider(LinearLayout card, String label, String key, int min, int max,
                        int fallback) {
        int sample = key.equals(Prefs.MUSIC_WIDTH)
                ? IslandService.SAMPLE_MUSIC : IslandService.SAMPLE_NOTCH;
        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, label, 14, Ui.INK, false), new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView number = Ui.text(this, "", 14, Ui.ACCENT, true);
        head.addView(number);
        Ui.add(card, head, 16);

        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        Runnable sync = () -> {
            int value = Prefs.get(this).getInt(key, fallback);
            number.setText(String.valueOf(value));
            bar.setProgress(value - min);
        };
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                number.setText(String.valueOf(progress + min));
                Prefs.get(MainActivity.this).edit().putInt(key, progress + min).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                handler.removeCallbacks(endSample);
                IslandService.preview(true, sample);
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                IslandService.preview(true, IslandService.SAMPLE_NONE);
            }
        });

        LinearLayout row = Ui.row(this);
        row.addView(Ui.button(this, "−", Ui.ACCENT_SOFT, Ui.ACCENT,
                () -> {
                    flash(sample);
                    step(key, -1, min, max, fallback, sync);
                }),
                new LinearLayout.LayoutParams(dp(44), dp(44)));
        row.addView(bar, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.button(this, "+", Ui.ACCENT_SOFT, Ui.ACCENT,
                () -> {
                    flash(sample);
                    step(key, 1, min, max, fallback, sync);
                }),
                new LinearLayout.LayoutParams(dp(44), dp(44)));
        Ui.add(card, row, 6);

        sync.run();
        sliderSync.add(sync);
    }

    /** Menampilkan contoh sebentar setelah tombol − atau + ditekan. */
    private void flash(int sample) {
        handler.removeCallbacks(endSample);
        IslandService.preview(true, sample);
        handler.postDelayed(endSample, 2000);
    }

    private void step(String key, int delta, int min, int max, int fallback, Runnable sync) {
        int value = Prefs.get(this).getInt(key, fallback) + delta;
        Prefs.get(this).edit().putInt(key, Math.max(min, Math.min(max, value))).apply();
        sync.run();
    }

    private void slimeCard(LinearLayout page) {
        LinearLayout card = Ui.card(page, "Slime iseng");
        Ui.add(card, Ui.text(this, "Sesekali mengintip dari balik kamera saat pulau diam.",
                13, Ui.MUTED, false), 4);
        Switch on = new Switch(this);
        on.setText("Munculkan slime");
        on.setTextSize(14);
        on.setTextColor(Ui.INK);
        on.setChecked(Prefs.get(this).getBoolean(Prefs.SLIME, true));
        on.setOnCheckedChangeListener((v, checked) ->
                Prefs.get(this).edit().putBoolean(Prefs.SLIME, checked).apply());
        Ui.add(card, on, 14);
        Ui.add(card, Ui.button(this, "Coba sekarang", Ui.ACCENT_SOFT, Ui.ACCENT, () -> {
            if (!IslandService.demoSlime()) {
                Toast.makeText(this, "Pastikan pulau aktif, musik dijeda, dan HP tegak.",
                        Toast.LENGTH_SHORT).show();
            }
        }), 12);
    }

    private void notificationCard(LinearLayout page) {
        LinearLayout card = Ui.card(page, "Notifikasi");
        appCount = Ui.text(this, "", 13, Ui.MUTED, false);
        Ui.add(card, appCount, 4);
        Ui.add(card, Ui.button(this, "Pilih aplikasi", Ui.ACCENT_SOFT, Ui.ACCENT,
                this::chooseApps), 14);
        Ui.add(card, Ui.button(this, "Tes notifikasi", Ui.ACCENT, Ui.CARD, () -> {
            if (IslandService.instance == null) {
                new AlertDialog.Builder(this)
                        .setMessage("Aktifkan dulu izin Aksesibilitas.")
                        .setPositiveButton("OK", null)
                        .show();
            } else {
                IslandService.instance.showNotification(getPackageName(), "Tes berhasil",
                        "Begini notifikasi muncul di pulau", null);
            }
        }), 10);

        listenerInfo = Ui.text(this, "", 13, Ui.MUTED, false);
        Ui.add(card, listenerInfo, 14);

        Ui.add(card, Ui.text(this, "Pop-up sistem masih muncul? Matikan pop-up aplikasinya saja, "
                + "jangan notifikasinya, supaya pulau tetap menerima.", 13, Ui.MUTED, false), 16);
        Ui.add(card, Ui.button(this, "Atur pop-up sistem", Ui.ACCENT_SOFT, Ui.ACCENT,
                this::choosePopupApp), 10);
    }

    /** Membuka halaman notifikasi milik aplikasi terpilih, tempat pop-up bisa dimatikan. */
    private void choosePopupApp() {
        PackageManager pm = getPackageManager();
        Map<String, String> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String app : Prefs.apps(this)) {
            try {
                if (pm.getLaunchIntentForPackage(app) == null) continue;
                byName.put(pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString(), app);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        List<String> packages = new ArrayList<>(byName.values());
        CharSequence[] labels = byName.keySet().toArray(new CharSequence[0]);
        new AlertDialog.Builder(this)
                .setTitle("Atur pop-up untuk")
                .setItems(labels, (dialog, which) ->
                        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, packages.get(which))))
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Hanya muncul kalau aplikasi pernah berhenti mendadak, supaya errornya bisa dikirim. */
    private void crashCard(LinearLayout page) {
        String report = App.crashReport(this);
        if (report == null) return;
        LinearLayout card = Ui.card(page, "Aplikasi sempat berhenti");
        Ui.add(card, Ui.text(this, "Salin laporannya lalu kirim supaya bisa diperbaiki.",
                13, Ui.MUTED, false), 4);
        Ui.add(card, Ui.button(this, "Salin laporan", Ui.ACCENT, Ui.CARD, () -> {
            ClipboardManager clipboard =
                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("Pulau Notch", report));
        }), 12);
        Ui.add(card, Ui.button(this, "Hapus", Ui.ACCENT_SOFT, Ui.ACCENT, () -> {
            App.clearCrashReport(this);
            card.setVisibility(View.GONE);
        }), 8);
    }

    private void refresh() {
        boolean running = IslandService.instance != null;
        boolean switchedOn = listed("enabled_accessibility_services");
        chip(accessibility, running);
        chip(notifications, listed("enabled_notification_listeners"));
        chip(microphone, checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED);
        stoppedHint.setVisibility(!running && switchedOn ? View.VISIBLE : View.GONE);
        restrictedHelp.setVisibility(running ? View.GONE : View.VISIBLE);

        status.setText(running ? "● Pulau aktif" : "● Pulau belum aktif. Nyalakan Aksesibilitas.");
        status.setTextColor(running ? Ui.OK : Ui.WARN);
        status.setBackground(Ui.shape(this, running ? Ui.OK_SOFT : Ui.WARN_SOFT, 14));

        int count = 0;
        for (String app : Prefs.apps(this)) {
            if (getPackageManager().getLaunchIntentForPackage(app) != null) count++;
        }
        appCount.setText(count + " aplikasi dipilih");

        StringBuilder info = new StringBuilder("Penerima notifikasi: ");
        if (NotifListener.connected) info.append("tersambung");
        else if (listed("enabled_notification_listeners")) info.append("terputus");
        else info.append("belum diizinkan");
        for (String line : NotifListener.LOG) info.append("\n").append(line);
        listenerInfo.setText(info);
        if (running) IslandService.instance.startMedia();
    }

    private boolean listed(String setting) {
        String value = Settings.Secure.getString(getContentResolver(), setting);
        return value != null && value.contains(getPackageName() + "/");
    }

    private void chip(Button b, boolean granted) {
        if (Boolean.valueOf(granted).equals(b.getTag())) return;
        b.setTag(granted);
        b.setText(granted ? "✓ Aktif" : "Izinkan");
        b.setTextColor(granted ? Ui.OK : Ui.CARD);
        Ui.paint(b, granted ? Ui.OK_SOFT : Ui.ACCENT);
    }

    private void chooseApps() {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String, String> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (ResolveInfo info : pm.queryIntentActivities(launcher, 0)) {
            String pkg = info.activityInfo.packageName;
            // Nama paket ikut jadi kunci supaya dua aplikasi bernama sama tidak tertimpa.
            byName.put(info.loadLabel(pm) + "\n" + pkg, pkg);
        }
        List<String> packages = new ArrayList<>(byName.values());
        CharSequence[] labels = new CharSequence[packages.size()];
        boolean[] checked = new boolean[packages.size()];
        Set<String> selected = Prefs.apps(this);
        int i = 0;
        for (Map.Entry<String, String> entry : byName.entrySet()) {
            labels[i] = entry.getKey().substring(0, entry.getKey().indexOf('\n'));
            checked[i] = selected.contains(entry.getValue());
            i++;
        }
        new AlertDialog.Builder(this)
                .setTitle("Tampilkan notifikasi dari")
                .setMultiChoiceItems(labels, checked, (dialog, which, on) -> {
                    if (on) selected.add(packages.get(which));
                    else selected.remove(packages.get(which));
                })
                .setPositiveButton("Simpan", (dialog, which) ->
                        Prefs.get(this).edit().putStringSet(Prefs.APPS, selected).apply())
                .setNegativeButton("Batal", null)
                .show();
    }

    private int dp(int value) {
        return Ui.dp(this, value);
    }
}
