package com.voidapp.focus;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

import java.util.Set;

public class AppBlockAccessibilityService extends AccessibilityService {
    private String lastPackage = "";
    private long lastRedirectAt = 0L;

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        if (!AppPrefs.isSessionActive(this)) return;

        long endAt = AppPrefs.getEndAt(this);
        if (endAt <= System.currentTimeMillis()) {
            AppPrefs.completeSession(this);
            stopService(new Intent(this, FocusSessionService.class));
            return;
        }

        String packageName = event.getPackageName().toString();
        if (getPackageName().equals(packageName)) return;
        Set<String> blocked = AppPrefs.getBlockedPackages(this);
        if (!blocked.contains(packageName)) return;

        long now = System.currentTimeMillis();
        if (packageName.equals(lastPackage) && now - lastRedirectAt < 1800L) return;
        lastPackage = packageName;
        lastRedirectAt = now;

        String appLabel = packageName;
        try {
            appLabel = getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(packageName, 0)).toString();
        } catch (Exception ignored) { }

        Intent blockedIntent = new Intent(this, BlockedActivity.class);
        blockedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        blockedIntent.putExtra("app_label", appLabel);
        startActivity(blockedIntent);
    }

    @Override public void onInterrupt() { }
}
