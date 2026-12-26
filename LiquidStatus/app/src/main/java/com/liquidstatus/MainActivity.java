package com.liquidstatus;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.Manifest;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int SHIZUKU_REQUEST = 41;
    private static final int PHONE_PERMISSION_REQUEST = 42;
    private static final String PREFS = "status_custom";
    private static final String ACTION_SETTINGS = "com.liquidstatus.SETTINGS_CHANGED";
    private TextView status;
    private LinearLayout root;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(17, 20, 29));
        getWindow().setNavigationBarColor(Color.rgb(17, 20, 29));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(28), dp(22), dp(28));
        root.setBackgroundColor(Color.rgb(17, 20, 29));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("iOS 27 Status Bar");
        title.setTextColor(Color.WHITE);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("جایگاه و اندازه هر بخش را جداگانه تنظیم کن.");
        desc.setTextColor(0xFFB8C2D8);
        desc.setTextSize(14);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
        dp.topMargin = dp(8);
        root.addView(desc, dp);

        status = new TextView(this);
        status.setTextColor(0xFFE7ECF7);
        status.setTextSize(13);
        status.setPadding(0, dp(18), 0, dp(12));
        root.addView(status);

        addButton("اجازه نمایش روی برنامه‌ها", v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        addButton("شروع نوار", v -> startGlass());
        addButton("توقف نوار", v -> stopService(new Intent(this, GlassStatusService.class)));

        addSection("ساعت", "time");
        addSection("آنتن", "signal");
        addSection("وای‌فای", "wifi");
        addSection("باتری", "battery");

        addButton("بازنشانی تنظیمات", v -> {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().clear().apply();
            recreate();
            sendSettingsChanged();
        });

        TextView note = new TextView(this);
        note.setText("تغییرات موقعیت و اندازه بعد از حرکت دادن نوار اعمال می‌شوند. نوار اصلی اندروید را خودت جداگانه مخفی کن.");
        note.setTextColor(0xFF9DAAC2);
        note.setTextSize(12);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(18);
        root.addView(note, np);
        setContentView(scroll);
        refreshStatus();
    }

    private void addSection(String title, String key) {
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(18);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(22);
        hp.bottomMargin = dp(5);
        root.addView(heading, hp);

        addSlider(key, "جابجایی افقی", "x", -40, 40, " dp");
        addSlider(key, "جابجایی عمودی", "y", -20, 20, " dp");
        addSlider(key, "اندازه", "size", 50, 180, "%");
    }

    private void addSlider(String key, String title, String suffix,
                           int min, int max, String unit) {
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String prefKey = key + "_" + suffix;
        int defaultValue = suffix.equals("size") ? 100 : 0;
        int initial = prefs.getInt(prefKey, defaultValue);

        TextView label = new TextView(this);
        label.setText(title + ": " + initial + unit);
        label.setTextColor(0xFFD8DFED);
        label.setTextSize(13);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(7);
        root.addView(label, lp);

        SeekBar seek = new SeekBar(this);
        seek.setMax(max - min);
        seek.setProgress(initial - min);
        root.addView(seek, new LinearLayout.LayoutParams(-1, dp(36)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int value = progress + min;
                label.setText(title + ": " + value + unit);
                if (fromUser) {
                    prefs.edit().putInt(prefKey, value).apply();
                    sendSettingsChanged();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
    }

    private void sendSettingsChanged() {
        sendBroadcast(new Intent(ACTION_SETTINGS).setPackage(getPackageName()));
    }

    private void addButton(String label, View.OnClickListener listener) {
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
            status.setText("Shizuku متصل نیست.");
            return;
        }
        if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            status.setText("مجوز Shizuku فعال است.");
        } else {
            Shizuku.requestPermission(SHIZUKU_REQUEST);
            status.setText("درخواست مجوز ارسال شد.");
        }
    }

    private void startGlass() {
        if (!Settings.canDrawOverlays(this)) {
            status.setText("اول اجازه نمایش روی برنامه‌ها را فعال کن.");
            return;
        }
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE},
                PHONE_PERMISSION_REQUEST);
            status.setText("برای نمایش قدرت واقعی آنتن، مجوز تلفن را تأیید کن.");
            return;
        }
        startService(new Intent(this, GlassStatusService.class));
        status.setText("نوار فعال شد.");
    }

    @Override public void onRequestPermissionsResult(int requestCode,
            String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PHONE_PERMISSION_REQUEST) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startGlass();
            } else if (status != null) {
                status.setText("مجوز تلفن داده نشد؛ آنتن واقعی قابل خواندن نیست.");
            }
        }
    }

    private void refreshStatus() {
        boolean overlay = Settings.canDrawOverlays(this);
        status.setText("مجوز نمایش روی برنامه‌ها: " + (overlay ? "فعال" : "غیرفعال"));
    }

    private int dp(int value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onResume() {
        super.onResume();
        if (status != null) refreshStatus();
    }
}