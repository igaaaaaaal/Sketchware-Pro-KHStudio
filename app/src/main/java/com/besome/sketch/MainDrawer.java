package com.besome.sketch;

import static com.google.android.material.theme.overlay.MaterialThemeOverlay.wrap;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.besome.sketch.help.ProgramInfoActivity;
import com.besome.sketch.tools.NewKeyStoreActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.navigation.NavigationView;

import a.a.a.UiUtils;
import dev.chrisbanes.insetter.Insetter;
import dev.chrisbanes.insetter.Side;
import mod.hilal.saif.activities.tools.AppSettings;
import pro.sketchware.R;
import pro.sketchware.activities.about.AboutActivity;
import pro.sketchware.activities.main.activities.MainActivity;
import pro.sketchware.khstudio.ide.KhStudioBootstrapManager;
import pro.sketchware.khstudio.ide.KhStudioTerminalActivity;
import pro.sketchware.khstudio.ide.KhStudioTheme;
import pro.sketchware.utility.UI;

public class MainDrawer extends NavigationView {
    private static final int DEF_STYLE_RES = R.style.Widget_SketchwarePro_NavigationView_Main;

    private LinearLayout headerShellChip;
    private View headerShellDot;
    private TextView headerShellText;
    private FrameLayout terminalIconBox;
    private ImageView terminalIconView;
    private TextView terminalBadge;
    private View footerStatusDot;

    public MainDrawer(@NonNull Context context) {
        this(context, null);
    }

    public MainDrawer(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, R.attr.navigationViewStyle);
    }

    public MainDrawer(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(wrap(context, attrs, defStyleAttr, DEF_STYLE_RES), attrs, defStyleAttr);
        context = getContext();

        var layoutDirection = context.getResources().getConfiguration().getLayoutDirection();
        Insetter.builder()
                .margin(WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.navigationBars(),
                        Side.create(layoutDirection == LAYOUT_DIRECTION_LTR,
                                false, layoutDirection == LAYOUT_DIRECTION_RTL, false))
                .applyToView(this);

        // Preserve menu resource & IDs for compatibility with NavigationView callers
        inflateMenu(R.menu.main_drawer_menu);
        setNavigationItemSelectedListener(item -> {
            handleItemClick(item.getItemId());
            return false;
        });

        // Hide default NavigationMenuView so the custom KHStudio layout owns the full drawer surface
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).setVisibility(View.GONE);
        }

        if (!isInEditMode()) {
            setBackgroundColor(KhStudioTheme.bg(context));
            buildDrawerUi(context);
            refreshRuntimeBadges(context);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!isInEditMode()) {
            refreshRuntimeBadges(getContext());
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus && !isInEditMode()) {
            refreshRuntimeBadges(getContext());
        }
    }

    private void buildDrawerUi(Context ctx) {
        int dp1 = KhStudioTheme.dp(ctx, 1);

        LinearLayout drawerRoot = new LinearLayout(ctx);
        drawerRoot.setOrientation(LinearLayout.VERTICAL);
        drawerRoot.setBackgroundColor(KhStudioTheme.bg(ctx));

        // 1. Header
        ViewGroup headerView = (ViewGroup) LayoutInflater.from(ctx).inflate(R.layout.main_drawer_header, drawerRoot, false);
        View overlapper = headerView.findViewById(R.id.status_bar_overlapper);
        if (overlapper != null) {
            overlapper.setVisibility(View.GONE);
        }
        Insetter.builder()
                .padding(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout(), Side.TOP)
                .applyToView(headerView);
        styleHeader(ctx, headerView);
        drawerRoot.addView(headerView);

        // 2. Scrollable grouped menu
        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(false);

        LinearLayout menuContainer = new LinearLayout(ctx);
        menuContainer.setOrientation(LinearLayout.VERTICAL);
        menuContainer.setPadding(
                KhStudioTheme.dp(ctx, 12),
                KhStudioTheme.dp(ctx, 4),
                KhStudioTheme.dp(ctx, 12),
                KhStudioTheme.dp(ctx, 16));

        menuContainer.addView(makeSectionLabel(ctx, "WORKSPACE & TOOLS"));

        // Terminal row (with live bash/sh badge)
        LinearLayout terminalRow = makeNavItem(
                ctx,
                R.id.khstudio_terminal,
                R.drawable.ic_mtrl_terminal,
                "KHStudio Terminal",
                "Built-in Linux & Android shell",
                KhStudioTheme.cyanBg(ctx),
                KhStudioTheme.cyanBorder(ctx),
                KhStudioTheme.cyanText(ctx),
                true);
        menuContainer.addView(terminalRow, navItemLp(ctx));

        menuContainer.addView(makeNavItem(
                ctx,
                R.id.create_release_keystore,
                R.drawable.ic_mtrl_key,
                ctx.getString(R.string.common_word_create_keystore),
                "Generate APK signing keys",
                KhStudioTheme.blueBg(ctx),
                KhStudioTheme.blueBorder(ctx),
                KhStudioTheme.blueText(ctx),
                false), navItemLp(ctx));

        menuContainer.addView(makeNavItem(
                ctx,
                R.id.app_settings,
                R.drawable.ic_mtrl_settings,
                ctx.getString(R.string.common_word_settings),
                "IDE, editor & build preferences",
                KhStudioTheme.surfaceAlt(ctx),
                KhStudioTheme.border(ctx),
                KhStudioTheme.textSecondary(ctx),
                false), navItemLp(ctx));

        // Divider between groups
        View groupDivider = new View(ctx);
        groupDivider.setBackgroundColor(KhStudioTheme.border(ctx));
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp1);
        divLp.setMargins(
                KhStudioTheme.dp(ctx, 4),
                KhStudioTheme.dp(ctx, 10),
                KhStudioTheme.dp(ctx, 4),
                KhStudioTheme.dp(ctx, 10));
        menuContainer.addView(groupDivider, divLp);

        menuContainer.addView(makeSectionLabel(ctx, "PROJECT & ABOUT"));

        menuContainer.addView(makeNavItem(
                ctx,
                R.id.changelog,
                R.drawable.ic_mtrl_update,
                ctx.getString(R.string.about_changelog_title),
                "Latest updates & fixes",
                KhStudioTheme.cyanBg(ctx),
                KhStudioTheme.cyanBorder(ctx),
                KhStudioTheme.cyanText(ctx),
                false), navItemLp(ctx));

        menuContainer.addView(makeNavItem(
                ctx,
                R.id.about_team,
                R.drawable.ic_mtrl_team,
                ctx.getString(R.string.msg_about_the_team),
                "Contributors & credits",
                KhStudioTheme.surfaceAlt(ctx),
                KhStudioTheme.border(ctx),
                KhStudioTheme.textSecondary(ctx),
                false), navItemLp(ctx));

        menuContainer.addView(makeNavItem(
                ctx,
                R.id.program_info,
                R.drawable.ic_mtrl_info,
                ctx.getString(R.string.common_word_app_information),
                "Version, storage & diagnostics",
                KhStudioTheme.surfaceAlt(ctx),
                KhStudioTheme.border(ctx),
                KhStudioTheme.textSecondary(ctx),
                false), navItemLp(ctx));

        scroll.addView(menuContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        drawerRoot.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 3. Pinned footer
        LinearLayout footer = buildFooter(ctx);
        drawerRoot.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addView(drawerRoot, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Subtle vertical edge border between drawer and main screen (RTL-safe)
        View endBorder = new View(ctx);
        endBorder.setBackgroundColor(KhStudioTheme.border(ctx));
        addView(endBorder, new FrameLayout.LayoutParams(
                dp1, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));
    }

    private void styleHeader(Context ctx, ViewGroup headerView) {
        int dp1 = KhStudioTheme.dp(ctx, 1);

        MaterialCardView card = headerView.findViewById(R.id.drawer_header_card);
        card.setCardBackgroundColor(KhStudioTheme.surface(ctx));
        card.setStrokeColor(KhStudioTheme.border(ctx));
        card.setStrokeWidth(dp1);

        FrameLayout logoFrame = headerView.findViewById(R.id.drawer_logo_frame);
        logoFrame.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.bg(ctx),
                KhStudioTheme.borderStrong(ctx),
                dp1,
                KhStudioTheme.dp(ctx, 13)));

        TextView title = headerView.findViewById(R.id.drawer_title);
        title.setTextColor(KhStudioTheme.textPrimary(ctx));

        TextView subtitle = headerView.findViewById(R.id.drawer_subtitle);
        subtitle.setTextColor(KhStudioTheme.textSecondary(ctx));

        TextView badgeIde = headerView.findViewById(R.id.drawer_badge_ide);
        badgeIde.setTextColor(KhStudioTheme.blueText(ctx));
        badgeIde.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.blueBg(ctx),
                KhStudioTheme.blueBorder(ctx),
                dp1,
                KhStudioTheme.dp(ctx, 99)));

        TextView chipKotlin = headerView.findViewById(R.id.drawer_chip_kotlin);
        chipKotlin.setTextColor(KhStudioTheme.blueText(ctx));
        chipKotlin.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.blueBg(ctx),
                KhStudioTheme.blueBorder(ctx),
                dp1,
                KhStudioTheme.dp(ctx, 99)));

        headerShellChip = headerView.findViewById(R.id.drawer_chip_shell);
        headerShellDot = headerView.findViewById(R.id.drawer_shell_dot);
        headerShellText = headerView.findViewById(R.id.drawer_shell_text);

        View divider = headerView.findViewById(R.id.drawer_header_divider);
        divider.setBackgroundColor(KhStudioTheme.border(ctx));
    }

    private TextView makeSectionLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(KhStudioTheme.textMuted(ctx));
        tv.setTextSize(10f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        tv.setPadding(
                KhStudioTheme.dp(ctx, 8),
                KhStudioTheme.dp(ctx, 2),
                KhStudioTheme.dp(ctx, 8),
                KhStudioTheme.dp(ctx, 6));
        return tv;
    }

    private LinearLayout.LayoutParams navItemLp(Context ctx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = KhStudioTheme.dp(ctx, 4);
        return lp;
    }

    private LinearLayout makeNavItem(
            Context ctx,
            @IdRes int id,
            @DrawableRes int iconRes,
            String titleText,
            String subtitleText,
            int iconBgColor,
            int iconBorderColor,
            int iconTintColor,
            boolean isTerminalItem) {
        int dp1 = KhStudioTheme.dp(ctx, 1);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(KhStudioTheme.dp(ctx, 54));
        row.setPadding(
                KhStudioTheme.dp(ctx, 10),
                KhStudioTheme.dp(ctx, 8),
                KhStudioTheme.dp(ctx, 10),
                KhStudioTheme.dp(ctx, 8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(KhStudioTheme.rippleRect(
                ctx,
                isTerminalItem ? KhStudioTheme.surface(ctx) : Color.TRANSPARENT,
                isTerminalItem ? KhStudioTheme.border(ctx) : Color.TRANSPARENT,
                isTerminalItem ? dp1 : 0,
                KhStudioTheme.dp(ctx, 14)));
        row.setOnClickListener(v -> handleItemClick(id));

        // Tonal icon box
        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(KhStudioTheme.roundRect(
                iconBgColor,
                iconBorderColor,
                dp1,
                KhStudioTheme.dp(ctx, 11)));
        ImageView iv = new ImageView(ctx);
        Drawable drawable = AppCompatResources.getDrawable(ctx, iconRes);
        if (drawable != null) {
            drawable = DrawableCompat.wrap(drawable.mutate());
            DrawableCompat.setTint(drawable, iconTintColor);
            iv.setImageDrawable(drawable);
        }
        int iconSize = KhStudioTheme.dp(ctx, 18);
        iconBox.addView(iv, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        int boxSize = KhStudioTheme.dp(ctx, 36);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(boxSize, boxSize);
        boxLp.setMarginEnd(KhStudioTheme.dp(ctx, 12));
        row.addView(iconBox, boxLp);

        // Text column
        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(titleText);
        tvTitle.setTextColor(KhStudioTheme.textPrimary(ctx));
        tvTitle.setTextSize(13.5f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(tvTitle);

        TextView tvSub = new TextView(ctx);
        tvSub.setText(subtitleText);
        tvSub.setTextColor(KhStudioTheme.textSecondary(ctx));
        tvSub.setTextSize(11f);
        tvSub.setSingleLine(true);
        tvSub.setEllipsize(TextUtils.TruncateAt.END);
        tvSub.setPadding(0, KhStudioTheme.dp(ctx, 1), 0, 0);
        textCol.addView(tvSub);

        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMarginEnd(KhStudioTheme.dp(ctx, 8));
        row.addView(textCol, colLp);

        if (isTerminalItem) {
            terminalIconBox = iconBox;
            terminalIconView = iv;

            terminalBadge = new TextView(ctx);
            terminalBadge.setTextSize(9.5f);
            terminalBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            terminalBadge.setPadding(
                    KhStudioTheme.dp(ctx, 7),
                    KhStudioTheme.dp(ctx, 2),
                    KhStudioTheme.dp(ctx, 7),
                    KhStudioTheme.dp(ctx, 2));
            row.addView(terminalBadge, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            TextView chevron = new TextView(ctx);
            chevron.setText("›");
            chevron.setTextColor(KhStudioTheme.textMuted(ctx));
            chevron.setTextSize(18f);
            chevron.setIncludeFontPadding(false);
            chevron.setPadding(KhStudioTheme.dp(ctx, 2), 0, KhStudioTheme.dp(ctx, 2), 0);
            row.addView(chevron, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        return row;
    }

    private LinearLayout buildFooter(Context ctx) {
        LinearLayout footer = new LinearLayout(ctx);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setBackgroundColor(KhStudioTheme.consoleBg(ctx));

        View topLine = new View(ctx);
        topLine.setBackgroundColor(KhStudioTheme.border(ctx));
        footer.addView(topLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, KhStudioTheme.dp(ctx, 1)));

        LinearLayout inner = new LinearLayout(ctx);
        inner.setOrientation(LinearLayout.HORIZONTAL);
        inner.setGravity(Gravity.CENTER_VERTICAL);
        inner.setPadding(
                KhStudioTheme.dp(ctx, 16),
                KhStudioTheme.dp(ctx, 12),
                KhStudioTheme.dp(ctx, 16),
                KhStudioTheme.dp(ctx, 12));

        footerStatusDot = new View(ctx);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                KhStudioTheme.dp(ctx, 6), KhStudioTheme.dp(ctx, 6));
        dotLp.setMarginEnd(KhStudioTheme.dp(ctx, 7));
        inner.addView(footerStatusDot, dotLp);

        String ver = getAppVersionName(ctx).trim();
        while (ver.startsWith("v") || ver.startsWith("V")) {
            ver = ver.substring(1).trim();
        }
        TextView versionLabel = new TextView(ctx);
        versionLabel.setText(TextUtils.isEmpty(ver) ? "KHStudio Code" : "KHStudio v" + ver);
        versionLabel.setTextColor(KhStudioTheme.textSecondary(ctx));
        versionLabel.setTextSize(11f);
        versionLabel.setSingleLine(true);
        versionLabel.setEllipsize(TextUtils.TruncateAt.END);
        inner.addView(versionLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView ktTag = new TextView(ctx);
        ktTag.setText("Kotlin 2.3.21");
        ktTag.setTextColor(KhStudioTheme.textMuted(ctx));
        ktTag.setTextSize(10f);
        ktTag.setTypeface(Typeface.MONOSPACE);
        ktTag.setSingleLine(true);
        inner.addView(ktTag, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        footer.addView(inner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Insetter.builder()
                .padding(WindowInsetsCompat.Type.navigationBars(), Side.BOTTOM)
                .applyToView(footer);

        return footer;
    }

    private void refreshRuntimeBadges(Context ctx) {
        if (headerShellChip == null || headerShellDot == null || headerShellText == null) {
            return;
        }
        boolean hasLinux = false;
        try {
            hasLinux = KhStudioBootstrapManager.isInstalled(ctx);
        } catch (Throwable ignored) {
        }

        int dp1 = KhStudioTheme.dp(ctx, 1);
        int dp99 = KhStudioTheme.dp(ctx, 99);
        int bg = hasLinux ? KhStudioTheme.greenBg(ctx) : KhStudioTheme.cyanBg(ctx);
        int border = hasLinux ? KhStudioTheme.greenBorder(ctx) : KhStudioTheme.cyanBorder(ctx);
        int fg = hasLinux ? KhStudioTheme.greenText(ctx) : KhStudioTheme.cyanText(ctx);

        headerShellChip.setBackground(KhStudioTheme.roundRect(bg, border, dp1, dp99));
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(fg);
        headerShellDot.setBackground(dot);
        headerShellText.setText(hasLinux ? "bash ready" : "sh shell");
        headerShellText.setTextColor(fg);

        if (terminalIconBox != null && terminalIconView != null && terminalBadge != null) {
            terminalIconBox.setBackground(KhStudioTheme.roundRect(
                    bg, border, dp1, KhStudioTheme.dp(ctx, 11)));
            Drawable d = terminalIconView.getDrawable();
            if (d != null) {
                d = DrawableCompat.wrap(d.mutate());
                DrawableCompat.setTint(d, fg);
                terminalIconView.setImageDrawable(d);
            }
            terminalBadge.setText(hasLinux ? "bash" : "sh");
            terminalBadge.setTextColor(fg);
            terminalBadge.setBackground(KhStudioTheme.roundRect(bg, border, dp1, dp99));
        }

        if (footerStatusDot != null) {
            GradientDrawable fDot = new GradientDrawable();
            fDot.setShape(GradientDrawable.OVAL);
            fDot.setColor(hasLinux ? KhStudioTheme.greenText(ctx) : KhStudioTheme.accent(ctx));
            footerStatusDot.setBackground(fDot);
        }
    }

    private String getAppVersionName(Context ctx) {
        try {
            PackageInfo info = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return info.versionName != null ? info.versionName : "";
        } catch (Exception e) {
            return "";
        }
    }

    private void handleItemClick(@IdRes int id) {
        if (getParent() instanceof DrawerLayout) {
            ((DrawerLayout) getParent()).closeDrawer(this);
        }
        initializeSocialLinks(id);
        initializeDrawerItems(id);
    }

    private void initializeSocialLinks(@IdRes int id) {
        if (!UiUtils.a()) {
            @StringRes int url = -1;
            // Social links & SwAssist dihapus di KHStudio Code

            if (url != -1) {
                openUrl(getContext().getString(url));
            }
        }
    }

    private void initializeDrawerItems(@IdRes int id) {
        Activity activity = unwrap(getContext());
        if (activity == null) return;

        if (id == R.id.about_team) {
            Intent intent = new Intent(activity, AboutActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else if (id == R.id.changelog) {
            Intent intent = new Intent(activity, AboutActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra("select", "changelog");
            activity.startActivity(intent);
        } else if (id == R.id.program_info) {
            Intent intent = new Intent(activity, ProgramInfoActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            if (activity instanceof MainActivity) {
                ((MainActivity) activity).programInfoLauncher.launch(intent);
            } else {
                activity.startActivity(intent);
            }
        } else if (id == R.id.khstudio_terminal) {
            Intent intent = new Intent(activity, KhStudioTerminalActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else if (id == R.id.app_settings) {
            Intent intent = new Intent(activity, AppSettings.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else if (id == R.id.create_release_keystore) {
            Intent intent = new Intent(activity, NewKeyStoreActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        }
    }

    private void openUrl(String url) {
        Activity activity = unwrap(getContext());
        if (activity == null) return;
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        activity.startActivity(intent);
    }

    @Nullable
    private Activity unwrap(Context context) {
        while (!(context instanceof Activity) && context instanceof ContextWrapper) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        return context instanceof Activity ? (Activity) context : null;
    }
}
