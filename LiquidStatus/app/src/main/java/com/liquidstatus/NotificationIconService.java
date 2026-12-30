package com.liquidstatus;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.graphics.drawable.Drawable;
import android.content.Intent;
import java.util.ArrayList;
import java.util.List;

public class NotificationIconService extends NotificationListenerService {
    private static final Object LOCK = new Object();
    private static final ArrayList<Drawable> ICONS = new ArrayList<>();

    public static List<Drawable> getIcons() {
        synchronized (LOCK) { return new ArrayList<>(ICONS); }
    }

    @Override public void onListenerConnected() {
        super.onListenerConnected();
        refreshIcons();
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        refreshIcons();
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        refreshIcons();
    }

    private void refreshIcons() {
        ArrayList<Drawable> next = new ArrayList<>();
        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active != null) {
                for (StatusBarNotification item : active) {
                    if (item == null || item.getPackageName().equals(getPackageName())) continue;
                    if (item.getNotification() == null || item.getNotification().getSmallIcon() == null) continue;
                    Drawable icon = item.getNotification().getSmallIcon().loadDrawable(this);
                    if (icon != null) next.add(icon);
                    if (next.size() >= 5) break;
                }
            }
        } catch (Exception ignored) {}
        synchronized (LOCK) {
            ICONS.clear();
            ICONS.addAll(next);
        }
        sendBroadcast(new Intent("com.liquidstatus.NOTIFICATIONS_CHANGED").setPackage(getPackageName()));
    }
}