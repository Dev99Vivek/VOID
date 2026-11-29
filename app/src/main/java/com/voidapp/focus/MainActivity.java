package com.voidapp.focus;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int REQ_NOTIFICATIONS = 4001;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView focusTimeText;
    private TextView sessionCountText;
    private TextView timerText;
    private TextView timerStatusText;
    private TextView blockedCountText;
    private TextView blockingStatusText;
    private TextView usageStatusText;
    private TextView usageDetailsText;
    private FocusChartView weeklyChart;
    private int selectedMinutes = 25;

    private final Runnable refreshLoop = new Runnable() {
        @Override public void run() {
            refreshDynamicValues();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AppPrefs.isSessionActive(this) && AppPrefs.getEndAt(this) <= System.currentTimeMillis()) {
            AppPrefs.completeSession(this);
        }
        buildScreen();
        refreshDynamicValues();
        refreshUsageStats();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshDynamicValues();
        refreshUsageStats();
        handler.removeCallbacks(refreshLoop);
        handler.post(refreshLoop);
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refreshLoop);
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(16, 19, 24));
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(22), dp(20), dp(32));
        scroll.addView(page);

        TextView brand = text("VOID  /  FOCUS SYSTEM", 12, 0xFFB8F36B, true);
        brand.setLetterSpacing(0.12f);
        page.addView(brand, matchWrap());
        TextView heading = text("Take back your\nfocus.", 31, 0xFFF4F6F8, true);
        heading.setPadding(0, dp(14), 0, dp(8));
        page.addView(heading, matchWrap());
        TextView subtitle = text("A calmer phone. A stronger study routine.", 14, 0xFF9BA4B3, false);
        page.addView(subtitle, matchWrap());

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setPadding(dp(16), dp(18), dp(16), dp(18));
        stats.setBackground(cardBackground(20));
        LinearLayout focusCol = new LinearLayout(this);
        focusCol.setOrientation(LinearLayout.VERTICAL);
        TextView focusLabel = text("FOCUS TODAY", 11, 0xFF9BA4B3, true);
        focusTimeText = text("0m", 28, 0xFFF4F6F8, true);
        focusTimeText.setPadding(0, dp(7), 0, 0);
        focusCol.addView(focusLabel);
        focusCol.addView(focusTimeText);
        LinearLayout sessionCol = new LinearLayout(this);
        sessionCol.setOrientation(LinearLayout.VERTICAL);
        TextView sessionLabel = text("SESSIONS", 11, 0xFF9BA4B3, true);
        sessionCountText = text("0", 28, 0xFFF4F6F8, true);
        sessionCountText.setPadding(0, dp(7), 0, 0);
        sessionCol.addView(sessionLabel);
        sessionCol.addView(sessionCountText);
        stats.addView(focusCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(sessionCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(-1, -2);
        statsLp.topMargin = dp(22);
        page.addView(stats, statsLp);

        LinearLayout chartCard = card(page, "LAST 7 DAYS", "Your completed focus time, day by day.");
        weeklyChart = new FocusChartView(this);
        chartCard.addView(weeklyChart, new LinearLayout.LayoutParams(-1, dp(156)));

        LinearLayout timerCard = card(page, "FOCUS TIMER", "Build one distraction-free block of time.");
        timerText = text("25:00", 42, 0xFFF4F6F8, true);
        timerText.setGravity(Gravity.CENTER);
        timerText.setPadding(0, dp(18), 0, dp(4));
        timerCard.addView(timerText, matchWrap());
        timerStatusText = text("Choose a duration and begin.", 13, 0xFF9BA4B3, false);
        timerStatusText.setGravity(Gravity.CENTER);
        timerCard.addView(timerStatusText, matchWrap());

        LinearLayout durations = new LinearLayout(this);
        durations.setOrientation(LinearLayout.HORIZONTAL);
        durations.setGravity(Gravity.CENTER);
        durations.setPadding(0, dp(18), 0, dp(12));
        for (int m : new int[]{25, 50, 90}) {
            final int value = m;
            Button b = smallButton(m + " min", false, v -> {
                if (!AppPrefs.isSessionActive(this)) {
                    selectedMinutes = value;
                    refreshDynamicValues();
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(42), 1);
            p.setMargins(dp(4), 0, dp(4), 0);
            durations.addView(b, p);
        }
        timerCard.addView(durations);
        Button startButton = button("Start focus session", true, v -> startFocusSession());
        timerCard.addView(startButton, matchWrap());
        TextView strictHint = text("Strict session: selected apps stay blocked until the timer ends.", 12, 0xFF9BA4B3, false);
        strictHint.setPadding(0, dp(12), 0, 0);
        timerCard.addView(strictHint, matchWrap());
        timerCard.addView(button("Notification settings", false, v -> openNotificationSettings()), matchWrap());

        LinearLayout blockerCard = card(page, "APP BLOCKER", "Choose the apps that usually pull you away from studying.");
        blockedCountText = text("0 apps selected", 14, 0xFFF4F6F8, true);
        blockedCountText.setPadding(0, dp(10), 0, dp(12));
        blockerCard.addView(blockedCountText, matchWrap());
        blockingStatusText = text("Checking app-blocking permission...", 12, 0xFF9BA4B3, false);
        blockingStatusText.setPadding(0, 0, 0, dp(12));
        blockerCard.addView(blockingStatusText, matchWrap());
        blockerCard.addView(button("Choose distracting apps", false, v -> startActivity(new Intent(this, BlockedAppsActivity.class))), matchWrap());
        Button accessButton = button("Enable app-blocking permission", false, v -> openAccessibilitySettings());
        blockerCard.addView(accessButton, withTop(accessButton, 8));

        LinearLayout usageCard = card(page, "SCREEN-TIME INSIGHTS", "Your usage stays on this device.");
        usageStatusText = text("Usage Access not checked yet.", 13, 0xFF9BA4B3, false);
        usageStatusText.setPadding(0, dp(8), 0, dp(8));
        usageCard.addView(usageStatusText, matchWrap());
        usageDetailsText = text("Grant Usage Access to see today's screen time and most-used apps.", 13, 0xFFF4F6F8, false);
        usageDetailsText.setPadding(0, 0, 0, dp(12));
        usageCard.addView(usageDetailsText, matchWrap());
        usageCard.addView(button("Open Usage Access settings", false, v -> openUsageSettings()), matchWrap());

        TextView footer = text("PRIVATE BY DESIGN  •  NO ACCOUNT  •  NO ADS IN THIS BUILD", 10, 0xFF687281, true);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(24), 0, 0);
        page.addView(footer, matchWrap());

        setContentView(scroll);
    }

    private LinearLayout card(LinearLayout parent, String title, String description) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(cardBackground(20));
        TextView t = text(title, 11, 0xFFB8F36B, true);
        t.setLetterSpacing(0.1f);
        box.addView(t, matchWrap());
        TextView d = text(description, 13, 0xFF9BA4B3, false);
        d.setPadding(0, dp(7), 0, dp(2));
        box.addView(d, matchWrap());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(16);
        parent.addView(box, p);
        return box;
    }

    private void refreshDynamicValues() {
        if (focusTimeText == null) return;
        focusTimeText.setText(formatDuration(AppPrefs.getTodayFocusMs(this)));
        sessionCountText.setText(String.valueOf(AppPrefs.getTodaySessions(this)));
        refreshWeeklyChart();
        int blocked = AppPrefs.getBlockedPackages(this).size();
        blockedCountText.setText(blocked + (blocked == 1 ? " app selected" : " apps selected"));
        if (blockingStatusText != null) {
            blockingStatusText.setText(isAccessibilityEnabled() ? "App-blocking permission enabled." : "Enable Accessibility permission to block selected apps.");
            blockingStatusText.setTextColor(isAccessibilityEnabled() ? 0xFFB8F36B : 0xFF9BA4B3);
        }
        if (AppPrefs.isSessionActive(this)) {
            long remaining = Math.max(0, AppPrefs.getEndAt(this) - System.currentTimeMillis());
            timerText.setText(formatClock(remaining));
            timerStatusText.setText(notificationsAllowed()
                    ? "FOCUS SESSION ACTIVE  •  NOTIFICATION ENABLED"
                    : "SESSION ACTIVE  •  ENABLE VOID NOTIFICATIONS");
        } else {
            timerText.setText(String.format(Locale.getDefault(), "%02d:00", selectedMinutes));
            timerStatusText.setText("Choose a duration and begin.");
        }
    }

    private void refreshWeeklyChart() {
        if (weeklyChart == null) return;
        long[] values = new long[7];
        for (int i = 0; i < 7; i++) values[i] = AppPrefs.getDailyFocusMs(this, 6 - i);
        weeklyChart.setValues(values);
    }

    private void startFocusSession() {
        if (AppPrefs.isSessionActive(this)) return;
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
        }
        AppPrefs.startSession(this, selectedMinutes);
        FocusSessionService.start(this);
        refreshDynamicValues();
    }

    private void refreshUsageStats() {
        if (usageStatusText == null) return;
        if (!hasUsageAccess()) {
            usageStatusText.setText("Usage Access is off.");
            usageDetailsText.setText("Allow VOID to view app usage so it can calculate today's screen time.");
            return;
        }
        usageStatusText.setText("Usage Access enabled  •  Today's overview");
        try {
            long now = System.currentTimeMillis();
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
            cal.set(java.util.Calendar.MINUTE, 0);
            cal.set(java.util.Calendar.SECOND, 0);
            cal.set(java.util.Calendar.MILLISECOND, 0);
            UsageStatsManager manager = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            List<UsageStats> stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.getTimeInMillis(), now);
            Map<String, Long> totals = new HashMap<>();
            if (stats != null) {
                for (UsageStats s : stats) {
                    if (s.getTotalTimeInForeground() > 0 && !getPackageName().equals(s.getPackageName())) {
                        totals.put(s.getPackageName(), totals.getOrDefault(s.getPackageName(), 0L) + s.getTotalTimeInForeground());
                    }
                }
            }
            List<Map.Entry<String, Long>> ranked = new ArrayList<>(totals.entrySet());
            ranked.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
            long total = 0;
            for (long value : totals.values()) total += value;
            StringBuilder out = new StringBuilder("Total screen time: ").append(formatDuration(total));
            PackageManager pm = getPackageManager();
            int shown = 0;
            for (Map.Entry<String, Long> e : ranked) {
                if (shown >= 4) break;
                String appName = e.getKey();
                try { appName = pm.getApplicationLabel(pm.getApplicationInfo(e.getKey(), 0)).toString(); }
                catch (Exception ignored) {}
                out.append("\n").append(appName).append("  ·  ").append(formatDuration(e.getValue()));
                shown++;
            }
            usageDetailsText.setText(out.toString());
        } catch (Exception e) {
            usageDetailsText.setText("Unable to read usage details. Reopen Usage Access settings and enable VOID.");
        }
    }

    private boolean hasUsageAccess() {
        try {
            AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) { return false; }
    }

    private boolean isAccessibilityEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        String expected = new ComponentName(this, AppBlockAccessibilityService.class).flattenToString();
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabled);
        while (splitter.hasNext()) if (expected.equalsIgnoreCase(splitter.next())) return true;
        return false;
    }

    private boolean notificationsAllowed() {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.NotificationChannel channel = manager.getNotificationChannel("void_focus_session");
            return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }

    private void openNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void openUsageSettings() {
        try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    private void openAccessibilitySettings() {
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    private Button button(String label, boolean primary, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setTextColor(primary ? 0xFF101318 : 0xFFF4F6F8);
        b.setPadding(dp(14), dp(9), dp(14), dp(9));
        b.setBackground(roundRect(primary ? 0xFFB8F36B : 0xFF2A303B, 14));
        b.setOnClickListener(click);
        return b;
    }

    private Button smallButton(String label, boolean primary, View.OnClickListener click) {
        Button b = button(label, primary, click);
        b.setTextSize(12);
        b.setPadding(dp(2), 0, dp(2), 0);
        return b;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private GradientDrawable cardBackground(int radius) { return roundRect(0xFF1B2029, radius); }
    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    private LinearLayout.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(-1, -2); }
    private LinearLayout.LayoutParams withTop(View v, int top) {
        LinearLayout.LayoutParams p = matchWrap();
        p.topMargin = dp(top);
        v.setLayoutParams(p);
        return p;
    }
    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    static String formatDuration(long millis) {
        long minutes = Math.max(0, millis / 60000L);
        long hours = minutes / 60;
        long mins = minutes % 60;
        return hours > 0 ? hours + "h " + mins + "m" : mins + "m";
    }

    static String formatClock(long millis) {
        long seconds = Math.max(0, millis / 1000L);
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60);
    }
}
