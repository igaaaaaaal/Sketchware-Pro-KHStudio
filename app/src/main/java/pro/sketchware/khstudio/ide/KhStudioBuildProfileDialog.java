package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.StatFs;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Locale;

public class KhStudioBuildProfileDialog {

    private static final String PREF_NAME = "khstudio_build_profiles";
    private static final int[] SDK_OPTIONS = new int[]{34, 35, 36, 37};
    private static final String[] JAVA_OPTIONS = new String[]{"8", "11", "17"};

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        SharedPreferences prefs = activity.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);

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
        title.setText("Build Settings & Health");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Project ID: " + id + "  •  SDK • Toolchain • Presets");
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

        // 1. SDK & Play Store Compliance
        content.addView(makeSectionLabel(activity, "TARGET & COMPILE SDK"));
        LinearLayout sdkCard = makeCard(activity);
        LinearLayout sdkChips = new LinearLayout(activity);
        sdkChips.setOrientation(LinearLayout.HORIZONTAL);
        TextView sdkStatus = new TextView(activity);
        sdkStatus.setTextSize(11.5f);
        sdkStatus.setPadding(0, dp(activity, 10), 0, 0);

        Runnable[] rebuildSdk = new Runnable[1];
        rebuildSdk[0] = () -> {
            sdkChips.removeAllViews();
            int currentSdk = prefs.getInt("target_sdk_" + id, 36);
            for (int api : SDK_OPTIONS) {
                boolean active = api == currentSdk;
                TextView chip = makeChip(activity, "API " + api, active);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(activity, 34), 1f);
                if (api != 37) clp.setMarginEnd(dp(activity, 6));
                chip.setOnClickListener(v -> {
                    prefs.edit().putInt("target_sdk_" + id, api).apply();
                    rebuildSdk[0].run();
                });
                sdkChips.addView(chip, clp);
            }
            if (currentSdk >= 36) {
                sdkStatus.setText("✓ Play Store ready (meets Android 16 / API 36 requirement)");
                sdkStatus.setTextColor(Color.parseColor("#86EFAC"));
            } else {
                sdkStatus.setText("⚠ API " + currentSdk + " is below Play Store target API 36 requirement");
                sdkStatus.setTextColor(Color.parseColor("#FBBF24"));
            }
        };
        rebuildSdk[0].run();
        sdkCard.addView(sdkChips);
        sdkCard.addView(sdkStatus);
        content.addView(sdkCard);

        // 2. Java Toolchain & Desugaring
        content.addView(makeSectionLabelTop(activity, "JAVA TOOLCHAIN & DESUGARING", 14));
        LinearLayout javaCard = makeCard(activity);
        LinearLayout javaChips = new LinearLayout(activity);
        javaChips.setOrientation(LinearLayout.HORIZONTAL);

        Runnable[] rebuildJava = new Runnable[1];
        rebuildJava[0] = () -> {
            javaChips.removeAllViews();
            String currentJava = prefs.getString("java_ver_" + id, "17");
            for (int i = 0; i < JAVA_OPTIONS.length; i++) {
                String ver = JAVA_OPTIONS[i];
                boolean active = ver.equals(currentJava);
                TextView chip = makeChip(activity, "Java " + ver, active);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(activity, 34), 1f);
                if (i < JAVA_OPTIONS.length - 1) clp.setMarginEnd(dp(activity, 6));
                chip.setOnClickListener(v -> {
                    prefs.edit().putString("java_ver_" + id, ver).apply();
                    Toast.makeText(activity, "Toolchain: Java " + ver, Toast.LENGTH_SHORT).show();
                    rebuildJava[0].run();
                });
                javaChips.addView(chip, clp);
            }
        };
        rebuildJava[0].run();
        javaCard.addView(javaChips);

        LinearLayout desugarRow = new LinearLayout(activity);
        desugarRow.setOrientation(LinearLayout.HORIZONTAL);
        desugarRow.setGravity(Gravity.CENTER_VERTICAL);
        desugarRow.setPadding(0, dp(activity, 12), 0, 0);

        LinearLayout desugarText = new LinearLayout(activity);
        desugarText.setOrientation(LinearLayout.VERTICAL);
        TextView dTitle = new TextView(activity);
        dTitle.setText("Core Library Desugaring");
        dTitle.setTextColor(Color.parseColor("#E2E8F0"));
        dTitle.setTextSize(12.5f);
        dTitle.setTypeface(Typeface.DEFAULT_BOLD);
        TextView dSub = new TextView(activity);
        dSub.setText("Support java.time & Stream APIs on older Android");
        dSub.setTextColor(Color.parseColor("#94A3B8"));
        dSub.setTextSize(11f);
        desugarText.addView(dTitle);
        desugarText.addView(dSub);
        desugarRow.addView(desugarText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch desugarSwitch = new Switch(activity);
        desugarSwitch.setChecked(prefs.getBoolean("desugar_" + id, true));
        desugarSwitch.setOnCheckedChangeListener((btn, isChecked) ->
                prefs.edit().putBoolean("desugar_" + id, isChecked).apply());
        desugarRow.addView(desugarSwitch);
        javaCard.addView(desugarRow);
        content.addView(javaCard);

        // 3. Build Presets
        content.addView(makeSectionLabelTop(activity, "BUILD PROFILE PRESET", 14));
        LinearLayout cardContainer = new LinearLayout(activity);
        cardContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(cardContainer);

        Runnable[] rebuildCards = new Runnable[1];
        rebuildCards[0] = () -> {
            cardContainer.removeAllViews();
            String current = prefs.getString("profile_" + id, "FAST_DEV");
            addProfileCard(activity, cardContainer, "FAST_DEV", current,
                    "Fast Dev", "D8 • No ProGuard • Quick iteration", () -> {
                        prefs.edit().putString("profile_" + id, "FAST_DEV").apply();
                        rebuildCards[0].run();
                    });
            addProfileCard(activity, cardContainer, "DEBUG_LOGCAT", current,
                    "Debug + Logcat", "D8 • Logcat enabled • Full warnings", () -> {
                        prefs.edit().putString("profile_" + id, "DEBUG_LOGCAT").apply();
                        rebuildCards[0].run();
                    });
            addProfileCard(activity, cardContainer, "RELEASE_R8", current,
                    "Release / R8", "D8 • R8/ProGuard • Shrink resources • Logcat off", () -> {
                        prefs.edit().putString("profile_" + id, "RELEASE_R8").apply();
                        rebuildCards[0].run();
                    });
        };
        rebuildCards[0].run();

        // 4. Health Check
        content.addView(makeSectionLabelTop(activity, "PRE-BUILD HEALTH CHECK", 10));
        LinearLayout healthCard = makeCard(activity);

        File myscDir = new File(Environment.getExternalStorageDirectory(), ".sketchware/mysc/" + id);
        File manifestFile = new File(myscDir, "app/src/main/AndroidManifest.xml");
        File gradleFile = new File(myscDir, "app/build.gradle");
        File javaDir = new File(myscDir, "app/src/main/java");
        File resDir = new File(myscDir, "app/src/main/res");

        long freeBytes = getFreeStorageBytes();
        boolean storageOk = freeBytes > 500L * 1024L * 1024L;

        addCheckRow(activity, healthCard, "Workspace (mysc/" + id + ")", myscDir.exists(), myscDir.exists() ? "OK" : "Missing");
        addCheckRow(activity, healthCard, "AndroidManifest.xml", manifestFile.exists(), manifestFile.exists() ? "Found" : "Not generated");
        addCheckRow(activity, healthCard, "app/build.gradle", gradleFile.exists(), gradleFile.exists() ? "Found" : "Not generated");
        addCheckRow(activity, healthCard, "Java & Res Folders", javaDir.exists() && resDir.exists(), (javaDir.exists() && resDir.exists()) ? "OK" : "Incomplete");
        addCheckRow(activity, healthCard, "Free Storage", storageOk, formatSize(freeBytes) + (storageOk ? " (OK)" : " (Low)"));
        content.addView(healthCard);

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dialog.setContentView(root);
        applyFullScreen(dialog);
        dialog.show();
    }

    private static LinearLayout makeCard(Activity a) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(Color.parseColor("#181D27"), Color.parseColor("#2E394D"), dp(a, 1), dp(a, 12)));
        int p = dp(a, 14);
        card.setPadding(p, p, p, p);
        return card;
    }

    private static TextView makeChip(Activity a, String text, boolean active) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(Color.parseColor(active ? "#FFFFFF" : "#94A3B8"));
        tv.setBackground(roundRect(
                Color.parseColor(active ? "#2563EB" : "#0D1117"),
                Color.parseColor(active ? "#3B82F6" : "#2E394D"),
                dp(a, 1), dp(a, 8)));
        return tv;
    }

    private static void addProfileCard(Activity a, LinearLayout parent, String key, String activeKey,
                                       String title, String desc, Runnable onSelect) {
        boolean selected = key.equals(activeKey);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(
                Color.parseColor(selected ? "#1B2A4A" : "#181D27"),
                Color.parseColor(selected ? "#3B82F6" : "#2E394D"),
                dp(a, selected ? 2 : 1),
                dp(a, 12)));
        int p = dp(a, 14);
        card.setPadding(p, p, p, p);
        card.setOnClickListener(v -> onSelect.run());

        LinearLayout top = new LinearLayout(a);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextColor(Color.parseColor("#F3F6FA"));
        t.setTextSize(13.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new TextView(a);
        badge.setText(selected ? "ACTIVE" : "SELECT");
        badge.setTextColor(Color.parseColor(selected ? "#93C5FD" : "#64748B"));
        badge.setTextSize(10.5f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(badge);

        TextView d = new TextView(a);
        d.setText(desc);
        d.setTextColor(Color.parseColor("#94A3B8"));
        d.setTextSize(11.5f);
        d.setPadding(0, dp(a, 4), 0, 0);

        card.addView(top);
        card.addView(d);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(a, 8);
        parent.addView(card, lp);
    }

    private static void addCheckRow(Activity a, LinearLayout parent, String label, boolean ok, String status) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(a, 5), 0, dp(a, 5));

        TextView k = new TextView(a);
        k.setText(label);
        k.setTextColor(Color.parseColor("#CBD5E1"));
        k.setTextSize(12f);
        row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView v = new TextView(a);
        v.setText(status);
        v.setTextColor(Color.parseColor(ok ? "#86EFAC" : "#FCA5A5"));
        v.setTextSize(11.5f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(v);

        parent.addView(row);
    }

    private static TextView makeSectionLabel(Activity a, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#60A5FA"));
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.06f);
        tv.setPadding(dp(a, 2), 0, 0, dp(a, 8));
        return tv;
    }

    private static TextView makeSectionLabelTop(Activity a, String text, int topDp) {
        TextView tv = makeSectionLabel(a, text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(a, topDp);
        tv.setLayoutParams(lp);
        return tv;
    }

    private static long getFreeStorageBytes() {
        try {
            StatFs stat = new StatFs(Environment.getExternalStorageDirectory().getPath());
            return stat.getAvailableBytes();
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        if (bytes < 1024L * 1024L * 1024L) return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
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
