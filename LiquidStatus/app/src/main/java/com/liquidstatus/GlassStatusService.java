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
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class GlassStatusService extends Service {
    private static final String PREFS = "status_custom";
    private static final String ACTION_SETTINGS = "com.liquidstatus.SETTINGS_CHANGED";
    private WindowManager windowManager;
    private StatusBarView statusBar;
    private BroadcastReceiver receiver;
    private int batteryLevel = 100;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean chargingGreen = false;
    private final Runnable showStatusBar = new Runnable() {
        @Override public void run() {
            if (statusBar != null) statusBar.setVisibility(View.VISIBLE);
        }
    };
    private final Runnable enableChargingGreen = new Runnable() {
        @Override public void run() {
            chargingGreen = true;
            if (statusBar != null) statusBar.invalidate();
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
    }

    private void registerUpdates() {
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (Intent.ACTION_BATTERY_CHANGED.equals(action)) readBattery(intent);
                if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
                    handler.removeCallbacks(showStatusBar);
        handler.removeCallbacks(enableChargingGreen);
                    handler.removeCallbacks(enableChargingGreen);
                    chargingGreen = false;
                    if (statusBar != null) statusBar.setVisibility(View.GONE);
                    handler.postDelayed(showStatusBar, 5000);
                    handler.postDelayed(enableChargingGreen, 5000);
                }
                if (Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
                    handler.removeCallbacks(enableChargingGreen);
                    chargingGreen = false;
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
        registerReceiver(receiver, filter);
    }

    private void readBattery(Intent intent) {
        Intent battery = intent;
        if (battery == null) battery = registerReceiver(null,
            new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, 100);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (scale > 0) batteryLevel = Math.max(0,
                Math.min(100, Math.round(level * 100f / scale)));
        }
        if (statusBar != null) statusBar.invalidate();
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
            iconColor = (nightMode == Configuration.UI_MODE_NIGHT_YES)
                ? Color.WHITE : Color.BLACK;
            float baseline = d(20);
            float timeX = d(16);
            beginElement(canvas, "time", timeX, baseline);
            fill();
            paint.setTypeface(android.graphics.Typeface.create(
                "sans-serif", android.graphics.Typeface.BOLD));
            paint.setTextSize(d(14));
            canvas.drawText(timeFormat.format(new Date()), timeX, baseline, paint);
            canvas.restore();

            // iOS 27 reference: four stepped bars; the first is active and the remaining bars are muted gray.
            float signalRight = getWidth() - d(87);
            float iconBase = d(20);
            beginElement(canvas, "signal", signalRight + d(8), iconBase - d(7));
            float[] heights = {6.0f, 9.5f, 13.0f, 17.0f};
            float barWidth = 4.1f;
            float barGap = 1.9f;
            int inactiveSignal = (nightMode == Configuration.UI_MODE_NIGHT_YES)
                ? Color.rgb(105, 105, 110) : Color.rgb(178, 178, 178);
            for (int i = 0; i < heights.length; i++) {
                paint.setColor(i == 0 ? iconColor : inactiveSignal);
                paint.setAlpha(255);
                paint.setStyle(Paint.Style.FILL);
                float left = signalRight + d(i * (barWidth + barGap));
                float top = iconBase - d(heights[i]);
                RectF bar = new RectF(left, top, left + d(barWidth), iconBase);
                canvas.drawRoundRect(bar, d(1.5f), d(1.5f), paint);
            }
            canvas.restore();

            // iOS 27 reference Wi-Fi: two broad smooth arches with rounded ends and a compact rounded base.
            float wifiCx = getWidth() - d(49);
            float wifiCy = d(11.5f);
            beginElement(canvas, "wifi", wifiCx, wifiCy + d(3));
            stroke(3.2f);
            Path wifiPath = new Path();
            wifiPath.moveTo(wifiCx - d(10.0f), wifiCy - d(1.0f));
            wifiPath.cubicTo(wifiCx - d(5.3f), wifiCy - d(7.0f),
                wifiCx + d(5.3f), wifiCy - d(7.0f),
                wifiCx + d(10.0f), wifiCy - d(1.0f));
            canvas.drawPath(wifiPath, paint);
            wifiPath.reset();
            wifiPath.moveTo(wifiCx - d(6.0f), wifiCy + d(2.2f));
            wifiPath.cubicTo(wifiCx - d(3.2f), wifiCy - d(1.8f),
                wifiCx + d(3.2f), wifiCy - d(1.8f),
                wifiCx + d(6.0f), wifiCy + d(2.2f));
            canvas.drawPath(wifiPath, paint);

            fill();
            Path wifiBase = new Path();
            wifiBase.moveTo(wifiCx - d(2.8f), wifiCy + d(4.0f));
            wifiBase.cubicTo(wifiCx - d(2.8f), wifiCy + d(2.0f),
                wifiCx - d(1.2f), wifiCy + d(1.2f),
                wifiCx, wifiCy + d(1.2f));
            wifiBase.cubicTo(wifiCx + d(1.2f), wifiCy + d(1.2f),
                wifiCx + d(2.8f), wifiCy + d(2.0f),
                wifiCx + d(2.8f), wifiCy + d(4.0f));
            wifiBase.quadTo(wifiCx + d(2.8f), wifiCy + d(5.0f),
                wifiCx + d(2.0f), wifiCy + d(5.8f));
            wifiBase.lineTo(wifiCx + d(0.8f), wifiCy + d(7.1f));
            wifiBase.quadTo(wifiCx, wifiCy + d(7.8f),
                wifiCx - d(0.8f), wifiCy + d(7.1f));
            wifiBase.lineTo(wifiCx - d(2.0f), wifiCy + d(5.8f));
            wifiBase.quadTo(wifiCx - d(2.8f), wifiCy + d(5.0f),
                wifiCx - d(2.8f), wifiCy + d(4.0f));
            wifiBase.close();
            canvas.drawPath(wifiBase, paint);
            canvas.restore();

            // iOS 27 battery: the charge fill meets the inner left wall with no dark seam.
            float bx = getWidth() - d(40);
            float by = d(7.25f);
            float bw = d(21.5f);
            float bh = d(11.5f);
            float radius = d(3.1f);
            float outlineWidth = 1.15f;
            RectF body = new RectF(bx, by, bx + bw, by + bh);
            beginElement(canvas, "battery", bx + bw / 2f, by + bh / 2f);

            // Subtle translucent interior, then the charge is clipped to the exact inner cavity.
            fill();
            paint.setAlpha(48);
            canvas.drawRoundRect(body, radius, radius, paint);
            paint.setAlpha(255);

            // Draw the shell before the fill so the fill can run underneath its inner edge.
            stroke(outlineWidth);
            canvas.drawRoundRect(body, radius, radius, paint);

            float wall = outlineWidth / 2f;
            RectF inner = new RectF(bx + wall, by + wall,
                bx + bw - wall, by + bh - wall);
            Path clip = new Path();
            clip.addRoundRect(inner, radius - wall, radius - wall, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
            paint.setColor(chargingGreen ? Color.rgb(52, 199, 89) : iconColor);
            float fillLeft = inner.left - d(0.8f); // overlap the outline; clipping leaves no gap.
            float fillRight = inner.left
                + (inner.width() * batteryLevel / 100f);
            canvas.drawRect(fillLeft, inner.top, fillRight, inner.bottom, paint);
            canvas.restore();

            // Repaint only the outer contour; do not draw an inner inset line.
            stroke(outlineWidth);
            canvas.drawRoundRect(body, radius, radius, paint);
            fill();
            RectF cap = new RectF(bx + bw + d(1f), by + d(3.35f),
                bx + bw + d(3.1f), by + d(8.15f));
            canvas.drawRoundRect(cap, d(0.9f), d(0.9f), paint);
            canvas.restore();
        }
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(showStatusBar);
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