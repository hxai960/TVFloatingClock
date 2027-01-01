package vn.tvfloatingclock.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

public class FloatingClockService extends Service {

    public static final String ACTION_START = "vn.tvfloatingclock.app.ACTION_START";
    public static final String ACTION_STOP = "vn.tvfloatingclock.app.ACTION_STOP";
    public static final String ACTION_UPDATE = "vn.tvfloatingclock.app.ACTION_UPDATE";
    public static final String ACTION_STATE_CHANGED = "vn.tvfloatingclock.app.STATE_CHANGED";

    private static final String CHANNEL_ID = "floating_clock_channel";
    private static final int NOTIFICATION_ID = 4201;

    private static volatile boolean running = false;

    private WindowManager windowManager;
    private ClockView clockView;
    private WindowManager.LayoutParams layoutParams;
    private ClockConfig config;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int driftStep = 0;
    private static final int[][] DRIFT_OFFSETS_DP = {
            {0, 0}, {3, 0}, {3, 3}, {0, 3}, {-3, 3}, {-3, 0}, {-3, -2}, {0, -2}
    };

    private final Runnable driftRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running || clockView == null || config == null) return;
            if (config.burnInProtect && !config.draggable) {
                driftStep = (driftStep + 1) % DRIFT_OFFSETS_DP.length;
                applyLayoutParams();
            }
            handler.postDelayed(this, 60_000L);
        }
    };

    public static boolean isRunning() {
        return running;
    }

    public static boolean canDrawOverlays(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(context);
        }
        return true;
    }

    public static void startOverlay(Context context) {
        Intent intent = new Intent(context, FloatingClockService.class);
        intent.setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stopOverlay(Context context) {
        Intent intent = new Intent(context, FloatingClockService.class);
        intent.setAction(ACTION_STOP);
        context.startService(intent);
    }

    public static void notifyConfigUpdated(Context context) {
        if (!running) return;
        Intent intent = new Intent(context, FloatingClockService.class);
        intent.setAction(ACTION_UPDATE);
        context.startService(intent);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        config = ClockConfig.load(this);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;

        if (ACTION_STOP.equals(action)) {
            ClockConfig.setServiceEnabled(this, false);
            removeOverlay();
            running = false;
            broadcastState(false);
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!canDrawOverlays(this)) {
            ClockConfig.setServiceEnabled(this, false);
            running = false;
            broadcastState(false);
            stopSelf();
            return START_NOT_STICKY;
        }

        config = ClockConfig.load(this);
        startForegroundSafe();

        if (ACTION_UPDATE.equals(action) && clockView != null) {
            clockView.setConfig(config);
            applyLayoutParams();
            setupDragListener();
        } else {
            ClockConfig.setServiceEnabled(this, true);
            showOrRefreshOverlay();
            running = true;
            broadcastState(true);
        }

        return START_STICKY;
    }

    private void startForegroundSafe() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void showOrRefreshOverlay() {
        if (clockView == null) {
            clockView = new ClockView(this);
            clockView.setPreviewScale(1.0f);
            clockView.setSelfTicking(true);
            clockView.setConfig(config);

            layoutParams = createLayoutParams();
            setupDragListener();
            try {
                windowManager.addView(clockView, layoutParams);
            } catch (Exception e) {
                clockView = null;
                running = false;
                stopSelf();
                return;
            }
        } else {
            clockView.setConfig(config);
            applyLayoutParams();
            setupDragListener();
        }

        handler.removeCallbacks(driftRunnable);
        handler.postDelayed(driftRunnable, 60_000L);
    }

    private WindowManager.LayoutParams createLayoutParams() {
        int overlayType;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        } else {
            overlayType = WindowManager.LayoutParams.TYPE_PHONE;
        }

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if (!config.draggable) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                flags,
                PixelFormat.TRANSLUCENT
        );
        lp.gravity = config.getGravity();
        lp.x = computeOffsetX();
        lp.y = computeOffsetY();
        return lp;
    }

    private void applyLayoutParams() {
        if (clockView == null || layoutParams == null || windowManager == null) return;

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if (!config.draggable) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        layoutParams.flags = flags;
        layoutParams.gravity = config.getGravity();
        layoutParams.x = computeOffsetX();
        layoutParams.y = computeOffsetY();
        try {
            windowManager.updateViewLayout(clockView, layoutParams);
        } catch (IllegalArgumentException ignored) {
        }
    }

    private int computeOffsetX() {
        float density = getResources().getDisplayMetrics().density;
        int col = config.getHorizontalIndex();
        int base = col == 1 ? 0 : Math.round(config.marginX * density);
        int drift = (config.burnInProtect && !config.draggable)
                ? Math.round(DRIFT_OFFSETS_DP[driftStep][0] * density) : 0;
        return Math.max(0, base + (col == 2 ? -drift : drift));
    }

    private int computeOffsetY() {
        float density = getResources().getDisplayMetrics().density;
        int row = config.getVerticalIndex();
        int base = row == 1 ? 0 : Math.round(config.marginY * density);
        int drift = (config.burnInProtect && !config.draggable)
                ? Math.round(DRIFT_OFFSETS_DP[driftStep][1] * density) : 0;
        return Math.max(0, base + (row == 2 ? -drift : drift));
    }

    private void setupDragListener() {
        if (clockView == null) return;
        if (!config.draggable) {
            clockView.setOnTouchListener(null);
            return;
        }
        clockView.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchStartX, touchStartY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (layoutParams == null || windowManager == null) return false;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = layoutParams.x;
                        startY = layoutParams.y;
                        touchStartX = event.getRawX();
                        touchStartY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = Math.round(event.getRawX() - touchStartX);
                        int dy = Math.round(event.getRawY() - touchStartY);
                        int signX = (layoutParams.gravity & Gravity.END) == Gravity.END ? -1 : 1;
                        int signY = (layoutParams.gravity & Gravity.BOTTOM) == Gravity.BOTTOM ? -1 : 1;
                        layoutParams.x = Math.max(0, startX + dx * signX);
                        layoutParams.y = Math.max(0, startY + dy * signY);
                        try {
                            windowManager.updateViewLayout(clockView, layoutParams);
                        } catch (IllegalArgumentException ignored) {
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        float density = getResources().getDisplayMetrics().density;
                        config.marginX = Math.max(0, Math.min(240, Math.round(layoutParams.x / density)));
                        config.marginY = Math.max(0, Math.min(180, Math.round(layoutParams.y / density)));
                        config.save(FloatingClockService.this);
                        return true;
                }
                return false;
            }
        });
    }

    private void removeOverlay() {
        handler.removeCallbacks(driftRunnable);
        if (clockView != null && windowManager != null) {
            try {
                clockView.setSelfTicking(false);
                windowManager.removeView(clockView);
            } catch (IllegalArgumentException ignored) {
            }
            clockView = null;
        }
    }

    private void broadcastState(boolean active) {
        Intent i = new Intent(ACTION_STATE_CHANGED);
        i.setPackage(getPackageName());
        i.putExtra("active", active);
        sendBroadcast(i);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Đồng hồ nổi TV",
                    NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("Giữ đồng hồ nổi hoạt động trên các ứng dụng TV khác");
            ch.setShowBadge(false);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification() {
        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        }

        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent openPending = PendingIntent.getActivity(this, 0, openIntent, pendingFlags);

        Intent stopIntent = new Intent(this, FloatingClockService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(this, 1, stopIntent, pendingFlags);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Đang hiển thị: " + config.style.label + " • " + config.sizePercent + "%")
                .setContentIntent(openPending)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Tắt đồng hồ", stopPending);

        return builder.build();
    }

    @Override
    public void onDestroy() {
        removeOverlay();
        running = false;
        broadcastState(false);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
