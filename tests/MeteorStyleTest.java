import com.fatkhur.mping.MeteorStyle;
import com.fatkhur.mping.PingEngine;

/** Unit test JVM untuk MeteorStyle. Jalankan lewat run-tests.sh. */
public class MeteorStyleTest {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("OK   " + name);
        } else {
            failed++;
            System.out.println("FAIL " + name);
        }
    }

    private static boolean close(double a, double b, double tolerance) {
        return Math.abs(a - b) < tolerance;
    }

    private static int brightness(int rgb) {
        return ((rgb >> 16) & 0xFF) + ((rgb >> 8) & 0xFF) + (rgb & 0xFF);
    }

    public static void main(String[] args) {
        float w = 1080f;
        float h = 2200f;
        float t = 9f; // 3dp pada density 3

        // --- Arah empat sisi searah jarum jam ---
        float innerW = MeteorStyle.innerWidth(w, t);
        float innerH = MeteorStyle.innerHeight(h, t);
        float[] p = MeteorStyle.perimeterPoint(0f, w, h, t);
        check("mulai sudut kiri atas sisi atas",
                p[2] == MeteorStyle.SIDE_TOP && close(p[0], t / 2, 0.01));
        p = MeteorStyle.perimeterPoint(innerW / 2f, w, h, t);
        check("atas bergerak kiri ke kanan",
                p[2] == MeteorStyle.SIDE_TOP && p[0] > w / 3f
                        && close(p[1], t / 2, 0.01));
        p = MeteorStyle.perimeterPoint(innerW + innerH / 2f, w, h, t);
        check("kanan bergerak atas ke bawah",
                p[2] == MeteorStyle.SIDE_RIGHT
                        && close(p[0], w - t / 2, 0.01) && p[1] > h / 3f);
        p = MeteorStyle.perimeterPoint(
                innerW + innerH + innerW / 2f, w, h, t);
        check("bawah bergerak kanan ke kiri",
                p[2] == MeteorStyle.SIDE_BOTTOM
                        && close(p[1], h - t / 2, 0.01) && p[0] < w * 2f / 3f);
        p = MeteorStyle.perimeterPoint(
                innerW * 2f + innerH + innerH / 2f, w, h, t);
        check("kiri bergerak bawah ke atas",
                p[2] == MeteorStyle.SIDE_LEFT
                        && close(p[0], t / 2, 0.01) && p[1] < h * 2f / 3f);
        float perimeter = MeteorStyle.perimeterLength(w, h, t);
        p = MeteorStyle.perimeterPoint(perimeter + innerW / 2f, w, h, t);
        check("jarak lebih keliling dibungkus ke sisi atas",
                p[2] == MeteorStyle.SIDE_TOP);
        p = MeteorStyle.perimeterPoint(-innerH / 2f, w, h, t);
        check("jarak negatif dibungkus ke sisi kiri (ekor lewat sudut)",
                p[2] == MeteorStyle.SIDE_LEFT);

        // --- Jumlah meteor 1..20 dan sebaran merata ---
        check("jumlah di bawah 1 dijepit 1",
                MeteorStyle.normalizeCount(0) == 1);
        check("jumlah di atas 20 dijepit 20",
                MeteorStyle.normalizeCount(99) == 20);
        check("bawaan 3 meteor", MeteorStyle.DEFAULT_COUNT == 3);
        check("fase meteor tersebar merata",
                close(MeteorStyle.meteorPhase(0f, 1, 4), 0.25, 0.0001)
                        && close(MeteorStyle.meteorPhase(0f, 3, 4),
                                0.75, 0.0001));
        check("ekor meteor banyak menyisakan celah transparan",
                MeteorStyle.cometLength(w, h, t, 20)
                        < MeteorStyle.meteorSpacing(w, h, t, 20));
        check("segmen total terjaga ringan",
                MeteorStyle.meteorSegments(1) == 48
                        && MeteorStyle.meteorSegments(20) >= 14
                        && MeteorStyle.meteorSegments(20) * 20 <= 400);

        // --- Kecepatan ---
        check("kecepatan tak dikenal jatuh ke Sedang",
                MeteorStyle.normalizeSpeed(9) == MeteorStyle.SPEED_SEDANG);
        float slow = MeteorStyle.advancePhase(
                0f, 100, MeteorStyle.SPEED_LAMBAT);
        float medium = MeteorStyle.advancePhase(
                0f, 100, MeteorStyle.SPEED_SEDANG);
        float fast = MeteorStyle.advancePhase(
                0f, 100, MeteorStyle.SPEED_CEPAT);
        check("lambat < sedang < cepat", slow < medium && medium < fast);
        check("fase dibungkus 0..1",
                MeteorStyle.advancePhase(0.99f, 100,
                        MeteorStyle.SPEED_CEPAT) < 1f);
        check("frame animasi 20fps", MeteorStyle.FRAME_MS == 50);

        // --- Ketebalan ---
        check("ketebalan pilihan 2/3/4/6",
                MeteorStyle.normalizeThicknessDp(2) == 2
                        && MeteorStyle.normalizeThicknessDp(3) == 3
                        && MeteorStyle.normalizeThicknessDp(4) == 4
                        && MeteorStyle.normalizeThicknessDp(6) == 6);
        check("ketebalan tak dikenal jatuh ke bawaan 3dp",
                MeteorStyle.normalizeThicknessDp(5) == 3
                        && MeteorStyle.DEFAULT_THICKNESS_DP == 3);

        // --- Tampil/hilang mengikuti ping ---
        PingEngine.Result ok = new PingEngine.Result(
                true, 42, PingEngine.METHOD_ICMP, null);
        PingEngine.Result fail = new PingEngine.Result(
                false, -1, PingEngine.METHOD_ICMP, "timeout");
        check("meteor tampil saat ping berhasil",
                MeteorStyle.meteorVisible(true, ok));
        check("meteor hilang saat ping gagal",
                !MeteorStyle.meteorVisible(true, fail));
        check("meteor hilang sebelum hasil pertama",
                !MeteorStyle.meteorVisible(true, null));
        check("meteor hilang saat saklar mati",
                !MeteorStyle.meteorVisible(false, ok));

        // --- Gradasi alpha ekor ke kepala ---
        check("alpha ujung ekor transparan",
                MeteorStyle.alphaAt(0f) == 0);
        check("alpha kepala penuh", MeteorStyle.alphaAt(1f) == 255);
        boolean alphaMonotonic = true;
        int previous = -1;
        for (int i = 0; i <= 20; i++) {
            int alpha = MeteorStyle.alphaAt(i / 20f);
            if (alpha < previous) alphaMonotonic = false;
            previous = alpha;
        }
        check("alpha gradasi selalu naik ke kepala", alphaMonotonic);

        // --- Warna permata berubah-ubah ---
        check("mode warna tak dikenal jatuh ke Permata Mewah",
                MeteorStyle.normalizeColorMode(99)
                        == MeteorStyle.COLOR_PERMATA);
        check("permata dan pelangi mode animasi",
                MeteorStyle.isAnimatedColor(MeteorStyle.COLOR_PERMATA)
                        && MeteorStyle.isAnimatedColor(
                                MeteorStyle.COLOR_PELANGI)
                        && !MeteorStyle.isAnimatedColor(
                                MeteorStyle.COLOR_EMAS));
        int permataAwal = MeteorStyle.colorRgb(
                MeteorStyle.COLOR_PERMATA, 46, 0.35f, 0f);
        int permataNanti = MeteorStyle.colorRgb(
                MeteorStyle.COLOR_PERMATA, 46, 0.35f, 6f);
        check("warna permata berubah mengikuti waktu",
                permataAwal != permataNanti);
        int permataSatuPutaran = MeteorStyle.colorRgb(
                MeteorStyle.COLOR_PERMATA, 46, 0.35f,
                MeteorStyle.JEWEL_CYCLE_SECONDS);
        check("warna permata kembali setelah satu putaran",
                permataAwal == permataSatuPutaran);
        int pelangiAwal = MeteorStyle.colorRgb(
                MeteorStyle.COLOR_PELANGI, 46, 0.35f, 0f);
        int pelangiNanti = MeteorStyle.colorRgb(
                MeteorStyle.COLOR_PELANGI, 46, 0.35f, 7.5f);
        check("warna pelangi berubah mengikuti waktu",
                pelangiAwal != pelangiNanti);
        int emasAwal = MeteorStyle.colorRgb(
                MeteorStyle.COLOR_EMAS, 46, 0.35f, 0f);
        int emasNanti = MeteorStyle.colorRgb(
                MeteorStyle.COLOR_EMAS, 46, 0.35f, 60f);
        check("warna emas tetap tidak berubah waktu",
                emasAwal == emasNanti);
        check("hue permata selalu dalam 0..360",
                MeteorStyle.jewelHue(0.5f, 3f) >= 0f
                        && MeteorStyle.jewelHue(0.5f, 3f) < 360f
                        && MeteorStyle.jewelHue(1f, 100f) >= 0f
                        && MeteorStyle.jewelHue(1f, 100f) < 360f);
        int[] modes = {MeteorStyle.COLOR_PERMATA, MeteorStyle.COLOR_EMAS,
                MeteorStyle.COLOR_ZAMRUD, MeteorStyle.COLOR_SAFIR,
                MeteorStyle.COLOR_VIOLET, MeteorStyle.COLOR_ROSE,
                MeteorStyle.COLOR_PELANGI, MeteorStyle.COLOR_KHUSUS};
        boolean headBrighter = true;
        for (int mode : modes) {
            int tail = MeteorStyle.colorRgb(mode, 200, 0.05f, 2f);
            int head = MeteorStyle.colorRgb(mode, 200, 1f, 2f);
            if (brightness(head) <= brightness(tail)) {
                headBrighter = false;
            }
        }
        check("kepala selalu lebih terang dari ekor di semua mode",
                headBrighter);
        int head = MeteorStyle.colorRgb(
                MeteorStyle.COLOR_PERMATA, 46, 1f, 0f);
        check("kepala putih keemasan (semua kanal tinggi)",
                ((head >> 16) & 0xFF) > 240
                        && ((head >> 8) & 0xFF) > 220
                        && (head & 0xFF) > 180);
        check("hue khusus dibungkus",
                MeteorStyle.normalizeHue(370) == 10
                        && MeteorStyle.normalizeHue(-10) == 350);

        // --- Glow dan percikan ---
        check("glow mati tanpa kekuatan dan percikan",
                MeteorStyle.glowStrength(MeteorStyle.GLOW_MATI) == 0f
                        && MeteorStyle.sparkleCount(
                                MeteorStyle.GLOW_MATI, 3) == 0);
        check("glow mewah lebih kuat dari halus",
                MeteorStyle.glowStrength(MeteorStyle.GLOW_MEWAH)
                        > MeteorStyle.glowStrength(MeteorStyle.GLOW_HALUS));
        check("percikan dikurangi saat meteor banyak",
                MeteorStyle.sparkleCount(MeteorStyle.GLOW_MEWAH, 20)
                        < MeteorStyle.sparkleCount(
                                MeteorStyle.GLOW_MEWAH, 3));
        check("glow tak dikenal jatuh ke Mewah",
                MeteorStyle.normalizeGlow(9) == MeteorStyle.GLOW_MEWAH);
        float twinkle = MeteorStyle.sparkleTwinkle(1, 2, 3.5f);
        check("kedip percikan dalam 0..1",
                twinkle >= 0f && twinkle <= 1f);
        check("hash percikan deterministik",
                MeteorStyle.hash01(3, 4) == MeteorStyle.hash01(3, 4));

        // --- Overlay meteor tidak memblokir sentuhan ---
        check("alpha jendela meteor <= batas untrusted touch 0,8",
                MeteorStyle.OVERLAY_WINDOW_ALPHA <= MeteorStyle.MAX_OBSCURING_OPACITY
                        && MeteorStyle.OVERLAY_WINDOW_ALPHA == 0.8f);
        check("opacity gabungan dua jendela 0,8 terhitung benar",
                Math.abs(MeteorStyle.combinedOpacity(0.8f, 0.8f) - 0.96f) < 0.001f
                        && MeteorStyle.combinedOpacity(0f, 0.8f) == 0.8f);
        check("strip meteor tipis, tengah layar bebas overlay",
                MeteorStyle.meteorStripDp(3) == 29
                        && MeteorStyle.meteorStripDp(6) == 50
                        && MeteorStyle.meteorStripDp(3) * 2 < 360);
        check("fase strip sinkron dari jam sistem",
                MeteorStyle.phaseAtTime(0, MeteorStyle.SPEED_SEDANG) == 0f
                        && MeteorStyle.phaseAtTime(7142, MeteorStyle.SPEED_SEDANG) > 0.49f
                        && MeteorStyle.phaseAtTime(7142, MeteorStyle.SPEED_SEDANG) < 0.51f);


        // --- Geometri strip: sudut tidak tumpang tindih, bawah tepat ---
        int[][] rects = MeteorStyle.stripRects(1080, 2200, 87);
        boolean noOverlap = true;
        for (int a = 0; a < 4; a++) {
            for (int b = a + 1; b < 4; b++) {
                int[] r = rects[a];
                int[] q = rects[b];
                if (r[0] < q[0] + q[2] && q[0] < r[0] + r[2]
                        && r[1] < q[1] + q[3] && q[1] < r[1] + r[3]) {
                    noOverlap = false;
                }
            }
        }
        check("strip sudut tidak tumpang tindih (tidak double-draw)",
                noOverlap);
        check("strip atas/bawah memiliki sudut, kiri/kanan di antaranya",
                rects[0][0] == 0 && rects[0][1] == 0
                        && rects[0][2] == 1080 && rects[0][3] == 87
                        && rects[1][0] == 1080 - 87 && rects[1][1] == 87
                        && rects[1][3] == 2200 - 174
                        && rects[3][0] == 0 && rects[3][1] == 87
                        && rects[3][3] == 2200 - 174);
        check("dasar strip bawah tepat di dasar bingkai di atas nav bar",
                rects[2][1] + rects[2][3] == 2200 && rects[2][2] == 1080
                        && rects[1][1] + rects[1][3] == rects[2][1]
                        && rects[3][1] + rects[3][3] == rects[2][1]);
        check("tengah layar bebas strip overlay",
                rects[3][0] + rects[3][2] < 540
                        && rects[1][0] > 540
                        && rects[0][1] + rects[0][3] < 1100
                        && rects[2][1] > 1100);
        check("lebar strip cukup untuk halo+percikan tanpa clip persegi",
                MeteorStyle.meteorStripDp(2) > 5.3f * 2
                        && MeteorStyle.meteorStripDp(3) > 5.3f * 3
                        && MeteorStyle.meteorStripDp(4) > 5.3f * 4
                        && MeteorStyle.meteorStripDp(6) > 5.3f * 6);


        // Bingkai fisik mirip realme 5 Pro (1080x2340, status 80, nav 126):
        // strip atas tepat di bawah status bar, strip bawah tepat di atas
        // nav bar, bukan melintas di tengah-bawah layar (bug 2026-12-30
        // akibat heightPixels area pakai dikurangi bar dua kali).
        int[] frame = MeteorStyle.frameRect(1080, 2340, 80, 126);
        check("bingkai mulai tepat di bawah status bar",
                frame[0] == 0 && frame[1] == 80 && frame[2] == 1080);
        check("bingkai berakhir tepat di atas nav bar",
                frame[1] + frame[3] == 2340 - 126);
        int[][] frameRects = MeteorStyle.stripRects(frame[2], frame[3], 87);
        check("strip atas fisik tepat di bawah status bar",
                frame[1] + frameRects[0][1] == 80);
        check("strip bawah fisik tepat di atas tombol navigasi",
                frame[1] + frameRects[2][1] + frameRects[2][3] == 2340 - 126
                        && frame[1] + frameRects[2][1] > 2340 * 0.9);
        check("strip kiri/kanan di tepi fisik layar",
                frameRects[3][0] == 0
                        && frameRects[1][0] + frameRects[1][2] == 1080);
        int[] gestureFrame = MeteorStyle.frameRect(1080, 2340, 80, 36);
        check("nav gesture kecil: bingkai tetap sampai atas gesture bar",
                gestureFrame[1] + gestureFrame[3] == 2340 - 36);
        int[] bareFrame = MeteorStyle.frameRect(1080, 2340, 0, 0);
        check("tanpa bar sistem bingkai = layar penuh",
                bareFrame[1] == 0 && bareFrame[3] == 2340);


        System.out.println();
        System.out.println("MeteorStyle: " + passed + " lolos, "
                + failed + " gagal");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
