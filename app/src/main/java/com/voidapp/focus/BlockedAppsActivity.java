package com.voidapp.focus;

import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class BlockedAppsActivity extends Activity {
    private final List<AppRow> allApps = new ArrayList<>();
    private final Set<String> selected = new java.util.HashSet<>();
    private LinearLayout listContainer;
    private EditText search;
    private TextView count;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        selected.addAll(AppPrefs.getBlockedPackages(this));
        loadApps();
        buildScreen();
        renderApps("");
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        try {
            List<ApplicationInfo> installed = pm.getInstalledApplications(0);
            for (ApplicationInfo info : installed) {
                if (getPackageName().equals(info.packageName)) continue;
                if (pm.getLaunchIntentForPackage(info.packageName) == null) continue;
                String label;
                try { label = pm.getApplicationLabel(info).toString(); }
                catch (Exception e) { label = info.packageName; }
                allApps.add(new AppRow(info.packageName, label, info));
            }
            Collections.sort(allApps, Comparator.comparing(a -> a.label.toLowerCase(Locale.ROOT)));
        } catch (Exception ignored) { }
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF0F111A);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(22), dp(20), dp(26));
        scroll.addView(page);

        TextView brand = text("ZENITH  /  APP BLOCKER", 12, 0xFF22D3EE, true);
        page.addView(brand, params(-1, -2));
        TextView title = text("Choose your\ndistractions.", 29, 0xFFF4F6F8, true);
        title.setPadding(0, dp(14), 0, dp(8));
        page.addView(title, params(-1, -2));
        TextView description = text("Selected apps will be redirected to the focus screen while a session is active.", 14, 0xFF94A3B8, false);
        description.setPadding(0, 0, 0, dp(18));
        page.addView(description, params(-1, -2));

        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setTextColor(0xFFF4F6F8);
        search.setHintTextColor(0xFF687281);
        search.setHint("Search installed apps");
        search.setPadding(dp(14), dp(8), dp(14), dp(8));
        search.setBackground(roundRect(0xFF181C2A, 13));
        page.addView(search, new LinearLayout.LayoutParams(-1, dp(50)));

        count = text("0 apps selected", 13, 0xFF22D3EE, true);
        count.setPadding(0, dp(16), 0, dp(12));
        page.addView(count, params(-1, -2));

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        page.addView(listContainer, params(-1, -2));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderApps(s.toString()); }
            @Override public void afterTextChanged(Editable s) { }
        });
        setContentView(scroll);
    }

    private void renderApps(String query) {
        if (listContainer == null) return;
        listContainer.removeAllViews();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (AppRow app : allApps) {
            if (!q.isEmpty() && !app.label.toLowerCase(Locale.ROOT).contains(q) && !app.packageName.toLowerCase(Locale.ROOT).contains(q)) continue;
            addAppRow(app);
            shown++;
        }
        if (shown == 0) {
            TextView empty = text("No matching apps found.", 14, 0xFF94A3B8, false);
            empty.setPadding(dp(6), dp(18), dp(6), dp(18));
            listContainer.addView(empty);
        }
        int amount = selected.size();
        count.setText(amount + (amount == 1 ? " app selected" : " apps selected"));
    }

    private void addAppRow(AppRow app) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        row.setBackground(roundRect(0xFF181C2A, 14));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, dp(64));
        rowLp.bottomMargin = dp(7);
        listContainer.addView(row, rowLp);

        ImageView icon = new ImageView(this);
        try { icon.setImageDrawable(getPackageManager().getApplicationIcon(app.info)); }
        catch (Exception ignored) { }
        row.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(11), 0, dp(6), 0);
        TextView name = text(app.label, 14, 0xFFF4F6F8, true);
        TextView pkg = text(app.packageName, 10, 0xFF7F8998, false);
        labels.addView(name, params(-1, -2));
        labels.addView(pkg, params(-1, -2));
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));

        CheckBox check = new CheckBox(this);
        check.setButtonTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{0xFF22D3EE, 0xFF7F8998}));
        check.setChecked(selected.contains(app.packageName));
        check.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) selected.add(app.packageName);
            else selected.remove(app.packageName);
            AppPrefs.setBlockedPackages(this, selected);
            int amount = selected.size();
            count.setText(amount + (amount == 1 ? " app selected" : " apps selected"));
        });
        row.addView(check, new LinearLayout.LayoutParams(dp(42), dp(48)));
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    private LinearLayout.LayoutParams params(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    private static class AppRow {
        final String packageName;
        final String label;
        final ApplicationInfo info;
        AppRow(String packageName, String label, ApplicationInfo info) {
            this.packageName = packageName;
            this.label = label;
            this.info = info;
        }
    }
}
