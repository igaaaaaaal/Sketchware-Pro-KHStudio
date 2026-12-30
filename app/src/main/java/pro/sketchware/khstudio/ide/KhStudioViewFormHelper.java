package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.CompoundButtonCompat;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.divider.MaterialDivider;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public final class KhStudioViewFormHelper {

    private KhStudioViewFormHelper() {}

    public static void applyManageViewShell(
            Activity activity,
            View root,
            AppBarLayout appBar,
            MaterialToolbar toolbar,
            TabLayout tabLayout,
            FloatingActionButton fab,
            MaterialCardView actionBarCard,
            View btnCancel,
            View btnDelete
    ) {
        if (activity == null || root == null) return;
        KhStudioTheme.applySystemBars(activity.getWindow(), activity);

        int bg = KhStudioTheme.bg(activity);
        int surface = KhStudioTheme.surface(activity);
        int borderStrong = KhStudioTheme.borderStrong(activity);
        int accent = KhStudioTheme.accent(activity);

        root.setBackgroundColor(bg);
        if (appBar != null) appBar.setBackgroundColor(surface);
        if (toolbar != null) {
            toolbar.setBackgroundColor(surface);
            toolbar.setTitleTextColor(KhStudioTheme.textPrimary(activity));
            if (toolbar.getNavigationIcon() != null) {
                toolbar.getNavigationIcon().mutate().setTint(KhStudioTheme.textPrimary(activity));
            }
        }
        if (tabLayout != null) {
            tabLayout.setBackgroundColor(surface);
            tabLayout.setTabTextColors(KhStudioTheme.textMuted(activity), accent);
            tabLayout.setSelectedTabIndicatorColor(accent);
            tabLayout.setTabRippleColor(ColorStateList.valueOf(KhStudioTheme.ripple(activity)));
        }
        if (fab != null) {
            fab.setBackgroundTintList(ColorStateList.valueOf(accent));
            fab.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        }
        if (actionBarCard != null) {
            actionBarCard.setCardBackgroundColor(surface);
            actionBarCard.setStrokeColor(borderStrong);
            actionBarCard.setStrokeWidth(KhStudioTheme.dp(activity, 1));
            actionBarCard.setRadius(KhStudioTheme.dp(activity, 18));
        }
        styleActionButton(activity, btnCancel,
                KhStudioTheme.surfaceAlt(activity), borderStrong, KhStudioTheme.textPrimary(activity));
        styleActionButton(activity, btnDelete,
                KhStudioTheme.redBg(activity), KhStudioTheme.redBorder(activity), KhStudioTheme.redText(activity));
    }

    public static LiveScreenPreviewView applyAddViewShell(
            Activity activity,
            View root,
            MaterialToolbar toolbar,
            MaterialCardView previewCard,
            View featureList,
            TextInputLayout nameLayout,
            TextInputEditText nameEdit,
            MaterialCardView tipCard,
            ImageView tipIcon,
            TextView tipTitle,
            MaterialButtonToggleGroup typeGroup,
            MaterialButtonToggleGroup orientationGroup,
            MaterialButtonToggleGroup keyboardGroup,
            View bottomBar,
            View btnCancel,
            View btnSave,
            String scId,
            boolean isEditMode
    ) {
        KhStudioTheme.applySystemBars(activity.getWindow(), activity);

        int bg = KhStudioTheme.bg(activity);
        int surface = KhStudioTheme.surface(activity);
        int surfaceAlt = KhStudioTheme.surfaceAlt(activity);
        int border = KhStudioTheme.border(activity);
        int borderStrong = KhStudioTheme.borderStrong(activity);
        int accent = KhStudioTheme.accent(activity);
        int textPrimary = KhStudioTheme.textPrimary(activity);
        int textSecondary = KhStudioTheme.textSecondary(activity);
        int textMuted = KhStudioTheme.textMuted(activity);

        root.setBackgroundColor(bg);
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View child = vg.getChildAt(i);
                if (child instanceof MaterialDivider) {
                    ((MaterialDivider) child).setDividerColor(border);
                }
            }
        }

        if (toolbar != null) {
            toolbar.setBackgroundColor(surface);
            toolbar.setTitleTextColor(textPrimary);
            if (toolbar.getNavigationIcon() != null) {
                toolbar.getNavigationIcon().mutate().setTint(textPrimary);
            }
        }

        if (featureList != null) {
            featureList.setOverScrollMode(View.OVER_SCROLL_NEVER);
        }

        if (nameLayout != null) {
            float r = KhStudioTheme.dp(activity, 12);
            nameLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
            nameLayout.setBoxCornerRadii(r, r, r, r);
            nameLayout.setBoxBackgroundColor(isEditMode ? surfaceAlt : surface);
            ColorStateList strokeColors = new ColorStateList(
                    new int[][]{
                            new int[]{android.R.attr.state_focused},
                            new int[]{}
                    },
                    new int[]{accent, borderStrong}
            );
            nameLayout.setBoxStrokeColorStateList(strokeColors);
            ColorStateList hintColors = ColorStateList.valueOf(textMuted);
            ColorStateList activeHintColors = ColorStateList.valueOf(isEditMode ? textMuted : accent);
            nameLayout.setDefaultHintTextColor(hintColors);
            nameLayout.setHintTextColor(activeHintColors);
            if (isEditMode) {
                nameLayout.setHelperText("Nama screen terkunci saat edit");
                nameLayout.setHelperTextColor(ColorStateList.valueOf(textMuted));
            }
        }

        if (nameEdit != null) {
            nameEdit.setTextColor(isEditMode ? textMuted : textPrimary);
            nameEdit.setHintTextColor(textMuted);
        }

        if (tipCard != null) {
            tipCard.setCardBackgroundColor(KhStudioTheme.blueBg(activity));
            tipCard.setStrokeColor(KhStudioTheme.blueBorder(activity));
            tipCard.setStrokeWidth(KhStudioTheme.dp(activity, 1));
            tipCard.setRadius(KhStudioTheme.dp(activity, 12));
            tipCard.setCardElevation(0f);
            if (tipIcon != null) {
                tipIcon.setColorFilter(KhStudioTheme.blueText(activity));
            }
            if (tipTitle != null) {
                tipTitle.setTextColor(KhStudioTheme.blueText(activity));
            }
            if (tipCard.getChildCount() > 0 && tipCard.getChildAt(0) instanceof ViewGroup) {
                ViewGroup inner = (ViewGroup) tipCard.getChildAt(0);
                for (int i = 0; i < inner.getChildCount(); i++) {
                    View ch = inner.getChildAt(i);
                    if (ch instanceof TextView && ch != tipTitle) {
                        ((TextView) ch).setTextColor(textSecondary);
                    }
                }
            }
        }

        styleToggleGroup(activity, typeGroup);
        styleToggleGroup(activity, orientationGroup);
        styleToggleGroup(activity, keyboardGroup);

        if (bottomBar != null) {
            GradientDrawable borderLayer = new GradientDrawable();
            borderLayer.setColor(border);
            GradientDrawable fillLayer = new GradientDrawable();
            fillLayer.setColor(surface);
            LayerDrawable barBg = new LayerDrawable(new GradientDrawable[]{borderLayer, fillLayer});
            barBg.setLayerInset(1, 0, KhStudioTheme.dp(activity, 1), 0, 0);
            bottomBar.setBackground(barBg);
        }

        styleActionButton(activity, btnCancel, surfaceAlt, borderStrong, textPrimary);
        styleActionButton(activity, btnSave, accent, accent, Color.WHITE);

        // Replace legacy preview visually while keeping original child views alive for bindings
        String frame = KhStudioNewProjectHelper.getDeviceFrame(activity, scId);
        LiveScreenPreviewView preview = new LiveScreenPreviewView(activity, frame);
        if (previewCard != null) {
            previewCard.setCardBackgroundColor(surfaceAlt);
            previewCard.setStrokeColor(border);
            previewCard.setStrokeWidth(KhStudioTheme.dp(activity, 1));
            previewCard.setRadius(KhStudioTheme.dp(activity, 16));
            previewCard.setCardElevation(0f);
            if (previewCard.getChildCount() > 0) {
                previewCard.getChildAt(0).setVisibility(View.GONE);
            }
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    KhStudioTheme.dp(activity, 146), KhStudioTheme.dp(activity, 242));
            lp.gravity = Gravity.CENTER;
            previewCard.addView(preview, lp);
        }
        return preview;
    }

    public static void styleFeatureRow(View row, TextView label, CheckBox checkBox, boolean enabled) {
        if (row == null) return;
        Context ctx = row.getContext();
        int fill = enabled ? KhStudioTheme.blueBg(ctx) : KhStudioTheme.surface(ctx);
        int stroke = enabled ? KhStudioTheme.blueBorder(ctx) : KhStudioTheme.border(ctx);
        row.setBackground(KhStudioTheme.rippleRect(
                ctx, fill, stroke, KhStudioTheme.dp(ctx, 1), KhStudioTheme.dp(ctx, 10)));
        int pxH = KhStudioTheme.dp(ctx, 10);
        int pxV = KhStudioTheme.dp(ctx, 7);
        row.setPadding(pxH, pxV, pxH, pxV);

        ViewGroup.LayoutParams lp = row.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).bottomMargin = KhStudioTheme.dp(ctx, 6);
            row.setLayoutParams(lp);
        }

        if (label != null) {
            label.setTextColor(enabled ? KhStudioTheme.textPrimary(ctx) : KhStudioTheme.textSecondary(ctx));
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            label.setTypeface(Typeface.DEFAULT, enabled ? Typeface.BOLD : Typeface.NORMAL);
            label.setPadding(KhStudioTheme.dp(ctx, 6), 0, 0, 0);
        }
        if (checkBox != null) {
            ColorStateList tint = new ColorStateList(
                    new int[][]{
                            new int[]{android.R.attr.state_checked},
                            new int[]{}
                    },
                    new int[]{KhStudioTheme.accent(ctx), KhStudioTheme.textMuted(ctx)}
            );
            CompoundButtonCompat.setButtonTintList(checkBox, tint);
        }
    }

    private static void styleActionButton(Context ctx, View view, int fill, int stroke, int textColor) {
        if (!(view instanceof MaterialButton)) return;
        MaterialButton btn = (MaterialButton) view;
        btn.setBackgroundTintList(ColorStateList.valueOf(fill));
        btn.setStrokeColor(ColorStateList.valueOf(stroke));
        btn.setStrokeWidth(KhStudioTheme.dp(ctx, 1));
        btn.setTextColor(textColor);
        btn.setCornerRadius(KhStudioTheme.dp(ctx, 14));
        btn.setAllCaps(false);
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        btn.setMinHeight(KhStudioTheme.dp(ctx, 44));
        btn.setMinimumHeight(KhStudioTheme.dp(ctx, 44));
        btn.setRippleColor(ColorStateList.valueOf(KhStudioTheme.ripple(ctx)));
    }

    private static void styleToggleGroup(Context ctx, MaterialButtonToggleGroup group) {
        if (group == null) return;
        int accent = KhStudioTheme.accent(ctx);
        int surface = KhStudioTheme.surface(ctx);
        int border = KhStudioTheme.border(ctx);
        int textSec = KhStudioTheme.textSecondary(ctx);

        // Style section header label above group
        ViewParent p = group.getParent();
        LinearLayout section = null;
        if (p instanceof LinearLayout) {
            section = (LinearLayout) p;
        } else if (p instanceof HorizontalScrollView && p.getParent() instanceof LinearLayout) {
            section = (LinearLayout) p.getParent();
        }
        if (section != null && section.getChildCount() > 0 && section.getChildAt(0) instanceof TextView) {
            TextView header = (TextView) section.getChildAt(0);
            header.setTextColor(textSec);
            header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            header.setTypeface(Typeface.DEFAULT_BOLD);
            header.setLetterSpacing(0.03f);
        }

        ColorStateList bgColors = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{accent, surface}
        );
        ColorStateList strokeColors = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{accent, border}
        );
        ColorStateList textColors = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{Color.WHITE, textSec}
        );
        ColorStateList ripple = ColorStateList.valueOf(KhStudioTheme.ripple(ctx));

        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof MaterialButton) {
                MaterialButton btn = (MaterialButton) child;
                btn.setBackgroundTintList(bgColors);
                btn.setStrokeColor(strokeColors);
                btn.setStrokeWidth(KhStudioTheme.dp(ctx, 1));
                btn.setTextColor(textColors);
                btn.setRippleColor(ripple);
                btn.setAllCaps(false);
                btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                btn.setInsetTop(0);
                btn.setInsetBottom(0);
                btn.setMinHeight(KhStudioTheme.dp(ctx, 40));
                btn.setMinimumHeight(KhStudioTheme.dp(ctx, 40));
            }
        }
    }

    public static final class LiveScreenPreviewView extends View {
        private final String frame;
        private final float dip;
        private final boolean isDarkUi;

        private final int accentColor;
        private final int chassisColor;
        private final int rimColor;
        private final int screenBgColor;
        private final int skeletonColor;
        private final int badgeBgColor;
        private final int badgeTextColor;

        private final RectF outerRect = new RectF();
        private final RectF screenRect = new RectF();
        private final RectF auxRect = new RectF();
        private final Path screenClip = new Path();
        private final Path bezelMask = new Path();
        private final Path sheetPath = new Path();

        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private int viewType = 0;
        private int orientation = 2;
        private int keyboardSetting = 0;
        private boolean statusBar = true;
        private boolean toolbar = true;
        private boolean drawer = false;
        private boolean fab = false;
        private String screenName = "";

        public LiveScreenPreviewView(Context ctx, String frame) {
            super(ctx);
            this.frame = frame == null ? KhStudioNewProjectHelper.DEVICE_FRAMES[0] : frame;
            this.dip = ctx.getResources().getDisplayMetrics().density;
            this.isDarkUi = KhStudioTheme.isDark(ctx);

            boolean isClean = "Clean".equals(this.frame);
            boolean isBezelDark = "Bezel Dark".equals(this.frame);

            this.accentColor = KhStudioTheme.accent(ctx);
            this.chassisColor = isBezelDark ? 0xFF0F172A
                    : isClean ? (isDarkUi ? 0xFF1E293B : 0xFFCBD5E1)
                    : 0xFF111827;
            this.rimColor = isBezelDark ? 0xFF475569
                    : isClean ? (isDarkUi ? 0xFF475569 : 0xFF94A3B8)
                    : 0xFF3B4C66;
            this.screenBgColor = isDarkUi ? 0xFF0B1220 : 0xFFFFFFFF;
            this.skeletonColor = isDarkUi ? 0xFF1E293B : 0xFFE2E8F0;
            this.badgeBgColor = isDarkUi ? 0xFF0F172A : 0xFFE2E8F0;
            this.badgeTextColor = KhStudioTheme.textSecondary(ctx);

            fillPaint.setStyle(Paint.Style.FILL);
            strokePaint.setStyle(Paint.Style.STROKE);
            bezelMask.setFillType(Path.FillType.EVEN_ODD);

            textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

            dashPaint.setStyle(Paint.Style.STROKE);
            dashPaint.setStrokeWidth(1.2f * dip);
            dashPaint.setColor(0xFF64748B);
            dashPaint.setPathEffect(new DashPathEffect(new float[]{4f * dip, 3f * dip}, 0f));
        }

        public void update(
                int viewType,
                int orientation,
                int keyboardSetting,
                boolean statusBar,
                boolean toolbar,
                boolean drawer,
                boolean fab,
                String screenName
        ) {
            this.viewType = viewType;
            this.orientation = orientation;
            this.keyboardSetting = keyboardSetting;
            this.statusBar = statusBar;
            this.toolbar = toolbar;
            this.drawer = drawer;
            this.fab = fab;
            this.screenName = screenName == null ? "" : screenName;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            int vw = getWidth();
            int vh = getHeight();
            if (vw <= 0 || vh <= 0) return;

            boolean isLandscape = (orientation == 1);
            boolean isClean = "Clean".equals(frame);
            boolean isBezelDark = "Bezel Dark".equals(frame);

            float bezel = isBezelDark ? 4.5f * dip : isClean ? 2f * dip : 3.2f * dip;
            float topExtra = isBezelDark ? 5f * dip : 0f;
            float bottomExtra = isBezelDark ? 4f * dip : 0f;

            float padTop = 10f * dip;
            float badgeH = 18f * dip;
            float padBottom = 9f * dip;
            float availW = vw - 16f * dip;
            float availH = vh - padTop - badgeH - padBottom - 8f * dip;

            float drawW;
            float drawH;
            if (isLandscape) {
                drawW = Math.min(availW - bezel * 2f - 4f * dip, 118f * dip);
                drawH = Math.min(availH - bezel * 2f, drawW * 0.60f);
            } else {
                drawH = Math.min(availH - bezel * 2f - topExtra - bottomExtra, 186f * dip);
                drawW = Math.min(availW - bezel * 2f - 4f * dip, drawH * 0.53f);
            }

            float stageCenterY = padTop + availH / 2f;
            float sL = (vw - drawW) / 2f;
            float sT = stageCenterY - drawH / 2f + (topExtra - bottomExtra) / 2f;
            float sR = sL + drawW;
            float sB = sT + drawH;

            float oL = sL - bezel;
            float oT = sT - bezel - topExtra;
            float oR = sR + bezel;
            float oB = sB + bezel + bottomExtra;

            float innerR = Math.min(drawW, drawH) * 0.13f;
            float outerR = innerR + bezel;

            outerRect.set(oL, oT, oR, oB);
            screenRect.set(sL, sT, sR, sB);

            // Drop shadow under phone
            fillPaint.setColor(0x33000000);
            auxRect.set(outerRect);
            auxRect.offset(0f, 3f * dip);
            c.drawRoundRect(auxRect, outerR, outerR, fillPaint);

            // Screen clipped interior
            screenClip.reset();
            screenClip.addRoundRect(screenRect, innerR, innerR, Path.Direction.CW);
            c.save();
            c.clipPath(screenClip);

            fillPaint.setColor(screenBgColor);
            c.drawRect(screenRect, fillPaint);

            float statusH = 0f;
            float toolbarH = 0f;
            if (viewType == 0) {
                if (statusBar) {
                    statusH = isLandscape ? 9f * dip
                            : "Dynamic Island".equals(frame) ? 13f * dip : 11f * dip;
                }
                if (toolbar) {
                    toolbarH = isLandscape ? 17f * dip : 22f * dip;
                }
            }
            float contentTop = sT + statusH + toolbarH;
            float kbH = (viewType == 0 && keyboardSetting == 1)
                    ? (isLandscape ? 25f * dip : 52f * dip)
                    : 0f;
            float contentBottom = sB - kbH;

            // Subtle skeleton content rows
            if (viewType == 0 || viewType == 1) {
                float pad = 7f * dip;
                float y = contentTop + pad;
                if (viewType == 1) {
                    auxRect.set(sL + 4f * dip, sT + 6f * dip, sR - 4f * dip, sB - 8f * dip);
                    c.drawRoundRect(auxRect, 6f * dip, 6f * dip, dashPaint);
                    textPaint.setColor(0xFF94A3B8);
                    textPaint.setTextSize(6.5f * dip);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    c.drawText("FRAGMENT", screenRect.centerX(), sT + 17f * dip, textPaint);
                    y = sT + 25f * dip;
                }
                if (y + 18f * dip < contentBottom) {
                    fillPaint.setColor(skeletonColor);
                    auxRect.set(sL + pad, y, sR - pad, y + (isLandscape ? 12f : 22f) * dip);
                    c.drawRoundRect(auxRect, 5f * dip, 5f * dip, fillPaint);
                    y += (isLandscape ? 17f : 28f) * dip;
                }
                float rowW = drawW - pad * 2f;
                for (int r = 0; r < 3 && y + 10f * dip < contentBottom; r++) {
                    fillPaint.setColor(skeletonColor);
                    auxRect.set(sL + pad, y, sL + pad + rowW * (r == 1 ? 0.65f : 0.88f), y + 6f * dip);
                    c.drawRoundRect(auxRect, 3f * dip, 3f * dip, fillPaint);
                    y += 11f * dip;
                }
            }

            // Toolbar
            if (toolbarH > 0f) {
                fillPaint.setColor(accentColor);
                c.drawRect(sL, sT + statusH, sR, sT + statusH + toolbarH, fillPaint);
                float midY = sT + statusH + toolbarH / 2f;
                strokePaint.setColor(Color.WHITE);
                strokePaint.setStrokeWidth(1.3f * dip);
                if (drawer) {
                    // Hamburger icon
                    for (int l = -1; l <= 1; l++) {
                        float ly = midY + l * 2.8f * dip;
                        c.drawLine(sL + 6f * dip, ly, sL + 13f * dip, ly, strokePaint);
                    }
                } else {
                    // Back arrow
                    c.drawLine(sL + 6.5f * dip, midY, sL + 12f * dip, midY, strokePaint);
                    c.drawLine(sL + 6.5f * dip, midY, sL + 9f * dip, midY - 2.6f * dip, strokePaint);
                    c.drawLine(sL + 6.5f * dip, midY, sL + 9f * dip, midY + 2.6f * dip, strokePaint);
                }
                String title = screenName.isEmpty() ? "New" : screenName;
                int maxLen = isLandscape ? 14 : 9;
                if (title.length() > maxLen) {
                    title = title.substring(0, maxLen - 1) + "..";
                }
                textPaint.setColor(Color.WHITE);
                textPaint.setTextSize(isLandscape ? 6.5f * dip : 7.5f * dip);
                textPaint.setTextAlign(Paint.Align.LEFT);
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                c.drawText(title, sL + 17f * dip, midY - (fm.ascent + fm.descent) / 2f, textPaint);
            }

            // Status bar
            if (statusH > 0f) {
                fillPaint.setColor(toolbarH > 0f ? darken(accentColor, 0.80f) : 0xFF020617);
                c.drawRect(sL, sT, sR, sT + statusH, fillPaint);
                float midY = sT + statusH / 2f;
                fillPaint.setColor(0xDDFFFFFF);
                c.drawCircle(sR - 11f * dip, midY, 1.3f * dip, fillPaint);
                auxRect.set(sR - 8f * dip, midY - 1.6f * dip, sR - 4.2f * dip, midY + 1.6f * dip);
                c.drawRoundRect(auxRect, 0.8f * dip, 0.8f * dip, fillPaint);
            }

            // Drawer overlay
            if (viewType == 0 && drawer) {
                float dw = drawW * (isLandscape ? 0.36f : 0.60f);
                fillPaint.setColor(0x70000000);
                c.drawRect(sL + dw, sT + statusH, sR, contentBottom, fillPaint);
                fillPaint.setColor(isDarkUi ? 0xFF111A2C : 0xFFF8FAFC);
                c.drawRect(sL, sT + statusH, sL + dw, sB, fillPaint);
                fillPaint.setColor(accentColor);
                c.drawCircle(sL + 13f * dip, sT + statusH + 14f * dip, 6f * dip, fillPaint);
                fillPaint.setColor(skeletonColor);
                for (int i = 0; i < 3; i++) {
                    float ry = sT + statusH + 28f * dip + i * 10f * dip;
                    if (ry + 5f * dip < sB - 8f * dip) {
                        auxRect.set(sL + 7f * dip, ry, sL + dw - 8f * dip, ry + 5f * dip);
                        c.drawRoundRect(auxRect, 2.5f * dip, 2.5f * dip, fillPaint);
                    }
                }
                strokePaint.setColor(0x4464748B);
                strokePaint.setStrokeWidth(1f * dip);
                c.drawLine(sL + dw, sT + statusH, sL + dw, sB, strokePaint);
            }

            // FAB (lifts above keyboard)
            if (fab && (viewType == 0 || viewType == 1)) {
                float r = isLandscape ? 7.5f * dip : 9f * dip;
                float fx = sR - r - 6f * dip;
                float fy = contentBottom - r - (kbH > 0f ? 5f * dip : 10f * dip);
                fillPaint.setColor(0x33000000);
                c.drawCircle(fx, fy + 1.5f * dip, r, fillPaint);
                fillPaint.setColor(accentColor);
                c.drawCircle(fx, fy, r, fillPaint);
                strokePaint.setColor(Color.WHITE);
                strokePaint.setStrokeWidth(1.5f * dip);
                float arm = r * 0.44f;
                c.drawLine(fx - arm, fy, fx + arm, fy, strokePaint);
                c.drawLine(fx, fy - arm, fx, fy + arm, strokePaint);
            }

            // Modern dark QWERTY mock keyboard (ONLY when keyboardSetting == Visible)
            if (kbH > 0f) {
                float kt = sB - kbH;
                fillPaint.setColor(0xFF0F172A);
                c.drawRect(sL, kt, sR, sB, fillPaint);
                strokePaint.setColor(0xFF334155);
                strokePaint.setStrokeWidth(0.8f * dip);
                c.drawLine(sL, kt, sR, kt, strokePaint);

                int rows = isLandscape ? 3 : 4;
                int[] cols = isLandscape ? new int[]{10, 9, 5} : new int[]{10, 9, 7, 4};
                float rowGap = 2.5f * dip;
                float padX = 3f * dip;
                float padY = 3.5f * dip;
                float keyH = (kbH - padY * 2f - rowGap * (rows - 1)) / rows;
                for (int r = 0; r < rows; r++) {
                    int n = cols[r];
                    float rowY = kt + padY + r * (keyH + rowGap);
                    float usableW = drawW - padX * 2f;
                    float gap = 1.8f * dip;
                    float kw = (usableW - gap * (n - 1)) / n;
                    for (int k = 0; k < n; k++) {
                        boolean isEnter = (r == rows - 1 && k == n - 1);
                        boolean isSpace = (r == rows - 1 && n >= 4 && k == 1);
                        float left = sL + padX + k * (kw + gap);
                        float right = left + kw;
                        if (r == rows - 1) {
                            // Spacebar wider layout
                            if (k == 0) { left = sL + padX; right = left + usableW * 0.16f; }
                            else if (isSpace) { left = sL + padX + usableW * 0.19f; right = sL + padX + usableW * 0.72f; }
                            else if (isEnter) { left = sL + padX + usableW * 0.75f; right = sR - padX; }
                            else { continue; }
                        }
                        fillPaint.setColor(isEnter ? accentColor : 0xFF334155);
                        auxRect.set(left, rowY, right, rowY + keyH);
                        c.drawRoundRect(auxRect, 1.8f * dip, 1.8f * dip, fillPaint);
                    }
                }
            }

            // DialogFragment / BottomSheetDialogFragment overlays
            if (viewType == 2 || viewType == 3) {
                fillPaint.setColor(0x99020617);
                c.drawRect(screenRect, fillPaint);
                if (viewType == 2) {
                    float dw = drawW * 0.78f;
                    float dh = Math.min(drawH * 0.44f, 68f * dip);
                    auxRect.set(screenRect.centerX() - dw / 2f, screenRect.centerY() - dh / 2f,
                            screenRect.centerX() + dw / 2f, screenRect.centerY() + dh / 2f);
                    fillPaint.setColor(isDarkUi ? 0xFF1E293B : 0xFFFFFFFF);
                    c.drawRoundRect(auxRect, 8f * dip, 8f * dip, fillPaint);
                    fillPaint.setColor(skeletonColor);
                    c.drawRoundRect(new RectF(auxRect.left + 8f * dip, auxRect.top + 12f * dip,
                            auxRect.right - 14f * dip, auxRect.top + 18f * dip), 3f * dip, 3f * dip, fillPaint);
                    c.drawRoundRect(new RectF(auxRect.left + 8f * dip, auxRect.top + 24f * dip,
                            auxRect.right - 22f * dip, auxRect.top + 29f * dip), 2.5f * dip, 2.5f * dip, fillPaint);
                    fillPaint.setColor(accentColor);
                    c.drawRoundRect(new RectF(auxRect.right - 28f * dip, auxRect.bottom - 16f * dip,
                            auxRect.right - 8f * dip, auxRect.bottom - 7f * dip), 4f * dip, 4f * dip, fillPaint);
                } else {
                    float sh = drawH * 0.46f;
                    auxRect.set(sL, sB - sh, sR, sB);
                    float sr = 10f * dip;
                    sheetPath.reset();
                    sheetPath.addRoundRect(auxRect,
                            new float[]{sr, sr, sr, sr, 0f, 0f, 0f, 0f}, Path.Direction.CW);
                    fillPaint.setColor(isDarkUi ? 0xFF1E293B : 0xFFFFFFFF);
                    c.drawPath(sheetPath, fillPaint);
                    fillPaint.setColor(0xFF64748B);
                    c.drawRoundRect(new RectF(screenRect.centerX() - 12f * dip, auxRect.top + 5f * dip,
                            screenRect.centerX() + 12f * dip, auxRect.top + 7.5f * dip), 2f * dip, 2f * dip, fillPaint);
                    fillPaint.setColor(skeletonColor);
                    for (int i = 0; i < 3; i++) {
                        float ry = auxRect.top + 16f * dip + i * 11f * dip;
                        if (ry + 5f * dip < sB - 8f * dip) {
                            c.drawRoundRect(new RectF(sL + 9f * dip, ry, sR - 14f * dip, ry + 5f * dip),
                                    2.5f * dip, 2.5f * dip, fillPaint);
                        }
                    }
                }
            }

            // Gesture indicator pill inside bottom edge
            if (kbH == 0f) {
                float gw = Math.min(30f * dip, drawW * 0.28f);
                fillPaint.setColor(0x6694A3B8);
                auxRect.set(screenRect.centerX() - gw / 2f, sB - 4.5f * dip,
                        screenRect.centerX() + gw / 2f, sB - 2.6f * dip);
                c.drawRoundRect(auxRect, 1.5f * dip, 1.5f * dip, fillPaint);
            }

            // Camera cutout (Portrait only when Activity statusbar area exists)
            if (!isLandscape) {
                if ("Punch-Hole".equals(frame)) {
                    float r = 2.6f * dip;
                    float cy = statusH > 0f ? sT + statusH / 2f : sT + 6f * dip;
                    fillPaint.setColor(0xFF020617);
                    c.drawCircle(screenRect.centerX(), cy, r, fillPaint);
                    fillPaint.setColor(0xFF334155);
                    c.drawCircle(screenRect.centerX(), cy, r * 0.4f, fillPaint);
                } else if ("Dynamic Island".equals(frame)) {
                    float pw = Math.min(28f * dip, drawW * 0.28f);
                    float ph = 6.5f * dip;
                    float py = statusH > 0f ? sT + (statusH - ph) / 2f : sT + 3.5f * dip;
                    fillPaint.setColor(0xFF020617);
                    auxRect.set(screenRect.centerX() - pw / 2f, py,
                            screenRect.centerX() + pw / 2f, py + ph);
                    c.drawRoundRect(auxRect, ph / 2f, ph / 2f, fillPaint);
                    fillPaint.setColor(0xFF334155);
                    c.drawCircle(auxRect.right - ph * 0.55f, auxRect.centerY(), ph * 0.22f, fillPaint);
                }
            }

            c.restore();

            // Hardware chassis bezel mask + rim + side buttons
            bezelMask.reset();
            bezelMask.addRoundRect(outerRect, outerR, outerR, Path.Direction.CW);
            bezelMask.addRoundRect(screenRect, innerR, innerR, Path.Direction.CW);
            fillPaint.setColor(chassisColor);
            c.drawPath(bezelMask, fillPaint);

            strokePaint.setColor(rimColor);
            strokePaint.setStrokeWidth(Math.max(1f, 1.1f * dip));
            c.drawRoundRect(outerRect, outerR, outerR, strokePaint);

            if (isBezelDark && !isLandscape) {
                float ew = Math.min(22f * dip, drawW * 0.22f);
                float eh = 2.2f * dip;
                float ey = oT + (topExtra + bezel - eh) / 2f;
                fillPaint.setColor(0xFF334155);
                auxRect.set(screenRect.centerX() - ew / 2f, ey,
                        screenRect.centerX() + ew / 2f, ey + eh);
                c.drawRoundRect(auxRect, eh / 2f, eh / 2f, fillPaint);
            }

            if (!isClean && !isLandscape) {
                fillPaint.setColor(rimColor);
                float bx = oR - 0.4f * dip;
                float bw = 2f * dip;
                float vt = oT + outerRect.height() * 0.22f;
                c.drawRoundRect(new RectF(bx, vt, bx + bw, vt + 18f * dip), 1f * dip, 1f * dip, fillPaint);
                c.drawRoundRect(new RectF(bx, vt + 23f * dip, bx + bw, vt + 34f * dip), 1f * dip, 1f * dip, fillPaint);
            }

            // Bottom status pill: orientation / keyboard indicator
            String badge = isLandscape ? "LANDSCAPE"
                    : orientation == 0 ? "PORTRAIT"
                    : "AUTO";
            if (viewType == 0 && keyboardSetting == 1) {
                badge = badge + " + KB";
            } else if (viewType == 0 && keyboardSetting == 2) {
                badge = badge + " · NO KB";
            }
            textPaint.setTextSize(7.2f * dip);
            textPaint.setTextAlign(Paint.Align.CENTER);
            float tw = textPaint.measureText(badge);
            float bwPill = Math.min(vw - 12f * dip, tw + 14f * dip);
            float pillTop = vh - padBottom - badgeH;
            auxRect.set((vw - bwPill) / 2f, pillTop, (vw + bwPill) / 2f, pillTop + badgeH);
            fillPaint.setColor(badgeBgColor);
            c.drawRoundRect(auxRect, badgeH / 2f, badgeH / 2f, fillPaint);
            strokePaint.setColor(rimColor);
            strokePaint.setStrokeWidth(0.8f * dip);
            c.drawRoundRect(auxRect, badgeH / 2f, badgeH / 2f, strokePaint);
            textPaint.setColor(badgeTextColor);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            c.drawText(badge, auxRect.centerX(), auxRect.centerY() - (fm.ascent + fm.descent) / 2f, textPaint);
        }

        private static int darken(int color, float factor) {
            int r = Math.max(0, Math.min(255, Math.round(Color.red(color) * factor)));
            int g = Math.max(0, Math.min(255, Math.round(Color.green(color) * factor)));
            int b = Math.max(0, Math.min(255, Math.round(Color.blue(color) * factor)));
            return Color.argb(Color.alpha(color), r, g, b);
        }
    }
}
