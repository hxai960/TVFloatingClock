package vn.tvfloatingclock.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;

public class ClockConfig {

    private static final String PREFS_NAME = "tv_floating_clock_prefs";

    private static final String KEY_STYLE = "style";
    private static final String KEY_SIZE_PERCENT = "size_percent";
    private static final String KEY_OPACITY_PERCENT = "opacity_percent";
    private static final String KEY_ACCENT_COLOR = "accent_color";
    private static final String KEY_BG_MODE = "bg_mode";
    private static final String KEY_POSITION = "position";
    private static final String KEY_MARGIN_X = "margin_x";
    private static final String KEY_MARGIN_Y = "margin_y";
    private static final String KEY_IS_24H = "is_24h";
    private static final String KEY_SHOW_SECONDS = "show_seconds";
    private static final String KEY_SHOW_DATE = "show_date";
    private static final String KEY_BURN_IN_PROTECT = "burn_in_protect";
    private static final String KEY_AUTO_START = "auto_start";
    private static final String KEY_DRAGGABLE = "draggable";
    private static final String KEY_SERVICE_ENABLED = "service_enabled";

    // 9-point TV screen snap positions
    public static final int POS_TOP_LEFT = 0;
    public static final int POS_TOP_CENTER = 1;
    public static final int POS_TOP_RIGHT = 2;
    public static final int POS_CENTER_LEFT = 3;
    public static final int POS_CENTER = 4;
    public static final int POS_CENTER_RIGHT = 5;
    public static final int POS_BOTTOM_LEFT = 6;
    public static final int POS_BOTTOM_CENTER = 7;
    public static final int POS_BOTTOM_RIGHT = 8;

    // Background modes
    public static final int BG_AUTO = 0;
    public static final int BG_TRANSPARENT = 1;
    public static final int BG_GLASS = 2;
    public static final int BG_DARK = 3;

    public static final int[] ACCENT_PALETTE = {
            0xFFFFFFFF, // Trắng băng
            0xFF38BDF8, // Xanh cyan
            0xFF34D399, // Xanh ngọc
            0xFFFBBF24, // Vàng hổ phách
            0xFFFB7185, // Hồng san hô
            0xFFA78BFA, // Tím pastel
            0xFFF97316, // Cam rực
            0xFFEF4444  // Đỏ nổi bật
    };

    public static final String[] ACCENT_NAMES = {
            "Trắng", "Cyan", "Ngọc", "Vàng", "San hô", "Tím", "Cam", "Đỏ"
    };

    public static final String[] POSITION_LABELS = {
            "Trên trái", "Trên giữa", "Trên phải",
            "Giữa trái", "Chính giữa", "Giữa phải",
            "Dưới trái", "Dưới giữa", "Dưới phải"
    };

    public static final String[] BG_MODE_LABELS = {
            "Mặc định", "Trong suốt", "Kính mờ", "Nền tối"
    };

    public static final int MIN_SIZE = 60;
    public static final int MAX_SIZE = 250;
    public static final int MIN_OPACITY = 20;
    public static final int MAX_OPACITY = 100;

    public ClockStyle style = ClockStyle.DIGITAL;
    public int sizePercent = 110;
    public int opacityPercent = 90;
    public int accentColor = ACCENT_PALETTE[1];
    public int bgMode = BG_AUTO;
    public int position = POS_TOP_RIGHT;
    public int marginX = 28; // dp
    public int marginY = 22; // dp
    public boolean is24Hour = true;
    public boolean showSeconds = true;
    public boolean showDate = true;
    public boolean burnInProtect = true;
    public boolean autoStartOnBoot = false;
    public boolean draggable = false;
    public boolean serviceEnabled = false;

    public static ClockConfig load(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        ClockConfig c = new ClockConfig();
        c.style = ClockStyle.fromId(sp.getString(KEY_STYLE, ClockStyle.DIGITAL.id));
        c.sizePercent = clamp(sp.getInt(KEY_SIZE_PERCENT, 110), MIN_SIZE, MAX_SIZE);
        c.opacityPercent = clamp(sp.getInt(KEY_OPACITY_PERCENT, 90), MIN_OPACITY, MAX_OPACITY);
        c.accentColor = sp.getInt(KEY_ACCENT_COLOR, ACCENT_PALETTE[1]);
        c.bgMode = clamp(sp.getInt(KEY_BG_MODE, BG_AUTO), 0, BG_MODE_LABELS.length - 1);
        c.position = clamp(sp.getInt(KEY_POSITION, POS_TOP_RIGHT), 0, 8);
        c.marginX = clamp(sp.getInt(KEY_MARGIN_X, 28), 0, 240);
        c.marginY = clamp(sp.getInt(KEY_MARGIN_Y, 22), 0, 180);
        c.is24Hour = sp.getBoolean(KEY_IS_24H, true);
        c.showSeconds = sp.getBoolean(KEY_SHOW_SECONDS, true);
        c.showDate = sp.getBoolean(KEY_SHOW_DATE, true);
        c.burnInProtect = sp.getBoolean(KEY_BURN_IN_PROTECT, true);
        c.autoStartOnBoot = sp.getBoolean(KEY_AUTO_START, false);
        c.draggable = sp.getBoolean(KEY_DRAGGABLE, false);
        c.serviceEnabled = sp.getBoolean(KEY_SERVICE_ENABLED, false);
        return c;
    }

    public void save(Context context) {
        SharedPreferences.Editor ed = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit();
        ed.putString(KEY_STYLE, style.id);
        ed.putInt(KEY_SIZE_PERCENT, clamp(sizePercent, MIN_SIZE, MAX_SIZE));
        ed.putInt(KEY_OPACITY_PERCENT, clamp(opacityPercent, MIN_OPACITY, MAX_OPACITY));
        ed.putInt(KEY_ACCENT_COLOR, accentColor);
        ed.putInt(KEY_BG_MODE, bgMode);
        ed.putInt(KEY_POSITION, clamp(position, 0, 8));
        ed.putInt(KEY_MARGIN_X, clamp(marginX, 0, 240));
        ed.putInt(KEY_MARGIN_Y, clamp(marginY, 0, 180));
        ed.putBoolean(KEY_IS_24H, is24Hour);
        ed.putBoolean(KEY_SHOW_SECONDS, showSeconds);
        ed.putBoolean(KEY_SHOW_DATE, showDate);
        ed.putBoolean(KEY_BURN_IN_PROTECT, burnInProtect);
        ed.putBoolean(KEY_AUTO_START, autoStartOnBoot);
        ed.putBoolean(KEY_DRAGGABLE, draggable);
        ed.putBoolean(KEY_SERVICE_ENABLED, serviceEnabled);
        ed.apply();
    }

    public static void setServiceEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SERVICE_ENABLED, enabled)
                .apply();
    }

    public int getGravity() {
        int horiz;
        int col = position % 3;
        if (col == 0) horiz = Gravity.START;
        else if (col == 1) horiz = Gravity.CENTER_HORIZONTAL;
        else horiz = Gravity.END;

        int vert;
        int row = position / 3;
        if (row == 0) vert = Gravity.TOP;
        else if (row == 1) vert = Gravity.CENTER_VERTICAL;
        else vert = Gravity.BOTTOM;

        return horiz | vert;
    }

    public int getHorizontalIndex() {
        return position % 3;
    }

    public int getVerticalIndex() {
        return position / 3;
    }

    public ClockConfig copy() {
        ClockConfig c = new ClockConfig();
        c.style = this.style;
        c.sizePercent = this.sizePercent;
        c.opacityPercent = this.opacityPercent;
        c.accentColor = this.accentColor;
        c.bgMode = this.bgMode;
        c.position = this.position;
        c.marginX = this.marginX;
        c.marginY = this.marginY;
        c.is24Hour = this.is24Hour;
        c.showSeconds = this.showSeconds;
        c.showDate = this.showDate;
        c.burnInProtect = this.burnInProtect;
        c.autoStartOnBoot = this.autoStartOnBoot;
        c.draggable = this.draggable;
        c.serviceEnabled = this.serviceEnabled;
        return c;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
