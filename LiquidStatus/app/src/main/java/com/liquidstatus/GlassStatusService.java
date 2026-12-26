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

    private void createBar() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(15), 0, dp(15), 0);

        GradientDrawable glass = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xD92C3446, 0xC91A2233, 0xD92C3446});
        glass.setCornerRadius(dp(24));
        glass.setStroke(dp(1), 0x66FFFFFF);
        row.setBackground(glass);
        row.setElevation(dp(8));

        clock = makeText(0xFFFFFFFF, 13, true);
        network = makeText(0xFFE8EDF8, 11, false);
        bluetooth = makeText(0xFFE8EDF8, 13, false);
        battery = makeText(0xFFFFFFFF, 12, true);

        row.addView(clock, new LinearLayout.LayoutParams(0, -1, 1));
        row.addView(network);
        TextView gap = makeText(Color.TRANSPARENT, 4, false);
        row.addView(gap, new LinearLayout.LayoutParams(dp(9), 1));
        row.addView(bluetooth);
        TextView gap2 = makeText(Color.TRANSPARENT, 4, false);
        row.addView(gap2, new LinearLayout.LayoutParams(dp(9), 1));
        row.addView(battery);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, dp(34),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = dp(5);
        if (Build.VERSION.SDK_INT >= 31) {
            params.setBlurBehindRadius(dp(18));
            params.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        }
        bar = row;
        windowManager.addView(bar, params);
    }

    private TextView makeText(int color, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private void registerUpdates() {
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { updateInfo(); }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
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
        if (i == null) return "BAT";
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = scale > 0 ? Math.round(level * 100f / scale) : -1;
        return pct >= 0 ? "▰ " + pct + "%" : "BAT";
    }

    private String readNetwork() {
        ConnectivityManager cm = (ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        if (cm == null) return "◌";
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        if (caps == null) return "○";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "4G";
        return "NET";
    }

    private String readBluetooth() {
        try {
            if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != PackageManager.PERMISSION_GRANTED)
                return "ᛒ";
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            return a != null && a.isEnabled() ? "ᛒ" : "ᛒ̸";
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
