package com.fatkhur.mping;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Debug;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Halaman utama M-Ping: tampilan gelap mewah emerald/hitam keemasan.
 * Header status + tombol utama di atas, pratinjau meteor animasi,
 * lalu kartu-kartu pengaturan (Meteor, Target, Pengukuran, Status,
 * Otomatis &amp; Baterai) dan Bantuan yang bisa dibuka/tutup. M-Ping
 * tidak punya panel: angka ms hanya tampil di sini dan notifikasi.
 */
public class MainActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 42;

    // Palet mewah: hitam zamrud, emerald, emas, krem. Selalu gelap.
    private final int colorBg = Color.rgb(6, 17, 13);
    private final int colorCard = Color.rgb(12, 30, 23);
    private final int colorText = Color.rgb(243, 238, 220);
    private final int colorMuted = Color.rgb(168, 186, 172);
    private final int colorEmerald = Color.rgb(16, 122, 95);
    private final int colorTeal = Color.rgb(53, 208, 186);
    private final int colorGold = Color.rgb(231, 196, 106);
    private final int colorChipBg = Color.rgb(18, 38, 30);
    private final int colorBorder = Color.rgb(122, 96, 44);
    private final int colorHeaderMuted = Color.rgb(190, 214, 198);

    private EditText targetInput;
    private TextView statusView;
    private TextView resultView;
    private TextView statsView;
    private TextView overlayValueView;
    private TextView notifValueView;
    private TextView autoValueView;
    private TextView batteryValueView;
    private TextView ramValueView;
    private Button startButton;
    private Switch autoSwitch;
    private Switch meteorSwitch;
    private MeteorView previewView;
    private TextView countValueView;
    private SeekBar countSeekBar;
    private TextView hueValueView;
    private SeekBar hueSeekBar;
    private TextView helpToggleView;
    private TextView helpBodyView;
    private boolean helpOpen = false;

    private String selectedMode = PingEngine.MODE_AUTO;
    private int selectedInterval = OverlayService.DEFAULT_INTERVAL_MS;
    private boolean selectedEnabled = MeteorStyle.DEFAULT_ENABLED;
    private int selectedCount = MeteorStyle.DEFAULT_COUNT;
    private int selectedColorMode = MeteorStyle.DEFAULT_COLOR_MODE;
    private int selectedCustomHue = MeteorStyle.DEFAULT_CUSTOM_HUE;
    private int selectedSpeed = MeteorStyle.DEFAULT_SPEED;
    private int selectedThickness = MeteorStyle.DEFAULT_THICKNESS_DP;
    private int selectedGlow = MeteorStyle.DEFAULT_GLOW;

    private final List<Button> targetChips = new ArrayList<Button>();
    private final List<Button> modeChips = new ArrayList<Button>();
    private final List<Button> intervalChips = new ArrayList<Button>();
    private final List<Button> colorChips = new ArrayList<Button>();
    private final List<Button> speedChips = new ArrayList<Button>();
    private final List<Button> thicknessChips = new ArrayList<Button>();
    private final List<Button> glowChips = new ArrayList<Button>();

    private final CompoundButton.OnCheckedChangeListener autoSwitchListener =
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView,
                                             boolean isChecked) {
                    PingControl.setAutoEnabled(MainActivity.this, isChecked);
                    if (isChecked) {
                        toast("Otomatis aktif: M-Ping menyala setelah "
                                + "HP booting/update");
                        autoStartAttempted = false;
                        maybeAutoStart();
                    } else {
                        toast("Otomatis mati: boot/update tidak "
                                + "menyalakan M-Ping");
                    }
                    refreshStatus();
                }
            };

    private final CompoundButton.OnCheckedChangeListener meteorSwitchListener =
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView,
                                             boolean isChecked) {
                    selectedEnabled = isChecked;
                    applySelectedStyleLive();
                    if (isChecked) maybeAutoStart();
                    refreshStatus();
                }
            };

    private boolean autoStartAttempted = false;
    private boolean openedForOverlayPermission = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PingEngine.Stats testStats = new PingEngine.Stats();
    private String testLast = "Belum dites";
    private String testMethod = "";
    private boolean testBusy = false;

    // Cache teks status: setText hanya bila berubah (hemat redraw/alokasi).
    private String lastStatusText = "";
    private String lastResultText = "";
    private String lastStatsText = "";
    private String lastRamText = "";
    private final Debug.MemoryInfo memoryInfo = new Debug.MemoryInfo();
    private long lastRamUpdate = 0;

    private final Runnable refresher = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            // Polling hemat: 2 detik, dan hanya saat halaman terlihat
            // (dihentikan di onPause).
            handler.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences(
                OverlayService.PREFS, MODE_PRIVATE);
        String savedTarget = prefs.getString(
                OverlayService.KEY_TARGET, "8.8.8.8");
        selectedInterval = SettingsSelection.intervalAt(SettingsSelection
                .intervalIndex(prefs.getInt(OverlayService.KEY_INTERVAL,
                        OverlayService.DEFAULT_INTERVAL_MS)));
        selectedMode = PingEngine.normalizeMode(prefs.getString(
                OverlayService.KEY_MODE, PingEngine.MODE_AUTO));
        selectedEnabled = prefs.getBoolean(
                OverlayService.KEY_ENABLED, MeteorStyle.DEFAULT_ENABLED);
        selectedCount = MeteorStyle.normalizeCount(
                prefs.getInt(OverlayService.KEY_COUNT,
                        MeteorStyle.DEFAULT_COUNT));
        selectedColorMode = MeteorStyle.normalizeColorMode(
                prefs.getInt(OverlayService.KEY_COLOR_MODE,
                        MeteorStyle.DEFAULT_COLOR_MODE));
        selectedCustomHue = MeteorStyle.normalizeHue(
                prefs.getInt(OverlayService.KEY_CUSTOM_HUE,
                        MeteorStyle.DEFAULT_CUSTOM_HUE));
        selectedSpeed = MeteorStyle.normalizeSpeed(
                prefs.getInt(OverlayService.KEY_SPEED,
                        MeteorStyle.DEFAULT_SPEED));
        selectedThickness = MeteorStyle.normalizeThicknessDp(
                prefs.getInt(OverlayService.KEY_THICKNESS_DP,
                        MeteorStyle.DEFAULT_THICKNESS_DP));
        selectedGlow = MeteorStyle.normalizeGlow(
                prefs.getInt(OverlayService.KEY_GLOW,
                        MeteorStyle.DEFAULT_GLOW));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(colorBg);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT,
                ScrollView.LayoutParams.WRAP_CONTENT));

        root.addView(buildHeaderCard());
        root.addView(buildPreviewCard());
        root.addView(buildMeteorCard());
        root.addView(buildTargetCard(savedTarget));
        root.addView(buildMeasureCard());
        root.addView(buildStatusCard());
        root.addView(buildAutoCard());
        root.addView(buildHelpCard());

        refreshAllChips();
        applyPreviewStyle();
        setContentView(scroll);
        openedForOverlayPermission = getIntent() != null
                && getIntent().getBooleanExtra(
                        PingControl.EXTRA_OPEN_OVERLAY_SETTINGS, false);
        refreshStatus();
        if (openedForOverlayPermission && !Settings.canDrawOverlays(this)) {
            openOverlaySettings();
        } else {
            maybeAutoStart();
        }
    }

    // ---------- Bagian-bagian halaman ----------

    private LinearLayout buildHeaderCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(10, 61, 44), Color.rgb(4, 16, 11)});
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), colorBorder);
        card.setBackground(bg);
        card.setLayoutParams(cardParams());

        TextView title = new TextView(this);
        title.setText("M-Ping");
        title.setTextSize(30);
        title.setTypeface(Typeface.create("serif", Typeface.BOLD));
        title.setTextColor(colorGold);
        card.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Meteor ping permata tanpa panel");
        subtitle.setTextSize(13);
        subtitle.setTextColor(colorHeaderMuted);
        subtitle.setPadding(0, dp(2), 0, dp(8));
        card.addView(subtitle);

        // Garis emas tipis pemisah, sentuhan mewah yang tidak ramai.
        View divider = new View(this);
        divider.setBackgroundColor(Color.argb(150, 231, 196, 106));
        LinearLayout.LayoutParams dividerParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dividerParams.bottomMargin = dp(10);
        card.addView(divider, dividerParams);

        statusView = new TextView(this);
        statusView.setTextSize(14);
        statusView.setTypeface(Typeface.DEFAULT_BOLD);
        statusView.setTextColor(colorText);
        card.addView(statusView);

        resultView = new TextView(this);
        resultView.setTextSize(22);
        resultView.setTypeface(Typeface.DEFAULT_BOLD);
        resultView.setTextColor(colorGold);
        resultView.setPadding(0, dp(4), 0, 0);
        card.addView(resultView);

        statsView = new TextView(this);
        statsView.setTextSize(13);
        statsView.setTextColor(colorHeaderMuted);
        statsView.setPadding(0, dp(2), 0, dp(14));
        card.addView(statsView);

        startButton = new Button(this);
        startButton.setText("Mulai M-Ping");
        stylePrimaryButton(startButton);
        startButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startOverlay();
            }
        });
        card.addView(startButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(10), 0, 0);

        Button stopButton = new Button(this);
        stopButton.setText("Berhenti");
        styleHeaderSecondaryButton(stopButton);
        stopButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PingControl.stop(MainActivity.this);
                toast("Sesi M-Ping dimatikan; saklar otomatis tidak berubah");
                refreshStatus();
            }
        });
        row.addView(stopButton, weightedParams(0, dp(6)));

        Button testButton = new Button(this);
        testButton.setText("Tes Sekali");
        styleHeaderSecondaryButton(testButton);
        testButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                testOnce();
            }
        });
        row.addView(testButton, weightedParams(dp(6), 0));
        card.addView(row);
        return card;
    }

    private LinearLayout buildPreviewCard() {
        LinearLayout card = card("Pratinjau Meteor");
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setPadding(dp(6), dp(6), dp(6), dp(6));
        GradientDrawable frameBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(8, 32, 24), Color.rgb(3, 10, 8)});
        frameBg.setCornerRadius(dp(16));
        frameBg.setStroke(dp(1), colorBorder);
        frame.setBackground(frameBg);
        previewView = new MeteorView(this);
        frame.addView(previewView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(150)));
        card.addView(frame);
        addHintText(card, "Beginilah meteor mengelilingi tepi layar. "
                + "Semua pengaturan di bawah langsung terlihat di sini.");
        return card;
    }

    private LinearLayout buildMeteorCard() {
        LinearLayout card = card("Meteor Permata");

        meteorSwitch = addSwitchRow(card, "Meteor keliling",
                selectedEnabled, meteorSwitchListener, 0);
        addHintText(card, "Tanpa panel: hanya meteor cahaya mengelilingi "
                + "tepi layar searah jarum jam. Berjalan saat ping "
                + "berhasil, hilang saat ping gagal. Angka ms hanya di "
                + "aplikasi dan notifikasi.");

        card.addView(fieldLabel("Jumlah meteor"));
        LinearLayout countRow = new LinearLayout(this);
        countRow.setOrientation(LinearLayout.HORIZONTAL);
        countRow.setGravity(Gravity.CENTER_VERTICAL);
        Button minusButton = chipButton("−", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setSelectedCount(SettingsSelection.stepCount(
                        selectedCount, -1), true);
            }
        });
        countRow.addView(minusButton, chipParams(0, 3));
        countValueView = new TextView(this);
        countValueView.setGravity(Gravity.CENTER);
        countValueView.setTextSize(16);
        countValueView.setTypeface(Typeface.DEFAULT_BOLD);
        countValueView.setTextColor(colorGold);
        countValueView.setText(SettingsSelection.countLabel(selectedCount));
        countRow.addView(countValueView, chipParams(1, 3));
        Button plusButton = chipButton("+", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setSelectedCount(SettingsSelection.stepCount(
                        selectedCount, 1), true);
            }
        });
        countRow.addView(plusButton, chipParams(2, 3));
        card.addView(countRow);

        countSeekBar = new SeekBar(this);
        countSeekBar.setMax(MeteorStyle.MAX_COUNT - MeteorStyle.MIN_COUNT);
        countSeekBar.setProgress(
                SettingsSelection.progressForCount(selectedCount));
        styleSeekBar(countSeekBar);
        countSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar,
                                                  int progress,
                                                  boolean fromUser) {
                        if (fromUser) {
                            setSelectedCount(SettingsSelection
                                    .countAtProgress(progress), false);
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                        applySelectedStyleLive();
                    }
                });
        card.addView(countSeekBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        card.addView(fieldLabel("Mode warna"));
        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout row = chipRow();
            for (int col = 0; col < 4; col++) {
                final int mode = rowIndex * 4 + col;
                Button chip = chipButton(
                        SettingsSelection.COLOR_CHIP_LABELS[mode],
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                selectedColorMode = mode;
                                refreshColorControls();
                                applySelectedStyleLive();
                            }
                        });
                chip.setTextSize(12);
                colorChips.add(chip);
                row.addView(chip, chipParams(col, 4));
            }
            card.addView(row);
        }
        addHintText(card, "Permata Mewah berubah-ubah halus: emas, "
                + "zamrud, safir, violet, rose. Pelangi Halus berputar "
                + "pelan. Kepala meteor selalu putih keemasan.");

        hueValueView = new TextView(this);
        hueValueView.setTextSize(13);
        hueValueView.setTypeface(Typeface.DEFAULT_BOLD);
        hueValueView.setPadding(0, dp(8), 0, 0);
        card.addView(hueValueView);
        hueSeekBar = new SeekBar(this);
        hueSeekBar.setMax(359);
        hueSeekBar.setProgress(MeteorStyle.normalizeHue(selectedCustomHue));
        styleSeekBar(hueSeekBar);
        hueSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar,
                                                  int progress,
                                                  boolean fromUser) {
                        if (fromUser) {
                            selectedColorMode = MeteorStyle.COLOR_KHUSUS;
                            selectedCustomHue =
                                    MeteorStyle.normalizeHue(progress);
                            refreshColorControls();
                            applyPreviewStyle();
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                        applySelectedStyleLive();
                    }
                });
        card.addView(hueSeekBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        card.addView(fieldLabel("Kecepatan"));
        LinearLayout speedRow = chipRow();
        for (int i = 0; i < SettingsSelection.SPEED_LABELS.length; i++) {
            final int speed = i;
            Button chip = chipButton(SettingsSelection.SPEED_LABELS[i],
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedSpeed = speed;
                            refreshSpeedChips();
                            applySelectedStyleLive();
                        }
                    });
            speedChips.add(chip);
            speedRow.addView(chip, chipParams(i,
                    SettingsSelection.SPEED_LABELS.length));
        }
        card.addView(speedRow);

        card.addView(fieldLabel("Ketebalan meteor"));
        LinearLayout thicknessRow = chipRow();
        for (int i = 0; i < MeteorStyle.THICKNESS_DP.length; i++) {
            final int index = i;
            Button chip = chipButton(SettingsSelection.thicknessLabel(
                    MeteorStyle.THICKNESS_DP[i]),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedThickness =
                                    SettingsSelection.thicknessAt(index);
                            refreshThicknessChips();
                            applySelectedStyleLive();
                        }
                    });
            thicknessChips.add(chip);
            thicknessRow.addView(chip, chipParams(i,
                    MeteorStyle.THICKNESS_DP.length));
        }
        card.addView(thicknessRow);

        card.addView(fieldLabel("Glow & percikan bintang"));
        LinearLayout glowRow = chipRow();
        for (int i = 0; i < SettingsSelection.GLOW_LABELS.length; i++) {
            final int glow = i;
            Button chip = chipButton(SettingsSelection.GLOW_LABELS[i],
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedGlow = glow;
                            refreshGlowChips();
                            applySelectedStyleLive();
                        }
                    });
            glowChips.add(chip);
            glowRow.addView(chip, chipParams(i,
                    SettingsSelection.GLOW_LABELS.length));
        }
        card.addView(glowRow);
        return card;
    }

    private LinearLayout buildTargetCard(String savedTarget) {
        LinearLayout card = card("Target");
        targetInput = new EditText(this);
        targetInput.setText(savedTarget);
        targetInput.setHint("8.8.8.8");
        targetInput.setSingleLine(true);
        targetInput.setTextSize(16);
        targetInput.setTextColor(colorText);
        targetInput.setHintTextColor(colorMuted);
        targetInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        targetInput.setBackground(rounded(colorChipBg, colorBorder, 12));
        targetInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        targetInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start,
                                          int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start,
                                      int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refreshTargetChips();
            }
        });
        card.addView(targetInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50)));

        LinearLayout chips = chipRow();
        for (int i = 0; i < SettingsSelection.PRESET_TARGETS.length; i++) {
            final String preset = SettingsSelection.PRESET_TARGETS[i];
            Button chip = chipButton(preset, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    targetInput.setText(preset);
                    targetInput.setSelection(preset.length());
                }
            });
            targetChips.add(chip);
            chips.addView(chip, chipParams(i,
                    SettingsSelection.PRESET_TARGETS.length));
        }
        card.addView(chips);
        return card;
    }

    private LinearLayout buildMeasureCard() {
        LinearLayout card = card("Pengukuran");
        card.addView(fieldLabel("Mode"));
        LinearLayout modeRow = chipRow();
        for (int i = 0; i < SettingsSelection.MODE_VALUES.length; i++) {
            final int index = i;
            Button chip = chipButton(SettingsSelection.MODE_SHORT_LABELS[i],
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedMode = SettingsSelection.modeAt(index);
                            refreshModeChips();
                        }
                    });
            modeChips.add(chip);
            modeRow.addView(chip, chipParams(i,
                    SettingsSelection.MODE_VALUES.length));
        }
        card.addView(modeRow);

        card.addView(fieldLabel("Interval"));
        LinearLayout intervalRow = chipRow();
        for (int i = 0; i < SettingsSelection.INTERVALS_MS.length; i++) {
            final int index = i;
            Button chip = chipButton(SettingsSelection.intervalLabel(
                    SettingsSelection.INTERVALS_MS[i]),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedInterval =
                                    SettingsSelection.intervalAt(index);
                            refreshIntervalChips();
                        }
                    });
            intervalChips.add(chip);
            intervalRow.addView(chip, chipParams(i,
                    SettingsSelection.INTERVALS_MS.length));
        }
        card.addView(intervalRow);
        return card;
    }

    private LinearLayout buildStatusCard() {
        LinearLayout card = card("Status");
        overlayValueView = statusRow(card, "Izin tampil di atas aplikasi");
        notifValueView = statusRow(card, "Izin notifikasi");
        autoValueView = statusRow(card, "Otomatis saat HP menyala");
        batteryValueView = statusRow(card, "Baterai tidak dibatasi");
        ramValueView = statusRow(card, "RAM proses (PSS)");

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        Button overlayButton = new Button(this);
        overlayButton.setText("Izin Overlay");
        styleSecondaryButton(overlayButton);
        overlayButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openOverlaySettings();
            }
        });
        row.addView(overlayButton, weightedParams(0,
                Build.VERSION.SDK_INT >= 33 ? dp(6) : 0));
        if (Build.VERSION.SDK_INT >= 33) {
            Button notifButton = new Button(this);
            notifButton.setText("Izin Notifikasi");
            styleSecondaryButton(notifButton);
            notifButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    requestNotificationPermission();
                }
            });
            row.addView(notifButton, weightedParams(dp(6), 0));
        }
        card.addView(row);
        return card;
    }

    private LinearLayout buildAutoCard() {
        LinearLayout card = card("Otomatis & Baterai");

        LinearLayout switchRow = new LinearLayout(this);
        switchRow.setOrientation(LinearLayout.HORIZONTAL);
        switchRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView switchLabel = new TextView(this);
        switchLabel.setText("Otomatis saat HP menyala");
        switchLabel.setTextSize(15);
        switchLabel.setTextColor(colorText);
        switchRow.addView(switchLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        autoSwitch = new Switch(this);
        styleSwitch(autoSwitch);
        autoSwitch.setChecked(PingControl.isAutoEnabled(this));
        autoSwitch.setOnCheckedChangeListener(autoSwitchListener);
        switchRow.addView(autoSwitch);
        card.addView(switchRow);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        Button batteryButton = new Button(this);
        batteryButton.setText("Atur Baterai");
        styleSecondaryButton(batteryButton);
        batteryButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openBatterySettings();
            }
        });
        row.addView(batteryButton, weightedParams(0, dp(6)));
        Button appInfoButton = new Button(this);
        appInfoButton.setText("Info Aplikasi");
        styleSecondaryButton(appInfoButton);
        appInfoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAppInfo();
            }
        });
        row.addView(appInfoButton, weightedParams(dp(6), 0));
        card.addView(row);
        return card;
    }

    private LinearLayout buildHelpCard() {
        LinearLayout card = card(null);
        helpToggleView = new TextView(this);
        helpToggleView.setTextSize(16);
        helpToggleView.setTypeface(Typeface.DEFAULT_BOLD);
        helpToggleView.setTextColor(colorText);
        helpToggleView.setPadding(0, dp(2), 0, dp(2));
        helpToggleView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                helpOpen = !helpOpen;
                helpBodyView.setVisibility(
                        helpOpen ? View.VISIBLE : View.GONE);
                updateHelpToggleText();
            }
        });
        card.addView(helpToggleView);
        updateHelpToggleText();

        helpBodyView = new TextView(this);
        helpBodyView.setTextSize(13);
        helpBodyView.setTextColor(colorMuted);
        helpBodyView.setPadding(0, dp(10), 0, 0);
        helpBodyView.setVisibility(View.GONE);
        helpBodyView.setText(helpText());
        card.addView(helpBodyView);
        return card;
    }

    private void updateHelpToggleText() {
        helpToggleView.setText(helpOpen
                ? "Bantuan & penjelasan  ▾" : "Bantuan & penjelasan  ▸");
    }

    private String helpText() {
        return "M-Ping tidak punya panel: hanya meteor cahaya permata yang "
                + "mengelilingi tepi layar. Tepi atasnya tepat di bawah "
                + "status bar; aplikasi biasa tidak bisa masuk ke dalam "
                + "status bar atau persis di samping ikon VPN. Angka ms "
                + "dan metode ICMP/TCP tampil di halaman ini dan "
                + "notifikasi. M-Ping aplikasi terpisah dari PingMeteor, "
                + "jadi izin tampil di atas aplikasi lain harus "
                + "diberikan lagi sekali.\n\n"
                + "Cara pakai:\n"
                + "1. Beri izin “Tampil di atas aplikasi lain” sekali — "
                + "izin ini yang membuat meteor bisa melayang di atas "
                + "game/browser. Sentuhan tetap tembus ke aplikasi di "
                + "bawahnya.\n"
                + "2. Biarkan saklar “Otomatis saat HP menyala” aktif. "
                + "M-Ping akan menyala sendiri setelah booting/update "
                + "dan saat aplikasi dibuka, selama saklar Meteor "
                + "aktif. Pertama kali tetap buka aplikasi sekali untuk "
                + "izin overlay dan notifikasi. Tombol Berhenti hanya "
                + "mematikan sesi ini; saklar otomatis tetap aktif "
                + "sampai kamu mematikannya di sini. Tile “M-Ping” juga "
                + "bisa ditambahkan ke panel Pengaturan Cepat. Di "
                + "realme/ColorOS, aktifkan juga autostart M-Ping dan "
                + "atur baterai ke “Tidak dibatasi” bila meteor tidak "
                + "muncul.\n"
                + "3. Atur jumlah meteor 1–20, mode warna, kecepatan, "
                + "ketebalan (bawaan 3 dp, paling kecil 2 dp), dan glow "
                + "& percikan di kartu Meteor Permata; semuanya langsung "
                + "terlihat di pratinjau dan berlaku seketika bila "
                + "M-Ping sedang berjalan. Isi target dan interval "
                + "(bawaan instalasi baru 2 detik); tekan Mulai hanya "
                + "bila ingin menyalakan sekarang atau menerapkan "
                + "target/mode/interval baru.\n"
                + "4. Meteor berjalan searah jarum jam: atas kiri ke "
                + "kanan, kanan atas ke bawah, bawah kanan ke kiri, lalu "
                + "kiri bawah ke atas, saat ping terakhir berhasil, "
                + "lalu hilang sepenuhnya saat ping timeout/gagal. "
                + "Mode Permata Mewah berubah-ubah halus emas → zamrud "
                + "→ safir → violet → rose; kepala meteor selalu putih "
                + "keemasan dengan glow dan percikan bintang halus.\n\n"
                + "Mode Otomatis (anti-timeout VPN): ICMP dicoba dulu. "
                + "Server VPN sering memblokir ICMP sehingga ping "
                + "timeout walau internet jalan; setelah 3 kali gagal "
                + "beruntun aplikasi pindah ke TCP connect (port 53 "
                + "untuk 8.8.8.8/1.1.1.1, port 443 untuk target lain) "
                + "yang diteruskan VPN, dan menetap di TCP selama sesi "
                + "itu supaya tidak bolak-balik. Statistik direset saat "
                + "metode berganti. Angka TCP mengukur waktu sambung "
                + "lewat VPN, jadi bisa lebih besar dari ICMP — itu "
                + "normal, bukan error. Mulai/Terapkan lagi untuk "
                + "mencoba ICMP dari awal.\n\n"
                + "RAM proses (PSS) adalah RAM proses Android-nya, bukan "
                + "ukuran file APK. Angka naik saat halaman pengaturan "
                + "dibuka dan turun setelah meteor jalan sendiri.\n\n"
                + "Catatan: meteor tidak tampil di beberapa layar "
                + "sistem (mis. layar izin). Android/ColorOS tetap bisa "
                + "menghentikan layanan bila autostart/baterai dibatasi "
                + "atau aplikasi dipaksa berhenti dari Pengaturan; "
                + "setelah Paksa Berhenti, buka aplikasi sekali lagi.";
    }

    // ---------- Pembantu tampilan ----------

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(14);
        return params;
    }

    private LinearLayout card(String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackground(rounded(colorCard, colorBorder, 18));
        card.setLayoutParams(cardParams());
        if (title != null) {
            TextView titleView = new TextView(this);
            titleView.setText(title);
            titleView.setTextSize(16);
            titleView.setTypeface(
                    Typeface.create("serif", Typeface.BOLD));
            titleView.setTextColor(colorGold);
            titleView.setPadding(0, 0, 0, dp(10));
            card.addView(titleView);
        }
        return card;
    }

    private Switch addSwitchRow(LinearLayout card, String label,
                                boolean checked,
                                CompoundButton.OnCheckedChangeListener listener,
                                int topPaddingDp) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(topPaddingDp), 0, 0);
        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(15);
        labelView.setTypeface(Typeface.DEFAULT_BOLD);
        labelView.setTextColor(colorText);
        row.addView(labelView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch switchView = new Switch(this);
        styleSwitch(switchView);
        switchView.setChecked(checked);
        switchView.setOnCheckedChangeListener(listener);
        row.addView(switchView);
        card.addView(row);
        return switchView;
    }

    /** Saklar emas/emerald mengikuti palet mewah. */
    private void styleSwitch(Switch switchView) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{-android.R.attr.state_checked}};
        switchView.setThumbTintList(new ColorStateList(states,
                new int[]{colorGold, Color.rgb(150, 160, 152)}));
        switchView.setTrackTintList(new ColorStateList(states,
                new int[]{colorEmerald, Color.rgb(52, 66, 58)}));
    }

    private void styleSeekBar(SeekBar seekBar) {
        seekBar.setPadding(dp(8), dp(4), dp(8), 0);
        seekBar.setProgressTintList(ColorStateList.valueOf(colorGold));
        seekBar.setThumbTintList(ColorStateList.valueOf(colorGold));
    }

    private void addHintText(LinearLayout card, String text) {
        TextView hint = new TextView(this);
        hint.setText(text);
        hint.setTextSize(12);
        hint.setTextColor(colorMuted);
        hint.setPadding(0, dp(4), 0, 0);
        card.addView(hint);
    }

    private void setSelectedCount(int count, boolean applyLive) {
        selectedCount = MeteorStyle.normalizeCount(count);
        if (countValueView != null) {
            countValueView.setText(
                    SettingsSelection.countLabel(selectedCount));
        }
        if (countSeekBar != null
                && countSeekBar.getProgress()
                != SettingsSelection.progressForCount(selectedCount)) {
            countSeekBar.setProgress(
                    SettingsSelection.progressForCount(selectedCount));
        }
        applyPreviewStyle();
        if (applyLive) applySelectedStyleLive();
    }

    private TextView fieldLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(colorMuted);
        tv.setPadding(0, dp(10), 0, dp(6));
        return tv;
    }

    private TextView statusRow(LinearLayout card, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(3), 0, dp(3));
        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(14);
        labelView.setTextColor(colorMuted);
        row.addView(labelView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView valueView = new TextView(this);
        valueView.setTextSize(14);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(colorText);
        valueView.setGravity(Gravity.END);
        row.addView(valueView);
        card.addView(row);
        return valueView;
    }

    private LinearLayout chipRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(2), 0, dp(2));
        return row;
    }

    private LinearLayout.LayoutParams chipParams(int index, int count) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, dp(42), 1f);
        if (index > 0) params.leftMargin = dp(4);
        if (index < count - 1) params.rightMargin = dp(4);
        return params;
    }

    private LinearLayout.LayoutParams weightedParams(int leftMargin,
                                                      int rightMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, dp(46), 1f);
        params.leftMargin = leftMargin;
        params.rightMargin = rightMargin;
        return params;
    }

    private Button chipButton(String text, View.OnClickListener listener) {
        Button chip = new Button(this);
        chip.setText(text);
        chip.setTextSize(13);
        chip.setAllCaps(false);
        chip.setMinWidth(0);
        chip.setMinimumWidth(0);
        chip.setPadding(dp(4), 0, dp(4), 0);
        chip.setOnClickListener(listener);
        return chip;
    }

    private void styleChip(Button chip, boolean selected) {
        if (selected) {
            chip.setBackground(rounded(colorEmerald, colorGold, 21));
            chip.setTextColor(Color.WHITE);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            chip.setBackground(rounded(colorChipBg, colorBorder, 21));
            chip.setTextColor(colorText);
            chip.setTypeface(Typeface.DEFAULT);
        }
    }

    private void stylePrimaryButton(Button button) {
        button.setTextSize(16);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);
        button.setTextColor(Color.rgb(26, 36, 16));
        button.setBackground(rounded(colorGold, colorGold, 14));
    }

    private void styleHeaderSecondaryButton(Button button) {
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTextColor(colorText);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(36, 231, 196, 106));
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.argb(140, 231, 196, 106));
        button.setBackground(bg);
    }

    private void styleSecondaryButton(Button button) {
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTextColor(colorGold);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackground(rounded(colorChipBg, colorBorder, 12));
    }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void refreshAllChips() {
        refreshTargetChips();
        refreshModeChips();
        refreshIntervalChips();
        refreshColorControls();
        refreshSpeedChips();
        refreshThicknessChips();
        refreshGlowChips();
    }

    private void refreshTargetChips() {
        int selected = targetInput == null ? -1
                : SettingsSelection.presetIndex(
                        targetInput.getText().toString());
        for (int i = 0; i < targetChips.size(); i++) {
            styleChip(targetChips.get(i), i == selected);
        }
    }

    private void refreshModeChips() {
        int selected = SettingsSelection.modeIndex(selectedMode);
        for (int i = 0; i < modeChips.size(); i++) {
            styleChip(modeChips.get(i), i == selected);
        }
    }

    private void refreshIntervalChips() {
        int selected = SettingsSelection.intervalIndex(selectedInterval);
        for (int i = 0; i < intervalChips.size(); i++) {
            styleChip(intervalChips.get(i), i == selected);
        }
    }

    private void refreshSpeedChips() {
        for (int i = 0; i < speedChips.size(); i++) {
            styleChip(speedChips.get(i), i == selectedSpeed);
        }
    }

    private void refreshThicknessChips() {
        int selected = SettingsSelection.thicknessIndex(selectedThickness);
        for (int i = 0; i < thicknessChips.size(); i++) {
            styleChip(thicknessChips.get(i), i == selected);
        }
    }

    private void refreshGlowChips() {
        for (int i = 0; i < glowChips.size(); i++) {
            styleChip(glowChips.get(i), i == selectedGlow);
        }
    }

    private void refreshColorControls() {
        for (int i = 0; i < colorChips.size(); i++) {
            Button chip = colorChips.get(i);
            boolean selected = i == selectedColorMode;
            int rgb = MeteorStyle.colorRgb(i, selectedCustomHue, 0.30f, 0f);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.argb(selected ? 110 : 46,
                    Color.red(rgb), Color.green(rgb), Color.blue(rgb)));
            bg.setCornerRadius(dp(21));
            bg.setStroke(dp(selected ? 3 : 1),
                    selected ? colorGold : colorBorder);
            chip.setBackground(bg);
            chip.setTextColor(colorText);
            chip.setTypeface(selected
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (hueValueView != null) {
            boolean custom = selectedColorMode == MeteorStyle.COLOR_KHUSUS;
            hueValueView.setText(custom
                    ? SettingsSelection.hueLabel(selectedCustomHue)
                    : "Geser untuk warna khusus");
            int rgb = MeteorStyle.colorRgb(
                    selectedColorMode, selectedCustomHue, 0.35f, 0f);
            hueValueView.setTextColor(Color.rgb(
                    Color.red(rgb), Color.green(rgb), Color.blue(rgb)));
        }
        applyPreviewStyle();
    }

    /** Pratinjau selalu memakai pengaturan terpilih saat ini. */
    private void applyPreviewStyle() {
        if (previewView == null) return;
        previewView.applyStyle(selectedCount, selectedColorMode,
                selectedCustomHue, selectedSpeed, dp(selectedThickness),
                selectedGlow);
    }

    // ---------- Perilaku ----------

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openedForOverlayPermission = intent != null
                && intent.getBooleanExtra(
                        PingControl.EXTRA_OPEN_OVERLAY_SETTINGS, false);
        if (openedForOverlayPermission && !Settings.canDrawOverlays(this)) {
            openOverlaySettings();
        } else {
            maybeAutoStart();
        }
    }

    private void maybeAutoStart() {
        if (!selectedEnabled) return;
        if (!AutoStartPolicy.shouldStartOnOpen(
                PingControl.isAutoEnabled(this),
                Settings.canDrawOverlays(this), autoStartAttempted)) {
            return;
        }
        autoStartAttempted = true;
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        }
        if (!OverlayService.running) {
            PingControl.start(this);
        }
    }

    private void openBatterySettings() {
        try {
            startActivity(new Intent(
                    Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            toast("Cari M-Ping, lalu pilih Tidak dibatasi");
        } catch (RuntimeException e) {
            openAppInfo();
        }
    }

    private void openAppInfo() {
        Intent intent = new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
        toast("Cari menu Autostart/Baterai untuk M-Ping");
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }

    /**
     * Simpan tampilan pilihan, perbarui pratinjau, dan terapkan seketika
     * ke M-Ping yang berjalan tanpa memulai ulang sesi ping/statistik.
     */
    private void applySelectedStyleLive() {
        applyPreviewStyle();
        SharedPreferences prefs = getSharedPreferences(
                OverlayService.PREFS, MODE_PRIVATE);
        boolean savedEnabled = prefs.getBoolean(
                OverlayService.KEY_ENABLED, MeteorStyle.DEFAULT_ENABLED);
        int savedCount = MeteorStyle.normalizeCount(
                prefs.getInt(OverlayService.KEY_COUNT,
                        MeteorStyle.DEFAULT_COUNT));
        int savedColorMode = MeteorStyle.normalizeColorMode(
                prefs.getInt(OverlayService.KEY_COLOR_MODE,
                        MeteorStyle.DEFAULT_COLOR_MODE));
        int savedCustomHue = MeteorStyle.normalizeHue(
                prefs.getInt(OverlayService.KEY_CUSTOM_HUE,
                        MeteorStyle.DEFAULT_CUSTOM_HUE));
        int savedSpeed = MeteorStyle.normalizeSpeed(
                prefs.getInt(OverlayService.KEY_SPEED,
                        MeteorStyle.DEFAULT_SPEED));
        int savedThickness = MeteorStyle.normalizeThicknessDp(
                prefs.getInt(OverlayService.KEY_THICKNESS_DP,
                        MeteorStyle.DEFAULT_THICKNESS_DP));
        int savedGlow = MeteorStyle.normalizeGlow(
                prefs.getInt(OverlayService.KEY_GLOW,
                        MeteorStyle.DEFAULT_GLOW));
        if (selectedEnabled == savedEnabled
                && selectedCount == savedCount
                && selectedColorMode == savedColorMode
                && selectedCustomHue == savedCustomHue
                && selectedSpeed == savedSpeed
                && selectedThickness == savedThickness
                && selectedGlow == savedGlow) return;
        prefs.edit()
                .putBoolean(OverlayService.KEY_ENABLED, selectedEnabled)
                .putInt(OverlayService.KEY_COUNT, selectedCount)
                .putInt(OverlayService.KEY_COLOR_MODE, selectedColorMode)
                .putInt(OverlayService.KEY_CUSTOM_HUE, selectedCustomHue)
                .putInt(OverlayService.KEY_SPEED, selectedSpeed)
                .putInt(OverlayService.KEY_THICKNESS_DP, selectedThickness)
                .putInt(OverlayService.KEY_GLOW, selectedGlow)
                .apply();
        if (!OverlayService.running) return;
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction(OverlayService.ACTION_APPLY_STYLE);
        putStyleExtras(intent);
        try {
            startForegroundService(intent);
        } catch (RuntimeException ignored) {
            // Pilihan sudah tersimpan; sesi berikutnya akan memakainya.
        }
    }

    private void putStyleExtras(Intent intent) {
        intent.putExtra(OverlayService.EXTRA_ENABLED, selectedEnabled);
        intent.putExtra(OverlayService.EXTRA_COUNT, selectedCount);
        intent.putExtra(OverlayService.EXTRA_COLOR_MODE, selectedColorMode);
        intent.putExtra(OverlayService.EXTRA_CUSTOM_HUE, selectedCustomHue);
        intent.putExtra(OverlayService.EXTRA_SPEED, selectedSpeed);
        intent.putExtra(OverlayService.EXTRA_THICKNESS_DP, selectedThickness);
        intent.putExtra(OverlayService.EXTRA_GLOW, selectedGlow);
    }

    private String readTargetOrToast() {
        String target = targetInput.getText().toString().trim();
        String error = PingEngine.validateTarget(target);
        if (error != null) {
            toast(error);
            return null;
        }
        return target;
    }

    private void saveSettings(String target) {
        getSharedPreferences(OverlayService.PREFS, MODE_PRIVATE).edit()
                .putString(OverlayService.KEY_TARGET, target)
                .putInt(OverlayService.KEY_INTERVAL, selectedInterval)
                .putString(OverlayService.KEY_MODE, selectedMode)
                .putBoolean(OverlayService.KEY_ENABLED, selectedEnabled)
                .putInt(OverlayService.KEY_COUNT, selectedCount)
                .putInt(OverlayService.KEY_COLOR_MODE, selectedColorMode)
                .putInt(OverlayService.KEY_CUSTOM_HUE, selectedCustomHue)
                .putInt(OverlayService.KEY_SPEED, selectedSpeed)
                .putInt(OverlayService.KEY_THICKNESS_DP, selectedThickness)
                .putInt(OverlayService.KEY_GLOW, selectedGlow)
                .apply();
    }

    private void openOverlaySettings() {
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
        toast("Aktifkan izin untuk M-Ping, lalu kembali ke sini");
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        } else {
            toast("Izin notifikasi sudah aktif");
        }
    }

    private void startOverlay() {
        String target = readTargetOrToast();
        if (target == null) return;
        if (!selectedEnabled) {
            toast("Nyalakan saklar Meteor keliling dulu ya");
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            toast("Beri izin tampil di atas aplikasi lain dulu ya");
            openOverlaySettings();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        }
        saveSettings(target);
        autoStartAttempted = true;
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction(OverlayService.ACTION_START);
        intent.putExtra(OverlayService.EXTRA_TARGET, target);
        intent.putExtra(OverlayService.EXTRA_INTERVAL_MS, selectedInterval);
        intent.putExtra(OverlayService.EXTRA_MODE, selectedMode);
        putStyleExtras(intent);
        startForegroundService(intent);
        toast("M-Ping jalan: " + target + " tiap "
                + SettingsSelection.intervalLabel(selectedInterval) + " ("
                + PingEngine.modeLabel(selectedMode) + ")");
        // M-Ping sudah jalan di service: tutup halaman ini supaya
        // Activity tidak tertahan di RAM. Pengaturan tetap bisa dibuka
        // lagi dari ikon aplikasi, tile, atau notifikasi. Bila izin
        // notifikasi masih diminta, tetap di sini agar dialognya tidak
        // ikut tertutup.
        if (Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            finish();
        }
    }

    private void testOnce() {
        final String target = readTargetOrToast();
        if (target == null || testBusy) return;
        final String mode = selectedMode;
        testBusy = true;
        testLast = "Menguji " + target + "…";
        refreshStatus();
        new Thread(null, new Runnable() {
            @Override
            public void run() {
                final PingEngine.Result result =
                        PingEngine.pingOnceMode(target, 3000, mode);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        testBusy = false;
                        if (!result.method.equals(testMethod)) {
                            // Metode berganti: jangan campur statistik.
                            testStats.reset();
                            testMethod = result.method;
                        }
                        testStats.add(result);
                        testLast = target + " → " + result.display()
                                + " (" + result.methodLabel() + ")";
                        refreshStatus();
                    }
                });
            }
        }, "mping-ping-test", 256 * 1024).start();
    }

    private static String setTextIfChanged(TextView view, String last,
                                           String text) {
        if (!text.equals(last)) {
            view.setText(text);
            return text;
        }
        return last;
    }

    private void refreshStatus() {
        if (statusView == null) return;
        boolean overlayOk = Settings.canDrawOverlays(this);
        String notif = "tidak perlu";
        if (Build.VERSION.SDK_INT >= 33) {
            notif = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED ? "aktif" : "belum";
        }
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean batteryUnrestricted = pm != null
                && pm.isIgnoringBatteryOptimizations(getPackageName());
        boolean autoEnabled = PingControl.isAutoEnabled(this);

        setTextIfChanged(overlayValueView,
                overlayValueView.getText().toString(),
                overlayOk ? "aktif" : "BELUM aktif");
        overlayValueView.setTextColor(overlayOk ? colorTeal : colorGold);
        setTextIfChanged(notifValueView,
                notifValueView.getText().toString(), notif);
        setTextIfChanged(autoValueView,
                autoValueView.getText().toString(),
                autoEnabled ? "aktif" : "mati");
        setTextIfChanged(batteryValueView,
                batteryValueView.getText().toString(),
                batteryUnrestricted ? "ya" : "belum");
        if (autoSwitch != null && autoSwitch.isChecked() != autoEnabled) {
            // Samakan saklar tanpa memicu toast/aksi pengguna.
            autoSwitch.setOnCheckedChangeListener(null);
            autoSwitch.setChecked(autoEnabled);
            autoSwitch.setOnCheckedChangeListener(autoSwitchListener);
        }

        String visualStatus;
        if (!OverlayService.running) {
            visualStatus = "○ M-Ping mati";
        } else if (selectedEnabled) {
            visualStatus = "● " + selectedCount + " meteor "
                    + SettingsSelection.colorFullLabel(selectedColorMode)
                    + " jalan";
        } else {
            visualStatus = "● M-Ping siap — meteor mati";
        }
        lastStatusText = setTextIfChanged(statusView, lastStatusText,
                OverlayService.running
                        ? visualStatus + " — " + OverlayService.currentTarget
                        + " • " + PingEngine.modeLabel(
                                OverlayService.currentMode)
                        : visualStatus);
        String startLabel = OverlayService.running
                ? "Terapkan Pengaturan Baru" : "Mulai M-Ping";
        if (!startLabel.equals(startButton.getText().toString())) {
            startButton.setText(startLabel);
        }

        // RAM proses asli (PSS), diperbarui hemat: paling cepat tiap 4
        // detik dan hanya saat halaman ini terlihat.
        long now = System.currentTimeMillis();
        if (now - lastRamUpdate >= 4000) {
            lastRamUpdate = now;
            Debug.getMemoryInfo(memoryInfo);
            lastRamText = setTextIfChanged(ramValueView, lastRamText,
                    PingEngine.formatPssMb(memoryInfo.getTotalPss()));
        }

        if (OverlayService.running) {
            lastResultText = setTextIfChanged(resultView, lastResultText,
                    "Terakhir: " + OverlayService.lastDisplay
                    + (OverlayService.lastMethod.isEmpty()
                            ? "" : " (" + OverlayService.lastMethod + ")"));
            lastStatsText = setTextIfChanged(statsView, lastStatsText,
                    OverlayService.statsSummary);
        } else {
            lastResultText = setTextIfChanged(
                    resultView, lastResultText, testLast);
            lastStatsText = setTextIfChanged(
                    statsView, lastStatsText, testStats.summary());
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        lastRamUpdate = 0;
        handler.post(refresher);
        if (previewView != null) {
            applyPreviewStyle();
            previewView.setMeteorShown(true);
        }
        maybeAutoStart();
        refreshStatus();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresher);
        if (previewView != null) {
            previewView.stopAnimation();
        }
        super.onPause();
    }
}
