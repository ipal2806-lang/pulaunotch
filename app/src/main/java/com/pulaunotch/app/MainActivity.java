package com.pulaunotch.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Layar pengaturan: izin, posisi notch, dan pilihan aplikasi. */
public class MainActivity extends Activity {
    private LinearLayout page;
    private Button accessibility;
    private Button notifications;
    private Button microphone;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        page.setPadding(pad, pad, pad, pad * 3);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);

        heading("1. Izin");
        accessibility = button(() ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        notifications = button(() ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        microphone = button(() ->
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1));
        note("Tombol izin abu-abu / \"setelan terbatas\"? Buka Info aplikasi, ketuk menu titik "
                + "tiga di kanan atas, pilih \"Izinkan setelan terbatas\", lalu coba lagi.");
        button(() -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())))).setText("Buka Info aplikasi");

        heading("2. Paskan dengan notch");
        slider("Lebar", Prefs.WIDTH, 40, 240, Prefs.DEFAULT_WIDTH);
        slider("Tinggi", Prefs.HEIGHT, 20, 60, Prefs.DEFAULT_HEIGHT);
        slider("Geser kiri / kanan", Prefs.X, -180, 180, 0);
        slider("Geser turun", Prefs.Y, 0, 60, 0);
        CheckBox idle = new CheckBox(this);
        idle.setText("Tampilkan pulau hitam saat diam");
        idle.setChecked(Prefs.get(this).getBoolean(Prefs.IDLE, true));
        idle.setOnCheckedChangeListener((v, on) ->
                Prefs.get(this).edit().putBoolean(Prefs.IDLE, on).apply());
        page.addView(idle);

        heading("3. Notifikasi");
        button(this::chooseApps).setText("Pilih aplikasi");
        button(() -> {
            if (IslandService.instance == null) {
                accessibility.requestFocus();
                new AlertDialog.Builder(this)
                        .setMessage("Aktifkan dulu layanan Aksesibilitas.")
                        .setPositiveButton("OK", null).show();
            } else {
                IslandService.instance.showNotification(getPackageName(), "Tes berhasil",
                        "Begini notifikasi muncul di pulau", null);
            }
        }).setText("Tes notifikasi");
    }

    @Override
    protected void onResume() {
        super.onResume();
        String listeners = Settings.Secure.getString(getContentResolver(),
                "enabled_notification_listeners");
        status(accessibility, "Aksesibilitas (tampil di notch)", IslandService.instance != null);
        status(notifications, "Akses notifikasi dan musik",
                listeners != null && listeners.contains(getPackageName()));
        status(microphone, "Visualizer ikut suara (mikrofon)",
                checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED);
        if (IslandService.instance != null) IslandService.instance.startMedia();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        onResume();
    }

    private void status(Button b, String label, boolean granted) {
        b.setText((granted ? "✓ " : "Izinkan: ") + label);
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

    private void heading(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(20);
        t.setPadding(0, dp(20), 0, dp(8));
        page.addView(t);
    }

    private void note(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(13);
        t.setPadding(0, dp(8), 0, dp(4));
        page.addView(t);
    }

    private Button button(Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        page.addView(b);
        return b;
    }

    private void slider(String label, String key, int min, int max, int fallback) {
        TextView t = new TextView(this);
        SeekBar bar = new SeekBar(this);
        int value = Prefs.get(this).getInt(key, fallback);
        t.setText(label + ": " + value);
        t.setPadding(0, dp(10), 0, 0);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                t.setText(label + ": " + (progress + min));
                Prefs.get(MainActivity.this).edit().putInt(key, progress + min).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        page.addView(t);
        page.addView(bar);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
