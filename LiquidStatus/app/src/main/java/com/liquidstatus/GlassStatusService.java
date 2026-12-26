package com.liquidstatus;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class GlassStatusService extends Service {
    private WindowManager windowManager;
    private StatusBarView statusBar;
    private BroadcastReceiver receiver;
    private int batteryLevel = 100;

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        statusBar = new StatusBarView(this);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            dp(30),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        );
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
                if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) readBattery(intent);
                if (statusBar != null) statusBar.invalidate();
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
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
        private final SimpleDateFormat timeFormat =
            new SimpleDateFormat("HH:mm", Locale.getDefault());

        // MANUAL POSITIONING: change these values (dp) to move each element.
        private static final float TIME_X = 16f;
        private static final float TIME_BASELINE_Y = 20f;
        private static final float ICONS_BASELINE_Y = 20f;
        private static final float SIGNAL_RIGHT_GAP = 86f;
        private static final float WIFI_RIGHT_GAP = 49f;
        private static final float BATTERY_RIGHT_GAP = 17f;
        private static final float ICONS_Y_SHIFT = 0f;

        StatusBarView(Context context) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setBackgroundColor(Color.TRANSPARENT);
        }

        private float d(float value) { return value * density; }

        private void fill() {
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        private void stroke(float width) {
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(d(width));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            fill();
            paint.setTypeface(android.graphics.Typeface.create(
                "sans-serif", android.graphics.Typeface.BOLD));
            paint.setTextSize(d(14));
            canvas.drawText(timeFormat.format(new Date()),
                d(TIME_X), d(TIME_BASELINE_Y), paint);

            // iOS 27-style cellular bars: taller, wider and fully rounded.
            float signalRight = getWidth() - d(SIGNAL_RIGHT_GAP);
            float base = d(ICONS_BASELINE_Y + ICONS_Y_SHIFT);
            float[] heights = {5f, 8f, 11f, 14f};
            for (int i = 0; i < heights.length; i++) {
                float left = signalRight + d(i * 4.5f);
                float top = base - d(heights[i]);
                canvas.drawRoundRect(left, top, left + d(3.2f), base,
                    d(2f), d(2f), paint);
            }

            // iOS 27-style Wi-Fi: bold rounded arcs and a solid lower dot.
            float wifiCx = getWidth() - d(WIFI_RIGHT_GAP);
            float wifiCy = d(11.5f + ICONS_Y_SHIFT);
            stroke(2.6f);
            RectF arc = new RectF(wifiCx - d(9f), wifiCy - d(6f),
                wifiCx + d(9f), wifiCy + d(12f));
            canvas.drawArc(arc, 225f, 90f, false, paint);
            arc.set(wifiCx - d(6f), wifiCy - d(3.5f),
                wifiCx + d(6f), wifiCy + d(8.5f));
            canvas.drawArc(arc, 225f, 90f, false, paint);
            arc.set(wifiCx - d(3f), wifiCy - d(1f),
                wifiCx + d(3f), wifiCy + d(5f));
            canvas.drawArc(arc, 225f, 90f, false, paint);
            fill();
            canvas.drawCircle(wifiCx, wifiCy + d(6.2f), d(1.7f), paint);

            // iOS 27-inspired pill battery with a live charge fill.
            float bx = getWidth() - d(BATTERY_RIGHT_GAP) - d(23f);
            float by = d(7f + ICONS_Y_SHIFT);
            float bw = d(21f);
            float bh = d(12f);
            RectF body = new RectF(bx, by, bx + bw, by + bh);
            fill();
            paint.setAlpha(75);
            canvas.drawRoundRect(body, d(6f), d(6f), paint);
            paint.setAlpha(255);
            canvas.save();
            Path clip = new Path();
            clip.addRoundRect(body, d(6f), d(6f), Path.Direction.CW);
            canvas.clipPath(clip);
            canvas.drawRect(bx, by, bx + bw * batteryLevel / 100f, by + bh, paint);
            canvas.restore();
            RectF cap = new RectF(bx + bw + d(1f), by + d(3.5f),
                bx + bw + d(3f), by + d(8.5f));
            canvas.drawRoundRect(cap, d(1f), d(1f), paint);
        }
    }

    @Override public void onDestroy() {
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