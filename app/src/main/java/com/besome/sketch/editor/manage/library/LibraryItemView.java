package com.besome.sketch.editor.manage.library;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.widget.ImageViewCompat;

import com.besome.sketch.beans.ProjectLibraryBean;
import com.google.android.material.divider.MaterialDivider;

import a.a.a.wB;
import pro.sketchware.R;
import pro.sketchware.khstudio.ide.KhStudioTheme;

public class LibraryItemView extends FrameLayout {
    public final ViewGroup container;
    public final View iconContainer;
    public final ImageView icon;
    public final TextView title;
    public final TextView description;
    public final TextView enabled;
    public final TextView counter;
    public final TextView chevron;
    public final MaterialDivider divider;
    protected final Context context;

    public LibraryItemView(Context context) {
        super(context);
        this.context = context;

        wB.a(context, this, R.layout.manage_library_base_item);
        container = findViewById(R.id.container);
        iconContainer = findViewById(R.id.icon_container);
        icon = findViewById(R.id.lib_icon);
        title = findViewById(R.id.lib_title);
        description = findViewById(R.id.lib_desc);
        enabled = findViewById(R.id.tv_enable);
        counter = findViewById(R.id.tv_counter);
        chevron = findViewById(R.id.iv_chevron);
        divider = findViewById(R.id.divider);

        setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        container.setBackground(KhStudioTheme.rippleRect(context, Color.TRANSPARENT, 0, 0, 0));
        title.setTextColor(KhStudioTheme.textPrimary(context));
        description.setTextColor(KhStudioTheme.textSecondary(context));
        chevron.setTextColor(KhStudioTheme.textMuted(context));
        divider.setDividerColor(KhStudioTheme.border(context));
        applyNeutralIconBox();
        applyStateStyle(false);
    }

    public void setData(@Nullable ProjectLibraryBean projectLibraryBean) {
        if (projectLibraryBean == null) return;
        boolean enabledChecked = ProjectLibraryBean.LIB_USE_Y.equals(projectLibraryBean.useYn);
        CharSequence enabledLabel = enabledChecked ? "ON" : "OFF";

        icon.setImageResource(ProjectLibraryBean.getLibraryIcon(projectLibraryBean.libType));
        title.setText(ProjectLibraryBean.getLibraryResName(projectLibraryBean.libType));
        description.setText(ProjectLibraryBean.getLibraryResDesc(projectLibraryBean.libType));
        enabled.setText(enabledLabel);
        enabled.setSelected(enabledChecked);
        applyStateStyle(enabledChecked);
    }

    public void applyStateStyle(boolean isEnabled) {
        applyStateStyle(isEnabled, false);
    }

    public void applyStateStyle(boolean isEnabled, boolean warningAccent) {
        int strokeW = Math.max(1, KhStudioTheme.dp(context, 1));
        int pillRadius = KhStudioTheme.dp(context, 16);
        int iconRadius = KhStudioTheme.dp(context, 12);

        if (isEnabled && warningAccent) {
            boolean dark = KhStudioTheme.isDark(context);
            int bg = dark ? 0xFF2E2411 : 0xFFFEF3C7;
            int border = dark ? 0xFF6B4F1D : 0xFFFCD34D;
            int fg = dark ? 0xFFFCD34D : 0xFFB45309;
            enabled.setTextColor(fg);
            enabled.setBackground(KhStudioTheme.roundRect(bg, border, strokeW, pillRadius));
            iconContainer.setBackground(KhStudioTheme.roundRect(bg, border, strokeW, iconRadius));
            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(fg));
        } else if (isEnabled) {
            enabled.setTextColor(KhStudioTheme.greenText(context));
            enabled.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.greenBg(context),
                    KhStudioTheme.greenBorder(context),
                    strokeW,
                    pillRadius));
            iconContainer.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.blueBg(context),
                    KhStudioTheme.blueBorder(context),
                    strokeW,
                    iconRadius));
            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(KhStudioTheme.accent(context)));
        } else {
            enabled.setTextColor(KhStudioTheme.textMuted(context));
            enabled.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.surfaceAlt(context),
                    KhStudioTheme.border(context),
                    strokeW,
                    pillRadius));
            applyNeutralIconBox();
        }
    }

    private void applyNeutralIconBox() {
        int strokeW = Math.max(1, KhStudioTheme.dp(context, 1));
        iconContainer.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surfaceAlt(context),
                KhStudioTheme.border(context),
                strokeW,
                KhStudioTheme.dp(context, 12)));
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(KhStudioTheme.textSecondary(context)));
    }

    public void setHideEnabled() {
        enabled.setVisibility(View.GONE);
        chevron.setVisibility(View.VISIBLE);
        applyNeutralIconBox();
    }

    public void setCounterBadge(@Nullable String text) {
        setCounterBadge(text, false);
    }

    public void setCounterBadge(@Nullable String text, boolean warningStyle) {
        if (text == null || text.isEmpty()) {
            counter.setVisibility(View.GONE);
            return;
        }
        int strokeW = Math.max(1, KhStudioTheme.dp(context, 1));
        counter.setVisibility(View.VISIBLE);
        counter.setText(text);
        if (warningStyle) {
            boolean dark = KhStudioTheme.isDark(context);
            int bg = dark ? 0xFF2E2411 : 0xFFFEF3C7;
            int border = dark ? 0xFF6B4F1D : 0xFFFCD34D;
            int fg = dark ? 0xFFFCD34D : 0xFFB45309;
            counter.setTextColor(fg);
            counter.setBackground(KhStudioTheme.roundRect(bg, border, strokeW, KhStudioTheme.dp(context, 12)));
        } else {
            counter.setTextColor(KhStudioTheme.blueText(context));
            counter.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.blueBg(context),
                    KhStudioTheme.blueBorder(context),
                    strokeW,
                    KhStudioTheme.dp(context, 12)));
        }
    }

    public void showDivider(boolean showDivider) {
        divider.setVisibility(showDivider ? View.VISIBLE : View.GONE);
    }

    @Override
    public void setOnClickListener(View.OnClickListener listener) {
        container.setOnClickListener(listener);
    }

    @Override
    public Object getTag() {
        return container.getTag();
    }

    @Override
    public void setTag(Object tag) {
        container.setTag(tag);
    }
}
