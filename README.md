<p align="center"><img src="assets/icon.png" width="128" alt="Ikon M-Ping"></p>

<h1 align="center">M-Ping</h1>

<p align="center">Meteor ping permata mewah mengelilingi tepi layar, tanpa panel.<br>
<em>Luxurious gem meteors around your screen edges, with no floating panel.</em></p>

## Bahasa Indonesia

M-Ping adalah aplikasi Android ringan (APK ±93 KB, tanpa iklan) yang
menunjukkan ping berhasil lewat meteor cahaya mengelilingi empat tepi layar:

- **Tanpa panel** — tidak ada globe/angka mengambang; angka ms hanya di
  aplikasi dan notifikasi.
- Meteor hanya berjalan saat ping berhasil dan **hilang sepenuhnya** saat
  ping gagal/timeout.
- Warna permata berubah halus (emas, zamrud, safir, violet, rose) dengan
  glow dan percikan bintang; mode warna lain dan warna khusus tersedia.
- Jumlah meteor **1–20**, kecepatan, ketebalan 2/3/4/6 dp, glow/percikan
  bisa diatur, dengan pratinjau animasi di dalam aplikasi.
- Ping asli **ICMP** dengan fallback **TCP** berlabel jelas; target dan
  interval bisa diatur.
- Otomatis menyala setelah booting, tile Quick Settings, notifikasi
  Berhenti, hemat baterai (pause saat layar mati).
- Tanpa akun, tanpa pelacakan, tanpa iklan.

Batas jujur: meteor berada tepat di bawah status bar dan di atas area
navigasi (aplikasi biasa tidak bisa masuk status bar), dan sebagian ROM
(mis. ColorOS) bisa memblokir autostart sampai izin diberikan manual.

### Instal

1. Unduh `M-Ping.apk` dari halaman **Releases**.
2. Instal APK, buka M-Ping, beri izin **Menampilkan di atas aplikasi
   lain**, lalu tekan **Mulai**.
3. Memperbarui: **jangan hapus dulu — instal/timpa saja** agar pengaturan
   dan izin tetap tersimpan.

### Build dari sumber

Butuh JDK 17 dan Android SDK (build-tools 34.0.0, platform android-34):

```bash
KEYSTORE_PASS=kata-sandi-lokalmu ./build-manual.sh
./run-tests.sh
```

Hasil build ada di `release/M-Ping.apk`. Keystore dibuat otomatis secara
lokal; **jangan pernah mengunggah file `.keystore` ke repositori**.

## English

M-Ping is a lightweight Android app (APK ~93 KB, no ads) that shows a
successful ping as light meteors travelling around all four screen edges:

- **No panel** — no floating globe/numbers; the ms value lives only in the
  app and its notification.
- Meteors run only while ping succeeds and **disappear completely** on
  failure/timeout.
- Smoothly shifting gem colors (gold, emerald, sapphire, violet, rose)
  with glow and sparkles; other color modes and a custom hue are available.
- **1–20 meteors**, speed, 2/3/4/6 dp thickness, and glow/sparkle controls,
  with an animated in-app preview.
- Real **ICMP** ping with clearly labeled **TCP** fallback; editable target
  and interval.
- Auto-start on boot, Quick Settings tile, Stop notification,
  battery-friendly (pauses when the screen is off).
- No account, no tracking, no ads.

Honest limits: meteors sit just below the status bar and above the
navigation area (regular apps cannot enter the status bar), and some ROMs
(e.g. ColorOS) may block auto-start until permission is granted manually.

### Install

1. Download `M-Ping.apk` from **Releases**.
2. Install it, open M-Ping, grant **Display over other apps**, tap start.
3. Updating: **do not uninstall first — install over it** to keep settings
   and permissions.

### Build from source

Requires JDK 17 and the Android SDK (build-tools 34.0.0, platform android-34):

```bash
KEYSTORE_PASS=your-local-password ./build-manual.sh
./run-tests.sh
```

The APK is written to `release/M-Ping.apk`. The keystore is generated
locally; **never upload a `.keystore` file to the repository**.

## Izin / Permissions

| Izin | Untuk apa / Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Ping ICMP/TCP ke target pilihanmu |
| `SYSTEM_ALERT_WINDOW` | Meteor mengambang di atas aplikasi lain |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Ping tetap berjalan dengan notifikasi |
| `POST_NOTIFICATIONS` | Notifikasi status + tombol Berhenti |
| `RECEIVE_BOOT_COMPLETED` | Otomatis menyala setelah HP booting |
