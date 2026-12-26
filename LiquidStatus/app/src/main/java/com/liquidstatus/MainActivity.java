package com.liquidstatus;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int SHIZUKU_REQUEST = 41;
    private TextView status;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(17, 20, 29));
        getWindow().setNavigationBarColor(Color.rgb(17, 20, 29));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(28), dp(22), dp(22));
        root.setBackgroundColor(Color.rgb(17, 20, 29));

        TextView title = new TextView(this);
        title.setText("Liquid Status");
        title.setTextColor(Color.WHITE);
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("iOS-inspired Liquid Glass status bar for Android");
        desc.setTextColor(0xFFB8C2D8);
        desc.setTextSize(14);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
        dp.topMargin = dp(8);
        root.addView(desc, dp);

        status = new TextView(this);
        status.setTextColor(0xFFE7ECF7);
        status.setTextSize(14);
        status.setPadding(0, dp(22), 0, dp(18));
        root.addView(status);

        addButton(root, "Allow display over other apps", v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        addButton(root, "Connect to Shizuku", v -> requestShizuku());
        addButton(root, "Start Liquid Status", v -> startGlass());
        addButton(root, "Stop Liquid Status", v -> stopService(new Intent(this, GlassStatusService.class)));

        TextView note = new TextView(this);
        note.setText("Build 0.1: status overlay prototype. The original Android status bar is NOT disabled in this build. We will only add that system-level step after verifying device-specific behaviour.");
        note.setTextColor(0xFF9DAAC2);
        note.setTextSize(12);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(22);
        root.addView(note, np);
        setContentView(root);
        refreshStatus();
    }

    private void addButton(LinearLayout root, String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(9);
        root.addView(b, p);
    }

    private void requestShizuku() {
        if (!Shizuku.pingBinder()) {
            status.setText("Shizuku binder is not connected. Open Shizuku and check its service.");
            return;
        }
        if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            status.setText("Shizuku permission already granted.");
        } else {
            Shizuku.requestPermission(SHIZUKU_REQUEST);
            status.setText("Shizuku permission request sent.");
        }
    }

    private void startGlass() {
        if (!Settings.canDrawOverlays(this)) {
            status.setText("First allow display over other apps.");
            return;
        }
        Intent i = new Intent(this, GlassStatusService.class);
        startService(i);
        status.setText("Liquid Status overlay started.");
    }

    private void refreshStatus() {
        boolean binder = Shizuku.pingBinder();
        boolean permission = binder && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED;
        status.setText("Shizuku: " + (binder ? "connected" : "not connected")
            + "\nShizuku permission: " + (permission ? "granted" : "not granted")
            + "\nOverlay permission: " + (Settings.canDrawOverlays(this) ? "granted" : "not granted"));
    }

    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
    @Override protected void onResume() { super.onResume(); if (status != null) refreshStatus(); }
}
