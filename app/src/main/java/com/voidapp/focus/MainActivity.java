package com.voidapp.focus;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageEvents;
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
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.animation.ValueAnimator;
import android.widget.Button;
import android.widget.FrameLayout;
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
    static final int BG = 0xFF0F111A, CARD = 0xFF181C2A, SURFACE = 0xFF23283B;
    static final int INDIGO = 0xFF6366F1, BLUE = 0xFF3B82F6, CYAN = 0xFF22D3EE;
    static final int TEAL = 0xFF10B981, AMBER = 0xFFF59E0B, WHITE = 0xFFFFFFFF, MUTED = 0xFF94A3B8;
    private static final long DAILY_GOAL_MS = 6L * 60L * 60L * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<TaskItem> tasks = new ArrayList<>();
    private LinearLayout root, content;
    private TextView todayFocusValue, todaySessionsValue, blockedCountText, blockingStatusText;
    private TextView timerStatusText, usageStatusText, usageDetailsText;
    private GoalRingView goalRing;
    private TimerRingView timerRing;
    private FocusChartView weeklyChart;
    private boolean showWeeklyAnalytics = false;
    private boolean showScreenTimeAnalytics = false;
    private TextView analyticsTotal, analyticsCaption;
    private long lastHourlyUsageChartUpdate, lastWeeklyUsageChartUpdate;
    private long[] cachedHourlyUsage, cachedWeeklyUsage;
    private int selectedMinutes = 25;
    private String selectedTask = "Personal study";
    private String currentScreen = "home";

    private final Runnable refreshLoop = new Runnable() {
        @Override public void run() {
            refreshDynamicValues();
            handler.postDelayed(this, 1000L);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        if (AppPrefs.isSessionActive(this) && AppPrefs.getRemainingMs(this) <= 0L) AppPrefs.completeSession(this);
        AppPrefs.migrateLegacyTodayFocus(this);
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

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refreshLoop);
    }

    private void seedTasks() {
        if (!tasks.isEmpty()) return;
        tasks.add(new TaskItem("Math: Calculus", "Math", 25));
        tasks.add(new TaskItem("Physics: Ray Optics", "Physics", 10));
        tasks.add(new TaskItem("Chemistry: Coordination", "Chemistry", 0));
        tasks.add(new TaskItem("UI/UX: Wireframe", "Coding", 60));
    }

    private void render(String screen) {
        currentScreen = screen;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(18), dp(20), dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        buildScreenContent();
        buildBottomNavigation();
        setContentView(root);
        refreshDynamicValues();
        refreshUsageStats();
    }

    private void buildScreenContent() {
        if ("home".equals(currentScreen)) buildHome();
        else if ("tasks".equals(currentScreen)) buildTasks();
        else if ("focus".equals(currentScreen)) buildFocus();
        else if ("analytics".equals(currentScreen)) buildAnalytics();
        else buildProfile();
    }

    private void buildHome() {
        addHeader("ZENITH", "A better rhythm starts here.", true);
        LinearLayout streak = new LinearLayout(this);
        streak.setGravity(Gravity.CENTER_VERTICAL);
        streak.setPadding(dp(14), dp(10), dp(14), dp(10));
        streak.setBackground(roundRect(0xFF1B2340, 999, 0x333B82F6));
        IconView flame = new IconView(this, "flame", CYAN, 19);
        streak.addView(flame, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView streakText = text("BUILD YOUR STREAK", 11, CYAN, true);
        streakText.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams st = new LinearLayout.LayoutParams(-2, -2);
        st.leftMargin = dp(8);
        streak.addView(streakText, st);
        TextView dot = text("  •  ", 12, MUTED, false);
        streak.addView(dot);
        TextView today = text("One focused day at a time", 11, MUTED, false);
        streak.addView(today);
        addContent(streak, 16);

        LinearLayout goal = card("TODAY'S STUDY GOAL", "Make your time count. Your progress updates as sessions finish.");
        goalRing = new GoalRingView(this);
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(-1, dp(206));
        ringLp.topMargin = dp(2);
        goal.addView(goalRing, ringLp);
        TextView target = text("DAILY TARGET  ·  6 HOURS", 10, MUTED, true);
        target.setGravity(Gravity.CENTER);
        target.setLetterSpacing(0.1f);
        target.setPadding(0, 0, 0, dp(4));
        goal.addView(target);
        addCard(goal, 14);

        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        metrics.addView(metricCard("FOCUS TODAY", todayFocusValue = text("0m", 24, WHITE, true), "clock", CYAN),
                new LinearLayout.LayoutParams(0, -2, 1));
        View gap = new View(this);
        metrics.addView(gap, new LinearLayout.LayoutParams(dp(10), 1));
        metrics.addView(metricCard("SESSIONS", todaySessionsValue = text("0", 24, WHITE, true), "check", INDIGO),
                new LinearLayout.LayoutParams(0, -2, 1));
        addContent(metrics, 12);

        sectionTitle("UPCOMING", "ALL TASKS", () -> render("tasks"));
        addTaskRow(tasks.get(0), true);
        addTaskRow(tasks.get(1), true);

        LinearLayout quick = card("QUICK FOCUS", "Start a focused session without losing your flow.");
        quick.addView(primaryButton("Start 25-minute session", v -> {
            selectedTask = "Personal study";
            selectedMinutes = 25;
            render("focus");
            startFocusSession();
        }));
        addCard(quick, 14);
    }

    private void buildTasks() {
        addHeader("TASK MANAGER", "Turn your plans into progress.", false);
        sectionTitle("TASK BARS", "+ ADD TASK", this::addTaskDialog);
        for (TaskItem task : tasks) addTaskRow(task, false);

        LinearLayout protection = card("FOCUS PROTECTION", "Choose the apps that usually pull you away from studying.");
        blockedCountText = text(AppPrefs.getBlockedPackages(this).size() + " apps selected", 14, WHITE, true);
        protection.addView(blockedCountText);
        blockingStatusText = text(isAccessibilityEnabled() ? "Accessibility permission enabled" : "Accessibility permission needed", 12, MUTED, false);
        blockingStatusText.setPadding(0, dp(7), 0, dp(12));
        protection.addView(blockingStatusText);
        protection.addView(secondaryButton("Manage blocked apps", v -> startActivity(new Intent(this, BlockedAppsActivity.class))));
        protection.addView(secondaryButton("Enable app-blocking permission", v -> openAccessibilitySettings()));
        addCard(protection, 14);
    }

    private void buildFocus() {
        addHeader("DEEP FOCUS", "Protect your attention. Stay in the zone.", false);
        LinearLayout context = card("CURRENT TASK", selectedTask);
        TextView status = chip(AppPrefs.isSessionActive(this)
                ? (AppPrefs.isSessionPaused(this) ? "SESSION PAUSED" : "TASK IN PROGRESS")
                : "READY WHEN YOU ARE", AppPrefs.isSessionPaused(this) ? AMBER : TEAL);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-2, dp(28));
        statusLp.gravity = Gravity.CENTER_HORIZONTAL;
        statusLp.topMargin = dp(8);
        context.addView(status, statusLp);

        timerRing = new TimerRingView(this);
        LinearLayout.LayoutParams timerLp = new LinearLayout.LayoutParams(-1, dp(292));
        timerLp.topMargin = dp(8);
        context.addView(timerRing, timerLp);

        timerStatusText = text(AppPrefs.isSessionActive(this)
                ? (AppPrefs.isSessionPaused(this) ? "Paused · Resume when you're ready" : "Stay focused. You've got this.")
                : "Choose your focus block and begin.", 12, MUTED, false);
        timerStatusText.setGravity(Gravity.CENTER);
        timerStatusText.setPadding(0, 0, 0, dp(12));
        context.addView(timerStatusText);

        if (!AppPrefs.isSessionActive(this)) {
            LinearLayout durations = new LinearLayout(this);
            durations.setOrientation(LinearLayout.HORIZONTAL);
            durations.setGravity(Gravity.CENTER);
            for (int minutes : new int[]{25, 50, 90}) {
                TextView option = pill(minutes + " min", selectedMinutes == minutes ? INDIGO : SURFACE,
                        WHITE, v -> { selectedMinutes = minutes; render("focus"); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(42), 1);
                p.setMargins(dp(4), 0, dp(4), 0);
                durations.addView(option, p);
            }
            LinearLayout.LayoutParams durLp = new LinearLayout.LayoutParams(-1, -2);
            durLp.bottomMargin = dp(9);
            context.addView(durations, durLp);
            TextView editTime = secondaryButton("✎  Edit focus duration", v -> showDurationEditor());
            LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(-1, dp(44));
            editLp.bottomMargin = dp(10);
            context.addView(editTime, editLp);
            context.addView(primaryButton("Start focus session", v -> startFocusSession()));
        } else {
            LinearLayout controls = new LinearLayout(this);
            controls.setOrientation(LinearLayout.HORIZONTAL);
            TextView pause = pill(AppPrefs.isSessionPaused(this) ? "Resume" : "Pause", BLUE, WHITE,
                    v -> togglePause());
            TextView end = pill("End session", SURFACE, MUTED, v -> confirmEndSession());
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(50), 1);
            cp.rightMargin = dp(6);
            controls.addView(pause, cp);
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, dp(50), 1);
            ep.leftMargin = dp(6);
            controls.addView(end, ep);
            context.addView(controls);
        }
        addCard(context, 14);

        LinearLayout next = card("TASK BAR MENU", "Switch tasks or continue with another subject.");
        next.addView(secondaryButton("View all tasks", v -> render("tasks")));
        addCard(next, 14);
    }

    private void buildAnalytics() {
        addHeader("INSIGHTS", "Your focus and device usage, side by side.", false);

        LinearLayout chart = card("ACTIVITY OVERVIEW", null);
        LinearLayout topRow = new LinearLayout(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        analyticsTotal = text("0m", 25, WHITE, true);
        topRow.addView(analyticsTotal, new LinearLayout.LayoutParams(0, -2, 1));
        TextView liveTag = chip(showScreenTimeAnalytics ? "SCREEN TIME" : "FOCUS", showScreenTimeAnalytics ? TEAL : CYAN);
        topRow.addView(liveTag);
        chart.addView(topRow);

        LinearLayout metricSwitch = new LinearLayout(this);
        metricSwitch.setOrientation(LinearLayout.HORIZONTAL);
        metricSwitch.setPadding(dp(4), dp(4), dp(4), dp(4));
        metricSwitch.setBackground(roundRect(BG, 14, 0x223B82F6));
        TextView focusTab = pill("Focus", showScreenTimeAnalytics ? SURFACE : INDIGO, WHITE,
                v -> { showScreenTimeAnalytics = false; render("analytics"); });
        TextView screenTab = pill("Screen time", showScreenTimeAnalytics ? TEAL : SURFACE, WHITE,
                v -> { showScreenTimeAnalytics = true; render("analytics"); });
        metricSwitch.addView(focusTab, new LinearLayout.LayoutParams(0, dp(40), 1));
        LinearLayout.LayoutParams screenLp = new LinearLayout.LayoutParams(0, dp(40), 1);
        screenLp.leftMargin = dp(5);
        metricSwitch.addView(screenTab, screenLp);
        LinearLayout.LayoutParams metricLp = new LinearLayout.LayoutParams(-1, -2);
        metricLp.topMargin = dp(14);
        chart.addView(metricSwitch, metricLp);

        LinearLayout periodSwitch = new LinearLayout(this);
        periodSwitch.setOrientation(LinearLayout.HORIZONTAL);
        periodSwitch.setPadding(dp(4), dp(4), dp(4), dp(4));
        periodSwitch.setBackground(roundRect(BG, 14, 0x223B82F6));
        TextView todayTab = pill("Today", showWeeklyAnalytics ? SURFACE : INDIGO, WHITE,
                v -> { showWeeklyAnalytics = false; render("analytics"); });
        TextView weekTab = pill("7 days", showWeeklyAnalytics ? INDIGO : SURFACE, WHITE,
                v -> { showWeeklyAnalytics = true; render("analytics"); });
        periodSwitch.addView(todayTab, new LinearLayout.LayoutParams(0, dp(38), 1));
        LinearLayout.LayoutParams weekLp = new LinearLayout.LayoutParams(0, dp(38), 1);
        weekLp.leftMargin = dp(5);
        periodSwitch.addView(weekTab, weekLp);
        LinearLayout.LayoutParams periodLp = new LinearLayout.LayoutParams(-1, -2);
        periodLp.topMargin = dp(8);
        chart.addView(periodSwitch, periodLp);

        analyticsCaption = text("", 10, MUTED, true);
        analyticsCaption.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams captionLp = new LinearLayout.LayoutParams(-1, -2);
        captionLp.topMargin = dp(16);
        chart.addView(analyticsCaption, captionLp);

        weeklyChart = new FocusChartView(this);
        weeklyChart.setWeeklyMode(showWeeklyAnalytics);
        weeklyChart.setScreenTimeMode(showScreenTimeAnalytics);
        chart.addView(weeklyChart, new LinearLayout.LayoutParams(-1, dp(220)));
        addCard(chart, 14);

        LinearLayout metricRow = new LinearLayout(this);
        metricRow.setOrientation(LinearLayout.HORIZONTAL);
        metricRow.addView(metricCard("FOCUS TIME", text(formatDuration(AppPrefs.getTodayFocusMs(this)), 22, WHITE, true), "clock", CYAN),
                new LinearLayout.LayoutParams(0, -2, 1));
        View gap = new View(this);
        metricRow.addView(gap, new LinearLayout.LayoutParams(dp(10), 1));
        metricRow.addView(metricCard("SESSIONS", text(String.valueOf(AppPrefs.getTodaySessions(this)), 22, WHITE, true), "check", TEAL),
                new LinearLayout.LayoutParams(0, -2, 1));
        addContent(metricRow, 12);

        LinearLayout usage = card("SCREEN-TIME INSIGHTS", "Usage totals and most-used apps from Android Usage Access.");
        usageStatusText = text("Checking Usage Access…", 12, MUTED, false);
        usage.addView(usageStatusText);
        usageDetailsText = text("Grant Usage Access to see today's screen time and most-used apps.", 13, WHITE, false);
        usageDetailsText.setPadding(0, dp(10), 0, dp(12));
        usage.addView(usageDetailsText);
        usage.addView(secondaryButton("Open Usage Access settings", v -> openUsageSettings()));
        addCard(usage, 14);
    }

    private void buildProfile() {
        addHeader("YOUR SPACE", "Your study space, your rules.", false);
        LinearLayout brand = card("ZENITH", "Focus deeper. Achieve further.");
        TextView version = text("STUDY PLANNER  ·  FOCUS TRACKER  ·  V1.1", 10, MUTED, true);
        version.setLetterSpacing(0.08f);
        brand.addView(version);
        addCard(brand, 14);

        LinearLayout privacy = card("PRIVACY FIRST", "No account, no ads and no analytics SDK. Your focus history stays on this device.");
        privacy.addView(secondaryButton("Notification settings", v -> openNotificationSettings()));
        privacy.addView(secondaryButton("Usage Access settings", v -> openUsageSettings()));
        addCard(privacy, 12);

        LinearLayout block = card("APP BLOCKING", "Select apps to block during an active focus session.");
        block.addView(secondaryButton("Manage blocked apps", v -> startActivity(new Intent(this, BlockedAppsActivity.class))));
        block.addView(secondaryButton("Accessibility settings", v -> openAccessibilitySettings()));
        addCard(block, 12);
    }

    private void addHeader(String title, String subtitle, boolean notificationAction) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text(title, 17, WHITE, true);
        brand.setLetterSpacing(0.13f);
        row.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        if (notificationAction) {
            FrameLayout bell = new FrameLayout(this);
            bell.setBackground(roundRect(CARD, 14, 0x22FFFFFF));
            IconView icon = new IconView(this, "bell", MUTED, 21);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER);
            bell.addView(icon, ip);
            row.addView(bell, new LinearLayout.LayoutParams(dp(44), dp(44)));
        } else {
            FrameLayout mark = new FrameLayout(this);
            mark.setBackground(roundRect(0xFF17283A, 14, 0xAA22D3EE));
            IconView logo = new IconView(this, "logo", CYAN, 28);
            mark.addView(logo, new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
            mark.setElevation(dp(3));
            row.addView(mark, new LinearLayout.LayoutParams(dp(44), dp(44)));
        }
        content.addView(row);
        TextView sub = text(subtitle, 13, MUTED, false);
        sub.setPadding(0, dp(7), 0, dp(13));
        content.addView(sub);
    }

    private LinearLayout card(String title, String subtitle) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(roundRect(CARD, 20, 0x18FFFFFF));
        TextView heading = text(title, 11, CYAN, true);
        heading.setLetterSpacing(0.09f);
        box.addView(heading);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView description = text(subtitle, 13, MUTED, false);
            description.setPadding(0, dp(7), 0, dp(8));
            box.addView(description);
        }
        return box;
    }

    private View metricCard(String caption, TextView value, String icon, int tint) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(13), dp(12), dp(14));
        box.setBackground(roundRect(CARD, 18, 0x18FFFFFF));
        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setBackground(roundRect(0x223B82F6, 12, 0));
        IconView glyph = new IconView(this, icon, tint, 18);
        iconWrap.addView(glyph, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        box.addView(iconWrap, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView cap = text(caption, 9, MUTED, true);
        cap.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(11);
        box.addView(cap, cp);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(4);
        box.addView(value, vp);
        return box;
    }

    private void sectionTitle(String title, String action, Runnable click) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(22), 0, dp(11));
        TextView h = text(title, 12, WHITE, true);
        h.setLetterSpacing(0.1f);
        row.addView(h, new LinearLayout.LayoutParams(0, -2, 1));
        TextView a = text(action, 10, CYAN, true);
        a.setLetterSpacing(0.06f);
        a.setOnClickListener(v -> click.run());
        row.addView(a);
        content.addView(row);
    }

    private void addTaskRow(TaskItem task, boolean compact) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setBackground(roundRect(CARD, 17, 0x18FFFFFF));

        TextView check = text(task.done ? "✓" : "", 14, WHITE, true);
        check.setGravity(Gravity.CENTER);
        check.setBackground(roundRect(task.done ? TEAL : SURFACE, 999, 0));
        row.addView(check, new LinearLayout.LayoutParams(dp(26), dp(26)));
        check.setOnClickListener(v -> { task.done = !task.done; render(currentScreen); });

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(11), 0, dp(8), 0);
        TextView name = text(task.name, 13, WHITE, true);
        details.addView(name);
        LinearLayout tags = new LinearLayout(this);
        tags.setGravity(Gravity.CENTER_VERTICAL);
        TextView subject = chip(task.subject.toUpperCase(Locale.US), INDIGO);
        tags.addView(subject);
        TextView state = chip(task.done ? "COMPLETED" : (task.progress > 0 ? "IN PROGRESS" : "PENDING"),
                task.done ? TEAL : (task.progress > 0 ? TEAL : AMBER));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, dp(22));
        sp.leftMargin = dp(6);
        tags.addView(state, sp);
        LinearLayout.LayoutParams tagp = new LinearLayout.LayoutParams(-2, -2);
        tagp.topMargin = dp(7);
        details.addView(tags, tagp);

        LinearLayout progressRow = new LinearLayout(this);
        progressRow.setGravity(Gravity.CENTER_VERTICAL);
        View track = new View(this);
        track.setBackground(roundRect(SURFACE, 99, 0));
        FrameLayout progress = new FrameLayout(this);
        progress.addView(track, new FrameLayout.LayoutParams(-1, dp(5), Gravity.CENTER_VERTICAL));
        View fill = new View(this);
        GradientDrawable fillBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{INDIGO, BLUE, CYAN});
        fillBg.setCornerRadius(dp(99));
        fill.setBackground(fillBg);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(
                Math.max(dp(4), (int) (dp(104) * (task.done ? 1f : task.progress / 100f))), dp(5), Gravity.CENTER_VERTICAL);
        progress.addView(fill, fp);
        progressRow.addView(progress, new LinearLayout.LayoutParams(0, dp(8), 1));
        TextView percent = text(task.done ? "100%" : task.progress + "%", 9, MUTED, false);
        percent.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams per = new LinearLayout.LayoutParams(dp(34), dp(14));
        progressRow.addView(percent, per);
        LinearLayout.LayoutParams prp = new LinearLayout.LayoutParams(-1, -2);
        prp.topMargin = dp(8);
        details.addView(progressRow, prp);
        row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));

        IconView arrow = new IconView(this, "chevron", MUTED, 16);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(18), dp(24)));
        row.setOnClickListener(v -> { selectedTask = task.name; render("focus"); });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.bottomMargin = dp(8);
        content.addView(row, rp);
    }

    private void addTaskDialog() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setSingleLine(true);
        input.setHint("e.g. Chemistry: Electrochemistry");
        new AlertDialog.Builder(this).setTitle("New task").setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) { tasks.add(new TaskItem(name, "Study", 0)); render("tasks"); }
                }).show();
    }

    private void buildBottomNavigation() {
        FrameLayout holder = new FrameLayout(this);
        holder.setBackgroundColor(CARD);
        View divider = new View(this);
        divider.setBackgroundColor(0x22FFFFFF);
        FrameLayout.LayoutParams dpLine = new FrameLayout.LayoutParams(-1, dp(1), Gravity.TOP);
        holder.addView(divider, dpLine);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(5), dp(7), dp(5), dp(4));
        String[][] navItems = {
                {"home", "Home"}, {"tasks", "Tasks"}, {"", ""}, {"analytics", "Insights"}, {"profile", "Profile"}
        };
        for (String[] item : navItems) {
            if (item[0].isEmpty()) {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, dp(54), 1));
                continue;
            }
            boolean selected = currentScreen.equals(item[0]);
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            IconView glyph = new IconView(this, item[0], selected ? CYAN : MUTED, 21);
            tab.addView(glyph, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView caption = text(item[1], 9, selected ? WHITE : MUTED, selected);
            caption.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = dp(3);
            tab.addView(caption, cp);
            tab.setOnClickListener(v -> render(item[0]));
            row.addView(tab, new LinearLayout.LayoutParams(0, dp(54), 1));
        }
        holder.addView(row, new FrameLayout.LayoutParams(-1, dp(66), Gravity.BOTTOM));

        TextView fab = new TextView(this);
        fab.setText("+");
        fab.setTextSize(32);
        fab.setTextColor(WHITE);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(roundRect(BLUE, 999, 0x6622D3EE));
        fab.setElevation(dp(8));
        fab.setOnClickListener(v -> addTaskDialog());
        FrameLayout.LayoutParams fabp = new FrameLayout.LayoutParams(dp(54), dp(54), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        fabp.topMargin = dp(2);
        holder.addView(fab, fabp);
        root.addView(holder, new LinearLayout.LayoutParams(-1, dp(72)));
    }

    private void refreshDynamicValues() {
        long today = AppPrefs.getTodayFocusMs(this);
        if (todayFocusValue != null) todayFocusValue.setText(formatDuration(today));
        if (todaySessionsValue != null) todaySessionsValue.setText(String.valueOf(AppPrefs.getTodaySessions(this)));
        if (blockedCountText != null) blockedCountText.setText(AppPrefs.getBlockedPackages(this).size() + " apps selected");
        if (blockingStatusText != null) {
            boolean enabled = isAccessibilityEnabled();
            blockingStatusText.setText(enabled ? "App-blocking permission enabled." : "Enable Accessibility permission to block selected apps.");
            blockingStatusText.setTextColor(enabled ? TEAL : MUTED);
        }
        if (goalRing != null) goalRing.setProgress(today / (float) DAILY_GOAL_MS, today);
        if (timerRing != null) {
            long total = AppPrefs.isSessionActive(this) ? AppPrefs.getDurationMs(this) : selectedMinutes * 60000L;
            long remaining = AppPrefs.isSessionActive(this) ? AppPrefs.getRemainingMs(this) : total;
            timerRing.setTime(remaining, total, AppPrefs.isSessionPaused(this));
            if (AppPrefs.isSessionActive(this) && remaining <= 0) {
                AppPrefs.completeSession(this);
                refreshDynamicValues();
            }
        }
        if (weeklyChart != null) {
            long[] values;
            if (showScreenTimeAnalytics) {
                values = showWeeklyAnalytics ? getScreenTimeDaily() : getScreenTimeHourly();
                if (analyticsCaption != null) analyticsCaption.setText(showWeeklyAnalytics
                        ? "SCREEN TIME · LAST 7 DAYS" : "HOURLY SCREEN TIME · TODAY");
            } else {
                if (showWeeklyAnalytics) {
                    values = new long[7];
                    for (int i = 0; i < 7; i++) values[i] = AppPrefs.getDailyFocusMs(this, 6 - i);
                } else {
                    values = new long[25];
                    values[0] = AppPrefs.getLegacyTodayFocusMs(this);
                    for (int i = 0; i < 24; i++) values[i + 1] = AppPrefs.getHourlyFocusMs(this, i);
                }
                if (analyticsCaption != null) analyticsCaption.setText(showWeeklyAnalytics
                        ? "FOCUSED TIME · LAST 7 DAYS" : "HOURLY FOCUS · TODAY");
            }
            weeklyChart.setValues(values);
            if (analyticsTotal != null) {
                long total = 0L;
                for (long value : values) total += value;
                analyticsTotal.setText(formatDuration(total));
            }
        }
    }

    private long[] getScreenTimeHourly() {
        long now = System.currentTimeMillis();
        if (cachedHourlyUsage != null && now - lastHourlyUsageChartUpdate < 30000L) return cachedHourlyUsage.clone();
        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        long startMs = start.getTimeInMillis();
        cachedHourlyUsage = aggregateUsageEvents(startMs, now, 24, 60L * 60L * 1000L);
        lastHourlyUsageChartUpdate = now;
        return cachedHourlyUsage.clone();
    }

    private long[] getScreenTimeDaily() {
        long now = System.currentTimeMillis();
        if (cachedWeeklyUsage != null && now - lastWeeklyUsageChartUpdate < 30000L) return cachedWeeklyUsage.clone();
        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        start.add(Calendar.DAY_OF_YEAR, -6);
        long startMs = start.getTimeInMillis();
        cachedWeeklyUsage = aggregateUsageEvents(startMs, now, 7, 24L * 60L * 60L * 1000L);
        lastWeeklyUsageChartUpdate = now;
        return cachedWeeklyUsage.clone();
    }

    private long[] aggregateUsageEvents(long startMs, long endMs, int bucketCount, long bucketMs) {
        long[] buckets = new long[bucketCount];
        if (!hasUsageAccess()) return buckets;
        try {
            UsageStatsManager manager = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            UsageEvents events = manager.queryEvents(startMs, endMs);
            if (events == null) return buckets;
            UsageEvents.Event event = new UsageEvents.Event();
            String foregroundPackage = null;
            long foregroundStart = 0L;
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                int type = event.getEventType();
                long timestamp = event.getTimeStamp();
                String packageName = event.getPackageName();
                boolean foreground = type == UsageEvents.Event.MOVE_TO_FOREGROUND
                        || (Build.VERSION.SDK_INT >= 29 && type == UsageEvents.Event.ACTIVITY_RESUMED);
                boolean background = type == UsageEvents.Event.MOVE_TO_BACKGROUND
                        || (Build.VERSION.SDK_INT >= 29 && type == UsageEvents.Event.ACTIVITY_PAUSED)
                        || (Build.VERSION.SDK_INT >= 28 && type == UsageEvents.Event.SCREEN_NON_INTERACTIVE);
                if (foreground) {
                    if (foregroundPackage != null && foregroundStart > 0L) {
                        addUsageInterval(buckets, startMs, foregroundStart, timestamp, bucketMs);
                    }
                    foregroundPackage = packageName;
                    foregroundStart = timestamp;
                } else if (background && foregroundPackage != null) {
                    if (packageName == null || packageName.equals(foregroundPackage)
                            || (Build.VERSION.SDK_INT >= 28 && type == UsageEvents.Event.SCREEN_NON_INTERACTIVE)) {
                        addUsageInterval(buckets, startMs, foregroundStart, timestamp, bucketMs);
                        foregroundPackage = null;
                        foregroundStart = 0L;
                    }
                }
            }
            if (foregroundPackage != null && foregroundStart > 0L) {
                addUsageInterval(buckets, startMs, foregroundStart, endMs, bucketMs);
            }
        } catch (Exception ignored) { }
        return buckets;
    }

    private void addUsageInterval(long[] buckets, long rangeStart, long intervalStart,
                                  long intervalEnd, long bucketMs) {
        long from = Math.max(rangeStart, intervalStart);
        long to = Math.max(from, intervalEnd);
        while (from < to) {
            int index = (int) ((from - rangeStart) / bucketMs);
            if (index < 0 || index >= buckets.length) break;
            long bucketEnd = rangeStart + ((long) index + 1L) * bucketMs;
            long segmentEnd = Math.min(to, bucketEnd);
            buckets[index] += Math.max(0L, segmentEnd - from);
            from = segmentEnd;
        }
    }

    private void refreshUsageStats() {
        if (usageStatusText == null || usageDetailsText == null) return;
        if (!hasUsageAccess()) {
            usageStatusText.setText("Usage Access is off.");
            usageDetailsText.setText("Allow ZENITH to view app usage for screen-time insights.");
            return;
        }
        usageStatusText.setText("Usage Access enabled · Today's overview");
        try {
            long now = System.currentTimeMillis();
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            UsageStatsManager manager = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            List<UsageStats> stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.getTimeInMillis(), now);
            Map<String, Long> totals = new HashMap<>();
            if (stats != null) for (UsageStats stat : stats) {
                if (stat.getTotalTimeInForeground() > 0 && !getPackageName().equals(stat.getPackageName())) {
                    totals.put(stat.getPackageName(), totals.getOrDefault(stat.getPackageName(), 0L) + stat.getTotalTimeInForeground());
                }
            }
            List<Map.Entry<String, Long>> ranked = new ArrayList<>(totals.entrySet());
            ranked.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
            long total = 0;
            for (long value : totals.values()) total += value;
            StringBuilder out = new StringBuilder("Total screen time: ").append(formatDuration(total));
            PackageManager pm = getPackageManager();
            int shown = 0;
            for (Map.Entry<String, Long> entry : ranked) {
                if (shown >= 4) break;
                String name = entry.getKey();
                try { name = pm.getApplicationLabel(pm.getApplicationInfo(entry.getKey(), 0)).toString(); }
                catch (Exception ignored) { }
                out.append("\n").append(name).append(" · ").append(formatDuration(entry.getValue()));
                shown++;
            }
            usageDetailsText.setText(out.toString());
        } catch (Exception e) {
            usageDetailsText.setText("Unable to read usage details. Reopen Usage Access settings and enable ZENITH.");
        }
    }

    private void showDurationEditor() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        input.setText(String.valueOf(selectedMinutes));
        input.setSelectAllOnFocus(true);
        input.setHint("Minutes (1–240)");
        input.setTextColor(WHITE);
        input.setHintTextColor(MUTED);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));
        input.setBackground(roundRect(SURFACE, 14, 0x554F6BFF));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(22), dp(8), dp(22), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(-1, dp(52)));
        new AlertDialog.Builder(this)
                .setTitle("Set focus duration")
                .setMessage("Choose any duration from 1 to 240 minutes.")
                .setView(wrap)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String raw = input.getText().toString().trim();
                    try {
                        int minutes = Integer.parseInt(raw);
                        if (minutes < 1 || minutes > 240) {
                            new AlertDialog.Builder(this).setMessage("Enter a value between 1 and 240 minutes.")
                                    .setPositiveButton("OK", null).show();
                            return;
                        }
                        selectedMinutes = minutes;
                        render("focus");
                    } catch (NumberFormatException e) {
                        new AlertDialog.Builder(this).setMessage("Enter a valid number of minutes.")
                                .setPositiveButton("OK", null).show();
                    }
                }).show();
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

    private void togglePause() {
        if (AppPrefs.isSessionPaused(this)) AppPrefs.resumeSession(this);
        else AppPrefs.pauseSession(this);
        refreshDynamicValues();
        render("focus");
    }

    private void confirmEndSession() {
        new AlertDialog.Builder(this)
                .setTitle("End focus session?")
                .setMessage("Your completed focus time will be saved.")
                .setNegativeButton("Keep studying", null)
                .setPositiveButton("End session", (dialog, which) -> {
                    AppPrefs.endSession(this);
                    FocusSessionService.stop(this);
                    render("focus");
                }).show();
    }

    private boolean hasUsageAccess() {
        try {
            AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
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
        return manager != null && manager.areNotificationsEnabled();
    }

    private void openNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
        } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }
    private void openUsageSettings() {
        try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }
    private void openAccessibilitySettings() {
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    private TextView chip(String value, int color) {
        TextView v = text(value, 9, color, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(8), 0, dp(8), 0);
        v.setBackground(roundRect(withAlpha(color, 0x22), 999, 0));
        return v;
    }

    private TextView pill(String value, int bg, int fg, View.OnClickListener listener) {
        TextView v = text(value, 13, fg, true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(roundRect(bg, 999, 0x22FFFFFF));
        v.setOnClickListener(listener);
        return v;
    }

    private TextView primaryButton(String value, View.OnClickListener listener) {
        TextView v = pill(value, BLUE, WHITE, listener);
        v.setTextSize(14);
        v.setElevation(dp(2));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(50));
        p.topMargin = dp(6);
        v.setLayoutParams(p);
        return v;
    }

    private TextView secondaryButton(String value, View.OnClickListener listener) {
        TextView v = pill(value, SURFACE, WHITE, listener);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(dp(14), 0, dp(14), 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(46));
        p.topMargin = dp(8);
        v.setLayoutParams(p);
        return v;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private void addContent(View view, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        content.addView(view, p);
    }
    private void addCard(View view, int top) { addContent(view, top); }

    private GradientDrawable roundRect(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private int withAlpha(int color, int alpha) { return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24); }
    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    static String formatDuration(long millis) {
        long minutes = Math.max(0, millis / 60000L);
        long hours = minutes / 60L;
        long mins = minutes % 60L;
        return hours > 0 ? hours + "h " + mins + "m" : mins + "m";
    }
    static String formatClock(long millis) {
        long seconds = Math.max(0, millis / 1000L);
        return String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L);
    }

    private static class TaskItem {
        final String name, subject;
        final int progress;
        boolean done;
        TaskItem(String name, String subject, int progress) {
            this.name = name;
            this.subject = subject;
            this.progress = progress;
        }
    }

    private class GoalRingView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float progress;
        private long focusMs;
        GoalRingView(Context context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }
        void setProgress(float value, long focus) {
            progress = Math.max(0f, Math.min(1f, value));
            focusMs = focus;
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float radius = dp(70);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(10));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(SURFACE);
            canvas.drawCircle(cx, cy, radius, p);
            p.setColor(INDIGO);
            p.setShadowLayer(dp(10), 0, 0, 0x556366F1);
            RectF oval = new RectF(cx - radius, cy - radius, cx + radius, cy + radius);
            canvas.drawArc(oval, -90, 360f * progress, false, p);
            p.clearShadowLayer();
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(MUTED);
            p.setTextSize(dp(11));
            canvas.drawText("Today's study goal", cx, cy - dp(15), p);
            p.setColor(WHITE);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            p.setTextSize(dp(28));
            canvas.drawText(formatGoal(focusMs), cx, cy + dp(17), p);
            p.setTypeface(Typeface.DEFAULT);
            p.setColor(MUTED);
            p.setTextSize(dp(11));
            canvas.drawText("of 6 hours", cx, cy + dp(37), p);
        }
        private String formatGoal(long ms) {
            double hours = ms / 3600000.0;
            return String.format(Locale.US, "%.1fh", hours);
        }
    }

    private class TimerRingView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private long remainingMs = 25L * 60000L;
        private long totalMs = 25L * 60000L;
        private boolean paused;
        private float pulse = 0.65f;
        private ValueAnimator animator;

        TimerRingView(Context context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }
        void setTime(long remaining, long total, boolean isPaused) {
            remainingMs = Math.max(0L, remaining);
            totalMs = Math.max(1L, total);
            paused = isPaused;
            invalidate();
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            animator = ValueAnimator.ofFloat(0.45f, 0.95f);
            animator.setDuration(1500L);
            animator.setRepeatMode(ValueAnimator.REVERSE);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> { pulse = (float) a.getAnimatedValue(); invalidate(); });
            animator.start();
        }
        @Override protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            animator = null;
            super.onDetachedFromWindow();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float radius = Math.min(getWidth(), getHeight()) * 0.36f;
            RectF arc = new RectF(cx - radius, cy - radius, cx + radius, cy + radius);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(dp(11));
            p.setColor(SURFACE);
            canvas.drawArc(arc, -90, 360, false, p);
            p.setColor(withAlpha(CYAN, (int) (65 + 75 * pulse)));
            p.setShadowLayer(dp(16), 0, 0, withAlpha(CYAN, 100));
            canvas.drawArc(arc, -90, 360, false, p);
            p.clearShadowLayer();
            float progress = Math.max(0f, Math.min(1f, remainingMs / (float) totalMs));
            p.setStrokeWidth(dp(10));
            p.setColor(paused ? AMBER : CYAN);
            p.setShadowLayer(dp(12), 0, 0, withAlpha(paused ? AMBER : CYAN, 150));
            canvas.drawArc(arc, -90, 360f * progress, false, p);
            p.clearShadowLayer();

            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(WHITE);
            p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            p.setTextSize(dp(43));
            canvas.drawText(formatClock(remainingMs), cx, cy + dp(10), p);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            p.setTextSize(dp(10));
            p.setColor(paused ? AMBER : CYAN);
            canvas.drawText(paused ? "PAUSED" : (AppPrefs.isSessionActive(MainActivity.this) ? "FOCUS IN PROGRESS" : "READY TO FOCUS"),
                    cx, cy + dp(34), p);
            p.setColor(MUTED);
            p.setTextSize(dp(10));
            p.setTypeface(Typeface.DEFAULT);
            canvas.drawText("BREATHE  •  RESET  •  FOCUS", cx, cy + radius + dp(32), p);
        }
    }

    private static class IconView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String name;
        private final int tint;
        IconView(Context context, String name, int tint, int size) {
            super(context);
            this.name = name;
            this.tint = tint;
            setContentDescription(name);
            setMinimumWidth((int) (size * getResources().getDisplayMetrics().density));
            setMinimumHeight((int) (size * getResources().getDisplayMetrics().density));
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float s = Math.min(getWidth(), getHeight()) / 24f;
            canvas.save();
            canvas.translate((getWidth() - 24f * s) / 2f, (getHeight() - 24f * s) / 2f);
            canvas.scale(s, s);
            p.setColor(tint);
            p.setStrokeWidth(1.8f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStyle(Paint.Style.STROKE);
            switch (name) {
                case "home": {
                    PathBuilder path = new PathBuilder();
                    path.move(3, 10).line(12, 3).line(21, 10);
                    canvas.drawPath(path.path, p);
                    canvas.drawRoundRect(5, 9, 19, 21, 2, 2, p);
                    p.setStyle(Paint.Style.FILL);
                    canvas.drawRoundRect(10, 14, 14, 21, 1, 1, p);
                    break;
                }
                case "tasks":
                    canvas.drawRoundRect(4, 3, 20, 21, 2, 2, p);
                    canvas.drawLine(8, 8, 10, 10, p); canvas.drawLine(10, 10, 13, 6, p);
                    canvas.drawLine(15, 8, 18, 8, p);
                    canvas.drawLine(8, 15, 10, 17, p); canvas.drawLine(10, 17, 13, 13, p);
                    canvas.drawLine(15, 15, 18, 15, p);
                    break;
                case "analytics":
                    canvas.drawLine(3, 20, 21, 20, p); canvas.drawLine(3, 20, 3, 4, p);
                    p.setStyle(Paint.Style.FILL);
                    canvas.drawRoundRect(6, 12, 9, 19, 1, 1, p);
                    canvas.drawRoundRect(11, 8, 14, 19, 1, 1, p);
                    canvas.drawRoundRect(16, 4, 19, 19, 1, 1, p);
                    break;
                case "profile":
                    canvas.drawCircle(12, 8, 4, p);
                    canvas.drawArc(4, 13, 20, 24, 180, 180, false, p);
                    break;
                case "bell":
                    canvas.drawArc(5, 4, 19, 20, 180, 180, false, p);
                    canvas.drawLine(5, 12, 5, 17, p); canvas.drawLine(19, 12, 19, 17, p);
                    canvas.drawLine(5, 17, 19, 17, p);
                    canvas.drawCircle(12, 20, 1.5f, p);
                    break;
                case "flame": {
                    PathBuilder path = new PathBuilder();
                    path.move(12, 2).curve(12, 7, 20, 9, 19, 15).curve(18, 21, 14, 22, 11, 22)
                         .curve(5, 22, 3, 16, 6, 12).curve(7, 10, 9, 8, 9, 5)
                         .curve(13, 8, 14, 11, 13, 14).curve(16, 12, 16, 8, 12, 2);
                    canvas.drawPath(path.path, p);
                    break;
                }
                case "clock":
                    canvas.drawCircle(12, 12, 9, p);
                    canvas.drawLine(12, 6, 12, 12, p);
                    canvas.drawLine(12, 12, 17, 14, p);
                    break;
                case "check":
                    canvas.drawCircle(12, 12, 9, p);
                    canvas.drawLine(7, 12, 10, 15, p); canvas.drawLine(10, 15, 17, 8, p);
                    break;
                case "chevron":
                    canvas.drawLine(9, 5, 15, 12, p); canvas.drawLine(15, 12, 9, 19, p);
                    break;
                case "logo":
                    p.setStrokeWidth(2.2f);
                    PathBuilder z = new PathBuilder();
                    z.move(5, 6).line(19, 6).line(7, 18).line(19, 18);
                    canvas.drawPath(z.path, p);
                    p.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(19, 5, 2, p);
                    break;
                case "back":
                    canvas.drawLine(15, 4, 7, 12, p); canvas.drawLine(7, 12, 15, 20, p); canvas.drawLine(7, 12, 21, 12, p);
                    break;
            }
            canvas.restore();
        }
    }

    private static class PathBuilder {
        final android.graphics.Path path = new android.graphics.Path();
        PathBuilder move(float x, float y) { path.moveTo(x, y); return this; }
        PathBuilder line(float x, float y) { path.lineTo(x, y); return this; }
        PathBuilder curve(float x1, float y1, float x2, float y2, float x3, float y3) {
            path.cubicTo(x1, y1, x2, y2, x3, y3); return this;
        }
    }
}
