package pro.sketchware.khstudio.ide;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;

import androidx.core.view.WindowInsetsControllerCompat;

import pro.sketchware.utility.ThemeUtils;

public final class KhStudioTheme {

    private KhStudioTheme() {}

    public static boolean isDark(Context ctx) {
        return ThemeUtils.isDarkThemeEnabled(ctx);
    }

    // Core surfaces & borders (selaras dengan ProjectsStoreFragment)
    public static int bg(Context c) {
        return isDark(c) ? Color.parseColor("#0A0E17") : Color.parseColor("#F7F9FC");
    }

    public static int surface(Context c) {
        return isDark(c) ? Color.parseColor("#101726") : Color.parseColor("#FFFFFF");
    }

    public static int surfaceAlt(Context c) {
        return isDark(c) ? Color.parseColor("#172033") : Color.parseColor("#EBF0F7");
    }

    public static int consoleBg(Context c) {
        return isDark(c) ? Color.parseColor("#0D1320") : Color.parseColor("#F1F5F9");
    }

    public static int border(Context c) {
        return isDark(c) ? Color.parseColor("#26334D") : Color.parseColor("#DCE3EE");
    }

    public static int borderStrong(Context c) {
        return isDark(c) ? Color.parseColor("#334466") : Color.parseColor("#C6D1E1");
    }

    // Text
    public static int textPrimary(Context c) {
        return isDark(c) ? Color.parseColor("#F3F6FA") : Color.parseColor("#111827");
    }

    public static int textSecondary(Context c) {
        return isDark(c) ? Color.parseColor("#8FA0B5") : Color.parseColor("#5A6577");
    }

    public static int textMuted(Context c) {
        return isDark(c) ? Color.parseColor("#6B7B93") : Color.parseColor("#64748B");
    }

    // Brand Accent
    public static int accent(Context c) {
        return isDark(c) ? Color.parseColor("#3B82F6") : Color.parseColor("#2563EB");
    }

    public static int ripple(Context c) {
        return isDark(c) ? Color.parseColor("#28FFFFFF") : Color.parseColor("#18000000");
    }

    // Tonal Card Accents (Snapshot / Clean / NDK / Python)
    public static int blueBg(Context c) {
        return isDark(c) ? Color.parseColor("#13233F") : Color.parseColor("#EFF6FF");
    }

    public static int blueBorder(Context c) {
        return isDark(c) ? Color.parseColor("#2563EB") : Color.parseColor("#BFDBFE");
    }

    public static int blueText(Context c) {
        return isDark(c) ? Color.parseColor("#93C5FD") : Color.parseColor("#1D4ED8");
    }

    public static int redBg(Context c) {
        return isDark(c) ? Color.parseColor("#2B161C") : Color.parseColor("#FEF2F2");
    }

    public static int redBorder(Context c) {
        return isDark(c) ? Color.parseColor("#991B1B") : Color.parseColor("#FECACA");
    }

    public static int redText(Context c) {
        return isDark(c) ? Color.parseColor("#FCA5A5") : Color.parseColor("#B91C1C");
    }

    public static int cyanBg(Context c) {
        return isDark(c) ? Color.parseColor("#102537") : Color.parseColor("#F0F9FF");
    }

    public static int cyanBorder(Context c) {
        return isDark(c) ? Color.parseColor("#0284C7") : Color.parseColor("#BAE6FD");
    }

    public static int cyanText(Context c) {
        return isDark(c) ? Color.parseColor("#7DD3FC") : Color.parseColor("#0369A1");
    }

    public static int greenBg(Context c) {
        return isDark(c) ? Color.parseColor("#0E2921") : Color.parseColor("#ECFDF5");
    }

    public static int greenBorder(Context c) {
        return isDark(c) ? Color.parseColor("#059669") : Color.parseColor("#A7F3D0");
    }

    public static int greenText(Context c) {
        return isDark(c) ? Color.parseColor("#6EE7B7") : Color.parseColor("#047857");
    }

    // Syntax colors (GitHub Dark / GitHub Light)
    public static int synKeyword(Context c) {
        return isDark(c) ? Color.parseColor("#FF7B72") : Color.parseColor("#CF222E");
    }

    public static int synBuiltin(Context c) {
        return isDark(c) ? Color.parseColor("#79C0FF") : Color.parseColor("#0550AE");
    }

    public static int synDecorator(Context c) {
        return isDark(c) ? Color.parseColor("#D2A8FF") : Color.parseColor("#8250DF");
    }

    public static int synString(Context c) {
        return isDark(c) ? Color.parseColor("#A5D6FF") : Color.parseColor("#0A3069");
    }

    public static int synNumber(Context c) {
        return isDark(c) ? Color.parseColor("#79C0FF") : Color.parseColor("#0550AE");
    }

    public static int synComment(Context c) {
        return isDark(c) ? Color.parseColor("#8B949E") : Color.parseColor("#6E7781");
    }

    public static int synFunc(Context c) {
        return isDark(c) ? Color.parseColor("#D2A8FF") : Color.parseColor("#8250DF");
    }

    // Helpers
    public static GradientDrawable roundRect(int fill, int stroke, int strokeW, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        if (strokeW > 0) d.setStroke(strokeW, stroke);
        d.setCornerRadius(radius);
        return d;
    }

    public static RippleDrawable rippleRect(Context c, int fill, int stroke, int strokeW, int radius) {
        GradientDrawable content = roundRect(fill, stroke, strokeW, radius);
        GradientDrawable mask = roundRect(Color.WHITE, 0, 0, radius);
        return new RippleDrawable(ColorStateList.valueOf(ripple(c)), content, mask);
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(border(c));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    @SuppressWarnings("deprecation")
    public static void applySystemBars(Window window, Context ctx) {
        if (window == null || ctx == null) return;
        boolean dark = isDark(ctx);
        View decor = window.getDecorView();
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, decor);
        controller.setAppearanceLightStatusBars(!dark);
        controller.setAppearanceLightNavigationBars(!dark);
        if (Build.VERSION.SDK_INT < 35) {
            int barColor = surface(ctx);
            window.setStatusBarColor(barColor);
            window.setNavigationBarColor(bg(ctx));
        }
    }

    public static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }
}
