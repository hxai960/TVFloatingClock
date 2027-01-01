package vn.tvfloatingclock.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            ClockConfig config = ClockConfig.load(context);
            if (config.autoStartOnBoot && config.serviceEnabled
                    && FloatingClockService.canDrawOverlays(context)) {
                FloatingClockService.startOverlay(context);
            }
        }
    }
}
