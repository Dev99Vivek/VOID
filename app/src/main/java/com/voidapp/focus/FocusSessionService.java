package com.voidapp.focus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class FocusSessionService extends Service {
    private static final String CHANNEL_ID = "void_focus_session";
    private static final int NOTIFICATION_ID = 7101;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!AppPrefs.isSessionActive(FocusSessionService.this)) {
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf();
                return;
            }
            if (AppPrefs.getRemainingMs(FocusSessionService.this) <= 0L) {
                AppPrefs.completeSession(FocusSessionService.this);
                updateNotification("Focus session complete. Nice work.", false);
                handler.postDelayed(() -> {
                    stopForeground(STOP_FOREGROUND_REMOVE);
                    stopSelf();
                }, 1800L);
                return;
            }
            String message = AppPrefs.isSessionPaused(FocusSessionService.this)
                    ? "Session paused · " + MainActivity.formatClock(AppPrefs.getRemainingMs(FocusSessionService.this)) + " left"
                    : "Focus time left: " + MainActivity.formatClock(AppPrefs.getRemainingMs(FocusSessionService.this));
            updateNotification(message, true);
            handler.postDelayed(this, 1000L);
        }
    };

    public static void start(Context context) {
        Intent intent = new Intent(context, FocusSessionService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent);
        else context.startService(intent);
    }
    public static void stop(Context context) {
        context.stopService(new Intent(context, FocusSessionService.class));
    }

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIFICATION_ID, buildNotification("Focus session is running.", true));
        handler.removeCallbacks(ticker);
        handler.post(ticker);
        return START_STICKY;
    }
    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "ZENITH focus sessions", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Shows the remaining time for an active focus session.");
            channel.setShowBadge(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }
    private Notification buildNotification(String message, boolean ongoing) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("ZENITH · Focus session")
                .setContentText(message).setContentIntent(pending).setOngoing(ongoing)
                .setAutoCancel(false).setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_PROGRESS);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return builder.build();
    }
    private void updateNotification(String message, boolean ongoing) {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        manager.notify(NOTIFICATION_ID, buildNotification(message, ongoing));
    }
    @Override public void onDestroy() {
        handler.removeCallbacks(ticker);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
