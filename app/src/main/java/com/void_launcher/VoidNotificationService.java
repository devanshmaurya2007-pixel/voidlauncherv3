package com.void_launcher;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * VoidNotificationService
 * ───────────────────────
 * Listens to ONLY phone/call notifications from the system telephony stack.
 * All other notifications are silently cancelled so they never appear.
 *
 * The user must grant Notification Access in:
 *   Settings → Apps → Special app access → Notification access → Void
 *
 * (The root freeze script handles this grant automatically via ADB.)
 */
public class VoidNotificationService extends NotificationListenerService {

    // Only allow notifications from these packages through
    private static final String[] ALLOWED_NOTIF_PKGS = {
        "com.android.phone",
        "com.android.server.telecom",
        "com.samsung.android.dialer",
        "com.android.dialer",
    };

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        for (String allowed : ALLOWED_NOTIF_PKGS) {
            if (pkg.equals(allowed)) return; // allow through
        }
        // Cancel everything else immediately
        try { cancelNotification(sbn.getKey()); } catch (Exception ignored) {}
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        // nothing needed
    }
}
