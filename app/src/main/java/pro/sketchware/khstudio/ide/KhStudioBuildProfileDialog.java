package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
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

import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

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
        boolean dark = KhStudioTheme.isDark(activity);

        int bg = KhStudioTheme.bg(activity);
        int surface = KhStudioTheme.surface(activity);
        int textPrimary = KhStudioTheme.textPrimary(activity);
        int textSecondary = KhStudioTheme.textSecondary(activity);
        int accent = KhStudioTheme.accent(activity);
        int warnText = dark ? Color.parseColor("#FBBF24") : Color.parseColor("#B45309");

        int dialogTheme = dark
                ? android.R.style.Theme_Black_NoTitleBar
                : android.R.style.Theme_Light_NoTitleBar;
        Dialog dialog = new Dialog(activity, dialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);

        // Toolbar
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(surface);
        int tbPadStart = dp(activity, 8);
        int tbPadV = dp(activity, 10);
        int tbPadEnd = dp(activity, 14);
        toolbar.setPadding(tbPadStart, tbPadV, tbPadEnd, tbPadV);

        TextView btnBack = new TextView(activity);
        btnBack.setText("←");
        btnBack.setTextColor(textPrimary);
        btnBack.setTextSize(20f);
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setBackground(KhStudioTheme.rippleRect(activity, Color.TRANSPARENT, 0, 0, dp(activity, 20)));
        btnBack.setClickable(true);
        btnBack.setFocusable(true);
        btnBack.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(activity, 40), dp(activity, 40));
        backLp.setMarginEnd(dp(activity, 6));
        toolbar.addView(btnBack, backLp);

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        title.setText("Build Settings & Health");
        title.setTextColor(textPrimary);
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Project ID: " + id + "  •  SDK • Toolchain • Presets");
        subtitle.setTextColor(textSecondary);
        subtitle.setTextSize(11f);
        subtitle.setPadding(0, dp(activity, 1), 0, 0);
        titleBox.addView(title);
        titleBox.addView(subtitle);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(toolbar);
        root.addView(KhStudioTheme.divider(activity));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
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
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(activity, 36), 1f);
                if (api != 37) clp.setMarginEnd(dp(activity, 6));
                chip.setOnClickListener(v -> {
                    prefs.edit().putInt("target_sdk_" + id, api).apply();
                    rebuildSdk[0].run();
                });
                sdkChips.addView(chip, clp);
            }
            if (currentSdk >= 36) {
                if (currentSdk == 37) {
                    sdkStatus.setText("✓ Play Store ready (Android 17 / API 37 • exceeds API 36 requirement)");
                } else {
                    sdkStatus.setText("✓ Play Store ready (meets Android 16 / API 36 requirement)");
                }
                sdkStatus.setTextColor(KhStudioTheme.greenText(activity));
            } else {
                sdkStatus.setText("⚠ API " + currentSdk + " is below Play Store target API 36 requirement");
                sdkStatus.setTextColor(warnText);
            }
        };
        rebuildSdk[0].run();
        sdkCard.addView(sdkChips);
        sdkCard.addView(sdkStatus);
        content.addView(sdkCard);

        // 2. Java Toolchain & Desugaring
        content.addView(makeSectionLabelTop(activity, "JAVA TOOLCHAIN & DESUGARING", 16));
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
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(activity, 36), 1f);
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

        LinearLayout.LayoutParams jDivLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 1));
        jDivLp.topMargin = dp(activity, 14);
        jDivLp.bottomMargin = dp(activity, 12);
        View jDiv = new View(activity);
        jDiv.setBackgroundColor(KhStudioTheme.border(activity));
        javaCard.addView(jDiv, jDivLp);

        LinearLayout desugarRow = new LinearLayout(activity);
        desugarRow.setOrientation(LinearLayout.HORIZONTAL);
        desugarRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout desugarText = new LinearLayout(activity);
        desugarText.setOrientation(LinearLayout.VERTICAL);
        TextView dTitle = new TextView(activity);
        dTitle.setText("Core Library Desugaring");
        dTitle.setTextColor(textPrimary);
        dTitle.setTextSize(13f);
        dTitle.setTypeface(Typeface.DEFAULT_BOLD);
        TextView dSub = new TextView(activity);
        dSub.setText("Support java.time & Stream APIs on older Android");
        dSub.setTextColor(textSecondary);
        dSub.setTextSize(11f);
        dSub.setPadding(0, dp(activity, 2), 0, 0);
        desugarText.addView(dTitle);
        desugarText.addView(dSub);
        desugarRow.addView(desugarText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch desugarSwitch = new Switch(activity);
        desugarSwitch.setChecked(prefs.getBoolean("desugar_" + id, true));
        tintSwitch(activity, desugarSwitch, accent);
        desugarSwitch.setOnCheckedChangeListener((btn, isChecked) ->
                prefs.edit().putBoolean("desugar_" + id, isChecked).apply());
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.setMarginStart(dp(activity, 10));
        desugarRow.addView(desugarSwitch, swLp);
        javaCard.addView(desugarRow);
        content.addView(javaCard);

        // 3. Build Presets
        content.addView(makeSectionLabelTop(activity, "BUILD PROFILE PRESET", 16));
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

        File myscDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/mysc/" + id);
        File manifestFile = new File(myscDir, "app/src/main/AndroidManifest.xml");
        File gradleFile = new File(myscDir, "app/build.gradle");
        File javaDir = new File(myscDir, "app/src/main/java");
        File resDir = new File(myscDir, "app/src/main/res");

        long freeBytes = getFreeStorageBytes();
        boolean storageOk = freeBytes > 500L * 1024L * 1024L;

        addCheckRow(activity, healthCard, "Workspace (mysc/" + id + ")", myscDir.exists(), myscDir.exists() ? "OK" : "Missing", false);
        addCheckRow(activity, healthCard, "AndroidManifest.xml", manifestFile.exists(), manifestFile.exists() ? "Found" : "Not generated", true);
        addCheckRow(activity, healthCard, "app/build.gradle", gradleFile.exists(), gradleFile.exists() ? "Found" : "Not generated", true);
        addCheckRow(activity, healthCard, "Java & Res Folders", javaDir.exists() && resDir.exists(), (javaDir.exists() && resDir.exists()) ? "OK" : "Incomplete", true);
        addCheckRow(activity, healthCard, "Free Storage", storageOk, formatSize(freeBytes) + (storageOk ? " (OK)" : " (Low)"), true);
        content.addView(healthCard);

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets status = insets.getInsets(WindowInsetsCompat.Type.statusBars());
            Insets nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            toolbar.setPadding(tbPadStart, tbPadV + status.top, tbPadEnd, tbPadV);
            content.setPadding(pad, pad, pad, pad + nav.bottom);
            return insets;
        });

        dialog.setContentView(root);
        applyFullScreen(dialog, activity);
        dialog.show();
    }

    private static LinearLayout makeCard(Activity a) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(a),
                KhStudioTheme.border(a),
                dp(a, 1),
                dp(a, 16)));
        int p = dp(a, 16);
        card.setPadding(p, p, p, p);
        return card;
    }

    private static TextView makeChip(Activity a, String text, boolean active) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setTextColor(active ? Color.WHITE : KhStudioTheme.textSecondary(a));
        tv.setBackground(KhStudioTheme.rippleRect(
                a,
                active ? KhStudioTheme.accent(a) : KhStudioTheme.surfaceAlt(a),
                active ? KhStudioTheme.accent(a) : KhStudioTheme.border(a),
                dp(a, 1),
                dp(a, 10)));
        return tv;
    }

    private static void addProfileCard(Activity a, LinearLayout parent, String key, String activeKey,
                                       String title, String desc, Runnable onSelect) {
        boolean selected = key.equals(activeKey);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setFocusable(true);
        card.setBackground(KhStudioTheme.rippleRect(
                a,
                selected ? KhStudioTheme.blueBg(a) : KhStudioTheme.surface(a),
                selected ? KhStudioTheme.accent(a) : KhStudioTheme.border(a),
                dp(a, selected ? 2 : 1),
                dp(a, 14)));
        int p = dp(a, 14);
        card.setPadding(p, p, p, p);
        card.setOnClickListener(v -> onSelect.run());

        LinearLayout top = new LinearLayout(a);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextColor(KhStudioTheme.textPrimary(a));
        t.setTextSize(13.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new TextView(a);
        badge.setText(selected ? "ACTIVE" : "SELECT");
        badge.setTextSize(10f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setLetterSpacing(0.04f);
        if (selected) {
            badge.setTextColor(KhStudioTheme.blueText(a));
            badge.setPadding(dp(a, 8), dp(a, 3), dp(a, 8), dp(a, 3));
            badge.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.surface(a),
                    KhStudioTheme.blueBorder(a),
                    dp(a, 1),
                    dp(a, 10)));
        } else {
            badge.setTextColor(KhStudioTheme.textMuted(a));
            badge.setPadding(dp(a, 4), dp(a, 3), dp(a, 2), dp(a, 3));
        }
        top.addView(badge);

        TextView d = new TextView(a);
        d.setText(desc);
        d.setTextColor(KhStudioTheme.textSecondary(a));
        d.setTextSize(11.5f);
        d.setPadding(0, dp(a, 4), 0, 0);

        card.addView(top);
        card.addView(d);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(a, 8);
        parent.addView(card, lp);
    }

    private static void addCheckRow(Activity a, LinearLayout parent, String label, boolean ok, String status, boolean showDivider) {
        if (showDivider) {
            View div = KhStudioTheme.divider(a);
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1));
            divLp.topMargin = dp(a, 4);
            divLp.bottomMargin = dp(a, 4);
            parent.addView(div, divLp);
        }

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(a, 5), 0, dp(a, 5));

        TextView k = new TextView(a);
        k.setText(label);
        k.setTextColor(KhStudioTheme.textPrimary(a));
        k.setTextSize(12.5f);
        row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView v = new TextView(a);
        v.setText(status);
        v.setTextColor(ok ? KhStudioTheme.greenText(a) : KhStudioTheme.redText(a));
        v.setTextSize(11.5f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.setMarginStart(dp(a, 8));
        row.addView(v, vLp);

        parent.addView(row);
    }

    private static void tintSwitch(Activity a, Switch sw, int accent) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        int[] thumbColors = new int[]{accent, KhStudioTheme.surface(a)};
        int trackOff = KhStudioTheme.borderStrong(a);
        int trackOn = Color.argb(110, Color.red(accent), Color.green(accent), Color.blue(accent));
        int[] trackColors = new int[]{trackOn, trackOff};

        Drawable thumb = sw.getThumbDrawable();
        if (thumb != null) {
            Drawable wrapped = DrawableCompat.wrap(thumb.mutate());
            DrawableCompat.setTintList(wrapped, new ColorStateList(states, thumbColors));
            sw.setThumbDrawable(wrapped);
        }
        Drawable track = sw.getTrackDrawable();
        if (track != null) {
            Drawable wrapped = DrawableCompat.wrap(track.mutate());
            DrawableCompat.setTintList(wrapped, new ColorStateList(states, trackColors));
            sw.setTrackDrawable(wrapped);
        }
    }

    private static TextView makeSectionLabel(Activity a, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(KhStudioTheme.accent(a));
        tv.setTextSize(11f);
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

    private static void applyFullScreen(Dialog dialog, Activity activity) {
        Window w = dialog.getWindow();
        if (w == null) return;
        WindowCompat.setDecorFitsSystemWindows(w, false);
        w.setBackgroundDrawable(new ColorDrawable(KhStudioTheme.bg(activity)));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        KhStudioTheme.applySystemBars(w, activity);
    }

    private static int dp(Activity activity, int value) {
        return KhStudioTheme.dp(activity, value);
    }
}
