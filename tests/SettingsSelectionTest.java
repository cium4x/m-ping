import com.fatkhur.mping.MeteorStyle;
import com.fatkhur.mping.PingEngine;
import com.fatkhur.mping.SettingsSelection;

/** Unit test JVM untuk SettingsSelection. Jalankan lewat run-tests.sh. */
public class SettingsSelectionTest {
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

    public static void main(String[] args) {
        check("target preset dikenali",
                SettingsSelection.presetIndex("1.1.1.1") == 1
                        && SettingsSelection.presetIndex("google.com") == 2
                        && SettingsSelection.presetIndex("9.9.9.9") == -1);
        check("interval chip dan label",
                SettingsSelection.intervalAt(0) == 1000
                        && SettingsSelection.intervalIndex(5000) == 2
                        && SettingsSelection.intervalIndex(777) == 1
                        && "2 detik".equals(
                                SettingsSelection.intervalLabel(2000)));
        check("mode chip",
                PingEngine.MODE_TCP.equals(SettingsSelection.modeAt(2))
                        && SettingsSelection.modeIndex("aneh") == 0);
        check("label mode warna lengkap",
                "Permata Mewah".equals(SettingsSelection.colorFullLabel(
                        MeteorStyle.COLOR_PERMATA))
                        && "Emas Kerajaan".equals(
                                SettingsSelection.colorFullLabel(
                                        MeteorStyle.COLOR_EMAS))
                        && "Permata Mewah".equals(
                                SettingsSelection.colorFullLabel(99)));
        check("delapan chip warna sejajar mode",
                SettingsSelection.COLOR_CHIP_LABELS.length
                        == MeteorStyle.COLOR_MODE_COUNT
                        && SettingsSelection.COLOR_FULL_LABELS.length
                        == MeteorStyle.COLOR_MODE_COUNT);
        check("label hue khusus",
                "Warna khusus: 10°".equals(SettingsSelection.hueLabel(370)));
        check("label kecepatan dan glow",
                "Sedang".equals(SettingsSelection.speedLabel(
                        MeteorStyle.SPEED_SEDANG))
                        && "Mewah ★".equals(SettingsSelection.glowLabel(
                                MeteorStyle.GLOW_MEWAH)));
        check("ketebalan chip 2/3/4/6 bawaan 3",
                SettingsSelection.thicknessAt(0) == 2
                        && SettingsSelection.thicknessAt(3) == 6
                        && SettingsSelection.thicknessIndex(3) == 1
                        && SettingsSelection.thicknessIndex(5) == 1
                        && "3 dp".equals(
                                SettingsSelection.thicknessLabel(3)));
        check("slider jumlah meteor 1..20",
                SettingsSelection.countAtProgress(0) == 1
                        && SettingsSelection.countAtProgress(19) == 20
                        && SettingsSelection.progressForCount(3) == 2
                        && SettingsSelection.stepCount(20, 1) == 20
                        && SettingsSelection.stepCount(1, -1) == 1
                        && "3 meteor".equals(
                                SettingsSelection.countLabel(3)));

        System.out.println();
        System.out.println("SettingsSelection: " + passed + " lolos, "
                + failed + " gagal");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
