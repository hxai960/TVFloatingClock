package vn.tvfloatingclock.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.StateSet;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQUEST_OVERLAY_PERMISSION = 1001;
    private static final int REQUEST_POST_NOTIFICATIONS = 1002;

    private ClockConfig config;

    private TextView tvStatusBadge;
    private Button btnToggleService;
    private LinearLayout permissionCard;
    private PreviewFrameView previewFrame;
    private TextView tvSummary;

    private View styleDigital, styleAnalog, styleFlip, styleMinimal;
    private TextView tvSizeValue, tvOpacityValue, tvPositionName, tvMxValue, tvMyValue;
    private Button opt24h, optSeconds, optDate, optBurnIn, optAutoStart, optDraggable;

    private View[] swatchViews;
    private Button[] bgModeButtons;
    private Button[] posButtons;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateServiceStatusUI();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        config = ClockConfig.load(this);

        bindViews();
        buildColorSwatches();
        buildBgModeButtons();
        buildPositionGrid();
        setupListeners();
        refreshAllUI();

        // Focus primary button for immediate TV remote usability
        btnToggleService.post(() -> btnToggleService.requestFocus());

        // Ask notification permission politely on Android 13+
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQUEST_POST_NOTIFICATIONS);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(FloatingClockService.ACTION_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stateReceiver, filter);
        }
        updatePermissionUI();
        updateServiceStatusUI();
        if (previewFrame != null) {
            previewFrame.updateConfig(config);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(stateReceiver);
        } catch (IllegalArgumentException ignored) {
        }
    }

    private void bindViews() {
        tvStatusBadge = findViewById(R.id.tv_status_badge);
        btnToggleService = findViewById(R.id.btn_toggle_service);
        permissionCard = findViewById(R.id.permission_card);
        previewFrame = findViewById(R.id.preview_frame);
        tvSummary = findViewById(R.id.tv_summary);

        styleDigital = findViewById(R.id.style_digital);
        styleAnalog = findViewById(R.id.style_analog);
        styleFlip = findViewById(R.id.style_flip);
        styleMinimal = findViewById(R.id.style_minimal);

        tvSizeValue = findViewById(R.id.tv_size_value);
        tvOpacityValue = findViewById(R.id.tv_opacity_value);
        tvPositionName = findViewById(R.id.tv_position_name);
        tvMxValue = findViewById(R.id.tv_mx_value);
        tvMyValue = findViewById(R.id.tv_my_value);

        opt24h = findViewById(R.id.opt_24h);
        optSeconds = findViewById(R.id.opt_seconds);
        optDate = findViewById(R.id.opt_date);
        optBurnIn = findViewById(R.id.opt_burnin);
        optAutoStart = findViewById(R.id.opt_autostart);
        optDraggable = findViewById(R.id.opt_draggable);
    }

    private void buildColorSwatches() {
        LinearLayout row = findViewById(R.id.color_swatch_row);
        row.removeAllViews();
        int count = ClockConfig.ACCENT_PALETTE.length;
        swatchViews = new View[count];
        float d = getResources().getDisplayMetrics().density;

        for (int i = 0; i < count; i++) {
            final int color = ClockConfig.ACCENT_PALETTE[i];
            View swatch = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(32 * d), 1f);
            lp.setMargins(i == 0 ? 0 : Math.round(4 * d), 0, Math.round(4 * d), 0);
            swatch.setLayoutParams(lp);
            swatch.setFocusable(true);
            swatch.setClickable(true);
            swatch.setContentDescription(ClockConfig.ACCENT_NAMES[i]);
            swatch.setBackground(createSwatchDrawable(color, d));
            swatch.setOnClickListener(v -> {
                config.accentColor = color;
                applyAndPersist();
            });
            row.addView(swatch);
            swatchViews[i] = swatch;
        }
    }

    private StateListDrawable createSwatchDrawable(int color, float d) {
        StateListDrawable sld = new StateListDrawable();

        GradientDrawable focusedSelected = new GradientDrawable();
        focusedSelected.setShape(GradientDrawable.RECTANGLE);
        focusedSelected.setCornerRadius(8 * d);
        focusedSelected.setColor(color);
        focusedSelected.setStroke(Math.round(3.5f * d), Color.WHITE);
        sld.addState(new int[]{android.R.attr.state_focused, android.R.attr.state_selected}, focusedSelected);

        GradientDrawable focused = new GradientDrawable();
        focused.setShape(GradientDrawable.RECTANGLE);
        focused.setCornerRadius(8 * d);
        focused.setColor(color);
        focused.setStroke(Math.round(3 * d), Color.WHITE);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);

        GradientDrawable selected = new GradientDrawable();
        selected.setShape(GradientDrawable.RECTANGLE);
        selected.setCornerRadius(8 * d);
        selected.setColor(color);
        selected.setStroke(Math.round(3 * d), 0xFF38BDF8);
        sld.addState(new int[]{android.R.attr.state_selected}, selected);

        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.RECTANGLE);
        normal.setCornerRadius(8 * d);
        normal.setColor(color);
        normal.setStroke(Math.round(1 * d), 0x44FFFFFF);
        sld.addState(StateSet.WILD_CARD, normal);

        return sld;
    }

    private void buildBgModeButtons() {
        LinearLayout row = findViewById(R.id.bg_mode_row);
        row.removeAllViews();
        int count = ClockConfig.BG_MODE_LABELS.length;
        bgModeButtons = new Button[count];
        float d = getResources().getDisplayMetrics().density;

        for (int i = 0; i < count; i++) {
            final int mode = i;
            Button btn = new Button(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(32 * d), 1f);
            lp.setMargins(0, 0, i == count - 1 ? 0 : Math.round(6 * d), 0);
            btn.setLayoutParams(lp);
            btn.setBackgroundResource(R.drawable.btn_card_selector);
            btn.setText(ClockConfig.BG_MODE_LABELS[i]);
            btn.setTextColor(0xFFF8FAFC);
            btn.setTextSize(10.5f);
            btn.setAllCaps(false);
            btn.setFocusable(true);
            btn.setStateListAnimator(null);
            btn.setOnClickListener(v -> {
                config.bgMode = mode;
                applyAndPersist();
            });
            row.addView(btn);
            bgModeButtons[i] = btn;
        }
    }

    private void buildPositionGrid() {
        LinearLayout grid = findViewById(R.id.position_grid);
        grid.removeAllViews();
        posButtons = new Button[9];
        String[] arrows = {"↖", "↑", "↗", "←", "●", "→", "↙", "↓", "↘"};
        float d = getResources().getDisplayMetrics().density;

        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            for (int c = 0; c < 3; c++) {
                final int idx = r * 3 + c;
                Button btn = new Button(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Math.round(44 * d), Math.round(34 * d));
                lp.setMargins(Math.round(2 * d), Math.round(2 * d), Math.round(2 * d), Math.round(2 * d));
                btn.setLayoutParams(lp);
                btn.setPadding(0, 0, 0, 0);
                btn.setBackgroundResource(R.drawable.btn_card_selector);
                btn.setText(arrows[idx]);
                btn.setTextColor(0xFFF8FAFC);
                btn.setTextSize(14f);
                btn.setFocusable(true);
                btn.setStateListAnimator(null);
                btn.setContentDescription(ClockConfig.POSITION_LABELS[idx]);
                btn.setOnClickListener(v -> {
                    config.position = idx;
                    applyAndPersist();
                });
                row.addView(btn);
                posButtons[idx] = btn;
            }
            grid.addView(row);
        }
    }

    private void setupListeners() {
        btnToggleService.setOnClickListener(v -> {
            if (FloatingClockService.isRunning()) {
                FloatingClockService.stopOverlay(this);
            } else {
                if (!FloatingClockService.canDrawOverlays(this)) {
                    openOverlayPermissionSettings();
                    return;
                }
                FloatingClockService.startOverlay(this);
            }
        });

        findViewById(R.id.btn_grant_permission).setOnClickListener(v -> openOverlayPermissionSettings());

        // Styles
        styleDigital.setOnClickListener(v -> { config.style = ClockStyle.DIGITAL; applyAndPersist(); });
        styleAnalog.setOnClickListener(v -> { config.style = ClockStyle.ANALOG; applyAndPersist(); });
        styleFlip.setOnClickListener(v -> { config.style = ClockStyle.FLIP; applyAndPersist(); });
        styleMinimal.setOnClickListener(v -> { config.style = ClockStyle.MINIMAL; applyAndPersist(); });

        // Size steppers & presets
        findViewById(R.id.btn_size_minus).setOnClickListener(v -> changeSize(-10));
        findViewById(R.id.btn_size_plus).setOnClickListener(v -> changeSize(10));
        findViewById(R.id.btn_size_s).setOnClickListener(v -> { config.sizePercent = 80; applyAndPersist(); });
        findViewById(R.id.btn_size_m).setOnClickListener(v -> { config.sizePercent = 110; applyAndPersist(); });
        findViewById(R.id.btn_size_l).setOnClickListener(v -> { config.sizePercent = 150; applyAndPersist(); });
        findViewById(R.id.btn_size_xl).setOnClickListener(v -> { config.sizePercent = 200; applyAndPersist(); });

        // Opacity steppers
        findViewById(R.id.btn_opacity_minus).setOnClickListener(v -> changeOpacity(-10));
        findViewById(R.id.btn_opacity_plus).setOnClickListener(v -> changeOpacity(10));

        // Margin steppers
        findViewById(R.id.btn_mx_minus).setOnClickListener(v -> changeMarginX(-8));
        findViewById(R.id.btn_mx_plus).setOnClickListener(v -> changeMarginX(8));
        findViewById(R.id.btn_my_minus).setOnClickListener(v -> changeMarginY(-8));
        findViewById(R.id.btn_my_plus).setOnClickListener(v -> changeMarginY(8));

        // Display & system toggles
        opt24h.setOnClickListener(v -> { config.is24Hour = !config.is24Hour; applyAndPersist(); });
        optSeconds.setOnClickListener(v -> { config.showSeconds = !config.showSeconds; applyAndPersist(); });
        optDate.setOnClickListener(v -> { config.showDate = !config.showDate; applyAndPersist(); });
        optBurnIn.setOnClickListener(v -> { config.burnInProtect = !config.burnInProtect; applyAndPersist(); });
        optAutoStart.setOnClickListener(v -> { config.autoStartOnBoot = !config.autoStartOnBoot; applyAndPersist(); });
        optDraggable.setOnClickListener(v -> { config.draggable = !config.draggable; applyAndPersist(); });

        findViewById(R.id.btn_reset).setOnClickListener(v -> {
            boolean keepRunning = config.serviceEnabled;
            config = new ClockConfig();
            config.serviceEnabled = keepRunning;
            applyAndPersist();
            Toast.makeText(this, "Đã khôi phục cài đặt mặc định", Toast.LENGTH_SHORT).show();
        });
    }

    private void changeSize(int delta) {
        config.sizePercent = Math.max(ClockConfig.MIN_SIZE,
                Math.min(ClockConfig.MAX_SIZE, config.sizePercent + delta));
        applyAndPersist();
    }

    private void changeOpacity(int delta) {
        config.opacityPercent = Math.max(ClockConfig.MIN_OPACITY,
                Math.min(ClockConfig.MAX_OPACITY, config.opacityPercent + delta));
        applyAndPersist();
    }

    private void changeMarginX(int delta) {
        config.marginX = Math.max(0, Math.min(240, config.marginX + delta));
        applyAndPersist();
    }

    private void changeMarginY(int delta) {
        config.marginY = Math.max(0, Math.min(180, config.marginY + delta));
        applyAndPersist();
    }

    private void applyAndPersist() {
        config.save(this);
        FloatingClockService.notifyConfigUpdated(this);
        refreshAllUI();
    }

    private void refreshAllUI() {
        styleDigital.setSelected(config.style == ClockStyle.DIGITAL);
        styleAnalog.setSelected(config.style == ClockStyle.ANALOG);
        styleFlip.setSelected(config.style == ClockStyle.FLIP);
        styleMinimal.setSelected(config.style == ClockStyle.MINIMAL);

        tvSizeValue.setText(config.sizePercent + "%");
        tvOpacityValue.setText(config.opacityPercent + "%");
        tvPositionName.setText("Vị trí: " + ClockConfig.POSITION_LABELS[config.position]);
        tvMxValue.setText(config.marginX + "dp");
        tvMyValue.setText(config.marginY + "dp");

        for (int i = 0; i < swatchViews.length; i++) {
            swatchViews[i].setSelected(ClockConfig.ACCENT_PALETTE[i] == config.accentColor);
        }
        for (int i = 0; i < bgModeButtons.length; i++) {
            bgModeButtons[i].setSelected(i == config.bgMode);
        }
        for (int i = 0; i < posButtons.length; i++) {
            posButtons[i].setSelected(i == config.position);
        }

        opt24h.setText("Định dạng: " + (config.is24Hour ? "24 giờ" : "12 giờ"));
        opt24h.setSelected(config.is24Hour);

        optSeconds.setText("Hiện giây: " + (config.showSeconds ? "BẬT" : "TẮT"));
        optSeconds.setSelected(config.showSeconds);

        optDate.setText("Hiện ngày: " + (config.showDate ? "BẬT" : "TẮT"));
        optDate.setSelected(config.showDate);

        optBurnIn.setText("Chống lưu ảnh OLED: " + (config.burnInProtect ? "BẬT" : "TẮT"));
        optBurnIn.setSelected(config.burnInProtect);

        optAutoStart.setText("Tự bật cùng TV: " + (config.autoStartOnBoot ? "BẬT" : "TẮT"));
        optAutoStart.setSelected(config.autoStartOnBoot);

        optDraggable.setText("Kéo bằng chuột: " + (config.draggable ? "BẬT" : "TẮT"));
        optDraggable.setSelected(config.draggable);

        previewFrame.updateConfig(config);
        tvSummary.setText(config.style.label
                + " • " + config.sizePercent + "%"
                + " • Độ mờ " + config.opacityPercent + "%"
                + " • " + ClockConfig.POSITION_LABELS[config.position]);

        updatePermissionUI();
        updateServiceStatusUI();
    }

    private void updatePermissionUI() {
        boolean granted = FloatingClockService.canDrawOverlays(this);
        permissionCard.setVisibility(granted ? View.GONE : View.VISIBLE);
    }

    private void updateServiceStatusUI() {
        boolean active = FloatingClockService.isRunning();
        if (active) {
            tvStatusBadge.setText(R.string.status_running);
            tvStatusBadge.setTextColor(0xFF22C55E);
            btnToggleService.setText(R.string.btn_stop_clock);
            btnToggleService.setBackgroundResource(R.drawable.btn_stop_selector);
        } else {
            tvStatusBadge.setText(R.string.status_stopped);
            tvStatusBadge.setTextColor(0xFF94A3B8);
            btnToggleService.setText(R.string.btn_start_clock);
            btnToggleService.setBackgroundResource(R.drawable.btn_primary_selector);
        }
    }

    private void openOverlayPermissionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION);
        } catch (ActivityNotFoundException e) {
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
                        REQUEST_OVERLAY_PERMISSION);
            } catch (ActivityNotFoundException e2) {
                Toast.makeText(this,
                        "TV không mở được trang cấp quyền. Vui lòng cấp qua ADB: appops set vn.tvfloatingclock.app SYSTEM_ALERT_WINDOW allow",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OVERLAY_PERMISSION) {
            updatePermissionUI();
            if (FloatingClockService.canDrawOverlays(this)) {
                Toast.makeText(this, "Đã cấp quyền hiển thị! Đang bật đồng hồ nổi...", Toast.LENGTH_SHORT).show();
                FloatingClockService.startOverlay(this);
            }
        }
    }
}
