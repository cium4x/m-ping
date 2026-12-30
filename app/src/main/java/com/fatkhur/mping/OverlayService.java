package com.fatkhur.mping;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;

/**
 * Foreground service meteor ping permata M-Ping. Tanpa panel sama
 * sekali: satu-satunya visual adalah meteor cahaya mengelilingi empat
 * tepi area overlay searah jarum jam, hanya saat ping terakhir
 * berhasil dan hilang sepenuhnya saat gagal/timeout. Angka ms dan
 * metode ICMP/TCP hanya tampil di aplikasi dan notifikasi. Satu
 * thread ping ber-stack kecil; animasi meteor sekitar 20 fps dan
 * berhenti saat layar mati. Tepi atas meteor tepat di bawah status
 * bar; aplikasi biasa tidak bisa masuk ke dalam status bar.
 */
public class OverlayService extends Service {

    public static final String ACTION_START = "com.fatkhur.mping.START";
    public static final String ACTION_STOP = "com.fatkhur.mping.STOP";
    public static final String ACTION_APPLY_STYLE =
            "com.fatkhur.mping.APPLY_STYLE";
    public static final String EXTRA_TARGET = "target";
    public static final String EXTRA_INTERVAL_MS = "interval_ms";
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_ENABLED = "meteor_enabled";
    public static final String EXTRA_COUNT = "meteor_count";
    public static final String EXTRA_COLOR_MODE = "color_mode";
    public static final String EXTRA_CUSTOM_HUE = "custom_hue";
    public static final String EXTRA_SPEED = "speed";
    public static final String EXTRA_THICKNESS_DP = "thickness_dp";
    public static final String EXTRA_GLOW = "glow";

    public static final String PREFS = "mping";
    public static final String KEY_TARGET = "target";
    public static final String KEY_INTERVAL = "interval_ms";
    public static final String KEY_MODE = "mode";
    public static final String KEY_AUTO_START = "auto_start";
    public static final String KEY_ENABLED = "meteor_enabled";
    public static final String KEY_COUNT = "meteor_count";
    public static final String KEY_COLOR_MODE = "color_mode";
    public static final String KEY_CUSTOM_HUE = "custom_hue";
    public static final String KEY_SPEED = "speed";
    public static final String KEY_THICKNESS_DP = "thickness_dp";
    public static final String KEY_GLOW = "glow";

    /** Interval bawaan instalasi baru; pilihan lama pengguna tidak ditimpa. */
    public static final int DEFAULT_INTERVAL_MS = 2000;

    private static final int NOTIF_ID = 1001;
    private static final String CHANNEL_ID = "mping_overlay";

    // Keadaan bersama untuk dibaca MainActivity (proses yang sama).
    public static volatile boolean running = false;
    public static volatile boolean currentEnabled = true;
    public static volatile int currentCount = MeteorStyle.DEFAULT_COUNT;
    public static volatile int currentColorMode =
            MeteorStyle.DEFAULT_COLOR_MODE;
    public static volatile String currentTarget = "";
    public static volatile String currentMode = PingEngine.MODE_AUTO;
    public static volatile String lastDisplay = "—";
    public static volatile String lastMethod = "";
    public static volatile String statsSummary = "Belum ada data";

    private WindowManager windowManager;
    private NotificationManager notificationManager;
    private PowerManager powerManager;
    private final MeteorView[] meteorViews = new MeteorView[4];
    private final WindowManager.LayoutParams[] meteorParams =
            new WindowManager.LayoutParams[4];
    private float density = 1f;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Thread pingThread;
    private volatile boolean loopActive = false;
    private volatile int loopGeneration = 0;
    private volatile String target = "8.8.8.8";
    private volatile int intervalMs = DEFAULT_INTERVAL_MS;
    private volatile String mode = PingEngine.MODE_AUTO;
    private boolean meteorEnabled = MeteorStyle.DEFAULT_ENABLED;
    private int meteorCount = MeteorStyle.DEFAULT_COUNT;
    private int colorMode = MeteorStyle.DEFAULT_COLOR_MODE;
    private int customHue = MeteorStyle.DEFAULT_CUSTOM_HUE;
    private int speed = MeteorStyle.DEFAULT_SPEED;
    private int thicknessDp = MeteorStyle.DEFAULT_THICKNESS_DP;
    private int glow = MeteorStyle.DEFAULT_GLOW;
    private PingEngine.Result lastResult;
    private PingEngine.Session session =
            new PingEngine.Session(PingEngine.MODE_AUTO);

    // Notifikasi dipakai ulang; hanya diperbarui berkala bila teks berubah.
    private Notification.Builder notifBuilder;
    private long lastNotifUpdate = 0;
    private String lastNotifText = "";

    // Update UI digabung: satu Runnable dipakai ulang, hasil terakhir saja.
    private volatile PingEngine.Result pendingResult;
    private volatile boolean uiUpdatePending = false;
    private final Runnable uiUpdater = new Runnable() {
        @Override
        public void run() {
            uiUpdatePending = false;
            PingEngine.Result result = pendingResult;
            if (result != null) {
                lastResult = result;
                updateMeteorVisibility(result);
            }
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        notificationManager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        density = getResources().getDisplayMetrics().density;
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_APPLY_STYLE.equals(action)) {
            // Ubah tampilan yang sedang berjalan saja; jangan reset sesi
            // ping, statistik, atau target.
            if (!running) {
                startForegroundCompat(buildNotification("M-Ping berhenti"));
                stopSelf();
                return START_NOT_STICKY;
            }
            readStyleExtras(intent);
            publishVisualState();
            syncMeteorOverlay();
            updateNotificationNow();
            PingControl.requestTileUpdate(this);
            return START_STICKY;
        }

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (intent != null && intent.hasExtra(EXTRA_TARGET)) {
            target = intent.getStringExtra(EXTRA_TARGET);
            intervalMs = intent.getIntExtra(
                    EXTRA_INTERVAL_MS, DEFAULT_INTERVAL_MS);
            mode = PingEngine.normalizeMode(
                    intent.getStringExtra(EXTRA_MODE));
            readStyleExtras(intent);
        } else {
            target = prefs.getString(KEY_TARGET, "8.8.8.8");
            intervalMs = prefs.getInt(KEY_INTERVAL, DEFAULT_INTERVAL_MS);
            mode = PingEngine.normalizeMode(
                    prefs.getString(KEY_MODE, PingEngine.MODE_AUTO));
            readStylePrefs(prefs);
        }
        if (intervalMs < 500) intervalMs = 500;
        if (PingEngine.validateTarget(target) != null) {
            target = "8.8.8.8";
        }

        publishVisualState();
        startForegroundCompat(
                buildNotification("Memulai ping ke " + target + "…"));

        if (!meteorEnabled) {
            // Start baru dengan meteor mati tidak menjalankan service
            // tak terlihat. Pengguna menyalakan saklar Meteor di
            // aplikasi, lalu menekan Mulai M-Ping.
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            // Izin overlay dicabut: meteor tidak bisa ditampilkan.
            stopSelf();
            return START_NOT_STICKY;
        }

        currentTarget = target;
        currentMode = mode;
        session = new PingEngine.Session(mode);
        statsSummary = session.currentMethod() + " • "
                + session.stats().summary();
        lastDisplay = "…";
        lastMethod = "";
        pendingResult = null;
        lastResult = null;

        running = true;
        syncMeteorOverlay();
        updateNotificationNow();
        PingControl.requestTileUpdate(this);
        startLoop();
        return START_STICKY;
    }

    /** Baca pengaturan visual dari extra intent, yang tidak ada dipertahankan. */
    private void readStyleExtras(Intent intent) {
        if (intent.hasExtra(EXTRA_ENABLED)) {
            meteorEnabled = intent.getBooleanExtra(
                    EXTRA_ENABLED, meteorEnabled);
        }
        if (intent.hasExtra(EXTRA_COUNT)) {
            meteorCount = MeteorStyle.normalizeCount(
                    intent.getIntExtra(EXTRA_COUNT, meteorCount));
        }
        if (intent.hasExtra(EXTRA_COLOR_MODE)) {
            colorMode = MeteorStyle.normalizeColorMode(
                    intent.getIntExtra(EXTRA_COLOR_MODE, colorMode));
        }
        if (intent.hasExtra(EXTRA_CUSTOM_HUE)) {
            customHue = MeteorStyle.normalizeHue(
                    intent.getIntExtra(EXTRA_CUSTOM_HUE, customHue));
        }
        if (intent.hasExtra(EXTRA_SPEED)) {
            speed = MeteorStyle.normalizeSpeed(
                    intent.getIntExtra(EXTRA_SPEED, speed));
        }
        if (intent.hasExtra(EXTRA_THICKNESS_DP)) {
            thicknessDp = MeteorStyle.normalizeThicknessDp(
                    intent.getIntExtra(EXTRA_THICKNESS_DP, thicknessDp));
        }
        if (intent.hasExtra(EXTRA_GLOW)) {
            glow = MeteorStyle.normalizeGlow(
                    intent.getIntExtra(EXTRA_GLOW, glow));
        }
    }

    private void readStylePrefs(SharedPreferences prefs) {
        meteorEnabled = prefs.getBoolean(
                KEY_ENABLED, MeteorStyle.DEFAULT_ENABLED);
        meteorCount = MeteorStyle.normalizeCount(
                prefs.getInt(KEY_COUNT, MeteorStyle.DEFAULT_COUNT));
        colorMode = MeteorStyle.normalizeColorMode(
                prefs.getInt(KEY_COLOR_MODE, MeteorStyle.DEFAULT_COLOR_MODE));
        customHue = MeteorStyle.normalizeHue(
                prefs.getInt(KEY_CUSTOM_HUE, MeteorStyle.DEFAULT_CUSTOM_HUE));
        speed = MeteorStyle.normalizeSpeed(
                prefs.getInt(KEY_SPEED, MeteorStyle.DEFAULT_SPEED));
        thicknessDp = MeteorStyle.normalizeThicknessDp(
                prefs.getInt(KEY_THICKNESS_DP,
                        MeteorStyle.DEFAULT_THICKNESS_DP));
        glow = MeteorStyle.normalizeGlow(
                prefs.getInt(KEY_GLOW, MeteorStyle.DEFAULT_GLOW));
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notification);
        }
    }

    private void createChannel() {
        if (notificationManager != null
                && notificationManager.getNotificationChannel(CHANNEL_ID)
                == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Meteor ping M-Ping",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(
                    "Menampilkan meteor ping permata di tepi layar");
            channel.setShowBadge(false);
            notificationManager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String text) {
        if (notifBuilder == null) {
            Intent openIntent = new Intent(this, MainActivity.class);
            openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent openPi = PendingIntent.getActivity(
                    this, 0, openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);

            Intent stopIntent = new Intent(this, OverlayService.class);
            stopIntent.setAction(ACTION_STOP);
            PendingIntent stopPi = PendingIntent.getService(
                    this, 1, stopIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);

            notifBuilder = new Notification.Builder(this, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentIntent(openPi)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .addAction(new Notification.Action.Builder(
                            android.R.drawable.ic_menu_close_clear_cancel,
                            "Berhenti", stopPi).build());
        }
        lastNotifText = text;
        return notifBuilder.setContentTitle(notificationTitle())
                .setContentText(text).build();
    }

    private void publishVisualState() {
        currentEnabled = meteorEnabled;
        currentCount = meteorCount;
        currentColorMode = colorMode;
    }

    private String notificationTitle() {
        if (!meteorEnabled) return "M-Ping siap — meteor mati";
        return "M-Ping — " + meteorCount + " meteor "
                + SettingsSelection.colorFullLabel(colorMode);
    }

    /** Perbarui judul/isi notifikasi seketika setelah pengaturan berubah. */
    private void updateNotificationNow() {
        if (notificationManager == null) return;
        String text = lastNotifText;
        if (text == null || text.isEmpty()) {
            text = "Memulai ping ke " + target + "…";
        }
        if (!meteorEnabled) {
            text = "Ping tetap siap; nyalakan meteor di aplikasi "
                    + "atau tekan Berhenti";
        }
        lastNotifUpdate = System.currentTimeMillis();
        notificationManager.notify(NOTIF_ID, buildNotification(text));
    }

    /** Perbarui notifikasi paling cepat tiap 5 detik dan hanya bila berubah. */
    private void maybeUpdateNotification(PingEngine.Result result) {
        long now = System.currentTimeMillis();
        if (now - lastNotifUpdate < 5000) return;
        String text = target + " → " + result.display()
                + " (" + result.methodLabel() + ")";
        if (text.equals(lastNotifText)) return;
        lastNotifUpdate = now;
        if (notificationManager != null) {
            notificationManager.notify(NOTIF_ID, buildNotification(text));
        }
    }

    private int dp(int value) {
        return Math.round(value * density);
    }

    /**
     * Samakan overlay meteor dengan saklar/pengaturan/status ping.
     * Meteor digambar sebagai empat strip tepi tipis (atas/kanan/bawah/
     * kiri), BUKAN satu jendela full-screen: jendela full-screen
     * FLAG_NOT_TOUCHABLE dengan alpha 1,0 membuat Android/ColorOS
     * memblokir sentuhan ke aplikasi di bawahnya (untrusted touch,
     * opacity gabungan di atas 0,8), apalagi bila dua aplikasi meteor
     * berjalan bersamaan. Strip hanya menutup tepi layar, alpha
     * jendelanya 0,8, dan tengah layar bebas overlay sama sekali,
     * jadi ketukan di aplikasi lain selalu tembus. Setiap strip
     * menggambar keliling virtual yang sama dengan offset berbeda dan
     * fase dari jam sistem, jadi meteor tetap menyambung di sudut.
     * Tidak ada panel sama sekali di M-Ping.
     */
    private void syncMeteorOverlay() {
        if (!meteorEnabled || !running) {
            removeMeteorOverlay();
            return;
        }
        int stripPx = dp(MeteorStyle.meteorStripDp(thicknessDp));
        int[] frame = overlayFrame();
        int frameWidth = frame[2];
        int frameHeight = frame[3];
        // Strip men-tile bingkai tanpa tumpang tindih di sudut (strip
        // atas/bawah memiliki sudut, kiri/kanan di antaranya) dan semua
        // diposisikan eksplisit dari kiri-atas bingkai. Gravity BOTTOM/
        // END lama menempel ke dasar/kanan layar termasuk area nav bar,
        // tidak cocok dengan bingkai virtual, sehingga segmen bawah
        // melayang dan sudut tergambar dua kali seperti bracket.
        int[][] rects = MeteorStyle.stripRects(
                frameWidth, frameHeight, stripPx);
        for (int i = 0; i < meteorViews.length; i++) {
            if (meteorViews[i] == null) {
                meteorViews[i] = new MeteorView(this);
                meteorParams[i] = new WindowManager.LayoutParams(
                        rects[i][2], rects[i][3],
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                meteorParams[i].gravity = Gravity.TOP | Gravity.START;
                meteorParams[i].x = rects[i][0];
                meteorParams[i].y = frame[1] + rects[i][1];
                meteorParams[i].alpha = MeteorStyle.OVERLAY_WINDOW_ALPHA;
                try {
                    windowManager.addView(meteorViews[i], meteorParams[i]);
                } catch (RuntimeException e) {
                    // Izin overlay mungkin baru dicabut; service tetap
                    // jalan dan notifikasi menunjukkan status ping.
                    meteorViews[i] = null;
                    meteorParams[i] = null;
                    continue;
                }
            } else if (meteorParams[i] != null) {
                meteorParams[i].width = rects[i][2];
                meteorParams[i].height = rects[i][3];
                meteorParams[i].gravity = Gravity.TOP | Gravity.START;
                meteorParams[i].x = rects[i][0];
                meteorParams[i].y = frame[1] + rects[i][1];
                meteorParams[i].flags =
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
                meteorParams[i].alpha = MeteorStyle.OVERLAY_WINDOW_ALPHA;
                if (meteorViews[i].getParent() != null) {
                    try {
                        windowManager.updateViewLayout(
                                meteorViews[i], meteorParams[i]);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
            meteorViews[i].applyStyle(meteorCount, colorMode, customHue,
                    speed, dp(thicknessDp), glow);
            meteorViews[i].setStripFrame(frameWidth, frameHeight,
                    rects[i][0], rects[i][1]);
        }
        updateMeteorVisibility(lastResult);
    }

    /**
     * Bingkai meteor dalam koordinat layar fisik: tepat di bawah status
     * bar sampai tepat di atas nav/gesture bar. Ukuran diambil dari
     * Display.getRealSize (layar fisik penuh), bukan
     * DisplayMetrics.heightPixels yang sudah merupakan tinggi area
     * pakai tanpa kedua bar; menguranginya lagi membuat strip bawah
     * jatuh di tengah-bawah layar (bug 2026-12-30). Strip memakai
     * FLAG_LAYOUT_IN_SCREEN agar x/y dihitung dari sudut fisik layar,
     * dan y strip digeser setinggi status bar.
     */
    private int[] overlayFrame() {
        Point real = new Point();
        try {
            windowManager.getDefaultDisplay().getRealSize(real);
        } catch (RuntimeException ignored) {
        }
        if (real.x <= 0 || real.y <= 0) {
            real.x = getResources().getDisplayMetrics().widthPixels;
            real.y = getResources().getDisplayMetrics().heightPixels
                    + systemBarHeight("status_bar_height")
                    + systemBarHeight("navigation_bar_height");
        }
        return MeteorStyle.frameRect(real.x, real.y,
                systemBarHeight("status_bar_height"),
                systemBarHeight("navigation_bar_height"));
    }

    private int systemBarHeight(String resourceName) {
        int id = getResources().getIdentifier(
                resourceName, "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    private void updateMeteorVisibility(PingEngine.Result result) {
        boolean shown = MeteorStyle.meteorVisible(meteorEnabled, result);
        for (MeteorView view : meteorViews) {
            if (view != null) view.setMeteorShown(shown);
        }
    }

    private void removeMeteorOverlay() {
        for (int i = 0; i < meteorViews.length; i++) {
            if (meteorViews[i] != null) {
                meteorViews[i].stopAnimation();
                if (windowManager != null
                        && meteorViews[i].getParent() != null) {
                    try {
                        windowManager.removeView(meteorViews[i]);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                meteorViews[i] = null;
                meteorParams[i] = null;
            }
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        density = getResources().getDisplayMetrics().density;
        // Rotasi/ukuran layar berubah: strip meteor dihitung ulang dari
        // bingkai baru, keliling virtual mengikuti ukuran baru.
        syncMeteorOverlay();
    }

    private void startLoop() {
        stopLoop();
        loopActive = true;
        final int generation = ++loopGeneration;
        final String loopTarget = target;
        final int loopInterval = intervalMs;
        final PingEngine.Session loopSession = session;
        // Satu-satunya thread ping; stack kecil karena tanpa rekursi dalam.
        pingThread = new Thread(null, new Runnable() {
            @Override
            public void run() {
                while (loopActive && generation == loopGeneration) {
                    // Hemat baterai: jangan ping saat layar mati.
                    if (powerManager != null
                            && !powerManager.isInteractive()) {
                        sleepQuietly(2000);
                        continue;
                    }
                    long started = System.currentTimeMillis();
                    int timeout = Math.max(1000,
                            Math.min(4000, loopInterval * 2));
                    PingEngine.Result result =
                            loopSession.ping(loopTarget, timeout);
                    if (!loopActive || generation != loopGeneration) break;
                    lastDisplay = result.display();
                    lastMethod = result.methodLabel();
                    statsSummary = loopSession.currentMethod() + " • "
                            + loopSession.stats().summary();
                    pendingResult = result;
                    if (!uiUpdatePending) {
                        uiUpdatePending = true;
                        mainHandler.post(uiUpdater);
                    }
                    maybeUpdateNotification(result);
                    long rest = loopInterval
                            - (System.currentTimeMillis() - started);
                    if (rest > 0) {
                        sleepQuietly(rest);
                    }
                }
            }
        }, "mping-ping-loop", 256 * 1024);
        pingThread.setDaemon(true);
        pingThread.start();
    }

    private void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void stopLoop() {
        loopActive = false;
        loopGeneration++;
        mainHandler.removeCallbacks(uiUpdater);
        uiUpdatePending = false;
        if (pingThread != null) {
            pingThread.interrupt();
            pingThread = null;
        }
    }

    @Override
    public void onDestroy() {
        stopLoop();
        removeMeteorOverlay();
        running = false;
        PingControl.requestTileUpdate(this);
        super.onDestroy();
    }
}
