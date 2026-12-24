# Pulau Notch

Dynamic island untuk Android 8.0 ke atas.

## Cara mendapatkan APK

**Lewat GitHub (tanpa laptop, tapi perlu unggah semua isi folder ini):**

1. Buat repositori baru di github.com.
2. Unggah seluruh isi folder ini, termasuk folder tersembunyi `.github`.
3. Buka tab Actions, tunggu "Rakit APK" selesai (hijau).
4. Buka halaman Releases, unduh `PulauNotch.apk`.

**Lewat Android Studio (laptop):** buka folder ini, tunggu sinkronisasi, lalu
Build > Build APK(s).

## Setelah dipasang

1. Buka aplikasi, berikan izin Aksesibilitas, akses notifikasi, dan mikrofon.
2. Kalau izinnya abu-abu (Android 13+): Info aplikasi > menu titik tiga >
   Izinkan setelan terbatas.
3. Geser slider sampai pulau hitam menutupi notch.
4. Ketuk "Tes notifikasi", lalu coba putar musik.

## Gerakan

| Gerakan | Hasil |
|---|---|
| Ketuk pulau musik | Membesar: judul, artis, tombol putar |
| Ketuk lagi (bukan tombol) | Membuka aplikasi musik |
| Ketuk notifikasi | Membuka notifikasi |
| Usap ke atas | Menutup |
| Ketuk di luar pulau | Mengecil (musik) atau menutup (notifikasi) |

## Pop-up sistem

Matikan hanya pop-up-nya, jangan notifikasinya. Lewat aplikasi: Notifikasi >
Atur pop-up sistem. Untuk WhatsApp juga bisa: Setelan WhatsApp > Notifikasi >
matikan "Gunakan notifikasi prioritas tinggi" untuk pesan dan grup.

## Catatan

- Visualizer mengikuti suara asli jika HP mengizinkan. Jika tidak (atau izin
  mikrofon ditolak), batang tetap bergerak dengan animasi.
- Izin mikrofon dipakai Android untuk membaca suara keluaran. Tidak ada yang
  direkam, dan aplikasi tidak punya izin internet.
- Di HP Xiaomi, Oppo, Vivo, dan sejenisnya, matikan pembatasan baterai untuk
  aplikasi ini supaya tidak dimatikan sistem.
- Di mode lanskap pulau disembunyikan.
- Update dari versi 1.0: hapus dulu versi lama. Setelah itu build baru bisa
  menimpa versi lama selama kuncinya masih ada di cache GitHub (hilang kalau
  7 hari tidak ada build).
