package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.Locale;

public class KhStudioApkAnalyzerDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        File myscDir = new File(Environment.getExternalStorageDirectory(), ".sketchware/mysc/" + id);
        Handler mainHandler = new Handler(Looper.getMainLooper());

        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));

        // Toolbar
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.parseColor("#181D27"));
        toolbar.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 12), dp(activity, 10));

        TextView btnBack = new TextView(activity);
        btnBack.setText("←");
        btnBack.setTextColor(Color.parseColor("#E2E8F0"));
        btnBack.setTextSize(20f);
        btnBack.setPadding(dp(activity, 8), dp(activity, 4), dp(activity, 12), dp(activity, 4));
        btnBack.setOnClickListener(v -> dialog.dismiss());
        toolbar.addView(btnBack);

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        title.setText("APK & Project Analyzer");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Project ID: " + id + "  •  Size & File Breakdown");
        subtitle.setTextColor(Color.parseColor("#94A3B8"));
        subtitle.setTextSize(10.5f);
        titleBox.addView(title);
        titleBox.addView(subtitle);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(toolbar);
        root.addView(divider(activity, "#2E394D"));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 16);
        content.setPadding(pad, pad, pad, pad);

        TextView loading = new TextView(activity);
        loading.setText("Analyzing project files...");
        loading.setTextColor(Color.parseColor("#94A3B8"));
        loading.setTextSize(13f);
        content.addView(loading);

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dialog.setContentView(root);
        applyFullScreen(dialog);
        dialog.show();

        new Thread(() -> {
            File javaDir = new File(myscDir, "app/src/main/java");
            File resDir = new File(myscDir, "app/src/main/res");
            File assetsDir = new File(myscDir, "app/src/main/assets");
            File jniDir = new File(myscDir, "app/src/main/jniLibs");
            File binDir = new File(myscDir, "bin");

            long javaSize = folderSize(javaDir);
            long resSize = folderSize(resDir);
            long assetsSize = folderSize(assetsDir);
            long jniSize = folderSize(jniDir);
            long totalSrc = Math.max(1, javaSize + resSize + assetsSize + jniSize);
            long apkSize = findLatestApkSize(binDir);

            int javaCount = countExt(javaDir, ".java") + countExt(javaDir, ".kt");
            int xmlCount = countExt(resDir, ".xml");
            int layoutCount = countExt(new File(resDir, "layout"), ".xml");
            int assetCount = countFiles(assetsDir);

            mainHandler.post(() -> {
                content.removeAllViews();

                // Summary Card
                LinearLayout summary = makeCard(activity);
                addCardTitle(activity, summary, "SUMMARY");
                addStatRow(activity, summary, "Total Source Size", formatSize(javaSize + resSize + assetsSize + jniSize), "#F3F6FA");
                addStatRow(activity, summary, "Latest Built APK", apkSize > 0 ? formatSize(apkSize) : "Not built yet", apkSize > 0 ? "#86EFAC" : "#94A3B8");
                addStatRow(activity, summary, "Java / Kotlin Files", javaCount + " files", "#79C0FF");
                addStatRow(activity, summary, "XML / Layouts", xmlCount + " xml (" + layoutCount + " layouts)", "#7EE787");
                addStatRow(activity, summary, "Asset Files", assetCount + " files", "#D2A8FF");
                content.addView(summary);

                // Breakdown Card
                LinearLayout breakdown = makeCard(activity);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bLp.topMargin = dp(activity, 12);
                breakdown.setLayoutParams(bLp);

                addCardTitle(activity, breakdown, "SIZE BREAKDOWN");
                addBarRow(activity, breakdown, "res/ (Resources)", resSize, totalSrc, "#3B82F6");
                addBarRow(activity, breakdown, "java/ (Source Code)", javaSize, totalSrc, "#22C55E");
                addBarRow(activity, breakdown, "assets/ (Assets)", assetsSize, totalSrc, "#A855F7");
                addBarRow(activity, breakdown, "jniLibs/ (Native .so)", jniSize, totalSrc, "#F59E0B");
                content.addView(breakdown);

                TextView pathNote = new TextView(activity);
                pathNote.setText("Source path: " + myscDir.getAbsolutePath());
                pathNote.setTextColor(Color.parseColor("#64748B"));
                pathNote.setTextSize(10.5f);
                pathNote.setPadding(dp(activity, 4), dp(activity, 12), dp(activity, 4), 0);
                content.addView(pathNote);
            });
        }).start();
    }

    private static LinearLayout makeCard(Activity a) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(Color.parseColor("#181D27"), Color.parseColor("#2E394D"), dp(a, 1), dp(a, 12)));
        int p = dp(a, 14);
        card.setPadding(p, p, p, p);
        return card;
    }

    private static void addCardTitle(Activity a, LinearLayout parent, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#60A5FA"));
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.06f);
        tv.setPadding(0, 0, 0, dp(a, 10));
        parent.addView(tv);
    }

    private static void addStatRow(Activity a, LinearLayout parent, String label, String value, String valueColor) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(a, 4), 0, dp(a, 4));

        TextView k = new TextView(a);
        k.setText(label);
        k.setTextColor(Color.parseColor("#94A3B8"));
        k.setTextSize(12.5f);
        row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView v = new TextView(a);
        v.setText(value);
        v.setTextColor(Color.parseColor(valueColor));
        v.setTextSize(12.5f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(v);

        parent.addView(row);
    }

    private static void addBarRow(Activity a, LinearLayout parent, String label, long size, long total, String colorHex) {
        float pct = Math.min(1f, Math.max(0f, (float) size / (float) total));
        int pctInt = Math.round(pct * 100f);

        LinearLayout header = new LinearLayout(a);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(0, dp(a, 8), 0, dp(a, 4));

        TextView lbl = new TextView(a);
        lbl.setText(label);
        lbl.setTextColor(Color.parseColor("#E2E8F0"));
        lbl.setTextSize(12f);
        header.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView val = new TextView(a);
        val.setText(formatSize(size) + " (" + pctInt + "%)");
        val.setTextColor(Color.parseColor("#94A3B8"));
        val.setTextSize(11.5f);
        header.addView(val);
        parent.addView(header);

        LinearLayout track = new LinearLayout(a);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(roundRect(Color.parseColor("#0D1117"), 0, 0, dp(a, 999)));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 8));

        View fill = new View(a);
        fill.setBackground(roundRect(Color.parseColor(colorHex), 0, 0, dp(a, 999)));
        float weight = pct > 0 ? Math.max(0.02f, pct) : 0f;
        track.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight));

        View rest = new View(a);
        track.addView(rest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Math.max(0f, 1f - weight)));

        parent.addView(track, trackLp);
    }

    private static long folderSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        if (dir.isFile()) return dir.length();
        long sum = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) sum += folderSize(f);
        }
        return sum;
    }

    private static long findLatestApkSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        long maxSize = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".apk")) {
                    if (f.length() > maxSize) maxSize = f.length();
                }
            }
        }
        return maxSize;
    }

    private static int countExt(File dir, String ext) {
        if (dir == null || !dir.exists()) return 0;
        int c = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory()) c += countExt(f, ext);
                else if (f.getName().toLowerCase(Locale.ROOT).endsWith(ext)) c++;
            }
        }
        return c;
    }

    private static int countFiles(File dir) {
        if (dir == null || !dir.exists()) return 0;
        int c = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory()) c += countFiles(f);
                else c++;
            }
        }
        return c;
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private static GradientDrawable roundRect(int fill, int stroke, int strokeW, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        if (strokeW > 0) d.setStroke(strokeW, stroke);
        d.setCornerRadius(radius);
        return d;
    }

    private static View divider(Activity a, String color) {
        View v = new View(a);
        v.setBackgroundColor(Color.parseColor(color));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1)));
        return v;
    }

    private static void applyFullScreen(Dialog dialog) {
        Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.parseColor("#0D1117")));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
