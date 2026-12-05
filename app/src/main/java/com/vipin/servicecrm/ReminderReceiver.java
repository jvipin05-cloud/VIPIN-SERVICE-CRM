package com.vipin.servicecrm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

public class ReminderReceiver extends BroadcastReceiver {

    private static final String PREF = "vipin_service_crm";
    private static final String REMINDERS = "reminders";
    private static final String CHANNEL_ID = "vipin_crm_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;

        long reminderId = intent.getLongExtra("reminder_id", -1L);
        String type = safe(intent.getStringExtra("type"), "CUSTOMER REMINDER");
        String customer = safe(intent.getStringExtra("customer"), "CUSTOMER");
        String mobile = safe(intent.getStringExtra("mobile"), "");
        String details = safe(intent.getStringExtra("details"), "");

        // Ignore deleted, completed, or already-notified saved reminders.
        if (reminderId >= 0 && isReminderAlreadyHandled(context, reminderId)) return;

        // Do not mark FIRED when permission is missing. The saved reminder stays
        // pending and MainActivity can retry delivery after permission is granted.
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !manager.areNotificationsEnabled()) {
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "VIPIN SERVICE CRM REMINDERS",
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("AMC, PAYMENT AND SERVICE REMINDERS");
            manager.createNotificationChannel(channel);
        }

        Intent openApp = new Intent(context, MainActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (reminderId >= 0) openApp.putExtra("reminder_id", reminderId);

        int requestCode = reminderId >= 0
                ? (int) (reminderId & 0x7fffffff) : 8102;
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, requestCode, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String message = customer;
        if (!mobile.isEmpty()) message += " | " + mobile;
        if (!details.isEmpty()) message += "\n" + details;

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(context, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(context);
            builder.setPriority(Notification.PRIORITY_HIGH);
        }

        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("VIPIN CRM - " + type)
                .setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build();

        int notificationId = reminderId >= 0
                ? (int) (reminderId & 0x7fffffff)
                : (int) System.currentTimeMillis();

        try {
            manager.notify(notificationId, notification);
            // Persist FIRED only after NotificationManager accepts the notification.
            // The reminder object is never deleted here; only user action can delete it.
            if (reminderId >= 0) markReminderFired(context, reminderId);
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    private static String safe(String value, String fallback) {
        return value == null ? fallback : value;
    }

    private boolean isReminderAlreadyHandled(Context context, long reminderId) {
        SharedPreferences prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        try {
            JSONArray items = new JSONArray(prefs.getString(REMINDERS, "[]"));
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item != null && item.optLong("ID", -2L) == reminderId) {
                    return item.optBoolean("DONE", false)
                            || item.optBoolean("FIRED", false);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        // A missing/corrupt saved reminder must not create a stale notification.
        return true;
    }

    private void markReminderFired(Context context, long reminderId) {
        SharedPreferences prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        try {
            JSONArray items = new JSONArray(prefs.getString(REMINDERS, "[]"));
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item != null && item.optLong("ID", -2L) == reminderId) {
                    if (item.optBoolean("DONE", false)) return;
                    item.put("FIRED", true);
                    prefs.edit().putString(REMINDERS, items.toString()).commit();
                    return;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
