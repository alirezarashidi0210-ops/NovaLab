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
            dp(28),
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
                if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                    readBattery(intent);
                }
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
        if (battery == null) {
            battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        }
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, 100);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (scale > 0) batteryLevel = Math.max(0, Math.min(100, Math.round(level * 100f / scale)));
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

        StatusBarView(Context context) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setBackgroundColor(Color.TRANSPARENT);
        }

        private float d(float value) { return value * density; }

        private void stroke(Canvas canvas, float width) {
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(d(width));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float h = getHeight();
            float baseline = d(19);
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            paint.setTextSize(d(14));
            canvas.drawText(timeFormat.format(new Date()), d(16), baseline, paint);

            // Cellular signal: four clean iPhone-style bars.
            float right = getWidth() - d(83);
            float base = d(19);
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.FILL);
            float[] heights = {d(5), d(8), d(11), d(14)};
            for (int i = 0; i < heights.length; i++) {
                float x = right + d(i * 4.2f);
                canvas.drawRoundRect(x, base - heights[i], x + d(2.8f), base,
                    d(1.2f), d(1.2f), paint);
            }

            // Wi-Fi arcs.
            float cx = getWidth() - d(48);
            float cy = d(12);
            stroke(canvas, 1.8f);
            RectF arc = new RectF(cx - d(8), cy - d(5), cx + d(8), cy + d(11));
            canvas.drawArc(arc, 225, 90, false, paint);
            arc.set(cx - d(5.2f), cy - d(2.2f), cx + d(5.2f), cy + d(8.2f));
            canvas.drawArc(arc, 225, 90, false, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy + d(5.4f), d(1.35f), paint);

            // Battery outline and live fill level.
            float bx = getWidth() - d(34);
            float by = d(7);
            float bw = d(19);
            float bh = d(11);
            stroke(canvas, 1.35f);
            RectF body = new RectF(bx, by, bx + bw, by + bh);
            canvas.drawRoundRect(body, d(2.5f), d(2.5f), paint);
            paint.setStyle(Paint.Style.FILL);
            float innerWidth = (bw - d(4)) * batteryLevel / 100f;
            canvas.drawRoundRect(bx + d(2), by + d(2), bx + d(2) + innerWidth,
                by + bh - d(2), d(1), d(1), paint);
            canvas.drawRoundRect(bx + bw + d(1), by + d(3.3f),
                bx + bw + d(3), by + d(7.7f), d(1), d(1), paint);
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
