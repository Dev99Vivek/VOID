package com.voidapp.focus;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int REQ_NOTIFICATIONS = 4001;
    private static final int BG = 0xFF0F111A, CARD = 0xFF181C2A, SURFACE = 0xFF23283B;
    private static final int INDIGO = 0xFF6366F1, BLUE = 0xFF3B82F6, CYAN = 0xFF22D3EE;
    private static final int TEAL = 0xFF10B981, AMBER = 0xFFF59E0B, WHITE = 0xFFFFFFFF, MUTED = 0xFF94A3B8;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<TaskItem> tasks = new ArrayList<>();
    private LinearLayout root, content, nav;
    private TextView focusTimeText, sessionCountText, timerText, timerStatusText, blockedCountText, blockingStatusText, usageStatusText, usageDetailsText;
    private FocusChartView weeklyChart;
    private int selectedMinutes = 25;
    private String selectedTask = "Personal study";
    private String currentScreen = "home";

    private final Runnable refreshLoop = new Runnable() {
        @Override public void run() {
            refreshDynamicValues();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (AppPrefs.isSessionActive(this) && AppPrefs.getEndAt(this) <= System.currentTimeMillis()) AppPrefs.completeSession(this);
        seedTasks();
        render("home");
    }

    @Override protected void onResume() {
        super.onResume();
        refreshDynamicValues();
        refreshUsageStats();
        handler.removeCallbacks(refreshLoop);
        handler.post(refreshLoop);
    }

    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(refreshLoop); }

    private void seedTasks() {
        if (!tasks.isEmpty()) return;
        tasks.add(new TaskItem("Math: Calculus", "Math", 25, false));
        tasks.add(new TaskItem("Physics: Ray Optics", "Physics", 10, false));
        tasks.add(new TaskItem("Chemistry: Coordination", "Chemistry", 0, false));
        tasks.add(new TaskItem("UI/UX: Wireframe", "Coding", 60, false));
    }

    private void render(String screen) {
        currentScreen = screen;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        buildScreenContent();
        buildBottomNav();
        setContentView(root);
        refreshDynamicValues();
        refreshUsageStats();
    }

    private void buildScreenContent() {
        content.setPadding(dp(20), dp(18), dp(20), dp(18));
        if ("home".equals(currentScreen)) buildHome();
        else if ("tasks".equals(currentScreen)) buildTasks();
        else if ("focus".equals(currentScreen)) buildFocus();
        else if ("analytics".equals(currentScreen)) buildAnalytics();
        else buildProfile();
    }

    private void buildHome() {
        header("ZENITH", "Your focus, elevated.", "⌁");
        LinearLayout streak = horizontalCard();
        TextView flame = label("✦  12-day streak", 14, CYAN, true);
        flame.setGravity(Gravity.CENTER);
        streak.addView(flame, new LinearLayout.LayoutParams(-1, dp(44)));
        addCard(streak, 12);

        LinearLayout goal = card("TODAY'S STUDY GOAL", "A little progress, every day.");
        GoalRing ring = new GoalRing(this);
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(-1, dp(190));
        ringLp.topMargin = dp(4);
        goal.addView(ring, ringLp);
        TextView goalHint = label("Daily target  •  6 hours", 12, MUTED, false);
        goalHint.setGravity(Gravity.CENTER);
        goal.addView(goalHint);
        
        LinearLayout stats = horizontalCard();
        statBlock(stats, "FOCUS TODAY", focusTimeText = label("0m", 23, WHITE, true));
        statBlock(stats, "SESSIONS", sessionCountText = label("0", 23, WHITE, true));
        addCard(stats, 14);

        sectionTitle("UPCOMING", "View all", () -> render("tasks"));
        addTaskRow(tasks.get(0), true);
        addTaskRow(tasks.get(1), true);

        LinearLayout blocker = card("APP BLOCKER", "Keep distracting apps out of your study sessions.");
        blockedCountText = label("0 apps selected", 14, WHITE, true);
        blocker.addView(blockedCountText);
        blockingStatusText = label("Checking permissions…", 12, MUTED, false);
        blockingStatusText.setPadding(0, dp(7), 0, dp(10));
        blocker.addView(blockingStatusText);
        blocker.addView(actionButton("Choose distracting apps", false, v -> startActivity(new Intent(this, BlockedAppsActivity.class))));
        addCard(blocker, 14);
    }

    private void buildTasks() {
        header("TASK MANAGER", "Small steps. Serious progress.", "⚙");
        sectionTitle("TASK BARS", "＋ Add task", this::addTaskDialog);
        for (TaskItem task : tasks) addTaskRow(task, false);
        LinearLayout permissions = card("FOCUS PROTECTION", "App blocking works while a focus session is active.");
        blockedCountText = label(AppPrefs.getBlockedPackages(this).size() + " apps selected", 14, WHITE, true);
        permissions.addView(blockedCountText);
        blockingStatusText = label(isAccessibilityEnabled() ? "Accessibility permission enabled" : "Accessibility permission needed", 12, MUTED, false);
        blockingStatusText.setPadding(0, dp(8), 0, dp(10));
        permissions.addView(blockingStatusText);
        permissions.addView(actionButton("Manage blocked apps", false, v -> startActivity(new Intent(this, BlockedAppsActivity.class))));
        permissions.addView(actionButton("Enable app-blocking permission", false, v -> openAccessibilitySettings()));
        addCard(permissions, 14);
    }

    private void buildFocus() {
        header("DEEP FOCUS", "One task. One clear mind.", "⛶");
        LinearLayout timer = card("CURRENT TASK", selectedTask);
        TextView status = label(AppPrefs.isSessionActive(this) ? "SESSION IN PROGRESS" : "READY WHEN YOU ARE", 11, TEAL, true);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(12), 0, dp(6));
        timer.addView(status);
        timerText = label(String.format(Locale.getDefault(), "%02d:00", selectedMinutes), 48, WHITE, true);
        timerText.setGravity(Gravity.CENTER);
        timerText.setPadding(0, dp(22), 0, dp(10));
        timer.addView(timerText);
        timerStatusText = label("Choose a duration and begin.", 12, MUTED, false);
        timerStatusText.setGravity(Gravity.CENTER);
        timer.addView(timerStatusText);
        LinearLayout durations = horizontalCard();
        for (int minutes : new int[]{25, 50, 90}) {
            Button b = smallButton(minutes + " min", selectedMinutes == minutes, v -> {
                if (!AppPrefs.isSessionActive(this)) { selectedMinutes = minutes; render("focus"); }
            });
            durations.addView(b, new LinearLayout.LayoutParams(0, dp(42), 1));
        }
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = dp(18);
        timer.addView(durations, dlp);
        Button start = actionButton(AppPrefs.isSessionActive(this) ? "Focus session running" : "Start focus session", true, v -> startFocusSession());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(52));
        slp.topMargin = dp(14);
        timer.addView(start, slp);
        TextView note = label("Selected apps stay blocked until the timer ends. Your session continues if you leave this screen.", 12, MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, dp(14), 0, 0);
        timer.addView(note);
        addCard(timer, 16);

        LinearLayout notif = card("SESSION NOTIFICATIONS", "Keep the countdown visible while you study.");
        notif.addView(actionButton("Notification settings", false, v -> openNotificationSettings()));
        addCard(notif, 14);
    }

    private void buildAnalytics() {
        header("STUDY ANALYTICS", "See the effort add up.", "⌁");
        LinearLayout chart = card("STUDY CHARTS", "Your completed focus time over the last 7 days.");
        weeklyChart = new FocusChartView(this);
        chart.addView(weeklyChart, new LinearLayout.LayoutParams(-1, dp(180)));
        addCard(chart, 14);
        LinearLayout metrics = horizontalCard();
        LinearLayout focus = new LinearLayout(this);
        focus.setOrientation(LinearLayout.VERTICAL);
        focus.addView(label("FOCUS TIME", 10, MUTED, true));
        focus.addView(label(AppPrefs.getTodayFocusMs(this) / 60000 + " min", 24, WHITE, true));
        metrics.addView(focus, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout sessions = new LinearLayout(this);
        sessions.setOrientation(LinearLayout.VERTICAL);
        sessions.addView(label("SESSIONS", 10, MUTED, true));
        sessions.addView(label(String.valueOf(AppPrefs.getTodaySessions(this)), 24, WHITE, true));
        metrics.addView(sessions, new LinearLayout.LayoutParams(0, -2, 1));
        addCard(metrics, 14);
        LinearLayout usage = card("SCREEN-TIME INSIGHTS", "Your usage data stays on this device.");
        usageStatusText = label("Checking Usage Access…", 12, MUTED, false);
        usage.addView(usageStatusText);
        usageDetailsText = label("Grant Usage Access to see today's screen time and most-used apps.", 13, WHITE, false);
        usageDetailsText.setPadding(0, dp(10), 0, dp(12));
        usage.addView(usageDetailsText);
        usage.addView(actionButton("Open Usage Access settings", false, v -> openUsageSettings()));
        addCard(usage, 14);
    }

    private void buildProfile() {
        header("ZENITH", "Your study space, your rules.", "●");
        LinearLayout privacy = card("PRIVACY FIRST", "No account. No ads. No analytics SDK. Your focus history stays on this device.");
        privacy.addView(actionButton("Notification settings", false, v -> openNotificationSettings()));
        privacy.addView(actionButton("Usage Access settings", false, v -> openUsageSettings()));
        addCard(privacy, 14);
        LinearLayout block = card("APP BLOCKING", "Choose which apps should be blocked during a focus session.");
        block.addView(actionButton("Manage blocked apps", false, v -> startActivity(new Intent(this, BlockedAppsActivity.class))));
        block.addView(actionButton("Accessibility settings", false, v -> openAccessibilitySettings()));
        addCard(block, 14);
        LinearLayout about = card("ABOUT ZENITH", "Focus deeper. Achieve further.");
        about.addView(label("ZENITH • Study Planner & Focus Tracker • v1.0", 12, MUTED, false));
        addCard(about, 14);
    }

    private void header(String title, String subtitle, String right) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = label(title, 15, WHITE, true);
        brand.setLetterSpacing(0.12f);
        row.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView action = label(right, 20, MUTED, true);
        row.addView(action);
        content.addView(row);
        TextView sub = label(subtitle, 13, MUTED, false);
        sub.setPadding(0, dp(8), 0, dp(18));
        content.addView(sub);
    }

    private LinearLayout card(String title, String description) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(roundRect(CARD, 18, 0x14FFFFFF));
        TextView t = label(title, 11, CYAN, true);
        t.setLetterSpacing(0.08f);
        box.addView(t);
        if (description != null && !description.isEmpty()) {
            TextView d = label(description, 13, MUTED, false);
            d.setPadding(0, dp(7), 0, dp(8));
            box.addView(d);
        }
        return box;
    }

    private void addCard(View view, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        content.addView(view, p);
    }

    private LinearLayout horizontalCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        box.setBackground(roundRect(CARD, 18, 0x14FFFFFF));
        return box;
    }

    private void statBlock(LinearLayout parent, String title, TextView value) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(label(title, 10, MUTED, true));
        col.addView(value);
        parent.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void sectionTitle(String title, String action, Runnable callback) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(20), 0, dp(10));
        TextView t = label(title, 12, WHITE, true);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView a = label(action, 12, CYAN, true);
        a.setOnClickListener(v -> callback.run());
        row.addView(a);
        content.addView(row);
    }

    private void addTaskRow(TaskItem task, boolean compact) {
        LinearLayout row = horizontalCard();
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        TextView check = label(task.done ? "✓" : "○", 20, task.done ? TEAL : MUTED, true);
        check.setOnClickListener(v -> { task.done = !task.done; render(currentScreen); });
        row.addView(check);
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(12), 0, dp(6), 0);
        TextView name = label(task.name, 14, WHITE, true);
        details.addView(name);
        TextView meta = label(task.subject + "   •   " + (task.done ? "Completed" : task.progress + "% complete"), 11, task.done ? TEAL : MUTED, false);
        meta.setPadding(0, dp(5), 0, dp(7));
        details.addView(meta);
        View track = new View(this);
        track.setBackground(roundRect(SURFACE, 5, 0));
        details.addView(track, new LinearLayout.LayoutParams(-1, dp(5)));
        row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        row.setOnClickListener(v -> { selectedTask = task.name; render("focus"); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(8);
        content.addView(row, p);
    }

    private void addTaskDialog() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setSingleLine(true);
        input.setHint("e.g. Chemistry: Electrochemistry");
        new AlertDialog.Builder(this).setTitle("New task").setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) { tasks.add(new TaskItem(name, "Study", 0, false)); render("tasks"); }
                }).show();
    }

    private void buildBottomNav() {
        nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(6), dp(8), dp(6), dp(8));
        nav.setBackgroundColor(CARD);
        String[][] items = {{"⌂","Home","home"},{"☷","Tasks","tasks"},{"◉","Focus","focus"},{"▥","Insights","analytics"},{"○","Profile","profile"}};
        for (String[] item : items) {
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            TextView icon = label(item[0], 19, currentScreen.equals(item[2]) ? CYAN : MUTED, true);
            TextView name = label(item[1], 9, currentScreen.equals(item[2]) ? WHITE : MUTED, false);
            name.setPadding(0, dp(2), 0, 0);
            tab.addView(icon);
            tab.addView(name);
            tab.setOnClickListener(v -> render(item[2]));
            nav.addView(tab, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(62)));
    }

    private void refreshDynamicValues() {
        if (focusTimeText != null) focusTimeText.setText(formatDuration(AppPrefs.getTodayFocusMs(this)));
        if (sessionCountText != null) sessionCountText.setText(String.valueOf(AppPrefs.getTodaySessions(this)));
        if (blockedCountText != null) blockedCountText.setText(AppPrefs.getBlockedPackages(this).size() + " apps selected");
        if (blockingStatusText != null) {
            blockingStatusText.setText(isAccessibilityEnabled() ? "App-blocking permission enabled." : "Enable Accessibility permission to block selected apps.");
            blockingStatusText.setTextColor(isAccessibilityEnabled() ? TEAL : MUTED);
        }
        if (timerText != null) {
            if (AppPrefs.isSessionActive(this)) {
                long remaining = Math.max(0, AppPrefs.getEndAt(this) - System.currentTimeMillis());
                timerText.setText(formatClock(remaining));
                timerStatusText.setText(notificationsAllowed() ? "FOCUS SESSION ACTIVE  •  NOTIFICATION ENABLED" : "SESSION ACTIVE  •  ENABLE ZENITH NOTIFICATIONS");
            } else {
                timerText.setText(String.format(Locale.getDefault(), "%02d:00", selectedMinutes));
                timerStatusText.setText("Choose a duration and begin.");
            }
        }
        if (weeklyChart != null) {
            long[] values = new long[7];
            for (int i = 0; i < 7; i++) values[i] = AppPrefs.getDailyFocusMs(this, 6 - i);
            weeklyChart.setValues(values);
        }
    }

    private void refreshUsageStats() {
        if (usageStatusText == null || usageDetailsText == null) return;
        if (!hasUsageAccess()) {
            usageStatusText.setText("Usage Access is off.");
            usageDetailsText.setText("Allow ZENITH to view app usage for screen-time insights.");
            return;
        }
        usageStatusText.setText("Usage Access enabled  •  Today's overview");
        try {
            long now = System.currentTimeMillis();
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0);
            UsageStatsManager manager = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            List<UsageStats> stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.getTimeInMillis(), now);
            Map<String, Long> totals = new HashMap<>();
            if (stats != null) for (UsageStats s : stats) if (s.getTotalTimeInForeground() > 0 && !getPackageName().equals(s.getPackageName())) totals.put(s.getPackageName(), totals.getOrDefault(s.getPackageName(), 0L) + s.getTotalTimeInForeground());
            List<Map.Entry<String, Long>> ranked = new ArrayList<>(totals.entrySet());
            ranked.sort((a,b) -> Long.compare(b.getValue(), a.getValue()));
            long total = 0; for (long value : totals.values()) total += value;
            StringBuilder out = new StringBuilder("Total screen time: ").append(formatDuration(total));
            PackageManager pm = getPackageManager();
            int shown = 0;
            for (Map.Entry<String, Long> e : ranked) {
                if (shown++ >= 4) break;
                String name = e.getKey();
                try { name = pm.getApplicationLabel(pm.getApplicationInfo(e.getKey(), 0)).toString(); } catch (Exception ignored) { }
                out.append("\n").append(name).append("  ·  ").append(formatDuration(e.getValue()));
            }
            usageDetailsText.setText(out.toString());
        } catch (Exception e) { usageDetailsText.setText("Unable to read usage details. Reopen Usage Access settings and enable ZENITH."); }
    }

    private void startFocusSession() {
        if (AppPrefs.isSessionActive(this)) return;
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
        AppPrefs.startSession(this, selectedMinutes);
        FocusSessionService.start(this);
        refreshDynamicValues();
    }

    private boolean hasUsageAccess() {
        try { AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE); return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED; }
        catch (Exception e) { return false; }
    }

    private boolean isAccessibilityEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        String expected = new ComponentName(this, AppBlockAccessibilityService.class).flattenToString();
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':'); splitter.setString(enabled);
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
        try { Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS); i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()); startActivity(i); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }
    private void openUsageSettings() { try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); } }
    private void openAccessibilitySettings() { try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); } }

    private Button actionButton(String title, boolean primary, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(title); b.setAllCaps(false); b.setTextSize(13); b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setTextColor(primary ? WHITE : WHITE); b.setPadding(dp(12), dp(6), dp(12), dp(6));
        b.setBackground(roundRect(primary ? BLUE : SURFACE, 14, 0));
        b.setOnClickListener(listener);
        return b;
    }
    private Button smallButton(String title, boolean active, View.OnClickListener listener) {
        Button b = actionButton(title, active, listener); b.setTextSize(12); b.setPadding(dp(2), 0, dp(2), 0);
        b.setBackground(roundRect(active ? INDIGO : SURFACE, 999, 0)); return b;
    }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private GradientDrawable roundRect(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke); return d;
    }
    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    static String formatDuration(long millis) {
        long minutes = Math.max(0, millis / 60000L), hours = minutes / 60, mins = minutes % 60;
        return hours > 0 ? hours + "h " + mins + "m" : mins + "m";
    }
    static String formatClock(long millis) {
        long seconds = Math.max(0, millis / 1000L);
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60);
    }

    private static class TaskItem {
        final String name, subject; final int progress; boolean done;
        TaskItem(String name, String subject, int progress, boolean done) { this.name=name; this.subject=subject; this.progress=progress; this.done=done; }
    }

    private class GoalRing extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        GoalRing(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float cx=getWidth()/2f, cy=getHeight()/2f, r=dp(68);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(9)); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(SURFACE); c.drawCircle(cx,cy,r,p);
            p.setColor(INDIGO); c.drawArc(new RectF(cx-r,cy-r,cx+r,cy+r),-90,205,false,p);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setColor(MUTED); p.setTextSize(dp(11));
            c.drawText("Today's study goal",cx,cy-dp(13),p);
            p.setColor(WHITE); p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD)); p.setTextSize(dp(29));
            c.drawText("4.5 hrs",cx,cy+dp(17),p);
            p.setTypeface(Typeface.DEFAULT); p.setColor(MUTED); p.setTextSize(dp(11)); c.drawText("/ 6 hrs",cx,cy+dp(36),p);
        }
    }
}
