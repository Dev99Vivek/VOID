package com.voidapp.focus;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Set;

/** Displays a blocking screen in an accessibility-owned overlay window. */
public class AppBlockAccessibilityService extends AccessibilityService {
    private static final String TAG = "VOID-AppBlock";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager windowManager;
    private LinearLayout overlayView;
    private TextView appNameView;
    private TextView countdownView;
    private final Runnable delayedHide = () -> hideBlockingOverlay();

    private final Runnable countdownTicker = new Runnable() {
        @Override public void run() {
            if (overlayView == null || countdownView == null) return;
            if (!AppPrefs.isSessionActive(AppBlockAccessibilityService.this)) {
                hideBlockingOverlay();
                return;
            }
            long remaining = AppPrefs.getEndAt(AppBlockAccessibilityService.this)
                    - System.currentTimeMillis();
            if (remaining <= 0L) {
                AppPrefs.completeSession(AppBlockAccessibilityService.this);
                hideBlockingOverlay();
                return;
            }
            countdownView.setText("Time left  " + formatClock(remaining));
            handler.postDelayed(this, 1000L);
        }
    };

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        Log.i(TAG, "Accessibility app blocker connected");
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return;

        if (!AppPrefs.isSessionActive(this)) {
            hideBlockingOverlay();
            return;
        }

        long endAt = AppPrefs.getEndAt(this);
        if (endAt <= System.currentTimeMillis()) {
            AppPrefs.completeSession(this);
            hideBlockingOverlay();
            return;
        }

        String packageName = event.getPackageName().toString();
        if (getPackageName().equals(packageName) || isTransientSystemPackage(packageName)) return;

        Set<String> blocked = AppPrefs.getBlockedPackages(this);
        if (blocked.contains(packageName)) {
            handler.removeCallbacks(delayedHide);
            showBlockingOverlay(packageName);
        } else if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && overlayView != null) {
            // Ignore transient launcher and System UI window events to prevent overlay flashing.
            handler.removeCallbacks(delayedHide);
            handler.postDelayed(delayedHide, 1800L);
        }
    }

    private void showBlockingOverlay(String packageName) {
        if (overlayView != null) {
            if (appNameView != null) {
                appNameView.setText(resolveAppLabel(packageName)
                        + " is blocked during this focus session.\nYour focus timer is still running.");
            }
            updateCountdown();
            return;
        }

        if (windowManager == null) {
            windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        }
        if (windowManager == null) return;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));
        root.setBackgroundColor(Color.rgb(16, 19, 24));

        TextView mark = new TextView(this);
        mark.setText("VOID");
        mark.setTextColor(0xFFB8F36B);
        mark.setTextSize(13);
        mark.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        mark.setGravity(Gravity.CENTER);
        root.addView(mark, matchWrap());

        TextView title = new TextView(this);
        title.setText("Stay with your goal.");
        title.setTextColor(0xFFF4F6F8);
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(24), 0, dp(10));
        root.addView(title, matchWrap());

        appNameView = new TextView(this);
        appNameView.setText(resolveAppLabel(packageName)
                + " is blocked during this focus session.\nYour focus timer is still running.");
        appNameView.setTextColor(0xFF9BA4B3);
        appNameView.setTextSize(15);
        appNameView.setGravity(Gravity.CENTER);
        appNameView.setLineSpacing(dp(5), 1f);
        root.addView(appNameView, matchWrap());

        countdownView = new TextView(this);
        countdownView.setTextColor(0xFFB8F36B);
        countdownView.setTextSize(16);
        countdownView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        countdownView.setGravity(Gravity.CENTER);
        countdownView.setPadding(0, dp(28), 0, dp(28));
        root.addView(countdownView, matchWrap());

        Button home = new Button(this);
        home.setText("Return to home screen");
        home.setAllCaps(false);
        home.setTextSize(14);
        home.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        home.setTextColor(0xFF101318);
        GradientDrawable buttonBackground = new GradientDrawable();
        buttonBackground.setColor(0xFFB8F36B);
        buttonBackground.setCornerRadius(dp(14));
        home.setBackground(buttonBackground);
        home.setOnClickListener(v -> performGlobalAction(GLOBAL_ACTION_HOME));
        root.addView(home, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.CENTER;
        params.setTitle("VOID App Blocking");

        try {
            windowManager.addView(root, params);
            overlayView = root;
            updateCountdown();
            handler.removeCallbacks(countdownTicker);
            handler.postDelayed(countdownTicker, 1000L);
            Log.i(TAG, "Blocking overlay displayed for " + packageName);
        } catch (RuntimeException e) {
            overlayView = null;
            appNameView = null;
            countdownView = null;
            Log.e(TAG, "Could not display blocking overlay", e);
        }
    }

    private boolean isTransientSystemPackage(String packageName) {
        return "com.android.systemui".equals(packageName)
                || "com.android.permissioncontroller".equals(packageName)
                || "com.google.android.permissioncontroller".equals(packageName)
                || "com.samsung.android.honeyboard".equals(packageName)
                || "com.google.android.inputmethod.latin".equals(packageName);
    }

    private String resolveAppLabel(String packageName) {
        try {
            return getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(packageName, 0)).toString();
        } catch (Exception ignored) {
            return packageName;
        }
    }

    private void updateCountdown() {
        if (countdownView == null) return;
        long remaining = Math.max(0L,
                AppPrefs.getEndAt(this) - System.currentTimeMillis());
        countdownView.setText("Time left  " + formatClock(remaining));
    }

    private String formatClock(long millis) {
        long totalSeconds = Math.max(0L, millis / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L) return String.format(java.util.Locale.US,
                "%d:%02d:%02d", hours, minutes, seconds);
        return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void hideBlockingOverlay() {
        handler.removeCallbacks(countdownTicker);
        handler.removeCallbacks(delayedHide);
        if (overlayView != null && windowManager != null) {
            try {
                windowManager.removeView(overlayView);
            } catch (IllegalArgumentException ignored) {
                // Android may already have removed the accessibility window.
            } catch (RuntimeException e) {
                Log.w(TAG, "Error removing blocking overlay", e);
            }
        }
        overlayView = null;
        appNameView = null;
        countdownView = null;
    }

    @Override public void onInterrupt() {
        hideBlockingOverlay();
    }

    @Override public void onDestroy() {
        hideBlockingOverlay();
        super.onDestroy();
    }
}
