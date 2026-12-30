package com.fatkhur.mping;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;

/**
 * Satu sampai dua puluh meteor permata yang tersebar merata dan
 * mengelilingi tepi area overlay searah jarum jam: atas kiri ke
 * kanan, kanan atas ke bawah, bawah kanan ke kiri, lalu kiri bawah ke
 * atas. Tepi atas berada tepat di bawah status bar karena jendela
 * overlay dibatasi bingkai dekor sistem.
 *
 * Tampilan mewah: rel hampir transparan penuh, ekor gradasi warna
 * permata yang berubah-ubah halus (emas, zamrud, safir, violet, rose),
 * glow lembut berlapis di bawah inti, kepala putih keemasan bercahaya,
 * dan percikan bintang kecil yang berkedip halus di sepanjang ekor.
 * OverlayService menyembunyikan view ini sepenuhnya saat ping
 * gagal/timeout. Animasi dijadwalkan Handler sekitar 20 fps (bukan
 * busy loop) dan berhenti maju saat layar mati. Sebagai overlay view
 * ini non-touchable dari sisi WindowManager, jadi sentuhan tembus ke
 * aplikasi di bawahnya; sebagai pratinjau di aplikasi ia digambar
 * dengan pengaturan yang sama persis.
 */
public class MeteorView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint segmentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sparklePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();
    private final float[] startPoint = new float[3];
    private final float[] endPoint = new float[3];
    private final float[] sparklePoint = new float[3];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PowerManager powerManager;

    private float phase = 0f;
    private float thicknessPx;
    private int meteorCount = MeteorStyle.DEFAULT_COUNT;
    private int colorMode = MeteorStyle.DEFAULT_COLOR_MODE;
    private int customHue = MeteorStyle.DEFAULT_CUSTOM_HUE;
    private int speed = MeteorStyle.DEFAULT_SPEED;
    private int glow = MeteorStyle.DEFAULT_GLOW;
    private boolean meteorShown = false;
    private boolean animating = false;
    // Strip tepi: view ini hanya jendela tipis di satu sisi layar,
    // tetapi menggambar keliling virtual penuh yang digeser offset,
    // jadi tengah layar tidak tertutup jendela overlay sama sekali.
    // Pratinjau di aplikasi tidak memakai strip (virtual 0 = ukuran view).
    private float virtualWidth = 0f;
    private float virtualHeight = 0f;
    private float offsetX = 0f;
    private float offsetY = 0f;

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            if (!animating) return;
            if (powerManager != null && !powerManager.isInteractive()) {
                // Layar mati: jangan gerakkan/redraw meteor, cek lagi nanti.
                handler.postDelayed(this, 1000);
                return;
            }
            phase = MeteorStyle.phaseAtTime(SystemClock.uptimeMillis(), speed);
            invalidate();
            handler.postDelayed(this, MeteorStyle.FRAME_MS);
        }
    };

    public MeteorView(Context context) {
        super(context);
        powerManager = (PowerManager) context.getSystemService(
                Context.POWER_SERVICE);
        thicknessPx = MeteorStyle.DEFAULT_THICKNESS_DP
                * getResources().getDisplayMetrics().density;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeJoin(Paint.Join.ROUND);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        glowPaint.setStrokeJoin(Paint.Join.ROUND);
        segmentPaint.setStyle(Paint.Style.STROKE);
        segmentPaint.setStrokeCap(Paint.Cap.ROUND);
        segmentPaint.setStrokeJoin(Paint.Join.ROUND);
        corePaint.setStyle(Paint.Style.STROKE);
        corePaint.setStrokeCap(Paint.Cap.ROUND);
        corePaint.setStrokeJoin(Paint.Join.ROUND);
        headPaint.setStyle(Paint.Style.FILL);
        sparklePaint.setStyle(Paint.Style.STROKE);
        sparklePaint.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(GONE);
    }

    /** Terapkan semua pengaturan visual sekaligus; langsung digambar ulang. */
    public void applyStyle(int count, int mode, int hue, int speedValue,
                           float thicknessPxValue, int glowValue) {
        meteorCount = MeteorStyle.normalizeCount(count);
        colorMode = MeteorStyle.normalizeColorMode(mode);
        customHue = MeteorStyle.normalizeHue(hue);
        speed = MeteorStyle.normalizeSpeed(speedValue);
        thicknessPx = Math.max(1f, thicknessPxValue);
        glow = MeteorStyle.normalizeGlow(glowValue);
        invalidate();
    }

    public int getMeteorCount() {
        return meteorCount;
    }

    /** Atur bingkai virtual penuh + offset strip ini di dalamnya. */
    public void setStripFrame(float frameWidth, float frameHeight,
                              float stripOffsetX, float stripOffsetY) {
        virtualWidth = frameWidth;
        virtualHeight = frameHeight;
        offsetX = stripOffsetX;
        offsetY = stripOffsetY;
        invalidate();
    }

    /**
     * Tampilkan/sembunyikan meteor mengikuti status ping (atau selalu
     * tampil untuk pratinjau di aplikasi). Saat tampil animasi berjalan;
     * saat hilang animasi berhenti dan tidak ada sisa garis digambar.
     */
    public void setMeteorShown(boolean shown) {
        if (meteorShown == shown) {
            if (shown) startAnimation();
            return;
        }
        meteorShown = shown;
        setVisibility(shown ? VISIBLE : GONE);
        if (shown) {
            startAnimation();
            invalidate();
        } else {
            stopAnimation();
        }
    }

    public boolean isMeteorShown() {
        return meteorShown;
    }

    public void startAnimation() {
        if (animating || !meteorShown) return;
        animating = true;
        handler.removeCallbacks(frame);
        handler.postDelayed(frame, MeteorStyle.FRAME_MS);
    }

    public void stopAnimation() {
        animating = false;
        handler.removeCallbacks(frame);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (meteorShown) startAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int width, int height,
                                 int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        // Rotasi/ukuran berubah: fase yang sama dipetakan ulang ke
        // keliling baru oleh MeteorStyle saat frame berikutnya digambar.
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!meteorShown) return;
        phase = MeteorStyle.phaseAtTime(SystemClock.uptimeMillis(), speed);
        float width = virtualWidth > 0f ? virtualWidth : getWidth();
        float height = virtualHeight > 0f ? virtualHeight : getHeight();
        canvas.translate(-offsetX, -offsetY);
        if (width <= thicknessPx || height <= thicknessPx) return;

        float timeSeconds = SystemClock.uptimeMillis() / 1000f;
        float glowStrength = MeteorStyle.glowStrength(glow);

        // Rel keliling hampir transparan: hanya petunjuk sangat samar.
        float inset = thicknessPx / 2f;
        trackRect.set(inset, inset, width - inset, height - inset);
        trackPaint.setStrokeWidth(thicknessPx);
        int trackRgb = MeteorStyle.colorRgb(
                colorMode, customHue, 0.55f, timeSeconds);
        trackPaint.setColor(Color.argb(MeteorStyle.TRACK_ALPHA,
                Color.red(trackRgb), Color.green(trackRgb),
                Color.blue(trackRgb)));
        canvas.drawRect(trackRect, trackPaint);

        float perimeter = MeteorStyle.perimeterLength(
                width, height, thicknessPx);
        float cometLength = MeteorStyle.cometLength(
                width, height, thicknessPx, meteorCount);
        if (perimeter <= 0f || cometLength <= 0f) return;

        int segments = MeteorStyle.meteorSegments(meteorCount);
        int sparkles = MeteorStyle.sparkleCount(glow, meteorCount);

        // Semua meteor memakai fase dasar yang sama dengan offset merata
        // i/jumlah, jadi mereka mengelilingi empat sisi bersama-sama
        // searah jarum jam tanpa saling menumpuk.
        for (int meteor = 0; meteor < meteorCount; meteor++) {
            float meteorPhase = MeteorStyle.meteorPhase(
                    phase, meteor, meteorCount);
            float headDistance = MeteorStyle.headDistance(
                    meteorPhase, width, height, thicknessPx);
            float tailDistance = headDistance - cometLength;

            drawMeteorBody(canvas, width, height, tailDistance,
                    cometLength, segments, glowStrength, timeSeconds);
            if (sparkles > 0) {
                drawSparkles(canvas, width, height, meteor,
                        tailDistance, cometLength, sparkles,
                        glowStrength, timeSeconds);
            }
            drawHead(canvas, width, height, headDistance,
                    glowStrength, timeSeconds);
        }
    }

    /**
     * Badan meteor berlapis: glow lebar sangat samar, glow sedang,
     * inti gradasi permata, lalu inti terang tipis dekat kepala.
     * Lapisan glow memakai separuh segmen agar gambar tetap ringan.
     */
    private void drawMeteorBody(Canvas canvas, float width, float height,
                                float tailDistance, float cometLength,
                                int segments, float glowStrength,
                                float timeSeconds) {
        if (glowStrength > 0f) {
            drawLayer(canvas, width, height, tailDistance, cometLength,
                    Math.max(8, segments / 2), thicknessPx * 3.4f,
                    0.16f * glowStrength, timeSeconds);
            drawLayer(canvas, width, height, tailDistance, cometLength,
                    Math.max(8, segments / 2), thicknessPx * 2.0f,
                    0.30f * glowStrength, timeSeconds);
        }
        drawLayer(canvas, width, height, tailDistance, cometLength,
                segments, thicknessPx, 1f, timeSeconds);
        // Inti terang hanya di 45% terdepan menuju kepala putih keemasan.
        float coreStart = tailDistance + cometLength * 0.55f;
        drawLayer(canvas, width, height, coreStart, cometLength * 0.45f,
                Math.max(8, segments / 2), thicknessPx * 0.45f,
                0.9f, timeSeconds, 0.55f);
    }

    private void drawLayer(Canvas canvas, float width, float height,
                           float tailDistance, float cometLength,
                           int segments, float strokeWidth,
                           float alphaScale, float timeSeconds) {
        drawLayer(canvas, width, height, tailDistance, cometLength,
                segments, strokeWidth, alphaScale, timeSeconds, 0f);
    }

    /**
     * Satu lapisan garis mengikuti keliling. positionOffset menggeser
     * posisi gradasi (0 ekor..1 kepala) untuk lapisan inti terdepan.
     */
    private void drawLayer(Canvas canvas, float width, float height,
                           float tailDistance, float cometLength,
                           int segments, float strokeWidth,
                           float alphaScale, float timeSeconds,
                           float positionOffset) {
        Paint paint = alphaScale >= 0.99f ? segmentPaint : glowPaint;
        paint.setStrokeWidth(strokeWidth);
        float positionSpan = 1f - positionOffset;
        for (int i = 0; i < segments; i++) {
            float startFraction = i / (float) segments;
            float endFraction = (i + 1) / (float) segments;
            float middleFraction = (startFraction + endFraction) / 2f;
            float position = positionOffset + middleFraction * positionSpan;
            MeteorStyle.perimeterPoint(
                    tailDistance + cometLength * startFraction,
                    width, height, thicknessPx, startPoint);
            MeteorStyle.perimeterPoint(
                    tailDistance + cometLength * endFraction,
                    width, height, thicknessPx, endPoint);
            int rgb = MeteorStyle.colorRgb(
                    colorMode, customHue, position, timeSeconds);
            int alpha = Math.round(MeteorStyle.alphaAt(position)
                    * alphaScale);
            paint.setColor(Color.argb(alpha,
                    Color.red(rgb), Color.green(rgb), Color.blue(rgb)));
            canvas.drawLine(startPoint[0], startPoint[1],
                    endPoint[0], endPoint[1], paint);
        }
    }

    /**
     * Percikan bintang kecil di sepanjang ekor: posisi deterministik,
     * bergeser sedikit tegak lurus sisi, berkedip halus mengikuti waktu.
     * Bentuknya salib empat arah tipis, bukan titik ramai.
     */
    private void drawSparkles(Canvas canvas, float width, float height,
                              int meteorIndex, float tailDistance,
                              float cometLength, int sparkles,
                              float glowStrength, float timeSeconds) {
        sparklePaint.setStrokeWidth(Math.max(1f, thicknessPx * 0.32f));
        for (int i = 0; i < sparkles; i++) {
            float along = 0.15f + 0.80f
                    * MeteorStyle.hash01(meteorIndex * 31 + 7, i * 17 + 3);
            float twinkle = MeteorStyle.sparkleTwinkle(
                    meteorIndex, i, timeSeconds);
            if (twinkle < 0.04f) continue;
            MeteorStyle.perimeterPoint(
                    tailDistance + cometLength * along,
                    width, height, thicknessPx, sparklePoint);
            float side = sparklePoint[2];
            float offsetSign = MeteorStyle.hash01(i, meteorIndex) < 0.5f
                    ? -1f : 1f;
            float offset = offsetSign * thicknessPx
                    * (1.1f + MeteorStyle.hash01(meteorIndex, i) * 1.3f);
            float cx = sparklePoint[0];
            float cy = sparklePoint[1];
            if (side == MeteorStyle.SIDE_TOP
                    || side == MeteorStyle.SIDE_BOTTOM) {
                cy += offset;
            } else {
                cx += offset;
            }
            float radius = thicknessPx * (0.9f + 1.5f * twinkle);
            int rgb = MeteorStyle.colorRgb(
                    colorMode, customHue, along, timeSeconds);
            int alpha = Math.round(210f * twinkle * glowStrength
                    * MeteorStyle.alphaAt(along) / 255f);
            sparklePaint.setColor(Color.argb(alpha,
                    Color.red(rgb), Color.green(rgb), Color.blue(rgb)));
            canvas.drawLine(cx - radius, cy, cx + radius, cy, sparklePaint);
            canvas.drawLine(cx, cy - radius, cx, cy + radius, sparklePaint);
            // Inti titik kecil putih keemasan di tengah percikan.
            headPaint.setColor(Color.argb(Math.round(alpha * 0.9f),
                    255, 246, 220));
            canvas.drawCircle(cx, cy,
                    Math.max(1f, thicknessPx * 0.22f), headPaint);
        }
    }

    /**
     * Kepala meteor: halo cahaya berlapis, inti putih keemasan, dan
     * kilau salib kecil. Radius tetap proporsional ketebalan supaya
     * meteor 2dp pun tetap tipis dan elegan.
     */
    private void drawHead(Canvas canvas, float width, float height,
                          float headDistance, float glowStrength,
                          float timeSeconds) {
        MeteorStyle.perimeterPoint(
                headDistance, width, height, thicknessPx, endPoint);
        float cx = endPoint[0];
        float cy = endPoint[1];
        int headRgb = MeteorStyle.colorRgb(
                colorMode, customHue, 0.92f, timeSeconds);
        if (glowStrength > 0f) {
            // Halo luar ke dalam: alpha naik, radius mengecil.
            float[] haloRadii = {3.2f, 2.3f, 1.6f};
            int[] haloAlphas = {26, 48, 84};
            for (int i = 0; i < haloRadii.length; i++) {
                headPaint.setColor(Color.argb(
                        Math.round(haloAlphas[i] * glowStrength),
                        Color.red(headRgb), Color.green(headRgb),
                        Color.blue(headRgb)));
                canvas.drawCircle(cx, cy, thicknessPx * haloRadii[i],
                        headPaint);
            }
        }
        // Inti kepala putih keemasan.
        headPaint.setColor(Color.argb(255, 255, 248, 226));
        canvas.drawCircle(cx, cy, Math.max(thicknessPx * 0.72f, 1.6f),
                headPaint);
        if (glowStrength > 0f) {
            float radius = thicknessPx * 1.9f;
            sparklePaint.setStrokeWidth(
                    Math.max(1f, thicknessPx * 0.30f));
            sparklePaint.setColor(Color.argb(
                    Math.round(170f * glowStrength), 255, 240, 200));
            canvas.drawLine(cx - radius, cy, cx + radius, cy, sparklePaint);
            canvas.drawLine(cx, cy - radius, cx, cy + radius, sparklePaint);
        }
    }
}
