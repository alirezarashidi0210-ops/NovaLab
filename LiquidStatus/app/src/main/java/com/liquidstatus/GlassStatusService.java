package com.liquidstatus;

import android.app.Service;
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
        if (statusBar != null) statusBar.invalidate();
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

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            // Follow Android's light/dark appearance: dark glyphs on light UI, white glyphs on dark UI.
            int nightMode = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
            KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            boolean locked = keyguard != null && keyguard.isKeyguardLocked();
            iconColor = locked ? Color.rgb(78, 80, 88) : Color.WHITE;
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

            // Real cellular signal level from Android's telephony API (0-4).
            float signalRight = getWidth() - d(87);
            float iconBase = d(20);
            beginElement(canvas, "signal", signalRight + d(8), iconBase - d(7));
            float[] heights = {6.0f, 9.5f, 13.0f, 17.0f};
            float barWidth = 4.1f;
            float barGap = 3.2f;
            int inactiveSignal = (locked || nightMode == Configuration.UI_MODE_NIGHT_YES)
                ? Color.rgb(105, 105, 110) : Color.rgb(178, 178, 178);
            for (int i = 0; i < heights.length; i++) {
                paint.setColor(i < signalLevel ? iconColor : inactiveSignal);
                paint.setAlpha(255);
                paint.setStyle(Paint.Style.FILL);
                float left = signalRight + d(i * (barWidth + barGap));
                float top = iconBase - d(heights[i]);
                RectF bar = new RectF(left, top, left + d(barWidth), iconBase);
                canvas.drawRoundRect(bar, d(2.05f), d(2.05f), paint);
            }
            canvas.restore();

            // Wi-Fi stays visible: white when connected, muted gray when disconnected.
            int wifiColor = wifiConnected ? iconColor
                : (locked || nightMode == Configuration.UI_MODE_NIGHT_YES
                    ? Color.rgb(105, 105, 110) : Color.rgb(178, 178, 178));
            float wifiCx = getWidth() - d(49);
            float wifiCy = d(11.5f);
            beginElement(canvas, "wifi", wifiCx, wifiCy + d(3));
            stroke(2.8f);
            paint.setColor(wifiColor);
            Path wifiPath = new Path();

            // Outer layer
            wifiPath.moveTo(wifiCx - d(10.0f), wifiCy - d(0.2f));
            wifiPath.cubicTo(wifiCx - d(5.5f), wifiCy - d(5.8f),
                wifiCx + d(5.5f), wifiCy - d(5.8f),
                wifiCx + d(10.0f), wifiCy - d(0.2f));
            canvas.drawPath(wifiPath, paint);

            // Middle layer: same vertical interval as the outer-to-inner spacing.
            wifiPath.reset();
            wifiPath.moveTo(wifiCx - d(6.8f), wifiCy + d(3.0f));
            wifiPath.cubicTo(wifiCx - d(3.8f), wifiCy - d(0.5f),
                wifiCx + d(3.8f), wifiCy - d(0.5f),
                wifiCx + d(6.8f), wifiCy + d(3.0f));
            canvas.drawPath(wifiPath, paint);

            // Exactly two smooth Wi-Fi arches, with one centered dot below.
            fill();
            paint.setColor(wifiColor);
            canvas.drawCircle(wifiCx, wifiCy + d(7.5f), d(1.45f), paint);
            canvas.restore();

            // iOS 26-inspired battery: thick rounded outline, inset fill and separate terminal.
            float bx = getWidth() - d(40);
            float by = d(6.8f);
            float bw = d(22.8f);
            float bh = d(12.4f);
            float outerRadius = d(5.0f);
            beginElement(canvas, "battery", bx + bw / 2f, by + bh / 2f);

            boolean darkUi = locked || nightMode == Configuration.UI_MODE_NIGHT_YES;
            int outlineColor = darkUi ? Color.rgb(78, 80, 88) : Color.WHITE;
            int chargeColor = isCharging ? Color.rgb(40, 220, 125)
                : (batteryLevel <= 20 ? Color.rgb(255, 45, 55) : outlineColor);

            // Thick outer frame.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(d(1.8f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(outlineColor);
            RectF outer = new RectF(bx + d(0.9f), by + d(0.9f),
                bx + bw - d(0.9f), by + bh - d(0.9f));
            canvas.drawRoundRect(outer, outerRadius, outerRadius, paint);

            // Inner reservoir, evenly inset from the frame.
            float innerLeft = bx + d(2.35f);
            float innerTop = by + d(2.35f);
            float innerRight = bx + bw - d(2.35f);
            float innerBottom = by + bh - d(2.35f);
            float innerRadius = d(3.0f);
            float innerWidth = innerRight - innerLeft;
            paint.setStyle(Paint.Style.FILL);

            // Fill starts at the left and scales with the actual battery percentage.
            float fillWidth = innerWidth * batteryLevel / 100f;
            if (fillWidth > 0f) {
                float fillRight = Math.min(innerRight, innerLeft + fillWidth);
                Path fillPath = new Path();
                fillPath.moveTo(fillRight, innerTop);
                fillPath.lineTo(innerLeft + innerRadius, innerTop);
                fillPath.quadTo(innerLeft, innerTop, innerLeft, innerTop + innerRadius);
                fillPath.lineTo(innerLeft, innerBottom - innerRadius);
                fillPath.quadTo(innerLeft, innerBottom, innerLeft + innerRadius, innerBottom);
                fillPath.lineTo(fillRight, innerBottom);
                fillPath.close();
                paint.setColor(chargeColor);
                canvas.drawPath(fillPath, paint);
            }

            // Percentage appears while charging or at 20% and below.
            if (isCharging || batteryLevel <= 20) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(isCharging ? Color.WHITE : Color.rgb(255, 45, 55));
                paint.setTypeface(android.graphics.Typeface.create(
                    "sans-serif-medium", android.graphics.Typeface.NORMAL));
                paint.setTextSize(d(7.6f));
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setAlpha(255);
                canvas.drawText(String.valueOf(batteryLevel),
                    bx + bw / 2f, by + bh / 2f - (paint.ascent() + paint.descent()) / 2f, paint);
            }

            // Terminal: flat inner edge and rounded outer edge, centered vertically.
            float capLeft = bx + bw - d(0.1f);
            float capRight = bx + bw + d(2.7f);
            float capTop = by + d(3.65f);
            float capBottom = by + bh - d(3.65f);
            Path terminal = new Path();
            terminal.moveTo(capLeft, capTop);
            terminal.lineTo(capLeft + d(0.55f), capTop);
            terminal.quadTo(capRight, capTop, capRight, (capTop + capBottom) / 2f);
            terminal.quadTo(capRight, capBottom, capLeft + d(0.55f), capBottom);
            terminal.lineTo(capLeft, capBottom);
            terminal.close();
            paint.setColor(outlineColor);
            canvas.drawPath(terminal, paint);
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