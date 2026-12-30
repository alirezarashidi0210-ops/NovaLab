package com.liquidstatus;

import android.app.Service;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.telephony.PhoneStateListener;
import android.telephony.SignalStrength;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.content.pm.PackageManager;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.app.KeyguardManager;
import android.os.Process;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class GlassStatusService extends Service {
    private static final String PREFS = "status_custom";
    private static final String ACTION_SETTINGS = "com.liquidstatus.SETTINGS_CHANGED";
    private static final String ACTION_NOTIFICATIONS = "com.liquidstatus.NOTIFICATIONS_CHANGED";
    private WindowManager windowManager;
    private StatusBarView statusBar;
    private BroadcastReceiver receiver;
    private int batteryLevel = 100;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int signalLevel = 0;
    private TelephonyManager signalTelephony;
    private PhoneStateListener signalListener;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback wifiCallback;
    private boolean wifiConnected = false;
    private boolean isCharging = false;
    private final Runnable appVisibilityCheck = new Runnable() {
        @Override public void run() { updateAppVisibility(); handler.postDelayed(this, 1000); }
    };
    private final Runnable showStatusBar = new Runnable() {
        @Override public void run() {
            if (statusBar != null) statusBar.setVisibility(View.VISIBLE);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        statusBar = new StatusBarView(this);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, dp(42),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 0;
        params.y = 0;
        windowManager.addView(statusBar, params);
        registerUpdates();
        readBattery(null);
        startSignalUpdates();
        startWifiUpdates();
        handler.post(appVisibilityCheck);
    }

    private void registerUpdates() {
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (Intent.ACTION_BATTERY_CHANGED.equals(action)) readBattery(intent);
                if (ACTION_SETTINGS.equals(action)) updateAppVisibility();
                if (ACTION_NOTIFICATIONS.equals(action) && statusBar != null) statusBar.invalidate();
                if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
                    handler.removeCallbacks(showStatusBar);
                    if (statusBar != null) statusBar.setVisibility(View.GONE);
                    handler.postDelayed(showStatusBar, 5000);
                }
                if (Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
                    if (statusBar != null) statusBar.invalidate();
                }
                if (statusBar != null) statusBar.invalidate();
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(ACTION_SETTINGS);
        filter.addAction(ACTION_NOTIFICATIONS);
        registerReceiver(receiver, filter);
    }

    private void startWifiUpdates() {
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (connectivityManager == null) return;
        updateWifiState();
        wifiCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                updateWifiState();
            }
            @Override public void onLost(Network network) {
                updateWifiState();
            }
            @Override public void onCapabilitiesChanged(Network network,
                    NetworkCapabilities capabilities) {
                updateWifiState();
            }
        };
        try {
            connectivityManager.registerDefaultNetworkCallback(wifiCallback);
        } catch (Exception ignored) {}
    }

    private void updateWifiState() {
        boolean connected = false;
        try {
            if (connectivityManager != null) {
                Network network = connectivityManager.getActiveNetwork();
                NetworkCapabilities caps = network != null
                    ? connectivityManager.getNetworkCapabilities(network) : null;
                connected = caps != null
                    && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            }
        } catch (SecurityException ignored) {}
        wifiConnected = connected;
        if (statusBar != null) statusBar.postInvalidate();
    }

    private void startSignalUpdates() {
        if (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED) return;
        try {
            TelephonyManager base = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            if (base == null) return;
            int subId = SubscriptionManager.getDefaultDataSubscriptionId();
            signalTelephony = (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID)
                ? base.createForSubscriptionId(subId) : base;
            signalListener = new PhoneStateListener() {
                @Override public void onSignalStrengthsChanged(SignalStrength strength) {
                    super.onSignalStrengthsChanged(strength);
                    if (strength != null) {
                        signalLevel = Math.max(0, Math.min(4, strength.getLevel()));
                        if (statusBar != null) statusBar.postInvalidate();
                    }
                }
            };
            signalTelephony.listen(signalListener, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS);
        } catch (SecurityException ignored) {
            signalLevel = 0;
        } catch (Exception ignored) {
            signalLevel = 0;
        }
    }

    private void stopSignalUpdates() {
        try {
            if (signalTelephony != null && signalListener != null)
                signalTelephony.listen(signalListener, PhoneStateListener.LISTEN_NONE);
        } catch (Exception ignored) {}
    }

    private void readBattery(Intent intent) {
        Intent battery = intent;
        if (battery == null) battery = registerReceiver(null,
            new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            int state = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            isCharging = state == BatteryManager.BATTERY_STATUS_CHARGING || state == BatteryManager.BATTERY_STATUS_FULL;
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, 100);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (scale > 0) batteryLevel = Math.max(0,
                Math.min(100, Math.round(level * 100f / scale)));
        }
        updateAppVisibility();
        if (statusBar != null) {
            statusBar.animateBatteryState(batteryLevel, isCharging);
            statusBar.invalidate();
        }
    }

    private boolean hasUsageAccess() {
        try {
            AppOpsManager appOps = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            return appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
        } catch (Exception ignored) { return false; }
    }

    private String getForegroundPackage() {
        try {
            UsageStatsManager usage = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            if (usage == null) return null;
            long now = System.currentTimeMillis();
            UsageEvents events = usage.queryEvents(now - 5000, now);
            UsageEvents.Event event = new UsageEvents.Event();
            String foreground = null;
            long newest = 0;
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED && event.getTimeStamp() >= newest) {
                    newest = event.getTimeStamp();
                    foreground = event.getPackageName();
                }
            }
            return foreground;
        } catch (Exception ignored) { return null; }
    }

    private void updateAppVisibility() {
        if (statusBar == null) return;
        if (!hasUsageAccess()) { statusBar.setVisibility(View.VISIBLE); return; }
        String foreground = getForegroundPackage();
        if (foreground == null || foreground.equals(getPackageName())) return;
        boolean enabled = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("app_enabled_" + foreground, true);
        statusBar.setVisibility(enabled ? View.VISIBLE : View.GONE);
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private class StatusBarView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private int iconColor = Color.WHITE;
        private float animatedBatteryLevel = 100f;
        private float animatedPercentAlpha = 0f;
        private int animatedFillColor = Color.WHITE;
        private int animatedTextColor = Color.RED;
        private boolean batteryAnimationInitialized = false;
        private ValueAnimator batteryAnimator;
        private final ArgbEvaluator colorEvaluator = new ArgbEvaluator();
        private final SimpleDateFormat timeFormat =
            new SimpleDateFormat("h:mm", Locale.US);

        StatusBarView(Context context) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setBackgroundColor(Color.TRANSPARENT);
        }

        private float d(float value) { return value * density; }
        private int setting(String key, int fallback) {
            return getSharedPreferences(PREFS, MODE_PRIVATE).getInt(key, fallback);
        }
        private void fill() {
            paint.setColor(iconColor);
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }
        private void stroke(float width) {
            paint.setColor(iconColor);
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(d(width));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }
        private void beginElement(Canvas c, String key, float anchorX, float anchorY) {
            float scale = setting(key + "_size", 100) / 100f;
            float dx = d(setting(key + "_x", 0));
            float dy = d(setting(key + "_y", 0));
            c.save();
            c.translate(anchorX + dx, anchorY + dy);
            c.scale(scale, scale);
            c.translate(-anchorX, -anchorY);
        }

        private void drawVector(Canvas canvas, int resourceId, float left, float top,
                float width, float height, int color) {
            Drawable drawable = getContext().getDrawable(resourceId);
            if (drawable == null) return;
            drawable = drawable.mutate();
            drawable.setTint(color);
            drawable.setBounds(Math.round(left), Math.round(top),
                Math.round(left + width), Math.round(top + height));
            drawable.draw(canvas);
        }

        void animateBatteryState(int level, boolean charging) {
            boolean full = level >= 100;
            boolean showPercent = !full && (charging || level <= 20);
            int targetFillColor = charging && !full
                ? Color.rgb(42, 205, 105) : iconColor;
            int targetTextColor = charging ? Color.WHITE : Color.RED;
            float targetAlpha = showPercent ? 1f : 0f;

            if (!batteryAnimationInitialized) {
                animatedBatteryLevel = level;
                animatedFillColor = targetFillColor;
                animatedTextColor = targetTextColor;
                animatedPercentAlpha = targetAlpha;
                batteryAnimationInitialized = true;
                return;
            }

            if (batteryAnimator != null) batteryAnimator.cancel();
            final float startLevel = animatedBatteryLevel;
            final float startAlpha = animatedPercentAlpha;
            final int startFillColor = animatedFillColor;
            final int startTextColor = animatedTextColor;

            batteryAnimator = ValueAnimator.ofFloat(0f, 1f);
            batteryAnimator.setDuration(420);
            batteryAnimator.addUpdateListener(animation -> {
                float t = (float) animation.getAnimatedValue();
                animatedBatteryLevel = startLevel + (level - startLevel) * t;
                animatedPercentAlpha = startAlpha + (targetAlpha - startAlpha) * t;
                animatedFillColor = (Integer) colorEvaluator.evaluate(t, startFillColor, targetFillColor);
                animatedTextColor = (Integer) colorEvaluator.evaluate(t, startTextColor, targetTextColor);
                invalidate();
            });
            batteryAnimator.start();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            // Follow Android's light/dark appearance: dark glyphs on light UI, white glyphs on dark UI.
            int nightMode = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
            KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            boolean locked = keyguard != null && keyguard.isKeyguardLocked();
            iconColor = locked ? Color.rgb(40, 40, 40) : Color.WHITE;
            if (!isCharging && (batteryAnimator == null || !batteryAnimator.isRunning()))
                animatedFillColor = iconColor;
            float baseline = d(20);
            float timeX = d(16);
            beginElement(canvas, "time", timeX, baseline);
            fill();
            paint.setTypeface(android.graphics.Typeface.create(
                "sans-serif", android.graphics.Typeface.BOLD));
            paint.setTextSize(d(14));
            canvas.drawText(timeFormat.format(new Date()), timeX, baseline, paint);
            canvas.restore();

            // Live notification icons beside the clock.
            java.util.List<Drawable> notificationIcons = NotificationIconService.getIcons();
            float notificationX = timeX + paint.measureText(timeFormat.format(new Date())) + d(8);
            int notificationCount = Math.min(4, notificationIcons.size());
            for (int n = 0; n < notificationCount; n++) {
                Drawable notificationIcon = notificationIcons.get(n);
                if (notificationIcon == null) continue;
                float iconSize = d(11);
                int left = (int) notificationX;
                int top = (int) d(9);
                beginElement(canvas, "notifications", notificationX + iconSize / 2f, top + iconSize / 2f);
                notificationIcon.setBounds(left, top, left + (int) iconSize, top + (int) iconSize);
                try { notificationIcon.setTint(iconColor); } catch (Exception ignored) {}
                notificationIcon.draw(canvas);
                canvas.restore();
                notificationX += d(15);
            }

            // Exact signal geometry from the supplied signal.svg.
            float signalRight = getWidth() - d(87);
            float iconBase = d(20);
            float signalAnchorX = signalRight + d(8);
            float signalAnchorY = iconBase - d(7);
            beginElement(canvas, "signal", signalAnchorX, signalAnchorY);
            int inactiveSignal = locked ? Color.BLACK : Color.rgb(178, 178, 178);
            int[] signalResources = {
                R.drawable.status_signal_4,
                R.drawable.status_signal_1,
                R.drawable.status_signal_2,
                R.drawable.status_signal_3
            };
            for (int i = 0; i < signalResources.length; i++) {
                int color = i < signalLevel ? iconColor : inactiveSignal;
                drawVector(canvas, signalResources[i],
                    signalAnchorX - d(12), signalAnchorY - d(12),
                    d(24), d(24), color);
            }
            canvas.restore();

            // Exact Wi-Fi geometry from the supplied wifi.svg.
            int wifiColor = wifiConnected ? iconColor
                : (locked ? Color.BLACK : Color.rgb(178, 178, 178));
            float wifiCx = getWidth() - d(49);
            float wifiCy = d(11.5f);
            float wifiAnchorY = d(13);
            beginElement(canvas, "wifi", wifiCx, wifiAnchorY);
            drawVector(canvas, R.drawable.status_wifi,
                wifiCx - d(12), wifiAnchorY - d(12),
                d(24), d(24), wifiColor);
            canvas.restore();

            // Exact battery shell and reservoir geometry from the supplied battery .svg.
            float bx = getWidth() - d(34);
            float by = (getHeight() - d(24)) / 2f;
            beginElement(canvas, "battery", bx + d(12), by + d(12));

            // The empty reservoir stays fully transparent. Only the charge
            // amount is drawn, clipped to the exact SVG reservoir shape.
            float level = Math.max(0f, Math.min(100f, animatedBatteryLevel));
            boolean full = batteryLevel >= 100;
            boolean showPercent = animatedPercentAlpha > 0.01f;
            int fillColor = animatedFillColor;

            drawVector(canvas, R.drawable.status_battery_shell,
                bx, by, d(24), d(24), iconColor);

            if (level > 0) {
                canvas.save();
                float reservoirLeft = bx + d(4.90f);
                float reservoirRight = bx + d(19.10f);
                float fillRight = reservoirLeft
                    + (reservoirRight - reservoirLeft) * (level / 100f);
                canvas.clipRect(reservoirLeft, by + d(9.80f),
                    fillRight, by + d(14.20f));
                drawVector(canvas, R.drawable.status_battery_reservoir,
                    bx, by, d(24), d(24), fillColor);
                canvas.restore();
            }

            // Percentage appears only at 0-20%, or while charging; never at 100%.
            if (showPercent) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(animatedTextColor);
                paint.setAlpha(Math.round(255f * animatedPercentAlpha));
                paint.setTypeface(android.graphics.Typeface.create(
                    "sans-serif", android.graphics.Typeface.BOLD));
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(d(4.7f));
                float textX = bx + d(11.95f);
                float textY = by + d(13.15f);
                canvas.save();
                float textScale = 0.92f + 0.08f * animatedPercentAlpha;
                canvas.scale(textScale, textScale, textX, textY);
                canvas.drawText(String.valueOf(batteryLevel), textX, textY, paint);
                canvas.restore();
                paint.setAlpha(255);
            }
            canvas.restore();

        }
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(showStatusBar);
        handler.removeCallbacks(appVisibilityCheck);
        stopSignalUpdates();
        if (connectivityManager != null && wifiCallback != null) {
            try { connectivityManager.unregisterNetworkCallback(wifiCallback); }
            catch (Exception ignored) {}
        }
        if (receiver != null) {
            try { unregisterReceiver(receiver); } catch (Exception ignored) {}
        }
        if (windowManager != null && statusBar != null) {
            try { windowManager.removeView(statusBar); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}