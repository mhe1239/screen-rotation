package com.screenrotation.app;

import android.app.Service;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

public class ForceRotationService extends Service {
    public static final String ACTION_ENABLE = "com.screenrotation.app.ENABLE_FORCE_R_PORTRAIT";
    public static final String ACTION_DISABLE = "com.screenrotation.app.DISABLE_FORCE_R_PORTRAIT";

    private static boolean running;

    private WindowManager windowManager;
    private View overlay;

    static boolean isRunning() {
        return running;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_DISABLE.equals(intent.getAction())) {
            removeOverlay();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        addOverlay();
        // shortcut: no foreground-service notification, so OEM battery management can still stop this service.
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        removeOverlay();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void addOverlay() {
        if (overlay != null) return;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        overlay = new View(this);
        overlay.setBackgroundColor(Color.TRANSPARENT);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                0,
                0,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.screenOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT;
        try {
            windowManager.addView(overlay, params);
            running = true;
        } catch (RuntimeException exception) {
            overlay = null;
            stopSelf();
        }
    }

    private void removeOverlay() {
        if (overlay == null) return;
        try {
            windowManager.removeView(overlay);
        } catch (RuntimeException ignored) {
            // The system may already have detached the overlay while stopping the service.
        }
        overlay = null;
        running = false;
    }
}
