package com.fatkhur.mping;

/**
 * Logika pilihan pengaturan halaman utama M-Ping, tanpa dependensi
 * Android supaya bisa diuji di JVM: target cepat, mode, interval,
 * mode warna permata, kecepatan, ketebalan, glow, dan label chip.
 */
public final class SettingsSelection {

    public static final String[] PRESET_TARGETS = {
            "8.8.8.8", "1.1.1.1", "google.com"};
    public static final int[] INTERVALS_MS = {1000, 2000, 5000};
    public static final String[] MODE_VALUES = {
            PingEngine.MODE_AUTO, PingEngine.MODE_ICMP, PingEngine.MODE_TCP};
    public static final String[] MODE_SHORT_LABELS = {
            "Otomatis", "ICMP", "TCP"};

    /** Label chip mode warna (pendek agar muat empat sebaris). */
    public static final String[] COLOR_CHIP_LABELS = {
            "Permata ★", "Emas", "Zamrud", "Safir",
            "Violet", "Rose", "Pelangi", "Khusus"};
    /** Nama lengkap mode warna untuk status dan penjelasan. */
    public static final String[] COLOR_FULL_LABELS = {
            "Permata Mewah", "Emas Kerajaan", "Zamrud", "Safir",
            "Violet", "Rose", "Pelangi Halus", "Warna Khusus"};

    public static final String[] SPEED_LABELS = {
            "Lambat", "Sedang", "Cepat"};
    public static final String[] GLOW_LABELS = {
            "Mati", "Halus", "Mewah ★"};

    private SettingsSelection() {
    }

    /** Indeks chip target cepat yang cocok, atau -1 bila target manual. */
    public static int presetIndex(String target) {
        if (target == null) return -1;
        String trimmed = target.trim();
        for (int i = 0; i < PRESET_TARGETS.length; i++) {
            if (PRESET_TARGETS[i].equalsIgnoreCase(trimmed)) return i;
        }
        return -1;
    }

    /** Indeks chip interval; nilai tak dikenal jatuh ke 2 detik. */
    public static int intervalIndex(int intervalMs) {
        for (int i = 0; i < INTERVALS_MS.length; i++) {
            if (INTERVALS_MS[i] == intervalMs) return i;
        }
        return 1;
    }

    public static int intervalAt(int index) {
        if (index < 0 || index >= INTERVALS_MS.length) {
            return 2000; // sama dengan OverlayService.DEFAULT_INTERVAL_MS
        }
        return INTERVALS_MS[index];
    }

    public static String intervalLabel(int intervalMs) {
        return (intervalMs / 1000) + " detik";
    }

    /** Indeks chip mode; nilai tak dikenal jatuh ke Otomatis. */
    public static int modeIndex(String mode) {
        String normalized = PingEngine.normalizeMode(mode);
        for (int i = 0; i < MODE_VALUES.length; i++) {
            if (MODE_VALUES[i].equals(normalized)) return i;
        }
        return 0;
    }

    public static String modeAt(int index) {
        if (index < 0 || index >= MODE_VALUES.length) {
            return PingEngine.MODE_AUTO;
        }
        return MODE_VALUES[index];
    }

    /** Nama lengkap mode warna; nilai tak dikenal jatuh ke Permata Mewah. */
    public static String colorFullLabel(int mode) {
        return COLOR_FULL_LABELS[MeteorStyle.normalizeColorMode(mode)];
    }

    public static String hueLabel(int hue) {
        return "Warna khusus: " + MeteorStyle.normalizeHue(hue) + "°";
    }

    public static String speedLabel(int speed) {
        return SPEED_LABELS[MeteorStyle.normalizeSpeed(speed)];
    }

    public static String glowLabel(int glow) {
        return GLOW_LABELS[MeteorStyle.normalizeGlow(glow)];
    }

    /** Indeks chip ketebalan; nilai tak dikenal jatuh ke 3dp. */
    public static int thicknessIndex(int thicknessDp) {
        for (int i = 0; i < MeteorStyle.THICKNESS_DP.length; i++) {
            if (MeteorStyle.THICKNESS_DP[i] == thicknessDp) return i;
        }
        return 1;
    }

    public static int thicknessAt(int index) {
        if (index < 0 || index >= MeteorStyle.THICKNESS_DP.length) {
            return MeteorStyle.DEFAULT_THICKNESS_DP;
        }
        return MeteorStyle.THICKNESS_DP[index];
    }

    public static String thicknessLabel(int thicknessDp) {
        return MeteorStyle.normalizeThicknessDp(thicknessDp) + " dp";
    }

    /** Jumlah meteor dari posisi slider 0..19 menjadi nilai 1..20. */
    public static int countAtProgress(int progress) {
        return MeteorStyle.normalizeCount(progress + 1);
    }

    /** Posisi slider 0..19 untuk jumlah meteor tersimpan. */
    public static int progressForCount(int count) {
        return MeteorStyle.normalizeCount(count) - 1;
    }

    /** Naik/turunkan jumlah meteor dengan stepper, tetap dalam 1..20. */
    public static int stepCount(int count, int delta) {
        return MeteorStyle.normalizeCount(count + delta);
    }

    public static String countLabel(int count) {
        return MeteorStyle.normalizeCount(count) + " meteor";
    }
}
