package com.voidapp.focus;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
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

    static long getEndAt(Context context) {
        return get(context).getLong("session_end_at", 0L);
    }

    static long getDurationMs(Context context) {
        return get(context).getLong("session_duration_ms", 25L * 60L * 1000L);
    }

    static void startSession(Context context, int minutes) {
        long now = System.currentTimeMillis();
        long duration = minutes * 60L * 1000L;
        get(context).edit()
                .putBoolean("session_active", true)
                .putLong("session_started_at", now)
                .putLong("session_duration_ms", duration)
                .putLong("session_end_at", now + duration)
                .apply();
    }

    static void completeSession(Context context) {
        SharedPreferences prefs = get(context);
        if (!prefs.getBoolean("session_active", false)) return;
        long duration = prefs.getLong("session_duration_ms", 0L);
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        String savedDay = prefs.getString("stats_day", "");
        long focus = savedDay.equals(today) ? prefs.getLong("today_focus_ms", 0L) : 0L;
        int sessions = savedDay.equals(today) ? prefs.getInt("today_sessions", 0) : 0;
        long dailyFocus = prefs.getLong("focus_day_" + today, 0L);
        prefs.edit()
                .putBoolean("session_active", false)
                .putLong("today_focus_ms", focus + duration)
                .putInt("today_sessions", sessions + 1)
                .putLong("focus_day_" + today, dailyFocus + duration)
                .putString("stats_day", today)
                .apply();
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
