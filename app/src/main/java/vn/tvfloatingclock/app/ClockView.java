package vn.tvfloatingclock.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import java.util.Calendar;
import java.util.Locale;

/**
 * Custom Canvas View rendering four distinct TV-friendly clock styles:
 * - DIGITAL: Crisp beveled 7-segment LED display with subtle ghost segments & soft glow
 * - ANALOG: Classic dial with 60 precision ticks, luminous hands, optional date badge
 * - FLIP: Retro split-flap tiles with 3D vertical fold animation on digit change
 * - MINIMAL: Translucent frosted glass pill with clean modern typography
 */
public class ClockView extends View {

    private static final String[] VN_DAYS = {
            "", "CN", "Th 2", "Th 3", "Th 4", "Th 5", "Th 6", "Th 7"
    };

    private static final String[] VN_DAYS_LONG = {
            "", "CHỦ NHẬT", "THỨ HAI", "THỨ BA", "THỨ TƯ", "THỨ NĂM", "THỨ SÁU", "THỨ BẢY"
    };

    // 7-segment bitmask order: A(top), B(top-right), C(bot-right), D(bot), E(bot-left), F(top-left), G(mid)
    private static final boolean[][] SEGMENTS = {
            {true, true, true, true, true, true, false},     // 0
            {false, true, true, false, false, false, false}, // 1
            {true, true, false, true, true, false, true},    // 2
            {true, true, true, true, false, false, true},    // 3
            {false, true, true, false, false, true, true},   // 4
            {true, false, true, true, false, true, true},    // 5
            {true, false, true, true, true, true, true},     // 6
            {true, true, true, false, false, false, false},  // 7
            {true, true, true, true, true, true, true},      // 8
            {true, true, true, true, false, true, true}      // 9
    };

    private ClockConfig config = new ClockConfig();
    private float previewScale = 1.0f;
    private boolean selfTicking = false;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tempRect = new RectF();
    private final RectF cardRect = new RectF();
    private final Rect textBounds = new Rect();
    private final Path segPath = new Path();

    private final Typeface boldCondensed;
    private final Typeface lightSans;
    private final Typeface mediumSans;

    private int curHour = 0;
    private int curMinute = 0;
    private int curSecond = 0;
    private int curDayOfWeek = 1;
    private int curDay = 1;
    private int curMonth = 1;
    private int curYear = 2027;
    private boolean isPm = false;
    private boolean colonVisible = true;

    // Flip animation state
    private String prevHourStr = "00";
    private String prevMinStr = "00";
    private String prevSecStr = "00";
    private float hourFlipProgress = 1f;
    private float minFlipProgress = 1f;
    private float secFlipProgress = 1f;
    private ValueAnimator flipAnimator;

    private final Handler tickHandler = new Handler(Looper.getMainLooper());
    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            updateTime(true);
            if (selfTicking && isAttachedToWindow()) {
                long now = System.currentTimeMillis();
                long delay = 1000L - (now % 1000L);
                tickHandler.postDelayed(this, Math.max(80L, delay));
            }
        }
    };

    public ClockView(Context context) {
        this(context, null);
    }

    public ClockView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ClockView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        boldCondensed = Typeface.create("sans-serif-condensed", Typeface.BOLD);
        lightSans = Typeface.create("sans-serif-light", Typeface.NORMAL);
        mediumSans = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        strokePaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStyle(Paint.Style.FILL);
        updateTime(false);
    }

    public void setConfig(ClockConfig newConfig) {
        if (newConfig == null) return;
        this.config = newConfig.copy();
        setAlpha(Math.max(0.2f, Math.min(1.0f, config.opacityPercent / 100f)));
        requestLayout();
        invalidate();
    }

    public ClockConfig getConfig() {
        return config;
    }

    public void setPreviewScale(float scale) {
        this.previewScale = Math.max(0.15f, scale);
        requestLayout();
        invalidate();
    }

    public void setSelfTicking(boolean ticking) {
        this.selfTicking = ticking;
        tickHandler.removeCallbacks(tickRunnable);
        if (ticking && isAttachedToWindow()) {
            updateTime(false);
            tickHandler.post(tickRunnable);
        }
    }

    public void tickNow() {
        updateTime(true);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateTime(false);
        if (selfTicking) {
            tickHandler.removeCallbacks(tickRunnable);
            tickHandler.post(tickRunnable);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        tickHandler.removeCallbacks(tickRunnable);
        if (flipAnimator != null) {
            flipAnimator.cancel();
            flipAnimator = null;
        }
    }

    private float getDensity() {
        return getResources().getDisplayMetrics().density;
    }

    private float effectiveScale() {
        return (config.sizePercent / 100f) * previewScale * getDensity();
    }

    private void updateTime(boolean animateFlip) {
        Calendar cal = Calendar.getInstance();
        int rawHour = cal.get(Calendar.HOUR_OF_DAY);
        int newHour = config.is24Hour ? rawHour : (rawHour % 12 == 0 ? 12 : rawHour % 12);
        int newMinute = cal.get(Calendar.MINUTE);
        int newSecond = cal.get(Calendar.SECOND);

        String oldH = formatTwo(curHour);
        String oldM = formatTwo(curMinute);
        String oldS = formatTwo(curSecond);

        String newH = formatTwo(newHour);
        String newM = formatTwo(newMinute);
        String newS = formatTwo(newSecond);

        boolean hChanged = !oldH.equals(newH);
        boolean mChanged = !oldM.equals(newM);
        boolean sChanged = !oldS.equals(newS);

        curHour = newHour;
        curMinute = newMinute;
        curSecond = newSecond;
        curDayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        curDay = cal.get(Calendar.DAY_OF_MONTH);
        curMonth = cal.get(Calendar.MONTH) + 1;
        curYear = cal.get(Calendar.YEAR);
        isPm = rawHour >= 12;
        colonVisible = (newSecond % 2 == 0);

        if (animateFlip && config.style == ClockStyle.FLIP && (hChanged || mChanged || (config.showSeconds && sChanged))) {
            prevHourStr = hChanged ? oldH : newH;
            prevMinStr = mChanged ? oldM : newM;
            prevSecStr = (config.showSeconds && sChanged) ? oldS : newS;
            hourFlipProgress = hChanged ? 0f : 1f;
            minFlipProgress = mChanged ? 0f : 1f;
            secFlipProgress = (config.showSeconds && sChanged) ? 0f : 1f;
            startFlipAnimation(hChanged, mChanged, config.showSeconds && sChanged);
        } else {
            prevHourStr = newH;
            prevMinStr = newM;
            prevSecStr = newS;
            hourFlipProgress = 1f;
            minFlipProgress = 1f;
            secFlipProgress = 1f;
            invalidate();
        }
    }

    private void startFlipAnimation(final boolean flipH, final boolean flipM, final boolean flipS) {
        if (flipAnimator != null) {
            flipAnimator.cancel();
        }
        flipAnimator = ValueAnimator.ofFloat(0f, 1f);
        flipAnimator.setDuration(420);
        flipAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        flipAnimator.addUpdateListener(anim -> {
            float v = (float) anim.getAnimatedValue();
            if (flipH) hourFlipProgress = v;
            if (flipM) minFlipProgress = v;
            if (flipS) secFlipProgress = v;
            invalidate();
        });
        flipAnimator.start();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float s = effectiveScale();
        float w;
        float h;

        switch (config.style) {
            case ANALOG: {
                float dial = 132f * s;
                w = dial + 16f * s;
                h = dial + 16f * s;
                break;
            }
            case FLIP: {
                float padX = 12f * s;
                float padY = 10f * s;
                float cardW = 74f * s;
                float cardH = 74f * s;
                float gap = 10f * s;
                float secW = config.showSeconds ? (46f * s + gap) : 0f;
                float ampmW = config.is24Hour ? 0f : (24f * s);
                w = padX * 2f + cardW * 2f + gap + secW + ampmW;
                h = padY * 2f + cardH + (config.showDate ? 20f * s : 0f);
                break;
            }
            case MINIMAL: {
                float padX = 20f * s;
                float padY = 12f * s;
                float mainW = config.showSeconds ? 164f * s : 124f * s;
                float ampmW = config.is24Hour ? 0f : 28f * s;
                w = padX * 2f + 12f * s + mainW + ampmW;
                h = padY * 2f + 48f * s + (config.showDate ? 18f * s : 0f);
                break;
            }
            case DIGITAL:
            default: {
                float padX = 16f * s;
                float padY = 12f * s;
                float digitW = 30f * s;
                float digitGap = 6f * s;
                float colonW = 14f * s;
                float hhmm = digitW * 4f + digitGap * 2f + colonW;
                float secW = config.showSeconds ? (colonW + 21f * s * 2f + 4f * s) : 0f;
                float ampmW = config.is24Hour ? 0f : (28f * s);
                w = padX * 2f + hhmm + secW + ampmW;
                h = padY * 2f + 56f * s + (config.showDate ? 19f * s : 0f);
                break;
            }
        }

        int finalW = Math.max(16, Math.round(w));
        int finalH = Math.max(16, Math.round(h));
        setMeasuredDimension(
                resolveSize(finalW, widthMeasureSpec),
                resolveSize(finalH, heightMeasureSpec)
        );
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float s = effectiveScale();

        switch (config.style) {
            case ANALOG:
                drawAnalogClock(canvas, w, h, s);
                break;
            case FLIP:
                drawFlipClock(canvas, w, h, s);
                break;
            case MINIMAL:
                drawMinimalClock(canvas, w, h, s);
                break;
            case DIGITAL:
            default:
                drawDigitalClock(canvas, w, h, s);
                break;
        }
    }

    private void drawContainerBackground(Canvas canvas, float w, float h, float s, float radius, int defaultBgMode) {
        int mode = config.bgMode == ClockConfig.BG_AUTO ? defaultBgMode : config.bgMode;
        if (mode == ClockConfig.BG_TRANSPARENT) return;

        float inset = Math.max(1f, 1.5f * s);
        tempRect.set(inset, inset, w - inset, h - inset);

        if (mode == ClockConfig.BG_DARK) {
            fillPaint.setShader(null);
            fillPaint.setColor(0xD80A0F18);
            canvas.drawRoundRect(tempRect, radius, radius, fillPaint);

            strokePaint.setColor(applyAlpha(Color.WHITE, 32));
            strokePaint.setStrokeWidth(Math.max(1f, 1.0f * s));
            canvas.drawRoundRect(tempRect, radius, radius, strokePaint);
        } else if (mode == ClockConfig.BG_GLASS) {
            LinearGradient glassGrad = new LinearGradient(
                    0, inset, 0, h - inset,
                    new int[]{0x991E293B, 0x800F172A},
                    null,
                    Shader.TileMode.CLAMP
            );
            fillPaint.setShader(glassGrad);
            canvas.drawRoundRect(tempRect, radius, radius, fillPaint);
            fillPaint.setShader(null);

            strokePaint.setColor(applyAlpha(Color.WHITE, 64));
            strokePaint.setStrokeWidth(Math.max(1f, 1.2f * s));
            canvas.drawRoundRect(tempRect, radius, radius, strokePaint);
        }
    }

    // =========================================================================
    // 1. DIGITAL / LED 7-SEGMENT STYLE
    // =========================================================================
    private void drawDigitalClock(Canvas canvas, float w, float h, float s) {
        drawContainerBackground(canvas, w, h, s, 16f * s, ClockConfig.BG_DARK);

        float padX = 16f * s;
        float topPad = 12f * s;
        float digitH = 54f * s;
        float digitW = 30f * s;
        float segThick = 5.0f * s;
        float digitGap = 6f * s;
        float colonW = 14f * s;

        int accent = config.accentColor;
        int ghostColor = applyAlpha(accent, 26);
        int glowColor = applyAlpha(accent, 52);

        String hStr = formatTwo(curHour);
        String mStr = formatTwo(curMinute);
        String sStr = formatTwo(curSecond);

        float x = padX;
        float y = topPad;

        // Draw HH
        drawSevenSegmentDigit(canvas, hStr.charAt(0) - '0', x, y, digitW, digitH, segThick, accent, ghostColor, glowColor);
        x += digitW + digitGap;
        drawSevenSegmentDigit(canvas, hStr.charAt(1) - '0', x, y, digitW, digitH, segThick, accent, ghostColor, glowColor);
        x += digitW;

        // Colon
        drawDigitalColon(canvas, x, y, colonW, digitH, segThick * 0.9f, accent, ghostColor, colonVisible);
        x += colonW;

        // Draw MM
        drawSevenSegmentDigit(canvas, mStr.charAt(0) - '0', x, y, digitW, digitH, segThick, accent, ghostColor, glowColor);
        x += digitW + digitGap;
        drawSevenSegmentDigit(canvas, mStr.charAt(1) - '0', x, y, digitW, digitH, segThick, accent, ghostColor, glowColor);
        x += digitW;

        // Optional Seconds
        if (config.showSeconds) {
            float secH = 38f * s;
            float secW = 21f * s;
            float secThick = 3.5f * s;
            float secY = y + (digitH - secH);
            drawDigitalColon(canvas, x, secY, colonW, secH, secThick * 0.85f, accent, ghostColor, colonVisible);
            x += colonW;
            drawSevenSegmentDigit(canvas, sStr.charAt(0) - '0', x, secY, secW, secH, secThick, accent, ghostColor, glowColor);
            x += secW + 4f * s;
            drawSevenSegmentDigit(canvas, sStr.charAt(1) - '0', x, secY, secW, secH, secThick, accent, ghostColor, glowColor);
            x += secW;
        }

        // Optional AM/PM
        if (!config.is24Hour) {
            subTextPaint.setTypeface(boldCondensed);
            subTextPaint.setTextSize(11f * s);
            subTextPaint.setColor(applyAlpha(accent, 220));
            subTextPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(isPm ? "PM" : "AM", x + 6f * s, y + 14f * s, subTextPaint);
        }

        // Optional Date
        if (config.showDate) {
            String dateStr = String.format(Locale.getDefault(), "%s, %02d/%02d/%d",
                    VN_DAYS[curDayOfWeek], curDay, curMonth, curYear);
            subTextPaint.setTypeface(mediumSans);
            subTextPaint.setTextSize(12f * s);
            subTextPaint.setColor(applyAlpha(Color.WHITE, 200));
            subTextPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(dateStr, w / 2f, y + digitH + 15f * s, subTextPaint);
        }
    }

    private void drawDigitalColon(Canvas canvas, float x, float y, float w, float h, float dotSize,
                                  int activeColor, int ghostColor, boolean visible) {
        fillPaint.setShader(null);
        fillPaint.setColor(visible ? activeColor : ghostColor);
        float cx = x + w / 2f;
        float r = dotSize * 0.55f;
        canvas.drawCircle(cx, y + h * 0.34f, r, fillPaint);
        canvas.drawCircle(cx, y + h * 0.66f, r, fillPaint);
    }

    private void drawSevenSegmentDigit(Canvas canvas, int digit, float x, float y, float w, float h,
                                       float t, int activeColor, int ghostColor, int glowColor) {
        if (digit < 0 || digit > 9) digit = 0;
        boolean[] mask = SEGMENTS[digit];
        float gap = Math.max(0.8f, t * 0.28f);
        float midY = y + h / 2f;

        // Draw ghost segments first, then active segments with soft glow
        fillPaint.setShader(null);
        for (int i = 0; i < 7; i++) {
            buildSegmentPath(segPath, i, x, y, w, h, midY, t, gap);
            if (!mask[i]) {
                fillPaint.setColor(ghostColor);
                canvas.drawPath(segPath, fillPaint);
            }
        }

        // Hardware-accelerated soft halo pass
        strokePaint.setColor(glowColor);
        strokePaint.setStrokeWidth(t * 0.85f);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        for (int i = 0; i < 7; i++) {
            if (mask[i]) {
                buildSegmentPath(segPath, i, x, y, w, h, midY, t, gap);
                canvas.drawPath(segPath, strokePaint);
            }
        }

        fillPaint.setColor(activeColor);
        for (int i = 0; i < 7; i++) {
            if (mask[i]) {
                buildSegmentPath(segPath, i, x, y, w, h, midY, t, gap);
                canvas.drawPath(segPath, fillPaint);
            }
        }
    }

    private void buildSegmentPath(Path path, int seg, float x, float y, float w, float h,
                                  float midY, float t, float g) {
        path.reset();
        float halfT = t / 2f;
        switch (seg) {
            case 0: // A (top horizontal)
                path.moveTo(x + g + halfT, y);
                path.lineTo(x + w - g - halfT, y);
                path.lineTo(x + w - g, y + halfT);
                path.lineTo(x + w - g - halfT, y + t);
                path.lineTo(x + g + halfT, y + t);
                path.lineTo(x + g, y + halfT);
                break;
            case 1: // B (top-right vertical)
                path.moveTo(x + w - halfT, y + g);
                path.lineTo(x + w, y + g + halfT);
                path.lineTo(x + w, midY - g - halfT);
                path.lineTo(x + w - halfT, midY - g);
                path.lineTo(x + w - t, midY - g - halfT);
                path.lineTo(x + w - t, y + g + halfT);
                break;
            case 2: // C (bottom-right vertical)
                path.moveTo(x + w - halfT, midY + g);
                path.lineTo(x + w, midY + g + halfT);
                path.lineTo(x + w, y + h - g - halfT);
                path.lineTo(x + w - halfT, y + h - g);
                path.lineTo(x + w - t, y + h - g - halfT);
                path.lineTo(x + w - t, midY + g + halfT);
                break;
            case 3: // D (bottom horizontal)
                path.moveTo(x + g + halfT, y + h - t);
                path.lineTo(x + w - g - halfT, y + h - t);
                path.lineTo(x + w - g, y + h - halfT);
                path.lineTo(x + w - g - halfT, y + h);
                path.lineTo(x + g + halfT, y + h);
                path.lineTo(x + g, y + h - halfT);
                break;
            case 4: // E (bottom-left vertical)
                path.moveTo(x + halfT, midY + g);
                path.lineTo(x + t, midY + g + halfT);
                path.lineTo(x + t, y + h - g - halfT);
                path.lineTo(x + halfT, y + h - g);
                path.lineTo(x, y + h - g - halfT);
                path.lineTo(x, midY + g + halfT);
                break;
            case 5: // F (top-left vertical)
                path.moveTo(x + halfT, y + g);
                path.lineTo(x + t, y + g + halfT);
                path.lineTo(x + t, midY - g - halfT);
                path.lineTo(x + halfT, midY - g);
                path.lineTo(x, midY - g - halfT);
                path.lineTo(x, y + g + halfT);
                break;
            case 6: // G (middle horizontal)
                path.moveTo(x + g + halfT, midY - halfT);
                path.lineTo(x + w - g - halfT, midY - halfT);
                path.lineTo(x + w - g, midY);
                path.lineTo(x + w - g - halfT, midY + halfT);
                path.lineTo(x + g + halfT, midY + halfT);
                path.lineTo(x + g, midY);
                break;
        }
        path.close();
    }

    // =========================================================================
    // 2. ANALOG CLASSIC DIAL
    // =========================================================================
    private void drawAnalogClock(Canvas canvas, float w, float h, float s) {
        float cx = w / 2f;
        float cy = h / 2f;
        float radius = Math.min(w, h) / 2f - 4f * s;
        int accent = config.accentColor;

        int mode = config.bgMode == ClockConfig.BG_AUTO ? ClockConfig.BG_DARK : config.bgMode;
        if (mode != ClockConfig.BG_TRANSPARENT) {
            int centerColor = mode == ClockConfig.BG_GLASS ? 0xB81E293B : 0xE6111827;
            int edgeColor = mode == ClockConfig.BG_GLASS ? 0xA80B1220 : 0xF005080F;
            RadialGradient dialGrad = new RadialGradient(
                    cx, cy - radius * 0.25f, radius * 1.15f,
                    new int[]{centerColor, edgeColor},
                    null,
                    Shader.TileMode.CLAMP
            );
            fillPaint.setShader(dialGrad);
            canvas.drawCircle(cx, cy, radius, fillPaint);
            fillPaint.setShader(null);
        }

        // Outer sleek bezel
        strokePaint.setColor(applyAlpha(Color.WHITE, 60));
        strokePaint.setStrokeWidth(Math.max(1.2f, 2.6f * s));
        canvas.drawCircle(cx, cy, radius, strokePaint);

        strokePaint.setColor(applyAlpha(accent, 90));
        strokePaint.setStrokeWidth(Math.max(0.8f, 1.0f * s));
        canvas.drawCircle(cx, cy, radius - 3.5f * s, strokePaint);

        // 60 precision tick marks
        for (int i = 0; i < 60; i++) {
            double angle = Math.toRadians(i * 6 - 90);
            boolean isMajor = (i % 5 == 0);
            boolean isCardinal = (i % 15 == 0);
            float outer = radius - 7f * s;
            float inner = outer - (isCardinal ? 10f * s : isMajor ? 7f * s : 3.5f * s);

            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeWidth(isCardinal ? 2.6f * s : isMajor ? 1.8f * s : 1.0f * s);
            strokePaint.setColor(isCardinal ? accent : isMajor ? applyAlpha(Color.WHITE, 230) : applyAlpha(Color.WHITE, 90));

            canvas.drawLine(
                    cx + (float) Math.cos(angle) * inner,
                    cy + (float) Math.sin(angle) * inner,
                    cx + (float) Math.cos(angle) * outer,
                    cy + (float) Math.sin(angle) * outer,
                    strokePaint
            );
        }

        // Cardinal numerals
        textPaint.setTypeface(boldCondensed);
        textPaint.setTextSize(13f * s);
        textPaint.setColor(applyAlpha(Color.WHITE, 225));
        textPaint.setTextAlign(Paint.Align.CENTER);
        float numR = radius - 26f * s;
        String[] cardinals = {"12", "3", "6", "9"};
        for (int i = 0; i < 4; i++) {
            double angle = Math.toRadians(i * 90 - 90);
            textPaint.getTextBounds(cardinals[i], 0, cardinals[i].length(), textBounds);
            float nx = cx + (float) Math.cos(angle) * numR;
            float ny = cy + (float) Math.sin(angle) * numR + textBounds.height() / 2f;
            canvas.drawText(cardinals[i], nx, ny, textPaint);
        }

        // Optional date badge inside lower dial
        if (config.showDate) {
            String badge = String.format(Locale.getDefault(), "%02d/%02d", curDay, curMonth);
            float bw = 38f * s;
            float bh = 15f * s;
            float by = cy + radius * 0.34f;
            tempRect.set(cx - bw / 2f, by - bh / 2f, cx + bw / 2f, by + bh / 2f);
            fillPaint.setShader(null);
            fillPaint.setColor(applyAlpha(Color.WHITE, 26));
            canvas.drawRoundRect(tempRect, bh / 2f, bh / 2f, fillPaint);

            subTextPaint.setTypeface(mediumSans);
            subTextPaint.setTextSize(9.5f * s);
            subTextPaint.setColor(applyAlpha(Color.WHITE, 230));
            subTextPaint.setTextAlign(Paint.Align.CENTER);
            subTextPaint.getTextBounds(badge, 0, badge.length(), textBounds);
            canvas.drawText(badge, cx, by + textBounds.height() / 2f - 0.5f * s, subTextPaint);
        }

        // Compute exact hand angles
        float hour12 = curHour % 12;
        double hourAngle = Math.toRadians((hour12 + curMinute / 60f) * 30f - 90f);
        double minAngle = Math.toRadians((curMinute + curSecond / 60f) * 6f - 90f);
        double secAngle = Math.toRadians(curSecond * 6f - 90f);

        // Hour hand
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setColor(0x66000000);
        strokePaint.setStrokeWidth(5.4f * s);
        canvas.drawLine(cx + 1.5f * s, cy + 2f * s,
                cx + (float) Math.cos(hourAngle) * radius * 0.48f + 1.5f * s,
                cy + (float) Math.sin(hourAngle) * radius * 0.48f + 2f * s, strokePaint);
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(4.6f * s);
        canvas.drawLine(cx, cy,
                cx + (float) Math.cos(hourAngle) * radius * 0.48f,
                cy + (float) Math.sin(hourAngle) * radius * 0.48f, strokePaint);

        // Minute hand
        strokePaint.setColor(0x66000000);
        strokePaint.setStrokeWidth(3.8f * s);
        canvas.drawLine(cx + 1.5f * s, cy + 2f * s,
                cx + (float) Math.cos(minAngle) * radius * 0.72f + 1.5f * s,
                cy + (float) Math.sin(minAngle) * radius * 0.72f + 2f * s, strokePaint);
        strokePaint.setColor(0xFFF1F5F9);
        strokePaint.setStrokeWidth(3.2f * s);
        canvas.drawLine(cx, cy,
                cx + (float) Math.cos(minAngle) * radius * 0.72f,
                cy + (float) Math.sin(minAngle) * radius * 0.72f, strokePaint);

        // Second hand
        if (config.showSeconds) {
            strokePaint.setColor(accent);
            strokePaint.setStrokeWidth(1.6f * s);
            canvas.drawLine(
                    cx - (float) Math.cos(secAngle) * radius * 0.16f,
                    cy - (float) Math.sin(secAngle) * radius * 0.16f,
                    cx + (float) Math.cos(secAngle) * radius * 0.80f,
                    cy + (float) Math.sin(secAngle) * radius * 0.80f,
                    strokePaint
            );
        }

        // Center hub
        fillPaint.setShader(null);
        fillPaint.setColor(accent);
        canvas.drawCircle(cx, cy, 4.2f * s, fillPaint);
        fillPaint.setColor(0xFF0F172A);
        canvas.drawCircle(cx, cy, 1.8f * s, fillPaint);
    }

    // =========================================================================
    // 3. RETRO SPLIT-FLAP / FLIP CLOCK
    // =========================================================================
    private void drawFlipClock(Canvas canvas, float w, float h, float s) {
        drawContainerBackground(canvas, w, h, s, 14f * s, ClockConfig.BG_TRANSPARENT);

        float padX = 12f * s;
        float padY = 10f * s;
        float cardW = 74f * s;
        float cardH = 74f * s;
        float gap = 10f * s;

        String hStr = formatTwo(curHour);
        String mStr = formatTwo(curMinute);
        String sStr = formatTwo(curSecond);

        float x = padX;
        drawFlipCard(canvas, x, padY, cardW, cardH, prevHourStr, hStr, hourFlipProgress, s,
                !config.is24Hour ? (isPm ? "PM" : "AM") : null);
        x += cardW + gap;

        drawFlipCard(canvas, x, padY, cardW, cardH, prevMinStr, mStr, minFlipProgress, s, null);
        x += cardW + gap;

        if (config.showSeconds) {
            float secW = 46f * s;
            float secH = 46f * s;
            float secY = padY + (cardH - secH);
            drawFlipCard(canvas, x, secY, secW, secH, prevSecStr, sStr, secFlipProgress, s * 0.65f, null);
        }

        if (config.showDate) {
            String dateStr = String.format(Locale.getDefault(), "%s • %02d/%02d/%d",
                    VN_DAYS[curDayOfWeek], curDay, curMonth, curYear);
            subTextPaint.setTypeface(mediumSans);
            subTextPaint.setTextSize(11.5f * s);
            subTextPaint.setColor(applyAlpha(Color.WHITE, 215));
            subTextPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(dateStr, w / 2f, padY + cardH + 15f * s, subTextPaint);
        }
    }

    private void drawFlipCard(Canvas canvas, float x, float y, float w, float h,
                              String oldText, String newText, float progress, float s, String cornerBadge) {
        float radius = 10f * s;
        float midY = y + h / 2f;
        cardRect.set(x, y, x + w, y + h);

        // Card drop shadow
        fillPaint.setShader(null);
        fillPaint.setColor(0x55000000);
        tempRect.set(x, y + 3f * s, x + w, y + h + 3f * s);
        canvas.drawRoundRect(tempRect, radius, radius, fillPaint);

        // Static top half = NEW value
        drawFlipHalf(canvas, x, y, w, h, radius, true, newText, s, 0xFF1D2430, 0xFF151B24, 0, cornerBadge);
        // Static bottom half = OLD value (until second half of flip completes)
        String bottomBase = progress >= 1f ? newText : oldText;
        drawFlipHalf(canvas, x, y, w, h, radius, false, bottomBase, s, 0xFF121720, 0xFF0C1017, 0, null);

        // Animated folding flap
        if (progress < 0.5f) {
            // Top flap folding down from 1.0 -> 0.0 showing OLD text
            float p = progress / 0.5f;
            float scaleY = Math.max(0.02f, 1f - p);
            int shadeAlpha = (int) (p * 140);
            canvas.save();
            canvas.scale(1f, scaleY, x + w / 2f, midY);
            drawFlipHalf(canvas, x, y, w, h, radius, true, oldText, s, 0xFF1D2430, 0xFF151B24, shadeAlpha, cornerBadge);
            canvas.restore();
        } else if (progress < 1f) {
            // Bottom flap unfolding from 0.0 -> 1.0 showing NEW text
            float p = (progress - 0.5f) / 0.5f;
            float scaleY = Math.max(0.02f, p);
            int shadeAlpha = (int) ((1f - p) * 140);
            canvas.save();
            canvas.scale(1f, scaleY, x + w / 2f, midY);
            drawFlipHalf(canvas, x, y, w, h, radius, false, newText, s, 0xFF121720, 0xFF0C1017, shadeAlpha, null);
            canvas.restore();
        }

        // Card outer border
        strokePaint.setColor(applyAlpha(Color.WHITE, 28));
        strokePaint.setStrokeWidth(Math.max(0.8f, 1.0f * s));
        canvas.drawRoundRect(cardRect, radius, radius, strokePaint);

        // Mechanical center split line + side hinges
        fillPaint.setShader(null);
        fillPaint.setColor(0xFF04060A);
        canvas.drawRect(x, midY - 1.2f * s, x + w, midY + 1.2f * s, fillPaint);

        fillPaint.setColor(applyAlpha(config.accentColor, 180));
        canvas.drawRoundRect(x - 1f * s, midY - 4f * s, x + 3f * s, midY + 4f * s, 1.5f * s, 1.5f * s, fillPaint);
        canvas.drawRoundRect(x + w - 3f * s, midY - 4f * s, x + w + 1f * s, midY + 4f * s, 1.5f * s, 1.5f * s, fillPaint);
    }

    private void drawFlipHalf(Canvas canvas, float x, float y, float w, float h, float radius,
                              boolean topHalf, String text, float s,
                              int topColor, int bottomColor, int shadeAlpha, String cornerBadge) {
        float midY = y + h / 2f;
        canvas.save();
        if (topHalf) {
            canvas.clipRect(x - 2f, y - 2f, x + w + 2f, midY);
        } else {
            canvas.clipRect(x - 2f, midY, x + w + 2f, y + h + 2f);
        }

        LinearGradient grad = new LinearGradient(
                x, y, x, y + h,
                new int[]{topColor, bottomColor},
                null,
                Shader.TileMode.CLAMP
        );
        fillPaint.setShader(grad);
        tempRect.set(x, y, x + w, y + h);
        canvas.drawRoundRect(tempRect, radius, radius, fillPaint);
        fillPaint.setShader(null);

        textPaint.setTypeface(boldCondensed);
        textPaint.setTextSize(h * 0.66f);
        textPaint.setColor(config.accentColor);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.getTextBounds(text, 0, text.length(), textBounds);
        float textY = y + h / 2f + textBounds.height() / 2f - 1f * s;
        canvas.drawText(text, x + w / 2f, textY, textPaint);

        if (topHalf && cornerBadge != null) {
            subTextPaint.setTypeface(boldCondensed);
            subTextPaint.setTextSize(9.5f * s);
            subTextPaint.setColor(applyAlpha(Color.WHITE, 190));
            subTextPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(cornerBadge, x + 7f * s, y + 13f * s, subTextPaint);
        }

        if (shadeAlpha > 0) {
            fillPaint.setColor(Color.argb(shadeAlpha, 0, 0, 0));
            canvas.drawRoundRect(tempRect, radius, radius, fillPaint);
        }
        canvas.restore();
    }

    // =========================================================================
    // 4. MINIMAL / FROSTED GLASS PILL
    // =========================================================================
    private void drawMinimalClock(Canvas canvas, float w, float h, float s) {
        drawContainerBackground(canvas, w, h, s, 20f * s, ClockConfig.BG_GLASS);

        float padX = 20f * s;
        float topPad = 12f * s;
        int accent = config.accentColor;

        // Vertical accent bar
        float barX = padX;
        float barTop = topPad + 6f * s;
        float barBot = h - topPad - 6f * s;
        fillPaint.setShader(null);
        fillPaint.setColor(accent);
        tempRect.set(barX, barTop, barX + 3.5f * s, barBot);
        canvas.drawRoundRect(tempRect, 2f * s, 2f * s, fillPaint);

        float textStartX = barX + 12f * s;

        String timeMain = String.format(Locale.getDefault(), "%02d:%02d", curHour, curMinute);
        textPaint.setTypeface(lightSans);
        textPaint.setTextSize(46f * s);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.LEFT);
        float baselineY = topPad + 40f * s;
        canvas.drawText(timeMain, textStartX, baselineY, textPaint);

        float mainW = textPaint.measureText(timeMain);
        float cursorX = textStartX + mainW + 4f * s;

        if (config.showSeconds) {
            subTextPaint.setTypeface(mediumSans);
            subTextPaint.setTextSize(21f * s);
            subTextPaint.setColor(applyAlpha(accent, 235));
            subTextPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(String.format(Locale.getDefault(), "%02d", curSecond), cursorX, baselineY - 1f * s, subTextPaint);
            cursorX += subTextPaint.measureText("00") + 6f * s;
        }

        if (!config.is24Hour) {
            subTextPaint.setTypeface(boldCondensed);
            subTextPaint.setTextSize(11f * s);
            subTextPaint.setColor(applyAlpha(Color.WHITE, 190));
            subTextPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(isPm ? "PM" : "AM", cursorX, baselineY - 22f * s, subTextPaint);
        }

        if (config.showDate) {
            String dateStr = String.format(Locale.getDefault(), "%s • %02d THG %02d",
                    VN_DAYS_LONG[curDayOfWeek], curDay, curMonth);
            subTextPaint.setTypeface(mediumSans);
            subTextPaint.setTextSize(10.5f * s);
            subTextPaint.setColor(applyAlpha(Color.WHITE, 195));
            subTextPaint.setTextAlign(Paint.Align.LEFT);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                subTextPaint.setLetterSpacing(0.08f);
            }
            canvas.drawText(dateStr, textStartX + 2f * s, baselineY + 18f * s, subTextPaint);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                subTextPaint.setLetterSpacing(0f);
            }
        }
    }

    private static String formatTwo(int v) {
        return v < 10 ? ("0" + v) : String.valueOf(v);
    }

    private static int applyAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)),
                Color.red(color), Color.green(color), Color.blue(color));
    }
}
