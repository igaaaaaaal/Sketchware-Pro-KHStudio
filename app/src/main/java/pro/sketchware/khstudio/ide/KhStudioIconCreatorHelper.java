package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.slider.Slider;

public final class KhStudioIconCreatorHelper {

    private final Activity activity;
    private final float d;

    public KhStudioIconCreatorHelper(Activity activity) {
        this.activity = activity;
        this.d = activity.getResources().getDisplayMetrics().density;
    }

    public static void attach(Activity activity) {
        View root = activity.findViewById(android.R.id.content);
        if (root != null) {
            root.post(() -> new KhStudioIconCreatorHelper(activity).init());
        }
    }

    private void init() {
        polishColorCards();
        attachSliderValueBadges();
        injectTopControls();
    }

    private void polishColorCards() {
        String[] cardIds = {
                "color_preview_card",
                "grad_color_preview_card",
                "grad_color_preview_card2",
                "pattern_color_preview_card",
                "img_color_preview_card",
                "txt_color_preview_card",
                "badge_txt_color_preview_card",
                "badge_bg_color_preview_card"
        };
        for (String name : cardIds) {
            View v = findByIdName(name);
            if (v instanceof MaterialCardView) {
                MaterialCardView card = (MaterialCardView) v;
                card.setStrokeWidth(Math.max(1, (int) (1.5f * d)));
                card.setStrokeColor(ColorStateList.valueOf(0x6694A3B8));
                card.setRadius(10 * d);
            }
        }
    }

    private void attachSliderValueBadges() {
        String[][] sliders = {
                {"corners_slider", "px"},
                {"img_size_slider", ""},
                {"img_vertical_slider", ""},
                {"img_horizontal_slider", ""},
                {"txt_size_slider", ""},
                {"txt_vertical_slider", ""},
                {"txt_horizontal_slider", ""},
                {"texture_alpha_slider", ""},
                {"texture_scale_slider", ""},
                {"texture_rotation_slider", "°"}
        };
        for (String[] entry : sliders) {
            View v = findByIdName(entry[0]);
            if (v instanceof Slider) {
                attachBadge((Slider) v, entry[1]);
            }
        }
    }

    private void attachBadge(Slider slider, String suffix) {
        ViewGroup parent = slider.getParent() instanceof ViewGroup ? (ViewGroup) slider.getParent() : null;
        if (parent == null) return;
        String tag = "kh_val_" + slider.getId();
        if (parent.findViewWithTag(tag) != null) return;

        TextView badge = new TextView(activity);
        badge.setTag(tag);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(0xFF93C5FD);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding((int) (8 * d), (int) (2 * d), (int) (8 * d), (int) (2 * d));
        badge.setBackground(roundRect(0x263B82F6, 8 * d, 0x443B82F6, 1 * d));
        badge.setText(formatValue(slider.getValue(), suffix));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = (int) (6 * d);
        lp.gravity = Gravity.CENTER_VERTICAL;

        int idx = parent.indexOfChild(slider);
        parent.addView(badge, Math.min(idx + 1, parent.getChildCount()), lp);

        slider.addOnChangeListener((s, value, fromUser) -> badge.setText(formatValue(value, suffix)));
    }

    private void injectTopControls() {
        View scrollView = findByIdName("scroll_view");
        View cardBg = findByIdName("cardv");
        if (scrollView == null || cardBg == null || !(cardBg.getParent() instanceof LinearLayout)) return;

        LinearLayout container = (LinearLayout) cardBg.getParent();
        if (container.findViewWithTag("kh_icon_controls") != null) return;

        LinearLayout controlsWrap = new LinearLayout(activity);
        controlsWrap.setTag("kh_icon_controls");
        controlsWrap.setOrientation(LinearLayout.VERTICAL);
        controlsWrap.setPadding((int) (4 * d), (int) (2 * d), (int) (4 * d), (int) (10 * d));

        // 1. Row Shape Switcher + Reset
        HorizontalScrollView shapeScroll = new HorizontalScrollView(activity);
        shapeScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout shapeRow = new LinearLayout(activity);
        shapeRow.setOrientation(LinearLayout.HORIZONTAL);
        shapeRow.setGravity(Gravity.CENTER_VERTICAL);

        Slider cornersSlider = findSlider("corners_slider");
        String[] shapeNames = {"Square", "Rounded", "Squircle", "Circle"};
        float[] shapeRatios = {0f, 0.25f, 0.5f, 1f};
        for (int i = 0; i < shapeNames.length; i++) {
            final float ratio = shapeRatios[i];
            TextView chip = makeChip(shapeNames[i], false, i > 0 ? 6 : 0);
            chip.setOnClickListener(v -> {
                if (cornersSlider != null) {
                    float min = cornersSlider.getValueFrom();
                    float max = cornersSlider.getValueTo();
                    float target = min + (max - min) * ratio;
                    cornersSlider.setValue(clampStep(cornersSlider, target));
                }
            });
            shapeRow.addView(chip);
        }

        TextView resetChip = makeChip("Reset Sliders", true, 8);
        resetChip.setOnClickListener(v -> resetAllSliders());
        shapeRow.addView(resetChip);

        shapeScroll.addView(shapeRow);
        controlsWrap.addView(shapeScroll);

        // 2. Quick Jump Bar
        HorizontalScrollView jumpScroll = new HorizontalScrollView(activity);
        jumpScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams jumpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        jumpLp.topMargin = (int) (8 * d);
        jumpScroll.setLayoutParams(jumpLp);

        LinearLayout jumpRow = new LinearLayout(activity);
        jumpRow.setOrientation(LinearLayout.HORIZONTAL);

        String[][] targets = {
                {"BG", "bg_type"},
                {"Corners", "corners_slider"},
                {"Image", "img_size_slider"},
                {"Text", "text_input_layout"},
                {"Badge", "badge_input_layout"}
        };
        for (int i = 0; i < targets.length; i++) {
            final String targetId = targets[i][1];
            TextView chip = makeChip(targets[i][0], false, i > 0 ? 6 : 0);
            chip.setBackground(roundRect(0x1F94A3B8, 16 * d, 0x3394A3B8, 1 * d));
            chip.setOnClickListener(v -> scrollToTarget(scrollView, targetId));
            jumpRow.addView(chip);
        }
        jumpScroll.addView(jumpRow);
        controlsWrap.addView(jumpScroll);

        int bgIdx = container.indexOfChild(cardBg);
        container.addView(controlsWrap, Math.max(0, bgIdx));
    }

    private void resetAllSliders() {
        String[] centerSliders = {
                "img_vertical_slider", "img_horizontal_slider",
                "txt_vertical_slider", "txt_horizontal_slider"
        };
        for (String name : centerSliders) {
            Slider s = findSlider(name);
            if (s != null) {
                float mid = (s.getValueFrom() + s.getValueTo()) / 2f;
                s.setValue(clampStep(s, mid));
            }
        }
        String[] sizeSliders = {"img_size_slider", "txt_size_slider"};
        for (String name : sizeSliders) {
            Slider s = findSlider(name);
            if (s != null) {
                float mid = (s.getValueFrom() + s.getValueTo()) / 2f;
                s.setValue(clampStep(s, mid));
            }
        }
    }

    private void scrollToTarget(View scrollView, String idName) {
        View target = findByIdName(idName);
        if (target == null) return;
        int y = 0;
        View cur = target;
        while (cur != null && cur != scrollView) {
            y += cur.getTop();
            if (cur.getParent() instanceof View) {
                cur = (View) cur.getParent();
            } else {
                break;
            }
        }
        final int finalY = Math.max(0, y - (int) (24 * d));
        if (scrollView instanceof NestedScrollView) {
            ((NestedScrollView) scrollView).smoothScrollTo(0, finalY);
        } else if (scrollView instanceof ScrollView) {
            ((ScrollView) scrollView).smoothScrollTo(0, finalY);
        }
    }

    private TextView makeChip(String text, boolean accent, int leftMarginDp) {
        TextView chip = new TextView(activity);
        chip.setText(text);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setTextColor(accent ? Color.WHITE : 0xFFE2E8F0);
        chip.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
        chip.setBackground(roundRect(
                accent ? 0xFF0084C2 : 0x28334155,
                16 * d,
                accent ? 0xFF0084C2 : 0x4464748B,
                1 * d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (leftMarginDp > 0) lp.leftMargin = (int) (leftMarginDp * d);
        chip.setLayoutParams(lp);
        return chip;
    }

    private Slider findSlider(String idName) {
        View v = findByIdName(idName);
        return v instanceof Slider ? (Slider) v : null;
    }

    private View findByIdName(String name) {
        int id = activity.getResources().getIdentifier(name, "id", activity.getPackageName());
        return id == 0 ? null : activity.findViewById(id);
    }

    private static float clampStep(Slider s, float value) {
        float min = s.getValueFrom();
        float max = s.getValueTo();
        float step = s.getStepSize();
        float clamped = Math.max(min, Math.min(max, value));
        if (step > 0f) {
            clamped = min + Math.round((clamped - min) / step) * step;
            clamped = Math.max(min, Math.min(max, clamped));
        }
        return clamped;
    }

    private static String formatValue(float v, String suffix) {
        if (Math.abs(v - Math.round(v)) < 0.05f) {
            return Math.round(v) + suffix;
        }
        return String.format(java.util.Locale.US, "%.1f%s", v, suffix);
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
}
