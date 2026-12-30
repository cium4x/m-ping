package com.fatkhur.mping;

/**
 * Logika visual meteor permata M-Ping, tanpa dependensi Android supaya
 * bisa diuji di JVM: pemetaan keliling empat sisi searah jarum jam,
 * jumlah/kecepatan/ketebalan meteor, gradasi warna permata yang
 * berubah-ubah halus (emas, zamrud, safir, violet, rose), glow, dan
 * aturan tampil/hilang mengikuti hasil ping.
 *
 * M-Ping tidak punya panel sama sekali: satu-satunya visual adalah
 * meteor cahaya mengelilingi tepi area overlay. Tepi atas berada tepat
 * di bawah status bar karena jendela overlay dibatasi bingkai dekor
 * sistem; aplikasi biasa tidak bisa masuk ke dalam status bar.
 */
public final class MeteorStyle {

    // ---- Mode warna ----
    /** Bawaan: warna permata bergeser perlahan emas→zamrud→safir→violet→rose. */
    public static final int COLOR_PERMATA = 0;
    public static final int COLOR_EMAS = 1;
    public static final int COLOR_ZAMRUD = 2;
    public static final int COLOR_SAFIR = 3;
    public static final int COLOR_VIOLET = 4;
    public static final int COLOR_ROSE = 5;
    public static final int COLOR_PELANGI = 6;
    public static final int COLOR_KHUSUS = 7;
    public static final int COLOR_MODE_COUNT = 8;
    public static final int DEFAULT_COLOR_MODE = COLOR_PERMATA;
    public static final int DEFAULT_CUSTOM_HUE = 46;

    /** Hue tetap tiap mode non-animasi (indeks = mode warna). */
    public static final int[] FIXED_HUES = {
            46,   // permata: titik awal emas (dianimasikan terpisah)
            46,   // emas kerajaan
            152,  // zamrud
            222,  // safir
            272,  // violet
            335,  // rose
            0,    // pelangi: hue berputar penuh (dianimasikan terpisah)
            46};  // khusus: diganti hue geseran pengguna

    /**
     * Perhentian hue permata mewah: emas, zamrud, safir, violet, rose,
     * lalu kembali ke emas. Gradasi ekor menyapu perhentian ini dan
     * seluruhnya bergeser perlahan mengikuti waktu.
     */
    public static final float[] JEWEL_HUES = {46f, 152f, 222f, 272f, 335f};
    /** Detik untuk satu putaran penuh pergeseran warna permata. */
    public static final float JEWEL_CYCLE_SECONDS = 24f;
    /** Detik untuk satu putaran hue pelangi halus. */
    public static final float RAINBOW_CYCLE_SECONDS = 30f;

    // ---- Jumlah, kecepatan, ketebalan, glow ----
    public static final int MIN_COUNT = 1;
    public static final int MAX_COUNT = 20;
    /** Tiga meteor bawaan: mewah terlihat tanpa ramai. */
    public static final int DEFAULT_COUNT = 3;
    public static final boolean DEFAULT_ENABLED = true;

    public static final int SPEED_LAMBAT = 0;
    public static final int SPEED_SEDANG = 1;
    public static final int SPEED_CEPAT = 2;
    public static final int DEFAULT_SPEED = SPEED_SEDANG;
    /** Pengali kecepatan fase untuk Lambat/Sedang/Cepat. */
    public static final float[] SPEED_MULTIPLIERS = {0.5f, 1f, 1.8f};

    /** Ketebalan meteor; 2dp paling kecil, bawaan 3dp agar mewah terlihat. */
    public static final int[] THICKNESS_DP = {2, 3, 4, 6};
    public static final int DEFAULT_THICKNESS_DP = 3;

    public static final int GLOW_MATI = 0;
    public static final int GLOW_HALUS = 1;
    public static final int GLOW_MEWAH = 2;
    public static final int DEFAULT_GLOW = GLOW_MEWAH;

    // Animasi sekitar 20 fps: cukup halus untuk glow, tetap hemat baterai.
    public static final int FRAME_MS = 50;
    /**
     * Kemajuan fase per frame pada kecepatan Sedang; satu putaran penuh
     * keliling kira-kira 14,3 detik (50ms/frame), Lambat ~28,6 detik,
     * Cepat ~7,9 detik.
     */
    public static final float PHASE_PER_FRAME = 0.0035f;
    /**
     * Alpha jendela overlay meteor. Android 12+ memblokir sentuhan yang
     * menembus jendela FLAG_NOT_TOUCHABLE bila opacity gabungannya di
     * atas 0,8 (untrusted touch), jadi alpha jendela dibatasi 0,8 dan
     * meteor digambar sebagai strip tepi tipis, bukan jendela
     * full-screen, agar tengah layar bebas overlay sama sekali.
     */
    public static final float OVERLAY_WINDOW_ALPHA = 0.8f;
    /** Batas opacity gabungan agar sentuhan tembus tidak diblokir. */
    public static final float MAX_OBSCURING_OPACITY = 0.8f;

    /** Opacity gabungan dua jendela overlay yang bertumpuk. */
    public static float combinedOpacity(float first, float second) {
        float a = Math.max(0f, Math.min(1f, first));
        float b = Math.max(0f, Math.min(1f, second));
        return 1f - (1f - a) * (1f - b);
    }

    /** Lebar strip tepi meteor (dp): cukup untuk glow+percikan. */
    public static int meteorStripDp(int thicknessDp) {
        return normalizeThicknessDp(thicknessDp) * 7 + 8;
    }

    /**
     * Empat persegi strip tepi {x, y, lebar, tinggi} urutan atas, kanan,
     * bawah, kiri, yang men-tile bingkai TANPA tumpang tindih: strip
     * atas/bawah selebar bingkai dan memiliki sudutnya, strip kiri/kanan
     * hanya di antara keduanya. Tumpang tindih di sudut membuat glow,
     * rel, dan kepala tergambar dua kali sehingga tampak kotak/bracket
     * terang di sudut. Karena tiap strip menggambar keliling virtual
     * penuh yang ter-clip jendelanya sendiri, glow yang menyeberangi
     * batas strip tetap diteruskan strip tetangga dan menyambung mulus.
     * Dasar strip bawah tepat di dasar bingkai (di atas nav bar).
     */
    public static int[][] stripRects(int frameWidth, int frameHeight,
                                     int stripPx) {
        int width = Math.max(1, frameWidth);
        int height = Math.max(1, frameHeight);
        int strip = Math.max(1, Math.min(stripPx,
                Math.min(width, height) / 2));
        int sideHeight = Math.max(1, height - 2 * strip);
        return new int[][]{
                {0, 0, width, strip},
                {width - strip, strip, strip, sideHeight},
                {0, height - strip, width, strip},
                {0, strip, strip, sideHeight}};
    }

    /**
     * Bingkai meteor {x, y, lebar, tinggi} dalam koordinat layar FISIK:
     * mulai tepat di bawah status bar dan berakhir tepat di atas nav/
     * gesture bar. Ukuran masukan harus ukuran fisik layar penuh
     * (Display.getRealSize), BUKAN DisplayMetrics.heightPixels: metrik
     * itu sudah tinggi area pakai (tanpa status+nav bar), jadi
     * menguranginya lagi dengan tinggi kedua bar membuat bingkai
     * terlalu pendek dan strip bawah melintas di tengah-bawah layar
     * (bug screenshot 2026-12-30, strip bawah di ~87% layar).
     */
    public static int[] frameRect(int realWidth, int realHeight,
                                  int statusBarPx, int navBarPx) {
        int width = Math.max(1, realWidth);
        int status = Math.max(0, Math.min(statusBarPx, realHeight / 2));
        int nav = Math.max(0, Math.min(navBarPx, realHeight / 2));
        int height = Math.max(1, realHeight - status - nav);
        return new int[]{0, status, width, height};
    }

    /** Fase meteor dari jam sistem agar semua strip tetap sinkron. */
    public static float phaseAtTime(long uptimeMs, int speed) {
        double loopMs = FRAME_MS
                / (double) (PHASE_PER_FRAME * speedMultiplier(speed));
        double wrapped = (uptimeMs % (long) loopMs) / loopMs;
        return normalizePhase((float) wrapped);
    }

    /** Alpha rel latar: sangat rendah agar tidak tampak garis penuh. */
    public static final int TRACK_ALPHA = 7;
    /** Panjang ekor+kepala satu meteor sebagai fraksi sisi terpanjang. */
    public static final float COMET_FRACTION = 0.36f;
    /** Posisi gradasi alpha dari ujung ekor (0) sampai kepala (1). */
    public static final float[] GRADIENT_POSITIONS = {
            0f, 0.40f, 0.68f, 0.88f, 0.96f, 1f};
    /** Alpha gradasi: ekor transparan, kepala putih keemasan paling terang. */
    public static final int[] GRADIENT_ALPHAS = {0, 26, 92, 188, 250, 255};

    // Sisi keliling searah jarum jam, mulai dari tepi atas.
    public static final int SIDE_TOP = 0;
    public static final int SIDE_RIGHT = 1;
    public static final int SIDE_BOTTOM = 2;
    public static final int SIDE_LEFT = 3;

    private MeteorStyle() {
    }

    // ---------- Normalisasi pilihan ----------

    public static int normalizeColorMode(int mode) {
        if (mode < 0 || mode >= COLOR_MODE_COUNT) return DEFAULT_COLOR_MODE;
        return mode;
    }

    /** Mode yang warnanya berubah sendiri mengikuti waktu. */
    public static boolean isAnimatedColor(int mode) {
        int safe = normalizeColorMode(mode);
        return safe == COLOR_PERMATA || safe == COLOR_PELANGI;
    }

    /** Hue khusus selalu dibungkus ke 0..359 derajat. */
    public static int normalizeHue(int hue) {
        int wrapped = hue % 360;
        return wrapped < 0 ? wrapped + 360 : wrapped;
    }

    public static int normalizeCount(int count) {
        if (count < MIN_COUNT) return MIN_COUNT;
        if (count > MAX_COUNT) return MAX_COUNT;
        return count;
    }

    public static int normalizeSpeed(int speed) {
        if (speed < SPEED_LAMBAT || speed > SPEED_CEPAT) return DEFAULT_SPEED;
        return speed;
    }

    public static float speedMultiplier(int speed) {
        return SPEED_MULTIPLIERS[normalizeSpeed(speed)];
    }

    public static int normalizeThicknessDp(int thicknessDp) {
        for (int allowed : THICKNESS_DP) {
            if (allowed == thicknessDp) return thicknessDp;
        }
        return DEFAULT_THICKNESS_DP;
    }

    public static int normalizeGlow(int glow) {
        if (glow < GLOW_MATI || glow > GLOW_MEWAH) return DEFAULT_GLOW;
        return glow;
    }

    /**
     * Meteor hanya tampil bila saklarnya aktif dan hasil ping terakhir
     * berhasil. Awal memeriksa (belum ada hasil) dan timeout/gagal
     * membuat semua meteor hilang sepenuhnya.
     */
    public static boolean meteorVisible(boolean enabled,
                                        PingEngine.Result result) {
        return enabled && result != null && result.success;
    }

    // ---------- Warna permata ----------

    /**
     * Hue permata pada posisi ekor (0) sampai kepala (1) dan waktu
     * tertentu. Ekor menyapu emas→zamrud→safir→violet→rose dan seluruh
     * sapuan bergeser satu putaran penuh tiap JEWEL_CYCLE_SECONDS,
     * sehingga warna berubah-ubah halus tanpa lompatan.
     */
    public static float jewelHue(float position, float timeSeconds) {
        float pos = clamp01(position);
        float u = frac(pos * 0.85f + timeSeconds / JEWEL_CYCLE_SECONDS);
        float scaled = u * JEWEL_HUES.length;
        int index = (int) Math.floor(scaled);
        float fraction = scaled - index;
        float from = JEWEL_HUES[index % JEWEL_HUES.length];
        float to = JEWEL_HUES[(index + 1) % JEWEL_HUES.length];
        // Interpolasi hue terpendek, termasuk lompatan rose→emas.
        float delta = to - from;
        if (delta > 180f) delta -= 360f;
        if (delta < -180f) delta += 360f;
        return wrapHue(from + delta * smooth(fraction));
    }

    /** Hue efektif mode warna pada posisi ekor dan waktu tertentu. */
    public static float hueAt(int mode, int customHue, float position,
                              float timeSeconds) {
        int safeMode = normalizeColorMode(mode);
        float pos = clamp01(position);
        switch (safeMode) {
            case COLOR_PERMATA:
                return jewelHue(pos, timeSeconds);
            case COLOR_PELANGI:
                return wrapHue((timeSeconds / RAINBOW_CYCLE_SECONDS
                        + pos * 0.35f) * 360f);
            case COLOR_KHUSUS:
                return normalizeHue(customHue);
            default:
                return FIXED_HUES[safeMode];
        }
    }

    /**
     * Warna RGB meteor pada posisi ekor (0) sampai kepala (1).
     * Saturasi turun dan kecerahan naik menuju kepala, sehingga kepala
     * selalu putih keemasan terang dan ekor kaya warna permata. Mode
     * Permata/Pelangi berubah mengikuti waktu; mode tetap tidak.
     * Hasil dikemas 0xRRGGBB tanpa alpha; alpha gradasi terpisah.
     */
    public static int colorRgb(int mode, int customHue, float position,
                               float timeSeconds) {
        float pos = clamp01(position);
        float hue = hueAt(mode, customHue, pos, timeSeconds);
        // Warna permata tetap kaya sepanjang ekor, baru memutih cepat
        // di dekat kepala (pos→1): saturasi 1 → 0,10 mengikuti pos^3,
        // nilai 0,80 → 1. Kepala putih keemasan, ekor tidak pucat.
        float saturation = 1f - 0.90f * pos * pos * pos;
        float value = 0.80f + 0.20f * pos;
        return hsvToRgb(hue, saturation, value);
    }

    /** Alpha gradasi pada posisi relatif ekor (0) ke kepala (1). */
    public static int alphaAt(float position) {
        float pos = clamp01(position);
        for (int i = 1; i < GRADIENT_POSITIONS.length; i++) {
            float endPosition = GRADIENT_POSITIONS[i];
            if (pos <= endPosition) {
                float startPosition = GRADIENT_POSITIONS[i - 1];
                float span = endPosition - startPosition;
                float fraction = span <= 0f ? 1f
                        : (pos - startPosition) / span;
                int startAlpha = GRADIENT_ALPHAS[i - 1];
                int endAlpha = GRADIENT_ALPHAS[i];
                return Math.round(startAlpha
                        + (endAlpha - startAlpha) * fraction);
            }
        }
        return GRADIENT_ALPHAS[GRADIENT_ALPHAS.length - 1];
    }

    /**
     * Kekuatan glow (0..1) dari intensitas pilihan. Mati = tanpa glow
     * dan tanpa percikan; Halus lembut; Mewah paling bercahaya.
     */
    public static float glowStrength(int glow) {
        switch (normalizeGlow(glow)) {
            case GLOW_MATI:
                return 0f;
            case GLOW_HALUS:
                return 0.45f;
            default:
                return 1f;
        }
    }

    /**
     * Jumlah percikan bintang per meteor. Dikurangi saat meteor banyak
     * agar total gambar per frame tetap ringan dan tidak ramai.
     */
    public static int sparkleCount(int glow, int count) {
        int safeGlow = normalizeGlow(glow);
        if (safeGlow == GLOW_MATI) return 0;
        int base = safeGlow == GLOW_HALUS ? 4 : 8;
        int safeCount = normalizeCount(count);
        if (safeCount > 10) return Math.max(2, base / 2);
        if (safeCount > 5) return Math.max(3, base * 3 / 4);
        return base;
    }

    /**
     * Nilai acak semu deterministik 0..1 dari dua bilangan bulat, untuk
     * posisi/kedip percikan yang stabil antar frame tanpa Random.
     */
    public static float hash01(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >> 13)) * 1274126177;
        h = h ^ (h >> 16);
        return (h & 0xFFFF) / 65535f;
    }

    /** Kedip percikan 0..1 mengikuti waktu; tiap percikan beda fase. */
    public static float sparkleTwinkle(int meteorIndex, int sparkleIndex,
                                       float timeSeconds) {
        float phase = hash01(meteorIndex, sparkleIndex) * 6.2831855f;
        float speed = 2.2f + hash01(sparkleIndex, meteorIndex) * 2.4f;
        double wave = Math.sin(timeSeconds * speed + phase);
        float twinkle = (float) (0.5 + 0.5 * wave);
        // Dipangkatkan agar percikan lebih sering redup, sesekali berkilau.
        return twinkle * twinkle;
    }

    // ---------- Gerak keliling ----------

    /** Normalisasi fase ke rentang 0..1 (1 dibungkus ke 0). */
    public static float normalizePhase(float phase) {
        float wrapped = phase - (float) Math.floor(phase);
        return wrapped >= 1f ? 0f : wrapped;
    }

    /** Majukan fase sejumlah frame pada kecepatan pilihan. */
    public static float advancePhase(float phase, int frames, int speed) {
        return normalizePhase(phase
                + frames * PHASE_PER_FRAME * speedMultiplier(speed));
    }

    /**
     * Fase meteor ke-index dari count meteor. Offset i/count membuat
     * semua kepala tersebar merata di keliling dan bergerak bersama
     * searah jarum jam mengikuti fase dasar yang sama.
     */
    public static float meteorPhase(float basePhase, int index, int count) {
        int safeCount = normalizeCount(count);
        int safeIndex = Math.max(0, Math.min(safeCount - 1, index));
        return normalizePhase(basePhase + safeIndex / (float) safeCount);
    }

    /** Lebar garis tengah keliling setelah inset setengah ketebalan. */
    public static float innerWidth(float width, float thickness) {
        return Math.max(0f, width - Math.max(0f, thickness));
    }

    /** Tinggi garis tengah keliling setelah inset setengah ketebalan. */
    public static float innerHeight(float height, float thickness) {
        return Math.max(0f, height - Math.max(0f, thickness));
    }

    /** Panjang keliling garis tengah empat sisi area overlay. */
    public static float perimeterLength(float width, float height,
                                        float thickness) {
        return 2f * (innerWidth(width, thickness)
                + innerHeight(height, thickness));
    }

    /** Jarak antar kepala meteor berurutan sepanjang keliling. */
    public static float meteorSpacing(float width, float height,
                                      float thickness, int count) {
        return perimeterLength(width, height, thickness)
                / normalizeCount(count);
    }

    /**
     * Panjang kepala+ekor satu meteor: 36% sisi terpanjang, dibatasi
     * 45% keliling, dan saat meteor banyak dipendekkan sampai paling
     * banyak 72% jarak antar kepala agar selalu ada celah transparan
     * dan keliling tidak menjadi garis penuh.
     */
    public static float cometLength(float width, float height,
                                    float thickness, int count) {
        float perimeter = perimeterLength(width, height, thickness);
        float length = COMET_FRACTION
                * Math.max(innerWidth(width, thickness),
                        innerHeight(height, thickness));
        length = Math.min(length, perimeter * 0.45f);
        float maxForCount = meteorSpacing(width, height, thickness, count)
                * 0.72f;
        return Math.min(length, maxForCount);
    }

    /**
     * Jumlah segmen gambar inti per meteor. Total segmen inti dijaga
     * sekitar 360 per frame berapa pun jumlah meteornya, supaya glow
     * berlapis tetap ringan pada 20 fps.
     */
    public static int meteorSegments(int count) {
        int safeCount = normalizeCount(count);
        int segments = 360 / safeCount;
        if (segments < 14) segments = 14;
        if (segments > 48) segments = 48;
        return segments;
    }

    /** Jarak kepala meteor dari sudut kiri atas mengikuti fase 0..1. */
    public static float headDistance(float phase, float width, float height,
                                     float thickness) {
        return normalizePhase(phase) * perimeterLength(width, height, thickness);
    }

    /**
     * Petakan jarak sepanjang keliling ke titik garis tengah dan sisinya.
     * Arahnya searah jarum jam: atas kiri ke kanan, kanan atas ke bawah,
     * bawah kanan ke kiri, kiri bawah ke atas. Jarak negatif/lebih dari
     * keliling dibungkus, sehingga ekor yang melewati sudut tetap halus.
     * Hasil ditulis ke out[0]=x, out[1]=y, out[2]=sisi.
     */
    public static void perimeterPoint(float distance, float width,
                                      float height, float thickness,
                                      float[] out) {
        float safeThickness = Math.max(0f, thickness);
        float left = safeThickness / 2f;
        float top = safeThickness / 2f;
        float innerW = innerWidth(width, safeThickness);
        float innerH = innerHeight(height, safeThickness);
        float right = left + innerW;
        float bottom = top + innerH;
        float perimeter = 2f * (innerW + innerH);
        if (perimeter <= 0f) {
            out[0] = left;
            out[1] = top;
            out[2] = SIDE_TOP;
            return;
        }
        float d = distance - (float) Math.floor(distance / perimeter)
                * perimeter;
        if (d >= perimeter) d = 0f;
        if (d < innerW) {
            out[0] = left + d;
            out[1] = top;
            out[2] = SIDE_TOP;
        } else if (d < innerW + innerH) {
            out[0] = right;
            out[1] = top + (d - innerW);
            out[2] = SIDE_RIGHT;
        } else if (d < innerW * 2f + innerH) {
            out[0] = right - (d - innerW - innerH);
            out[1] = bottom;
            out[2] = SIDE_BOTTOM;
        } else {
            out[0] = left;
            out[1] = bottom - (d - innerW * 2f - innerH);
            out[2] = SIDE_LEFT;
        }
    }

    /** Bentuk praktis perimeterPoint yang mengalokasikan hasil baru. */
    public static float[] perimeterPoint(float distance, float width,
                                         float height, float thickness) {
        float[] out = new float[3];
        perimeterPoint(distance, width, height, thickness, out);
        return out;
    }

    // ---------- Pembantu warna ----------

    /** Konversi HSV sederhana tanpa dependensi Android, hasil 0xRRGGBB. */
    public static int hsvToRgb(float hue, float saturation, float value) {
        float h = wrapHue(hue) / 60f;
        float s = clamp01(saturation);
        float v = clamp01(value);
        float chroma = v * s;
        float x = chroma * (1f - Math.abs(h % 2f - 1f));
        float match = v - chroma;
        float red;
        float green;
        float blue;
        if (h < 1f) {
            red = chroma; green = x; blue = 0f;
        } else if (h < 2f) {
            red = x; green = chroma; blue = 0f;
        } else if (h < 3f) {
            red = 0f; green = chroma; blue = x;
        } else if (h < 4f) {
            red = 0f; green = x; blue = chroma;
        } else if (h < 5f) {
            red = x; green = 0f; blue = chroma;
        } else {
            red = chroma; green = 0f; blue = x;
        }
        int r = Math.round((red + match) * 255f);
        int g = Math.round((green + match) * 255f);
        int b = Math.round((blue + match) * 255f);
        return (r << 16) | (g << 8) | b;
    }

    public static float clamp01(float value) {
        if (value < 0f) return 0f;
        if (value > 1f) return 1f;
        return value;
    }

    private static float frac(float value) {
        float wrapped = value - (float) Math.floor(value);
        return wrapped >= 1f ? 0f : wrapped;
    }

    private static float wrapHue(float hue) {
        float wrapped = hue - (float) Math.floor(hue / 360f) * 360f;
        return wrapped >= 360f ? 0f : wrapped;
    }

    /** Kurva halus 0..1 (smoothstep) untuk transisi warna tanpa patahan. */
    private static float smooth(float value) {
        float v = clamp01(value);
        return v * v * (3f - 2f * v);
    }
}
