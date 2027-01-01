package vn.tvfloatingclock.app;

public enum ClockStyle {
    DIGITAL("DIGITAL", "Số LED", "Kiểu điện tử hiện đại"),
    ANALOG("ANALOG", "Kim cổ điển", "Mặt tròn thanh lịch"),
    FLIP("FLIP", "Lật số", "Phong cách retro 3D"),
    MINIMAL("MINIMAL", "Tối giản", "Kính mờ trong suốt");

    public final String id;
    public final String label;
    public final String description;

    ClockStyle(String id, String label, String description) {
        this.id = id;
        this.label = label;
        this.description = description;
    }

    public static ClockStyle fromId(String id) {
        if (id == null) return DIGITAL;
        for (ClockStyle style : values()) {
            if (style.id.equals(id)) return style;
        }
        return DIGITAL;
    }

    public ClockStyle next() {
        ClockStyle[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public ClockStyle prev() {
        ClockStyle[] all = values();
        return all[(ordinal() - 1 + all.length) % all.length];
    }
}
