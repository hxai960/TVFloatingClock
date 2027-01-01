package vn.tvfloatingclock.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.FrameLayout;

/**
 * Simulated 16:9 TV screen container rendering a live proportional preview
 * of the floating clock at the exact chosen position, style, size, and opacity.
 */
public class PreviewFrameView extends FrameLayout {

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private ClockView clockView;

    public PreviewFrameView(Context context) {
        this(context, null);
    }

    public PreviewFrameView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PreviewFrameView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setWillNotDraw(false);
        borderPaint.setStyle(Paint.Style.STROKE);

        clockView = new ClockView(context);
        clockView.setPreviewScale(0.46f);
        clockView.setSelfTicking(true);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        addView(clockView, lp);
    }

    public void updateConfig(ClockConfig config) {
        if (config == null || clockView == null) return;
        clockView.setConfig(config);
        LayoutParams lp = (LayoutParams) clockView.getLayoutParams();
        lp.gravity = config.getGravity();

        float d = getResources().getDisplayMetrics().density;
        float previewFactor = 0.44f;
        int mx = Math.round(config.marginX * previewFactor * d);
        int my = Math.round(config.marginY * previewFactor * d);

        int col = config.getHorizontalIndex();
        int row = config.getVerticalIndex();
        lp.leftMargin = col == 0 ? mx : 0;
        lp.rightMargin = col == 2 ? mx : 0;
        lp.topMargin = row == 0 ? my : 0;
        lp.bottomMargin = row == 2 ? my : 0;
        clockView.setLayoutParams(lp);
    }

    public void setPreviewScale(float scale) {
        if (clockView != null) {
            clockView.setPreviewScale(scale);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        float radius = 14f * d;

        // Ambient mock-TV wallpaper gradient so transparency & glass look realistic
        LinearGradient grad = new LinearGradient(
                0, 0, w, h,
                new int[]{0xFF10203A, 0xFF0E1729, 0xFF1B1633},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
        );
        bgPaint.setShader(grad);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, radius, radius, bgPaint);
        bgPaint.setShader(null);

        // Subtle mock TV content tiles (like a streaming home screen)
        cardPaint.setColor(0x18FFFFFF);
        float tileW = w * 0.21f;
        float tileH = h * 0.22f;
        float baseY = h * 0.62f;
        float gap = w * 0.025f;
        float startX = w * 0.05f;
        for (int i = 0; i < 4; i++) {
            float tx = startX + i * (tileW + gap);
            rect.set(tx, baseY, tx + tileW, baseY + tileH);
            canvas.drawRoundRect(rect, 6f * d, 6f * d, cardPaint);
        }
        // Subtle banner line simulating TV show art
        cardPaint.setColor(0x12FFFFFF);
        rect.set(startX, h * 0.16f, startX + w * 0.42f, h * 0.22f);
        canvas.drawRoundRect(rect, 4f * d, 4f * d, cardPaint);
        rect.set(startX, h * 0.26f, startX + w * 0.28f, h * 0.295f);
        canvas.drawRoundRect(rect, 3f * d, 3f * d, cardPaint);
        rect.set(startX, h * 0.34f, startX + w * 0.16f, h * 0.40f);
        canvas.drawRoundRect(rect, 5f * d, 5f * d, cardPaint);

        // Screen border
        borderPaint.setColor(0x40FFFFFF);
        borderPaint.setStrokeWidth(1.5f * d);
        rect.set(1f, 1f, w - 1f, h - 1f);
        canvas.drawRoundRect(rect, radius, radius, borderPaint);

        super.onDraw(canvas);
    }
}
