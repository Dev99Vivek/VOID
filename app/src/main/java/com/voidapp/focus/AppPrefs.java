package com.voidapp.focus;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Calendar;
import java.util.Locale;
import java.util.Set;

final class AppPrefs {
    static final String FILE = "void_focus";
    private AppPrefs() {}

    static SharedPreferences get(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
    static boolean isSessionActive(Context context) {
        return get(context).getBoolean("session_active", false);
    }
    static boolean isSessionPaused(Context context) {
        return isSessionActive(context) && get(context).getBoolean("session_paused", false);
    }
    static boolean isSessionBlocking(Context context) {
        return isSessionActive(context) && !isSessionPaused(context);
    }
    static long getEndAt(Context context) {
        return get(context).getLong("session_end_at", 0L);
    }
    static long getDurationMs(Context context) {
        return get(context).getLong("session_duration_ms", 25L * 60L * 1000L);
    }
    static long getRemainingMs(Context context) {
        SharedPreferences prefs = get(context);
        if (!prefs.getBoolean("session_active", false)) return 0L;
        if (prefs.getBoolean("session_paused", false)) return Math.max(0L, prefs.getLong("session_paused_remaining", 0L));
        return Math.max(0L, prefs.getLong("session_end_at", 0L) - System.currentTimeMillis());
    }
    static void startSession(Context context, int minutes) {
        long now = System.currentTimeMillis();
        long duration = minutes * 60L * 1000L;
        get(context).edit()
                .putBoolean("session_active", true)
                .putBoolean("session_paused", false)
                .putLong("session_started_at", now)
                .putLong("session_duration_ms", duration)
                .putLong("session_end_at", now + duration)
                .putLong("session_paused_remaining", duration)
                .apply();
    }
    static void pauseSession(Context context) {
        SharedPreferences prefs = get(context);
        if (!prefs.getBoolean("session_active", false) || prefs.getBoolean("session_paused", false)) return;
        prefs.edit().putLong("session_paused_remaining", getRemainingMs(context))
                .putBoolean("session_paused", true).apply();
    }
    static void resumeSession(Context context) {
        SharedPreferences prefs = get(context);
        if (!prefs.getBoolean("session_active", false) || !prefs.getBoolean("session_paused", false)) return;
        long remaining = Math.max(0L, prefs.getLong("session_paused_remaining", 0L));
        prefs.edit().putBoolean("session_paused", false)
                .putLong("session_end_at", System.currentTimeMillis() + remaining).apply();
    }
    static void endSession(Context context) {
        SharedPreferences prefs = get(context);
        if (!prefs.getBoolean("session_active", false)) return;
        long elapsed = Math.max(0L, getDurationMs(context) - getRemainingMs(context));
        recordCompletedTime(context, elapsed);
        prefs.edit().putBoolean("session_active", false)
                .putBoolean("session_paused", false)
                .putLong("session_paused_remaining", 0L).apply();
    }
    static void completeSession(Context context) {
        SharedPreferences prefs = get(context);
        if (!prefs.getBoolean("session_active", false)) return;
        recordCompletedTime(context, prefs.getLong("session_duration_ms", 0L));
        prefs.edit().putBoolean("session_active", false)
                .putBoolean("session_paused", false)
                .putLong("session_paused_remaining", 0L).apply();
    }
    private static void recordCompletedTime(Context context, long duration) {
        if (duration < 10000L) return;
        SharedPreferences prefs = get(context);
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        String savedDay = prefs.getString("stats_day", "");
        long todayFocus = savedDay.equals(today) ? prefs.getLong("today_focus_ms", 0L) : 0L;
        int sessions = savedDay.equals(today) ? prefs.getInt("today_sessions", 0) : 0;
        long daily = prefs.getLong("focus_day_" + today, 0L);
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        long hourly = prefs.getLong("focus_hour_" + today + "_" + hour, 0L);
        prefs.edit().putLong("today_focus_ms", todayFocus + duration)
                .putInt("today_sessions", sessions + 1)
                .putLong("focus_day_" + today, daily + duration)
                .putLong("focus_hour_" + today + "_" + hour, hourly + duration)
                .putString("stats_day", today).apply();
    }
    static void migrateLegacyTodayFocus(Context context) {
        SharedPreferences prefs = get(context);
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        String migrationKey = "hourly_migration_" + today;
        if (prefs.getBoolean(migrationKey, false)) return;
        long totalToday = today.equals(prefs.getString("stats_day", "")) ? prefs.getLong("today_focus_ms", 0L) : 0L;
        long alreadyHourly = 0L;
        for (int hour = 0; hour < 24; hour++) {
            alreadyHourly += prefs.getLong("focus_hour_" + today + "_" + hour, 0L);
        }
        long earlierToday = Math.max(0L, totalToday - alreadyHourly);
        prefs.edit().putLong("focus_legacy_" + today, earlierToday)
                .putBoolean(migrationKey, true).apply();
    }
    static long getLegacyTodayFocusMs(Context context) {
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        return get(context).getLong("focus_legacy_" + today, 0L);
    }
    static long getTodayFocusMs(Context context) {
        SharedPreferences prefs = get(context);
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        return today.equals(prefs.getString("stats_day", "")) ? prefs.getLong("today_focus_ms", 0L) : 0L;
    }
    static long getDailyFocusMs(Context context, int daysAgo) {
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        calendar.add(java.util.Calendar.DAY_OF_YEAR, -Math.max(0, daysAgo));
        String day = new SimpleDateFormat("yyyyMMdd", Locale.US).format(calendar.getTime());
        return get(context).getLong("focus_day_" + day, 0L);
    }
    static long getHourlyFocusMs(Context context, int hour) {
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        return get(context).getLong("focus_hour_" + today + "_" + Math.max(0, Math.min(23, hour)), 0L);
    }
    static int getTodaySessions(Context context) {
        SharedPreferences prefs = get(context);
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        return today.equals(prefs.getString("stats_day", "")) ? prefs.getInt("today_sessions", 0) : 0;
    }
    static Set<String> getBlockedPackages(Context context) {
        Set<String> saved = get(context).getStringSet("blocked_packages", new HashSet<>());
        return new HashSet<>(saved == null ? new HashSet<>() : saved);
    }
    static void setBlockedPackages(Context context, Set<String> packages) {
        get(context).edit().putStringSet("blocked_packages", new HashSet<>(packages)).apply();
    }
}
