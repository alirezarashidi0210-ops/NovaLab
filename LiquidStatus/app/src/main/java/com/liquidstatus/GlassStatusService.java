package com.liquidstatus;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.bluetooth.BluetoothAdapter;
import android.content.pm.PackageManager;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class GlassStatusService extends Service {
    private WindowManager windowManager;
    private View bar;
    private TextView clock, network, bluetooth, battery;
    private BroadcastReceiver receiver;

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createBar();
        registerUpdates();
        updateInfo();
    }

    private GradientDrawable glass(int radius) {
        GradientDrawable d = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xE83A465B, 0xD91B2435, 0xE82A3549});
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), 0x88FFFFFF);
        return d;
    }

    private TextView makeText(int color, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private TextView makeGlassIcon(String glyph) {
        TextView t = makeText(Color.WHITE, 13, true);
        t.setText(glyph);
        t.setBackground(glass(12));
        t.setElevation(dp(2));
        t.setPadding(dp(5), 0, dp(5), 0);
        return t;
    }

    private void createBar() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(12), 0, dp(10), 0);

        // A single edge-to-edge custom status strip; no floating bar below it.
        GradientDrawable background = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xF0161D2A, 0xEE202A3D});
        background.setStroke(dp(1), 0x55FFFFFF);
        row.setBackground(background);

        clock = makeText(Color.WHITE, 13, true);
        clock.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        network = makeGlassIcon("◉");
        bluetooth = makeGlassIcon("ᛒ");
        battery = makeGlassIcon("▰");

        row.addView(clock, new LinearLayout.LayoutParams(0, -1, 1));
        addIcon(row, network, 27);
        addIcon(row, bluetooth, 27);
        addIcon(row, battery, 48);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, dp(28),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = 0;
        bar = row;
        windowManager.addView(bar, params);
    }

    private void addIcon(LinearLayout row, TextView icon, int width) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(width), dp(23));
        p.leftMargin = dp(4);
        row.addView(icon, p);
    }

    private void registerUpdates() {
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { updateInfo(); }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        registerReceiver(receiver, f);
    }

    private void updateInfo() {
        if (clock == null) return;
        clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        battery.setText(readBattery());
        network.setText(readNetwork());
        bluetooth.setText(readBluetooth());
    }

    private String readBattery() {
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return "▰";
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = scale > 0 ? Math.round(level * 100f / scale) : -1;
        return pct >= 0 ? "▰ " + pct + "%" : "▰";
    }

    private String readNetwork() {
        ConnectivityManager cm = (ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        if (cm == null) return "◌";
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        if (caps == null) return "○";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "⌁";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "◉";
        return "○";
    }

    private String readBluetooth() {
        try {
            if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != PackageManager.PERMISSION_GRANTED)
                return "ᛒ";
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            return a != null && a.isEnabled() ? "ᛒ" : "ᛒ";
        } catch (Exception e) { return "ᛒ"; }
    }

    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onDestroy() {
        if (receiver != null) try { unregisterReceiver(receiver); } catch (Exception ignored) {}
        if (windowManager != null && bar != null) try { windowManager.removeView(bar); } catch (Exception ignored) {}
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}