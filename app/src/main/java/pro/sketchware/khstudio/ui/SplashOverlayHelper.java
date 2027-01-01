package pro.sketchware.khstudio.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;

public class SplashOverlayHelper {

    public static void attach(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        ViewGroup contentRoot = activity.findViewById(android.R.id.content);
        if (contentRoot == null || contentRoot.findViewWithTag("kh_splash_overlay") != null) return;

        boolean dark = isDarkMode(activity);
        int bgColor = dark ? 0xFF0A0E17 : 0xFFF6F9FF;
        int textPrimary = dark ? 0xFFF3F6FA : 0xFF111827;
        int textSecondary = dark ? 0xFF8FA0B5 : 0xFF5A6577;
        int accent = dark ? 0xFFE6C27A : 0xFFB88424;
        int track = dark ? 0xFF1F2A40 : 0xFFDCE3EE;

        float d = activity.getResources().getDisplayMetrics().density;

        FrameLayout overlay = new FrameLayout(activity);
        overlay.setTag("kh_splash_overlay");
        overlay.setBackgroundColor(bgColor);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setElevation(24 * d);

        LinearLayout center = new LinearLayout(activity);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding((int) (32 * d), 0, (int) (32 * d), 0);

        ImageView logo = new ImageView(activity);
        try {
            int logoId = activity.getResources().getIdentifier("splash_logo", "drawable", activity.getPackageName());
            if (logoId != 0) logo.setImageResource(logoId);
        } catch (Throwable ignored) {
        }
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams((int) (96 * d), (int) (96 * d));
        logoLp.bottomMargin = (int) (18 * d);
        center.addView(logo, logoLp);

        TextView title = new TextView(activity);
        title.setText("KHStudio Code");
        title.setTextColor(textPrimary);
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        center.addView(title);

        TextView status = new TextView(activity);
        status.setText("Menyiapkan workspace...");
        status.setTextColor(textSecondary);
        status.setTextSize(13f);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = (int) (6 * d);
        statusLp.bottomMargin = (int) (20 * d);
        center.addView(status, statusLp);

        ProgressBar progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(15);
        progressBar.setProgressTintList(ColorStateList.valueOf(accent));
        progressBar.setProgressBackgroundTintList(ColorStateList.valueOf(track));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams((int) (220 * d), (int) (6 * d));
        center.addView(progressBar, pbLp);

        FrameLayout.LayoutParams centerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        overlay.addView(center, centerLp);

        contentRoot.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        Handler handler = new Handler(Looper.getMainLooper());

        handler.postDelayed(() -> {
            if (isAlive(activity)) {
                status.setText("Memeriksa project lokal...");
                progressBar.setProgress(48, true);
            }
        }, 250);

        new Thread(() -> {
            // Pengecekan ringan di background biar UI tetap mulus
            File ext = Environment.getExternalStorageDirectory();
            File khDir = new File(ext, ".khstudio/data");
            File sketchDir = new File(ext, ".sketchware/data");
            boolean hasDir = khDir.exists() || sketchDir.exists();

            SharedPreferences prefs = activity.getSharedPreferences("khstudio_settings", Context.MODE_PRIVATE);
            boolean hasGit = !prefs.getString("git_token", "").trim().isEmpty();

            handler.postDelayed(() -> {
                if (!isAlive(activity)) return;
                status.setText(hasDir ? "Memuat daftar project..." : "Menyiapkan folder project...");
                progressBar.setProgress(75, true);
            }, 520);

            handler.postDelayed(() -> {
                if (!isAlive(activity)) return;
                status.setText(hasGit ? "Git & GitHub siap" : "Siap digunakan");
                progressBar.setProgress(100, true);
            }, 820);

            handler.postDelayed(() -> {
                if (!isAlive(activity)) return;
                overlay.animate()
                        .alpha(0f)
                        .setDuration(260)
                        .withEndAction(() -> {
                            overlay.setVisibility(View.GONE);
                            contentRoot.removeView(overlay);
                        })
                        .start();
            }, 1050);
        }).start();
    }

    private static boolean isDarkMode(Context ctx) {
        int mode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    private static boolean isAlive(Activity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }
}
