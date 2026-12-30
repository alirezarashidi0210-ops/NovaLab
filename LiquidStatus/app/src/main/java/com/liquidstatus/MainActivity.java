package com.liquidstatus;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {
    private static final String PREFS = "status_custom";
    private static final String ACTION_SETTINGS = "com.liquidstatus.SETTINGS_CHANGED";
    private LinearLayout root;
    private TextView permissionSummary;
    private TextView appSummary;
    private LinearLayout appList;
    private boolean showingEnabledOnly = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(8, 9, 18));
        getWindow().setNavigationBarColor(Color.rgb(8, 9, 18));
        getWindow().getDecorView().setSystemUiVisibility(0);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(8, 9, 18));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(30));
        scroll.addView(root);

        TextView brand = text("LIQUID STATUS", 12, 0xFFB79CFF, true);
        brand.setLetterSpacing(0.18f);
        root.addView(brand);

        TextView title = text("مرکز کنترل", 29, Color.WHITE, true);
        LinearLayout.LayoutParams titleP = params(-1, -2, 0, 5, 0, 0);
        root.addView(title, titleP);
        TextView subtitle = text("نوار وضعیتت رو دقیقاً همون‌طور که می‌خوای تنظیم کن.", 13, 0xFF9FA4B8, false);
        root.addView(subtitle, params(-1, -2, 0, 5, 0, 18));

        LinearLayout hero = card(0xFF17162A, 0xFF252044);
        hero.setOrientation(LinearLayout.VERTICAL);
        TextView heroTag = text("STATUS EXPERIENCE  /  27", 10, 0xFFBCA8FF, true);
        hero.addView(heroTag);
        TextView heroTitle = text("ظاهر تازه. کنترل کامل.", 21, Color.WHITE, true);
        hero.addView(heroTitle, params(-1, -2, 0, 9, 0, 3));
        TextView heroDesc = text("طراحی تیره با نور بنفش و آبی، بدون شلوغ‌کاری.", 12, 0xFFB9B7CC, false);
        hero.addView(heroDesc);
        root.addView(hero, params(-1, -2, 0, 0, 0, 16));

        LinearLayout preview = card(0xFF101521, 0xFF1E2B3D);
        preview.setOrientation(LinearLayout.VERTICAL);
        TextView previewLabel = text("پیش‌نمایش زنده", 12, 0xFFBBA6FF, true);
        preview.addView(previewLabel);
        TextView previewBar = text("۱۲:۴۵                                      )))  ▰", 18, Color.WHITE, true);
        previewBar.setGravity(Gravity.CENTER_VERTICAL);
        previewBar.setPadding(dp(5), dp(13), dp(5), dp(13));
        preview.addView(previewBar);
        TextView previewNote = text("رنگ و درصد باتری با وضعیت واقعی گوشی تغییر می‌کند.", 11, 0xFF9299AD, false);
        preview.addView(previewNote);
        root.addView(preview, params(-1, -2, 0, 0, 0, 16));

        TextView actionsTitle = text("کنترل نوار", 18, Color.WHITE, true);
        root.addView(actionsTitle, params(-1, -2, 0, 0, 0, 8));
        addAction("اجازه نمایش روی برنامه‌ها", "برای نمایش نوار روی صفحه", () -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        addAction("فعال‌سازی دسترسی برنامه‌ها", "برای تشخیص اینکه کدام اپ باز است", () ->
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        addAction("دسترسی اعلان‌ها", "برای نمایش آیکون اعلان‌ها کنار ساعت", () ->
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        addAction("شروع نوار وضعیت", "اجرای نوار شناور", () -> startStatusBar());
        addAction("توقف نوار وضعیت", "خاموش کردن نوار شناور", () ->
            stopService(new Intent(this, GlassStatusService.class)));

        permissionSummary = text("", 12, 0xFFB9B7CC, false);
        LinearLayout permissionCard = card(0xFF131522, 0xFF29213F);
        permissionCard.addView(permissionSummary);
        root.addView(permissionCard, params(-1, -2, 0, 8, 0, 18));

        TextView positionTitle = text("جابه‌جایی و اندازه آیکون‌ها", 18, Color.WHITE, true);
        root.addView(positionTitle, params(-1, -2, 0, 18, 0, 4));
        TextView positionHint = text("موقعیت افقی و عمودی و اندازه هر آیکون را جداگانه تنظیم کن.", 11, 0xFF9299AD, false);
        root.addView(positionHint, params(-1, -2, 0, 0, 0, 8));
        addIconControls("ساعت", "time", -100, 100, -30, 30);
        addIconControls("اعلان‌ها", "notifications", -100, 100, -30, 30);
        addIconControls("آنتن", "signal", -100, 100, -30, 30);
        addIconControls("وای‌فای", "wifi", -100, 100, -30, 30);
        addIconControls("باتری", "battery", -100, 100, -30, 30);

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        TextView appsTitle = text("مدیریت اپ‌ها", 19, Color.WHITE, true);
        heading.addView(appsTitle, new LinearLayout.LayoutParams(0, -2, 1));
        appSummary = text("", 11, 0xFFBBA6FF, true);
        heading.addView(appSummary);
        root.addView(heading, params(-1, -2, 0, 0, 0, 8));

        TextView appHint = text("روشن: نوار نمایش داده شود  •  خاموش: نوار پنهان شود", 11, 0xFF9299AD, false);
        root.addView(appHint, params(-1, -2, 0, 0, 0, 10));

        LinearLayout filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        TextView all = filterButton("همه برنامه‌ها", false);
        TextView enabled = filterButton("فقط فعال‌ها", true);
        filters.addView(all, new LinearLayout.LayoutParams(0, dp(42), 1));
        filters.addView(enabled, new LinearLayout.LayoutParams(0, dp(42), 1));
        all.setOnClickListener(v -> { showingEnabledOnly = false; refreshAppList(); });
        enabled.setOnClickListener(v -> { showingEnabledOnly = true; refreshAppList(); });
        root.addView(filters, params(-1, -2, 0, 0, 0, 10));

        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        root.addView(appList, params(-1, -2, 0, 0, 0, 12));

        TextView foot = text("نکته: بعضی برنامه‌های سیستمی یا صفحه قفل ممکن است محدودیت نمایش داشته باشند.", 11, 0xFF858CA1, false);
        LinearLayout note = card(0xFF111421, 0xFF24243A);
        note.addView(foot);
        root.addView(note, params(-1, -2, 0, 0, 0, 0));

        setContentView(scroll);
        refreshAppList();
        refreshPermissions();
    }

    private void startStatusBar() {
        if (!Settings.canDrawOverlays(this)) {
            permissionSummary.setText("اول مجوز نمایش روی برنامه‌ها را فعال کن.");
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        if (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.READ_PHONE_STATE}, 42);
            return;
        }
        startService(new Intent(this, GlassStatusService.class));
        permissionSummary.setText("نوار وضعیت فعال شد.");
    }

    private boolean hasUsageAccess() {
        try {
            AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) { return false; }
    }

    private void refreshPermissions() {
        if (permissionSummary == null) return;
        String overlay = Settings.canDrawOverlays(this) ? "فعال" : "نیاز به مجوز";
        String usage = hasUsageAccess() ? "فعال" : "نیاز به مجوز";
        boolean notifications = false;
        try {
            String enabled = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
            notifications = enabled != null && enabled.contains(getPackageName());
        } catch (Exception ignored) {}
        String notificationAccess = notifications ? "فعال" : "نیاز به مجوز";
        permissionSummary.setText("نمایش روی برنامه‌ها: " + overlay
            + "\nتشخیص برنامهٔ باز: " + usage
            + "\nدسترسی اعلان‌ها: " + notificationAccess);
    }

    private void refreshAppList() {
        if (appList == null) return;
        appList.removeAllViews();
        Intent launch = new Intent(Intent.ACTION_MAIN);
        launch.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = getPackageManager().queryIntentActivities(launch, 0);
        Collections.sort(apps, new Comparator<ResolveInfo>() {
            @Override public int compare(ResolveInfo a, ResolveInfo b) {
                return String.valueOf(a.loadLabel(getPackageManager())).compareToIgnoreCase(String.valueOf(b.loadLabel(getPackageManager())));
            }
        });
        int active = 0;
        int inactive = 0;
        for (ResolveInfo info : apps) {
            String packageName = info.activityInfo.packageName;
            boolean enabled = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("app_enabled_" + packageName, true);
            if (enabled) active++; else inactive++;
            if (showingEnabledOnly && !enabled) continue;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(12), dp(8));
            row.setBackground(round(0xFF171A29, 0xFF292B42, 16));
            ImageView icon = new ImageView(this);
            try { icon.setImageDrawable(info.loadIcon(getPackageManager())); } catch (Exception ignored) {}
            row.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));
            TextView name = text(String.valueOf(info.loadLabel(getPackageManager())), 14, Color.WHITE, true);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nameP = new LinearLayout.LayoutParams(0, -2, 1);
            nameP.leftMargin = dp(12);
            row.addView(name, nameP);
            Switch toggle = new Switch(this);
            toggle.setChecked(enabled);
            toggle.setShowText(false);
            toggle.setThumbTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{0xFFE6D9FF, 0xFF9295A5}));
            toggle.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{0xFF7546E8, 0xFF34384B}));
            toggle.setOnCheckedChangeListener((button, checked) -> {
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("app_enabled_" + packageName, checked).apply();
                sendSettingsChanged();
                refreshAppList();
            });
            row.addView(toggle);
            appList.addView(row, params(-1, -2, 0, 0, 0, 6));
        }
        appSummary.setText(active + " فعال  •  " + inactive + " غیرفعال");
        if (apps.isEmpty()) {
            appList.addView(text("برنامه‌ای برای نمایش پیدا نشد.", 13, 0xFF9FA4B8, false));
        }
    }

    private void addIconControls(String title, String key, int minX, int maxX, int minY, int maxY) {
        LinearLayout panel = card(0xFF141827, 0xFF20243A);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.addView(text(title, 14, Color.WHITE, true));
        addSettingSlider(panel, key, "جابجایی افقی", "_x", minX, maxX, 0);
        addSettingSlider(panel, key, "جابجایی عمودی", "_y", minY, maxY, 0);
        addSettingSlider(panel, key, "اندازه", "_size", 50, 150, 100);
        root.addView(panel, params(-1, -2, 0, 0, 0, 8));
    }

    private void addSettingSlider(LinearLayout parent, String key, String label, String suffix,
            int min, int max, int fallback) {
        TextView caption = text(label, 11, 0xFFB9B7CC, false);
        parent.addView(caption, params(-1, -2, 0, 7, 0, 0));
        SeekBar seek = new SeekBar(this);
        seek.setMax(max - min);
        int current = getSharedPreferences(PREFS, MODE_PRIVATE).getInt(key + suffix, fallback);
        seek.setProgress(Math.max(0, Math.min(max - min, current - min)));
        seek.setProgressTintList(ColorStateList.valueOf(0xFF9B78FF));
        seek.setThumbTintList(ColorStateList.valueOf(0xFFE0D5FF));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int value = min + progress;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(key + suffix, value).apply();
                sendSettingsChanged();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        parent.addView(seek, params(-1, dp(34), 0, 0, 0, 0));
    }

    private void sendSettingsChanged() {
        sendBroadcast(new Intent(ACTION_SETTINGS).setPackage(getPackageName()));
    }

    private TextView filterButton(String label, boolean selected) {
        TextView view = text(label, 12, selected ? 0xFFD8C8FF : 0xFFB6B8C8, true);
        view.setGravity(Gravity.CENTER);
        view.setBackground(round(selected ? 0xFF33205F : 0xFF171A29, 0xFF39304F, 22));
        return view;
    }

    private void addAction(String title, String subtitle, Runnable action) {
        LinearLayout item = card(0xFF171A29, 0xFF302A49);
        item.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(title, 14, Color.WHITE, true);
        TextView d = text(subtitle, 11, 0xFF9DA3B8, false);
        item.addView(t);
        item.addView(d, params(-1, -2, 0, 4, 0, 0));
        item.setOnClickListener(v -> action.run());
        root.addView(item, params(-1, -2, 0, 0, 0, 7));
    }

    private LinearLayout card(int start, int end) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(15), dp(14), dp(15), dp(14));
        box.setBackground(round(start, end, 20));
        return box;
    }

    private GradientDrawable round(int start, int end, int radius) {
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{start, end});
        gd.setCornerRadius(dp(radius));
        gd.setStroke(dp(1), 0xFF34304E);
        return gd;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private LinearLayout.LayoutParams params(int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return p;
    }

    private int dp(int value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onResume() {
        super.onResume();
        refreshPermissions();
        refreshAppList();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 42 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startStatusBar();
        refreshPermissions();
    }
}