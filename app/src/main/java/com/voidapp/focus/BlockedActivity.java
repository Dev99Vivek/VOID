package com.voidapp.focus;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class BlockedActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String app = getIntent().getStringExtra("app_label");
        if (app == null || app.trim().isEmpty()) app = "This app";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));
        root.setBackgroundColor(Color.rgb(16, 19, 24));

        TextView mark = new TextView(this);
        mark.setText("ZENITH");
        mark.setTextColor(0xFF22D3EE);
        mark.setTextSize(13);
        mark.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        mark.setLetterSpacing(0.2f);
        mark.setGravity(Gravity.CENTER);
        root.addView(mark, new LinearLayout.LayoutParams(-1, -2));

        TextView title = new TextView(this);
        title.setText("Stay with your goal.");
        title.setTextColor(0xFFF4F6F8);
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(24), 0, dp(10));
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView body = new TextView(this);
        body.setText(app + " is blocked during this focus session.\nYour study time is still running.");
        body.setTextColor(0xFF94A3B8);
        body.setTextSize(15);
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(dp(5), 1f);
        root.addView(body, new LinearLayout.LayoutParams(-1, -2));

        TextView countdown = new TextView(this);
        long remaining = Math.max(0, AppPrefs.getEndAt(this) - System.currentTimeMillis());
        countdown.setText("Time left  " + MainActivity.formatClock(remaining));
        countdown.setTextColor(0xFF22D3EE);
        countdown.setTextSize(16);
        countdown.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        countdown.setGravity(Gravity.CENTER);
        countdown.setPadding(0, dp(28), 0, dp(28));
        root.addView(countdown, new LinearLayout.LayoutParams(-1, -2));

        Button home = new Button(this);
        home.setText("Return to home screen");
        home.setAllCaps(false);
        home.setTextSize(14);
        home.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        home.setTextColor(0xFF0F111A);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF22D3EE);
        bg.setCornerRadius(dp(14));
        home.setBackground(bg);
        home.setOnClickListener(v -> goHome());
        root.addView(home, new LinearLayout.LayoutParams(-1, dp(52)));

        setContentView(root);
    }

    private void goHome() {
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(home);
        finish();
    }

    @Override public void onBackPressed() { goHome(); }
    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
}
