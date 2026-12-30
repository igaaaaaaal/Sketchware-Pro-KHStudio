package pro.sketchware.khstudio.ide;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.besome.sketch.projects.MyProjectSettingActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class KhStudioNewProjectHelper {

    public static final String PREF_NAME = "khstudio_project_templates";
    public static final String[] TEMPLATES = {"Empty", "Bottom Nav", "Login", "WebView", "Dashboard"};
    public static final String[] DEVICE_FRAMES = {"Clean", "Punch-Hole", "Dynamic Island", "Bezel Dark"};

    private final MyProjectSettingActivity activity;
    private final float d;
    private boolean userEditedPkg = false;
    private boolean userEditedProj = false;
    private boolean isAutoFilling = false;
    private String selectedTemplate = TEMPLATES[0];
    private String selectedFrame = DEVICE_FRAMES[0];
    private String currentScId = "default";

    // Emulator Views
    private FrameLayout phoneOuter;
    private View earpieceView;
    private View volBtnView;
    private View powerBtnView;
    private FrameLayout phoneFrame;
    private View notchView;
    private View notchLensView;
    private View statusBarView;
    private TextView statusTimeView;
    private final List<View> statusIcons = new ArrayList<>();
    private View batteryBodyView;
    private View batteryFillView;
    private View batteryCapView;
    private View toolbarView;
    private TextView toolbarTitleView;
    private final List<View> toolbarIcons = new ArrayList<>();
    private LinearLayout templateContainer;
    private LinearLayout bottomNavBar;
    private View fabView;
    private View fabPlusH;
    private View fabPlusV;

    // Header / Live Hex Badges
    private TextView previewSubView;
    private TextView frameBadgeView;
    private View dotPrimary;
    private View dotPrimaryDark;
    private View dotAccent;
    private TextView hexPrimaryView;
    private TextView hexDarkView;
    private TextView hexAccentView;

    // Dynamic accent views inside current template
    private final List<View> templateAccentViews = new ArrayList<>();
    private final List<View> templatePrimaryViews = new ArrayList<>();

    private TextView[] templateChips;
    private TextView[] frameChips;

    public KhStudioNewProjectHelper(MyProjectSettingActivity activity) {
        this.activity = activity;
        this.d = activity.getResources().getDisplayMetrics().density;
    }

    public void attach(boolean isUpdatingExisting, String scId) {
        this.currentScId = (scId == null || scId.trim().isEmpty()) ? "default" : scId.trim();
        this.selectedFrame = getDeviceFrame(activity, this.currentScId);

        KhStudioTheme.applySystemBars(activity.getWindow(), activity);

        ViewGroup formRoot = findScrollableLinearRoot(activity.binding.getRoot());
        if (formRoot != null) {
            int insertIdx = Math.min(4, formRoot.getChildCount());
            // 1. Live Emulator Preview tampil di New Project & Project Settings
            View previewCard = buildLivePreviewCard(activity);
            formRoot.addView(previewCard, insertIdx);

            // 2. Device Frame Picker (2x2 Grid, tidak terpotong)
            View frameCard = buildDeviceFramePicker(activity);
            formRoot.addView(frameCard, insertIdx + 1);

            // 3. Starter Template Picker hanya untuk New Project
            if (!isUpdatingExisting) {
                View templateCard = buildTemplatePicker(activity);
                formRoot.addView(templateCard, insertIdx + 2);
            }
        }

        if (!isUpdatingExisting) {
            setupAutoFill();
        } else {
            attachTitleMirrorOnly();
        }

        rebuildTemplatePreview();
        applyPreviewFrameStyle();
        updatePreviewColors();
    }

    public static String getDeviceFrame(Context ctx, String scId) {
        String key = (scId == null || scId.trim().isEmpty()) ? "default" : scId.trim();
        SharedPreferences prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getString("frame:" + key, DEVICE_FRAMES[0]);
    }

    public static void saveDeviceFrame(Context ctx, String scId, String frame) {
        String key = (scId == null || scId.trim().isEmpty()) ? "default" : scId.trim();
        SharedPreferences prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString("frame:" + key, frame).apply();
    }

    public static void applyCanvasFrame(FrameLayout shape, LinearLayout canvas, Context ctx, String scId, float dip) {
        String frame = getDeviceFrame(ctx, scId);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.TRANSPARENT);

        if ("Bezel Dark".equals(frame)) {
            gd.setCornerRadius(dip * 18f);
            gd.setStroke(Math.max(2, (int) (dip * 4f)), 0xFF1E293B);
        } else if ("Punch-Hole".equals(frame) || "Dynamic Island".equals(frame)) {
            gd.setCornerRadius(dip * 16f);
            gd.setStroke(Math.max(1, (int) (dip * 2f)), 0xFF334155);
        } else {
            gd.setStroke(Math.max(1, (int) (dip * 1.5f)), 0x44777777);
        }
        canvas.setElevation(0f);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            shape.setForeground(gd);
        }

        if ("Punch-Hole".equals(frame) || "Dynamic Island".equals(frame)) {
            View cutout = new View(ctx);
            cutout.setClickable(false);
            cutout.setFocusable(false);
            GradientDrawable cd = new GradientDrawable();
            cd.setColor(0xFF0F172A);
            FrameLayout.LayoutParams lp;
            if ("Punch-Hole".equals(frame)) {
                cd.setCornerRadius(dip * 8f);
                lp = new FrameLayout.LayoutParams((int) (dip * 10f), (int) (dip * 10f));
                lp.topMargin = (int) (dip * 5f);
            } else {
                cd.setCornerRadius(dip * 10f);
                lp = new FrameLayout.LayoutParams((int) (dip * 48f), (int) (dip * 12f));
                lp.topMargin = (int) (dip * 5f);
            }
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            cutout.setBackground(cd);
            cutout.setElevation(dip * 10f);
            shape.addView(cutout, lp);
        }
    }

    private void attachTitleMirrorOnly() {
        EditText etApp = activity.binding.etAppName;
        if (etApp.getText() != null && etApp.getText().length() > 0 && toolbarTitleView != null) {
            toolbarTitleView.setText(etApp.getText().toString().trim());
        }
        etApp.addTextChangedListener(new SimpleWatcher(() -> {
            if (toolbarTitleView != null) {
                String raw = etApp.getText() == null ? "" : etApp.getText().toString().trim();
                toolbarTitleView.setText(raw.isEmpty() ? "My App" : raw);
            }
        }));
    }

    private void setupAutoFill() {
        EditText etApp = activity.binding.etAppName;
        EditText etPkg = activity.binding.etPackageName;
        EditText etProj = activity.binding.etProjectName;

        etPkg.addTextChangedListener(new SimpleWatcher(() -> {
            if (!isAutoFilling) userEditedPkg = true;
        }));
        etProj.addTextChangedListener(new SimpleWatcher(() -> {
            if (!isAutoFilling) userEditedProj = true;
        }));

        etApp.addTextChangedListener(new SimpleWatcher(() -> {
            String raw = etApp.getText() == null ? "" : etApp.getText().toString().trim();
            if (toolbarTitleView != null) {
                toolbarTitleView.setText(raw.isEmpty() ? "My App" : raw);
            }
            if (raw.isEmpty()) return;

            String pascal = toPascalCase(raw);
            String slug = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "").trim();
            if (slug.isEmpty()) slug = "newproject";
            if (Character.isDigit(slug.charAt(0))) slug = "app" + slug;

            isAutoFilling = true;
            try {
                if (!userEditedProj && !pascal.isEmpty()) {
                    etProj.setText(pascal);
                }
                if (!userEditedPkg) {
                    etPkg.setText("com.my." + slug);
                }
            } finally {
                isAutoFilling = false;
            }
        }));
    }

    public void updatePreviewColors() {
        try {
            int accent = extractColor(0, 0xFF0084C2);
            int primary = extractColor(1, 0xFF0084C2);
            int primaryDark = extractColor(2, 0xFF006EA3);

            int onPrimaryDark = isColorDark(primaryDark) ? Color.WHITE : 0xFF0F172A;
            int onPrimary = isColorDark(primary) ? Color.WHITE : 0xFF0F172A;
            int onAccent = isColorDark(accent) ? Color.WHITE : 0xFF0F172A;

            if (statusBarView != null) statusBarView.setBackgroundColor(primaryDark);
            if (statusTimeView != null) statusTimeView.setTextColor(onPrimaryDark);
            for (View v : statusIcons) {
                v.setBackground(roundRect(onPrimaryDark, 1f * d, 0, 0));
            }
            if (batteryBodyView != null) {
                batteryBodyView.setBackground(roundRect(Color.TRANSPARENT, 2f * d, onPrimaryDark, 1f * d));
            }
            if (batteryFillView != null) {
                batteryFillView.setBackground(roundRect(onPrimaryDark, 1f * d, 0, 0));
            }
            if (batteryCapView != null) {
                batteryCapView.setBackground(roundRect(onPrimaryDark, 1f * d, 0, 0));
            }

            if (toolbarView != null) toolbarView.setBackgroundColor(primary);
            if (toolbarTitleView != null) toolbarTitleView.setTextColor(onPrimary);
            for (View v : toolbarIcons) {
                v.setBackground(roundRect(onPrimary, 1.5f * d, 0, 0));
            }

            if (fabView != null) fabView.setBackground(roundRect(accent, 9f * d, 0, 0));
            if (fabPlusH != null) fabPlusH.setBackground(roundRect(onAccent, 1f * d, 0, 0));
            if (fabPlusV != null) fabPlusV.setBackground(roundRect(onAccent, 1f * d, 0, 0));

            for (View v : templateAccentViews) {
                Object tag = v.getTag();
                float rad = tag instanceof Float ? (Float) tag : 6f * d;
                v.setBackground(roundRect(accent, rad, 0, 0));
            }
            for (View v : templatePrimaryViews) {
                Object tag = v.getTag();
                float rad = tag instanceof Float ? (Float) tag : 6f * d;
                v.setBackground(roundRect(primary, rad, 0, 0));
            }

            updateHexChip(dotPrimary, hexPrimaryView, primary, "PRI");
            updateHexChip(dotPrimaryDark, hexDarkView, primaryDark, "DRK");
            updateHexChip(dotAccent, hexAccentView, accent, "ACC");
        } catch (Throwable ignored) {
        }
    }

    private void updateHexChip(View dot, TextView tv, int color, String label) {
        if (dot != null) {
            dot.setBackground(roundRect(color, 5f * d, 0x33000000, 1f));
        }
        if (tv != null) {
            tv.setText(label + " " + String.format(Locale.ROOT, "#%06X", (0xFFFFFF & color)));
        }
    }

    public String getSelectedTemplate() {
        return selectedTemplate;
    }

    public void saveTemplateFor(String scId) {
        if (scId == null || scId.trim().isEmpty()) return;
        SharedPreferences prefs = activity.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit()
                .putString("template:" + scId, selectedTemplate)
                .putString("frame:" + scId, selectedFrame)
                .apply();
    }

    private void applyPreviewFrameStyle() {
        if (phoneOuter == null || phoneFrame == null || notchView == null) return;

        boolean darkTheme = KhStudioTheme.isDark(activity);
        int sideBtnColor = 0xFF334155;
        float innerRadius;

        if ("Bezel Dark".equals(selectedFrame)) {
            phoneOuter.setPadding(dp(8), dp(12), dp(8), dp(10));
            phoneOuter.setBackground(roundRect(0xFF0F172A, 28f * d, 0xFF475569, 1.5f * d));
            innerRadius = 18f * d;
            if (earpieceView != null) earpieceView.setVisibility(View.VISIBLE);
            notchView.setVisibility(View.GONE);
            sideBtnColor = 0xFF475569;
        } else if ("Punch-Hole".equals(selectedFrame)) {
            phoneOuter.setPadding(dp(5), dp(5), dp(5), dp(5));
            phoneOuter.setBackground(roundRect(0xFF111827, 26f * d, 0xFF3B4C66, 1.5f * d));
            innerRadius = 21f * d;
            if (earpieceView != null) earpieceView.setVisibility(View.GONE);

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(9), dp(9));
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = dp(5);
            notchView.setLayoutParams(lp);
            notchView.setBackground(roundRect(0xFF020617, 5f * d, 0xFF1E293B, 1f));
            if (notchLensView != null) {
                FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(dp(3), dp(3));
                llp.gravity = Gravity.CENTER;
                notchLensView.setLayoutParams(llp);
                notchLensView.setBackground(roundRect(0xFF334155, 2f * d, 0, 0));
                notchLensView.setVisibility(View.VISIBLE);
            }
            notchView.setVisibility(View.VISIBLE);
            sideBtnColor = 0xFF3B4C66;
        } else if ("Dynamic Island".equals(selectedFrame)) {
            phoneOuter.setPadding(dp(5), dp(5), dp(5), dp(5));
            phoneOuter.setBackground(roundRect(0xFF111827, 26f * d, 0xFF3B4C66, 1.5f * d));
            innerRadius = 21f * d;
            if (earpieceView != null) earpieceView.setVisibility(View.GONE);

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(44), dp(11));
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = dp(4);
            notchView.setLayoutParams(lp);
            notchView.setBackground(roundRect(0xFF020617, 6f * d, 0xFF1E293B, 1f));
            if (notchLensView != null) {
                FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(dp(5), dp(5));
                llp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
                llp.rightMargin = dp(4);
                notchLensView.setLayoutParams(llp);
                notchLensView.setBackground(roundRect(0xFF1E293B, 3f * d, 0xFF475569, 1f));
                notchLensView.setVisibility(View.VISIBLE);
            }
            notchView.setVisibility(View.VISIBLE);
            sideBtnColor = 0xFF3B4C66;
        } else {
            // Clean
            phoneOuter.setPadding(dp(3), dp(3), dp(3), dp(3));
            int outerBg = darkTheme ? 0xFF1E293B : 0xFFE2E8F0;
            int outerStroke = darkTheme ? 0xFF475569 : 0xFF94A3B8;
            phoneOuter.setBackground(roundRect(outerBg, 22f * d, outerStroke, 1.5f * d));
            innerRadius = 19f * d;
            if (earpieceView != null) earpieceView.setVisibility(View.GONE);
            notchView.setVisibility(View.GONE);
            sideBtnColor = outerStroke;
        }

        phoneFrame.setBackground(roundRect(0xFFF3F6FA, innerRadius, 0, 0));
        setRoundedClip(phoneFrame, innerRadius);

        if (volBtnView != null) volBtnView.setBackground(roundRect(sideBtnColor, 2f * d, 0, 0));
        if (powerBtnView != null) powerBtnView.setBackground(roundRect(sideBtnColor, 2f * d, 0, 0));

        if (frameBadgeView != null) frameBadgeView.setText(selectedFrame);
        if (previewSubView != null) {
            previewSubView.setText("Portrait Emulator  •  " + selectedTemplate);
        }
    }

    private void rebuildTemplatePreview() {
        if (templateContainer == null) return;
        templateContainer.removeAllViews();
        templateAccentViews.clear();
        templatePrimaryViews.clear();

        if (bottomNavBar != null) {
            bottomNavBar.setVisibility("Bottom Nav".equals(selectedTemplate) ? View.VISIBLE : View.GONE);
        }
        if (fabView != null) {
            boolean showFab = !"Login".equals(selectedTemplate) && !"WebView".equals(selectedTemplate);
            fabView.setVisibility(showFab ? View.VISIBLE : View.GONE);
        }

        if ("Login".equals(selectedTemplate)) {
            templateContainer.setGravity(Gravity.CENTER_HORIZONTAL);
            View logo = new View(activity);
            logo.setTag(18f * d);
            LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(36), dp(36));
            logoLp.topMargin = dp(22);
            logoLp.bottomMargin = dp(10);
            templatePrimaryViews.add(logo);
            templateContainer.addView(logo, logoLp);

            View titleSk = makeBar(0xFF94A3B8, 68, 7);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(dp(68), dp(7));
            tLp.bottomMargin = dp(14);
            templateContainer.addView(titleSk, tLp);

            templateContainer.addView(makeMockInput(activity));
            LinearLayout.LayoutParams in2Lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(24));
            in2Lp.topMargin = dp(7);
            templateContainer.addView(makeMockInput(activity), in2Lp);

            View btnSignIn = new View(activity);
            btnSignIn.setTag(7f * d);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(26));
            bLp.topMargin = dp(12);
            templateAccentViews.add(btnSignIn);
            templateContainer.addView(btnSignIn, bLp);

            View link = makeBar(0xFFCBD5E1, 56, 5);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(dp(56), dp(5));
            lLp.topMargin = dp(10);
            templateContainer.addView(link, lLp);
        } else if ("Dashboard".equals(selectedTemplate)) {
            templateContainer.setGravity(Gravity.TOP);
            LinearLayout statsRow = new LinearLayout(activity);
            statsRow.setOrientation(LinearLayout.HORIZONTAL);
            statsRow.addView(makeMiniStatCard(true), weightLp(dp(6)));
            statsRow.addView(makeMiniStatCard(false), weightLp(0));
            templateContainer.addView(statsRow, fullLp(0, 0));

            templateContainer.addView(makeHeroCard(), fullLp(8, 0));
            templateContainer.addView(makeListRowCard(true), fullLp(7, 0));
            templateContainer.addView(makeListRowCard(false), fullLp(6, 0));
        } else if ("WebView".equals(selectedTemplate)) {
            templateContainer.setGravity(Gravity.TOP);
            LinearLayout urlBar = new LinearLayout(activity);
            urlBar.setOrientation(LinearLayout.HORIZONTAL);
            urlBar.setGravity(Gravity.CENTER_VERTICAL);
            urlBar.setPadding(dp(7), dp(5), dp(7), dp(5));
            urlBar.setBackground(roundRect(Color.WHITE, 10f * d, 0xFFE2E8F0, 1f));
            View lockDot = new View(activity);
            lockDot.setTag(3f * d);
            templatePrimaryViews.add(lockDot);
            urlBar.addView(lockDot, new LinearLayout.LayoutParams(dp(6), dp(6)));
            View urlLine = makeBar(0xFFCBD5E1, 78, 5);
            LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(dp(78), dp(5));
            uLp.leftMargin = dp(5);
            urlBar.addView(urlLine, uLp);
            templateContainer.addView(urlBar, fullLp(0, 0));

            View progress = new View(activity);
            progress.setTag(1f * d);
            templateAccentViews.add(progress);
            templateContainer.addView(progress, new LinearLayout.LayoutParams(dp(96), dp(2)));

            View heroBanner = new View(activity);
            heroBanner.setBackground(roundRect(0xFFE2E8F0, 8f * d, 0, 0));
            templateContainer.addView(heroBanner, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
            ((LinearLayout.LayoutParams) heroBanner.getLayoutParams()).topMargin = dp(8);

            templateContainer.addView(makeListRowCard(false), fullLp(8, 0));
            templateContainer.addView(makeListRowCard(false), fullLp(6, 0));
        } else {
            // Empty & Bottom Nav
            templateContainer.setGravity(Gravity.TOP);
            templateContainer.addView(makeHeroCard(), fullLp(0, 0));
            templateContainer.addView(makeListRowCard(true), fullLp(8, 0));
            templateContainer.addView(makeListRowCard(false), fullLp(6, 0));
            templateContainer.addView(makeListRowCard(false), fullLp(6, 0));
        }

        if (previewSubView != null) {
            previewSubView.setText("Portrait Emulator  •  " + selectedTemplate);
        }
    }

    private LinearLayout makeHeroCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(9), dp(9), dp(9), dp(9));
        card.setBackground(roundRect(Color.WHITE, 10f * d, 0xFFE2E8F0, 1f));

        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        View strip = new View(activity);
        strip.setTag(2f * d);
        templateAccentViews.add(strip);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(dp(3.5f), dp(22));
        sLp.rightMargin = dp(7);
        top.addView(strip, sLp);

        LinearLayout lines = new LinearLayout(activity);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.addView(makeBar(0xFF94A3B8, 76, 6));
        View sub = makeBar(0xFFCBD5E1, 52, 5);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(dp(52), dp(5));
        subLp.topMargin = dp(4);
        lines.addView(sub, subLp);
        top.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        card.addView(top);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = dp(8);
        btnRow.setLayoutParams(brLp);

        View ghostBtn = new View(activity);
        ghostBtn.setBackground(roundRect(0xFFF1F5F9, 6f * d, 0xFFE2E8F0, 1f));
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(dp(34), dp(15));
        gLp.rightMargin = dp(6);
        btnRow.addView(ghostBtn, gLp);

        View accentBtn = new View(activity);
        accentBtn.setTag(6f * d);
        templateAccentViews.add(accentBtn);
        btnRow.addView(accentBtn, new LinearLayout.LayoutParams(dp(42), dp(15)));

        card.addView(btnRow);
        return card;
    }

    private LinearLayout makeListRowCard(boolean accentAvatar) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(7), dp(8), dp(7));
        row.setBackground(roundRect(Color.WHITE, 9f * d, 0xFFE2E8F0, 1f));

        View avatar = new View(activity);
        if (accentAvatar) {
            avatar.setTag(6f * d);
            templatePrimaryViews.add(avatar);
        } else {
            avatar.setBackground(roundRect(0xFFE2E8F0, 6f * d, 0, 0));
        }
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        avLp.rightMargin = dp(7);
        row.addView(avatar, avLp);

        LinearLayout lines = new LinearLayout(activity);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.addView(makeBar(0xFF94A3B8, 66, 5));
        View l2 = makeBar(0xFFCBD5E1, 46, 4);
        LinearLayout.LayoutParams l2Lp = new LinearLayout.LayoutParams(dp(46), dp(4));
        l2Lp.topMargin = dp(4);
        lines.addView(l2, l2Lp);
        row.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private LinearLayout makeMiniStatCard(boolean isPrimary) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(8), dp(7), dp(8), dp(7));
        card.setBackground(roundRect(Color.WHITE, 9f * d, 0xFFE2E8F0, 1f));

        View dot = new View(activity);
        dot.setTag(3f * d);
        if (isPrimary) templatePrimaryViews.add(dot);
        else templateAccentViews.add(dot);
        card.addView(dot, new LinearLayout.LayoutParams(dp(14), dp(4)));

        View val = makeBar(0xFF475569, 34, 8);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(dp(34), dp(8));
        vLp.topMargin = dp(6);
        card.addView(val, vLp);

        View sub = makeBar(0xFFCBD5E1, 44, 4);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(dp(44), dp(4));
        sLp.topMargin = dp(4);
        card.addView(sub, sLp);
        return card;
    }

    private LinearLayout makeMockInput(Context ctx) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(8), 0, dp(8), 0);
        box.setBackground(roundRect(Color.WHITE, 6f * d, 0xFFCBD5E1, 1f));
        box.addView(makeBar(0xFFCBD5E1, 56, 5));
        return box;
    }

    private View makeBar(int color, int wDp, int hDp) {
        View v = new View(activity);
        v.setBackground(roundRect(color, Math.max(2f, hDp * 0.5f) * d, 0, 0));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(wDp), dp(hDp)));
        return v;
    }

    private View buildLivePreviewCard(Context ctx) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(12), dp(14), dp(12));
        wrap.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(1),
                dp(16)));

        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapLp.topMargin = dp(12);
        wrap.setLayoutParams(wrapLp);

        // Header Row
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(10));

        LinearLayout titleCol = new LinearLayout(ctx);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView label = new TextView(ctx);
        label.setText("Live Theme Preview");
        label.setTextColor(KhStudioTheme.textPrimary(activity));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(label);

        previewSubView = new TextView(ctx);
        previewSubView.setText("Portrait Emulator  •  " + selectedTemplate);
        previewSubView.setTextColor(KhStudioTheme.textSecondary(activity));
        previewSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        titleCol.addView(previewSubView);

        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        frameBadgeView = new TextView(ctx);
        frameBadgeView.setText(selectedFrame);
        frameBadgeView.setTextColor(KhStudioTheme.blueText(activity));
        frameBadgeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        frameBadgeView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        frameBadgeView.setPadding(dp(8), dp(3), dp(8), dp(3));
        frameBadgeView.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.blueBg(activity),
                KhStudioTheme.blueBorder(activity),
                dp(1),
                dp(10)));
        header.addView(frameBadgeView);
        wrap.addView(header);

        // Emulator Stage Backdrop
        LinearLayout stage = new LinearLayout(ctx);
        stage.setOrientation(LinearLayout.VERTICAL);
        stage.setGravity(Gravity.CENTER_HORIZONTAL);
        stage.setPadding(dp(12), dp(14), dp(12), dp(12));
        stage.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.bg(activity),
                KhStudioTheme.border(activity),
                dp(1),
                dp(12)));

        // Phone + Side Hardware Buttons Wrapper
        FrameLayout emulatorWrap = new FrameLayout(ctx);

        // Volume & Power Buttons (right side edge)
        volBtnView = new View(ctx);
        FrameLayout.LayoutParams volLp = new FrameLayout.LayoutParams(dp(3), dp(38));
        volLp.gravity = Gravity.END | Gravity.TOP;
        volLp.topMargin = dp(66);
        emulatorWrap.addView(volBtnView, volLp);

        powerBtnView = new View(ctx);
        FrameLayout.LayoutParams powLp = new FrameLayout.LayoutParams(dp(3), dp(22));
        powLp.gravity = Gravity.END | Gravity.TOP;
        powLp.topMargin = dp(116);
        emulatorWrap.addView(powerBtnView, powLp);

        // Outer Chassis
        phoneOuter = new FrameLayout(ctx);
        FrameLayout.LayoutParams outerLp = new FrameLayout.LayoutParams(dp(174), dp(308));
        outerLp.rightMargin = dp(3);
        emulatorWrap.addView(phoneOuter, outerLp);

        // Bezel Earpiece Speaker (only Bezel Dark)
        earpieceView = new View(ctx);
        earpieceView.setBackground(roundRect(0xFF334155, 2f * d, 0, 0));
        earpieceView.setVisibility(View.GONE);
        FrameLayout.LayoutParams epLp = new FrameLayout.LayoutParams(dp(30), dp(3));
        epLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        epLp.topMargin = dp(5);
        phoneOuter.addView(earpieceView, epLp);

        // Inner Clipped Screen
        phoneFrame = new FrameLayout(ctx);
        phoneOuter.addView(phoneFrame, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout screen = new LinearLayout(ctx);
        screen.setOrientation(LinearLayout.VERTICAL);
        phoneFrame.addView(screen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 1) Status Bar
        LinearLayout sBar = new LinearLayout(ctx);
        sBar.setOrientation(LinearLayout.HORIZONTAL);
        sBar.setGravity(Gravity.CENTER_VERTICAL);
        sBar.setPadding(dp(12), 0, dp(12), 0);
        sBar.setBackgroundColor(0xFF006EA3);
        statusBarView = sBar;

        statusTimeView = new TextView(ctx);
        statusTimeView.setText("09:41");
        statusTimeView.setTextColor(Color.WHITE);
        statusTimeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7.5f);
        statusTimeView.setTypeface(Typeface.DEFAULT_BOLD);
        sBar.addView(statusTimeView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Signal bars + Battery
        statusIcons.clear();
        LinearLayout sysIcons = new LinearLayout(ctx);
        sysIcons.setOrientation(LinearLayout.HORIZONTAL);
        sysIcons.setGravity(Gravity.CENTER_VERTICAL | Gravity.BOTTOM);
        int[] heights = {3, 5, 7};
        for (int h : heights) {
            View bar = new View(ctx);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(2), dp(h));
            barLp.rightMargin = dp(1.5f);
            sysIcons.addView(bar, barLp);
            statusIcons.add(bar);
        }

        FrameLayout batWrap = new FrameLayout(ctx);
        batteryBodyView = new View(ctx);
        batWrap.addView(batteryBodyView, new FrameLayout.LayoutParams(dp(11), dp(6)));
        batteryFillView = new View(ctx);
        FrameLayout.LayoutParams fillLp = new FrameLayout.LayoutParams(dp(7), dp(3.5f));
        fillLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        fillLp.leftMargin = dp(1.5f);
        batWrap.addView(batteryFillView, fillLp);

        LinearLayout.LayoutParams bwLp = new LinearLayout.LayoutParams(dp(11), dp(6));
        bwLp.leftMargin = dp(4);
        sysIcons.addView(batWrap, bwLp);

        batteryCapView = new View(ctx);
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(dp(1.5f), dp(3));
        capLp.leftMargin = dp(1);
        capLp.gravity = Gravity.CENTER_VERTICAL;
        sysIcons.addView(batteryCapView, capLp);

        sBar.addView(sysIcons);
        screen.addView(sBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(20)));

        // 2) App Toolbar
        LinearLayout toolbar = new LinearLayout(ctx);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(0xFF0084C2);
        toolbar.setPadding(dp(10), 0, dp(10), 0);
        toolbarView = toolbar;

        toolbarIcons.clear();
        LinearLayout menuIcon = new LinearLayout(ctx);
        menuIcon.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < 3; i++) {
            View line = new View(ctx);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(10), dp(1.5f));
            if (i > 0) mLp.topMargin = dp(2);
            menuIcon.addView(line, mLp);
            toolbarIcons.add(line);
        }
        LinearLayout.LayoutParams menuWrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        menuWrapLp.rightMargin = dp(8);
        toolbar.addView(menuIcon, menuWrapLp);

        toolbarTitleView = new TextView(ctx);
        toolbarTitleView.setText("My App");
        toolbarTitleView.setTextColor(Color.WHITE);
        toolbarTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        toolbarTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        toolbarTitleView.setSingleLine(true);
        toolbarTitleView.setEllipsize(TextUtils.TruncateAt.END);
        toolbar.addView(toolbarTitleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout moreDots = new LinearLayout(ctx);
        moreDots.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < 3; i++) {
            View dot = new View(ctx);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(2.5f), dp(2.5f));
            if (i > 0) dLp.topMargin = dp(2);
            moreDots.addView(dot, dLp);
            toolbarIcons.add(dot);
        }
        toolbar.addView(moreDots);

        screen.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34)));

        // 3) Screen Content Area + Contained FAB
        FrameLayout bodyArea = new FrameLayout(ctx);
        bodyArea.setBackgroundColor(0xFFF3F6FA);

        templateContainer = new LinearLayout(ctx);
        templateContainer.setOrientation(LinearLayout.VERTICAL);
        templateContainer.setPadding(dp(8), dp(9), dp(8), dp(8));
        bodyArea.addView(templateContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Contained Material 3 Squircle FAB
        FrameLayout fabWrap = new FrameLayout(ctx);
        fabWrap.setElevation(3f * d);
        fabPlusH = new View(ctx);
        FrameLayout.LayoutParams hLp = new FrameLayout.LayoutParams(dp(11), dp(2));
        hLp.gravity = Gravity.CENTER;
        fabWrap.addView(fabPlusH, hLp);

        fabPlusV = new View(ctx);
        FrameLayout.LayoutParams vLp = new FrameLayout.LayoutParams(dp(2), dp(11));
        vLp.gravity = Gravity.CENTER;
        fabWrap.addView(fabPlusV, vLp);

        fabView = fabWrap;
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(dp(28), dp(28));
        fabLp.gravity = Gravity.END | Gravity.BOTTOM;
        fabLp.rightMargin = dp(9);
        fabLp.bottomMargin = dp(9);
        bodyArea.addView(fabWrap, fabLp);

        screen.addView(bodyArea, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 4) Optional Mini Bottom Nav Bar (for Bottom Nav template)
        bottomNavBar = new LinearLayout(ctx);
        bottomNavBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomNavBar.setGravity(Gravity.CENTER);
        bottomNavBar.setBackgroundColor(Color.WHITE);
        bottomNavBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams navOuterLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(24));
        View navTopLine = new View(ctx);
        navTopLine.setBackgroundColor(0xFFE2E8F0);
        screen.addView(navTopLine, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        for (int i = 0; i < 3; i++) {
            FrameLayout slot = new FrameLayout(ctx);
            View pill = new View(ctx);
            if (i == 0) {
                pill.setTag(5f * d);
                templateAccentViews.add(pill);
                slot.addView(pill, new FrameLayout.LayoutParams(dp(18), dp(8), Gravity.CENTER));
            } else {
                pill.setBackground(roundRect(0xFFCBD5E1, 4f * d, 0, 0));
                slot.addView(pill, new FrameLayout.LayoutParams(dp(10), dp(7), Gravity.CENTER));
            }
            bottomNavBar.addView(slot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        screen.addView(bottomNavBar, navOuterLp);

        // 5) Gesture Indicator Bar
        FrameLayout gestureBar = new FrameLayout(ctx);
        gestureBar.setBackgroundColor(0xFFF3F6FA);
        View gesturePill = new View(ctx);
        gesturePill.setBackground(roundRect(0x8894A3B8, 2f * d, 0, 0));
        gestureBar.addView(gesturePill, new FrameLayout.LayoutParams(dp(44), dp(3), Gravity.CENTER));
        screen.addView(gestureBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(12)));

        // Camera Cutout Overlay (inside clipped screen)
        FrameLayout notchHost = new FrameLayout(ctx);
        notchLensView = new View(ctx);
        notchLensView.setVisibility(View.GONE);
        notchHost.addView(notchLensView);
        notchView = notchHost;
        notchView.setVisibility(View.GONE);
        notchView.setElevation(8f * d);
        phoneFrame.addView(notchView);

        stage.addView(emulatorWrap);

        // Live Color Hex Strip below phone
        LinearLayout hexRow = new LinearLayout(ctx);
        hexRow.setOrientation(LinearLayout.HORIZONTAL);
        hexRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrLp.topMargin = dp(10);

        dotPrimary = new View(ctx);
        hexPrimaryView = new TextView(ctx);
        dotPrimaryDark = new View(ctx);
        hexDarkView = new TextView(ctx);
        dotAccent = new View(ctx);
        hexAccentView = new TextView(ctx);

        hexRow.addView(makeHexChip(ctx, dotPrimary, hexPrimaryView), chipMarginEnd(dp(6)));
        hexRow.addView(makeHexChip(ctx, dotPrimaryDark, hexDarkView), chipMarginEnd(dp(6)));
        hexRow.addView(makeHexChip(ctx, dotAccent, hexAccentView));
        stage.addView(hexRow, hrLp);

        wrap.addView(stage);
        return wrap;
    }

    private LinearLayout makeHexChip(Context ctx, View dot, TextView tv) {
        LinearLayout chip = new LinearLayout(ctx);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(dp(7), dp(3.5f), dp(7), dp(3.5f));
        chip.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(1),
                dp(8)));

        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dLp.rightMargin = dp(5);
        chip.addView(dot, dLp);

        tv.setText("#0084C2");
        tv.setTextColor(KhStudioTheme.textSecondary(activity));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        chip.addView(tv);
        return chip;
    }

    private View buildDeviceFramePicker(Context ctx) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(12), dp(14), dp(12));
        wrap.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(1),
                dp(16)));

        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapLp.topMargin = dp(10);
        wrap.setLayoutParams(wrapLp);

        TextView label = new TextView(ctx);
        label.setText("Editor Device Frame");
        label.setTextColor(KhStudioTheme.textPrimary(activity));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, 0, 0, dp(8));
        wrap.addView(label);

        // 2x2 Grid so all 4 frame names are fully visible
        frameChips = new TextView[DEVICE_FRAMES.length];
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (r > 0) {
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rLp.topMargin = dp(8);
                row.setLayoutParams(rLp);
            }
            for (int c = 0; c < 2; c++) {
                final int idx = r * 2 + c;
                if (idx >= DEVICE_FRAMES.length) break;
                TextView chip = new TextView(ctx);
                chip.setText(DEVICE_FRAMES[idx]);
                chip.setGravity(Gravity.CENTER);
                chip.setSingleLine(true);
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                chip.setTypeface(Typeface.DEFAULT_BOLD);
                chip.setPadding(dp(10), dp(9), dp(10), dp(9));
                chip.setOnClickListener(v -> {
                    selectedFrame = DEVICE_FRAMES[idx];
                    saveDeviceFrame(activity, currentScId, selectedFrame);
                    refreshFrameChips();
                    applyPreviewFrameStyle();
                });
                frameChips[idx] = chip;
                row.addView(chip, weightLp(c == 0 ? dp(8) : 0));
            }
            wrap.addView(row);
        }
        refreshFrameChips();
        return wrap;
    }

    private View buildTemplatePicker(Context ctx) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(12), dp(14), dp(12));
        wrap.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(1),
                dp(16)));

        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapLp.topMargin = dp(10);
        wrap.setLayoutParams(wrapLp);

        TextView label = new TextView(ctx);
        label.setText("Starter Template");
        label.setTextColor(KhStudioTheme.textPrimary(activity));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, 0, 0, dp(8));
        wrap.addView(label);

        templateChips = new TextView[TEMPLATES.length];
        // Row 1: 3 items, Row 2: 2 items
        LinearLayout row1 = new LinearLayout(ctx);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout row2 = new LinearLayout(ctx);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = dp(8);
        row2.setLayoutParams(r2Lp);

        for (int i = 0; i < TEMPLATES.length; i++) {
            final int idx = i;
            TextView chip = new TextView(ctx);
            chip.setText(TEMPLATES[i]);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding(dp(8), dp(9), dp(8), dp(9));
            chip.setOnClickListener(v -> {
                selectedTemplate = TEMPLATES[idx];
                refreshTemplateChips();
                rebuildTemplatePreview();
                updatePreviewColors();
            });
            templateChips[i] = chip;
            if (i < 3) {
                row1.addView(chip, weightLp(i < 2 ? dp(8) : 0));
            } else {
                row2.addView(chip, weightLp(i == 3 ? dp(8) : 0));
            }
        }
        wrap.addView(row1);
        wrap.addView(row2);
        refreshTemplateChips();
        return wrap;
    }

    private void refreshFrameChips() {
        if (frameChips == null) return;
        for (int i = 0; i < frameChips.length; i++) {
            boolean active = DEVICE_FRAMES[i].equals(selectedFrame);
            stylePickerChip(frameChips[i], active);
        }
    }

    private void refreshTemplateChips() {
        if (templateChips == null) return;
        for (int i = 0; i < templateChips.length; i++) {
            boolean active = TEMPLATES[i].equals(selectedTemplate);
            stylePickerChip(templateChips[i], active);
        }
    }

    private void stylePickerChip(TextView chip, boolean active) {
        chip.setTextColor(active ? Color.WHITE : KhStudioTheme.textSecondary(activity));
        chip.setBackground(KhStudioTheme.rippleRect(
                activity,
                active ? KhStudioTheme.accent(activity) : KhStudioTheme.surfaceAlt(activity),
                active ? KhStudioTheme.accent(activity) : KhStudioTheme.border(activity),
                dp(1),
                dp(10)));
    }

    private int extractColor(int index, int fallback) {
        if (activity.binding.layoutThemeColors.getChildCount() <= index) return fallback;
        View item = activity.binding.layoutThemeColors.getChildAt(index);
        View swatch = item.findViewById(
                activity.getResources().getIdentifier("color", "id", activity.getPackageName()));
        if (swatch != null && swatch.getBackground() instanceof ColorDrawable) {
            return ((ColorDrawable) swatch.getBackground()).getColor();
        }
        return fallback;
    }

    private static void setRoundedClip(View view, final float radiusPx) {
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radiusPx);
            }
        });
        view.setClipToOutline(true);
        view.invalidateOutline();
    }

    private static ViewGroup findScrollableLinearRoot(View root) {
        if (root instanceof LinearLayout && root.getParent() instanceof android.widget.ScrollView) {
            return (ViewGroup) root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                ViewGroup found = findScrollableLinearRoot(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static String toPascalCase(String input) {
        String[] parts = input.replaceAll("[^A-Za-z0-9\\s]+", " ").trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) sb.append(part.substring(1));
        }
        String res = sb.toString();
        if (!res.isEmpty() && Character.isDigit(res.charAt(0))) {
            res = "App" + res;
        }
        return res;
    }

    private static boolean isColorDark(int color) {
        double lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color);
        return lum < 160;
    }

    private static GradientDrawable roundRect(int fill, float radius, int stroke, float strokeW) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(radius);
        if (strokeW > 0 && stroke != 0) {
            gd.setStroke(Math.max(1, (int) strokeW), stroke);
        }
        return gd;
    }

    private LinearLayout.LayoutParams fullLp(int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        lp.bottomMargin = dp(bottomDp);
        return lp;
    }

    private LinearLayout.LayoutParams weightLp(int endMarginPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = endMarginPx;
        return lp;
    }

    private LinearLayout.LayoutParams chipMarginEnd(int endPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = endPx;
        return lp;
    }

    private int dp(float v) {
        return Math.round(v * d);
    }

    private static final class SimpleWatcher implements TextWatcher {
        private final Runnable onChange;
        SimpleWatcher(Runnable onChange) { this.onChange = onChange; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        @Override public void afterTextChanged(Editable s) { onChange.run(); }
    }
}
