package pro.sketchware.khstudio.ide;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.besome.sketch.projects.MyProjectSettingActivity;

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

    private FrameLayout phoneFrame;
    private View notchView;
    private View statusBarView;
    private View toolbarView;
    private TextView toolbarTitleView;
    private View accentBtnView;
    private View fabView;
    private View cardAccentStrip;
    private TextView[] templateChips;
    private TextView[] frameChips;

    public KhStudioNewProjectHelper(MyProjectSettingActivity activity) {
        this.activity = activity;
        this.d = activity.getResources().getDisplayMetrics().density;
    }

    public void attach(boolean isUpdatingExisting, String scId) {
        this.currentScId = (scId == null || scId.trim().isEmpty()) ? "default" : scId.trim();
        this.selectedFrame = getDeviceFrame(activity, this.currentScId);

        ViewGroup formRoot = findScrollableLinearRoot(activity.binding.getRoot());
        if (formRoot != null) {
            int insertIdx = Math.min(4, formRoot.getChildCount());
            // 1. Live Theme Preview Mini-HP tampil di New Project DAN Project Settings
            View previewCard = buildLivePreviewCard(activity);
            formRoot.addView(previewCard, insertIdx);

            // 2. Pilihan Device Frame tampil di New Project DAN Project Settings
            View frameCard = buildDeviceFramePicker(activity);
            formRoot.addView(frameCard, insertIdx + 1);

            // 3. Starter Template hanya untuk New Project
            if (!isUpdatingExisting) {
                View templateCard = buildTemplatePicker(activity);
                formRoot.addView(templateCard, insertIdx + 2);
            }
        }

        if (!isUpdatingExisting) {
            setupAutoFill();
        } else if (toolbarTitleView != null) {
            CharSequence appName = activity.binding.etAppName.getText();
            if (appName != null && appName.length() > 0) {
                toolbarTitleView.setText(appName.toString().trim());
            }
        }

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
            gd.setStroke(Math.max(2, (int) (dip * 5f)), 0xFF1E293B);
        } else if ("Punch-Hole".equals(frame) || "Dynamic Island".equals(frame)) {
            gd.setCornerRadius(dip * 16f);
            gd.setStroke(Math.max(2, (int) (dip * 3f)), 0xFF334155);
        } else {
            gd.setStroke(Math.max(1, (int) (dip * 1.5f)), 0x44777777);
        }
        canvas.setElevation(0f);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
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
                lp = new FrameLayout.LayoutParams((int) (dip * 12f), (int) (dip * 12f));
                lp.topMargin = (int) (dip * 6f);
            } else {
                cd.setCornerRadius(dip * 10f);
                lp = new FrameLayout.LayoutParams((int) (dip * 56f), (int) (dip * 14f));
                lp.topMargin = (int) (dip * 6f);
            }
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            cutout.setBackground(cd);
            cutout.setElevation(dip * 10f);
            shape.addView(cutout, lp);
        }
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
            String slug = raw.toLowerCase().replaceAll("[^a-z0-9]+", "").trim();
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

            if (statusBarView != null) statusBarView.setBackgroundColor(primaryDark);
            if (toolbarView != null) toolbarView.setBackgroundColor(primary);
            if (toolbarTitleView != null) toolbarTitleView.setTextColor(isDark(primary) ? Color.WHITE : 0xFF1F2328);
            if (accentBtnView != null) accentBtnView.setBackground(roundRect(accent, 8 * d, 0, 0));
            if (fabView != null) fabView.setBackground(roundRect(accent, 14 * d, 0, 0));
            if (cardAccentStrip != null) cardAccentStrip.setBackground(roundRect(accent, 2 * d, 0, 0));
        } catch (Throwable ignored) {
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
        if (phoneFrame == null || notchView == null) return;
        if ("Bezel Dark".equals(selectedFrame)) {
            phoneFrame.setBackground(roundRect(Color.WHITE, 16 * d, 0xFF1E293B, 4 * d));
            notchView.setVisibility(View.GONE);
        } else if ("Punch-Hole".equals(selectedFrame)) {
            phoneFrame.setBackground(roundRect(Color.WHITE, 14 * d, 0xFF334155, 2.5f * d));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (9 * d), (int) (9 * d));
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = (int) (4 * d);
            notchView.setLayoutParams(lp);
            notchView.setBackground(roundRect(0xFF0F172A, 9 * d, 0, 0));
            notchView.setVisibility(View.VISIBLE);
        } else if ("Dynamic Island".equals(selectedFrame)) {
            phoneFrame.setBackground(roundRect(Color.WHITE, 14 * d, 0xFF334155, 2.5f * d));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (46 * d), (int) (10 * d));
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = (int) (4 * d);
            notchView.setLayoutParams(lp);
            notchView.setBackground(roundRect(0xFF0F172A, 10 * d, 0, 0));
            notchView.setVisibility(View.VISIBLE);
        } else {
            phoneFrame.setBackground(roundRect(Color.WHITE, 12 * d, 0x4464748B, 1.5f * d));
            notchView.setVisibility(View.GONE);
        }
    }

    private int extractColor(int index, int fallback) {
        if (activity.binding.layoutThemeColors.getChildCount() <= index) return fallback;
        View item = activity.binding.layoutThemeColors.getChildAt(index);
        View swatch = item.findViewById(
                activity.getResources().getIdentifier("color", "id", activity.getPackageName()));
        if (swatch != null && swatch.getBackground() instanceof android.graphics.drawable.ColorDrawable) {
            return ((android.graphics.drawable.ColorDrawable) swatch.getBackground()).getColor();
        }
        return fallback;
    }

    private View buildLivePreviewCard(Context ctx) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (12 * d));
        wrap.setBackground(roundRect(0x14607D8B, 14 * d, 0x30607D8B, 1 * d));

        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapLp.topMargin = (int) (12 * d);
        wrap.setLayoutParams(wrapLp);

        TextView label = new TextView(ctx);
        label.setText("Live Theme Preview");
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, 0, 0, (int) (8 * d));
        wrap.addView(label);

        phoneFrame = new FrameLayout(ctx);
        phoneFrame.setClipToOutline(true);
        LinearLayout.LayoutParams phoneLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (126 * d));
        phoneFrame.setLayoutParams(phoneLp);

        LinearLayout screen = new LinearLayout(ctx);
        screen.setOrientation(LinearLayout.VERTICAL);
        phoneFrame.addView(screen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        statusBarView = new View(ctx);
        statusBarView.setBackgroundColor(0xFF006EA3);
        screen.addView(statusBarView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (18 * d)));

        LinearLayout toolbar = new LinearLayout(ctx);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(0xFF0084C2);
        toolbar.setPadding((int) (12 * d), 0, (int) (12 * d), 0);
        toolbarView = toolbar;

        toolbarTitleView = new TextView(ctx);
        toolbarTitleView.setText("My App");
        toolbarTitleView.setTextColor(Color.WHITE);
        toolbarTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        toolbarTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        toolbarTitleView.setSingleLine(true);
        toolbar.addView(toolbarTitleView);
        screen.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (32 * d)));

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        body.setBackgroundColor(0xFFF6F8FA);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding((int) (8 * d), (int) (8 * d), (int) (10 * d), (int) (8 * d));
        card.setBackground(roundRect(Color.WHITE, 8 * d, 0x1F000000, 1 * d));

        cardAccentStrip = new View(ctx);
        cardAccentStrip.setBackground(roundRect(0xFF0084C2, 2 * d, 0, 0));
        LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams((int) (4 * d), (int) (26 * d));
        stripLp.rightMargin = (int) (8 * d);
        card.addView(cardAccentStrip, stripLp);

        LinearLayout lines = new LinearLayout(ctx);
        lines.setOrientation(LinearLayout.VERTICAL);
        View line1 = new View(ctx);
        line1.setBackground(roundRect(0xFFCBD5E1, 3 * d, 0, 0));
        lines.addView(line1, new LinearLayout.LayoutParams((int) (88 * d), (int) (7 * d)));
        View line2 = new View(ctx);
        line2.setBackground(roundRect(0xFFE2E8F0, 3 * d, 0, 0));
        LinearLayout.LayoutParams l2Lp = new LinearLayout.LayoutParams((int) (56 * d), (int) (6 * d));
        l2Lp.topMargin = (int) (5 * d);
        lines.addView(line2, l2Lp);
        card.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        accentBtnView = new View(ctx);
        accentBtnView.setBackground(roundRect(0xFF0084C2, 8 * d, 0, 0));
        card.addView(accentBtnView, new LinearLayout.LayoutParams((int) (44 * d), (int) (18 * d)));

        body.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        screen.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        fabView = new View(ctx);
        fabView.setBackground(roundRect(0xFF0084C2, 14 * d, 0, 0));
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams((int) (24 * d), (int) (24 * d));
        fabLp.gravity = Gravity.END | Gravity.BOTTOM;
        fabLp.rightMargin = (int) (10 * d);
        fabLp.bottomMargin = (int) (8 * d);
        phoneFrame.addView(fabView, fabLp);

        notchView = new View(ctx);
        notchView.setVisibility(View.GONE);
        phoneFrame.addView(notchView);

        wrap.addView(phoneFrame);
        return wrap;
    }

    private View buildDeviceFramePicker(Context ctx) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (12 * d));
        wrap.setBackground(roundRect(0x14607D8B, 14 * d, 0x30607D8B, 1 * d));

        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapLp.topMargin = (int) (10 * d);
        wrap.setLayoutParams(wrapLp);

        TextView label = new TextView(ctx);
        label.setText("Editor Device Frame");
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, 0, 0, (int) (8 * d));
        wrap.addView(label);

        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(row);

        frameChips = new TextView[DEVICE_FRAMES.length];
        for (int i = 0; i < DEVICE_FRAMES.length; i++) {
            final int idx = i;
            TextView chip = new TextView(ctx);
            chip.setText(DEVICE_FRAMES[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding((int) (14 * d), (int) (7 * d), (int) (14 * d), (int) (7 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = (int) (8 * d);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                selectedFrame = DEVICE_FRAMES[idx];
                saveDeviceFrame(activity, currentScId, selectedFrame);
                refreshFrameChips();
                applyPreviewFrameStyle();
            });
            frameChips[i] = chip;
            row.addView(chip);
        }
        refreshFrameChips();
        wrap.addView(hsv);
        return wrap;
    }

    private View buildTemplatePicker(Context ctx) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (12 * d));
        wrap.setBackground(roundRect(0x14607D8B, 14 * d, 0x30607D8B, 1 * d));

        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapLp.topMargin = (int) (10 * d);
        wrap.setLayoutParams(wrapLp);

        TextView label = new TextView(ctx);
        label.setText("Starter Template");
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, 0, 0, (int) (8 * d));
        wrap.addView(label);

        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(row);

        templateChips = new TextView[TEMPLATES.length];
        for (int i = 0; i < TEMPLATES.length; i++) {
            final int idx = i;
            TextView chip = new TextView(ctx);
            chip.setText(TEMPLATES[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding((int) (14 * d), (int) (7 * d), (int) (14 * d), (int) (7 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = (int) (8 * d);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                selectedTemplate = TEMPLATES[idx];
                refreshTemplateChips();
            });
            templateChips[i] = chip;
            row.addView(chip);
        }
        refreshTemplateChips();
        wrap.addView(hsv);
        return wrap;
    }

    private void refreshFrameChips() {
        if (frameChips == null) return;
        for (int i = 0; i < frameChips.length; i++) {
            boolean active = DEVICE_FRAMES[i].equals(selectedFrame);
            frameChips[i].setTextColor(active ? Color.WHITE : 0xFF94A3B8);
            frameChips[i].setBackground(roundRect(
                    active ? 0xFF0084C2 : 0x2264748B,
                    20 * d,
                    active ? 0xFF0084C2 : 0x3364748B,
                    1 * d));
        }
    }

    private void refreshTemplateChips() {
        if (templateChips == null) return;
        for (int i = 0; i < templateChips.length; i++) {
            boolean active = TEMPLATES[i].equals(selectedTemplate);
            templateChips[i].setTextColor(active ? Color.WHITE : 0xFF94A3B8);
            templateChips[i].setBackground(roundRect(
                    active ? 0xFF0084C2 : 0x2264748B,
                    20 * d,
                    active ? 0xFF0084C2 : 0x3364748B,
                    1 * d));
        }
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

    private static boolean isDark(int color) {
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

    private static final class SimpleWatcher implements TextWatcher {
        private final Runnable onChange;
        SimpleWatcher(Runnable onChange) { this.onChange = onChange; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        @Override public void afterTextChanged(Editable s) { onChange.run(); }
    }
}
