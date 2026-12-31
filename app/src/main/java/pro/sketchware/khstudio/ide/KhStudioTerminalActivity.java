package pro.sketchware.khstudio.ide;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

import java.io.File;

public class KhStudioTerminalActivity extends AppCompatActivity implements TerminalViewClient, TerminalSessionClient {

    public static final String EXTRA_SC_ID = "extra_sc_id";

    private static final String PREFS_NAME = "khstudio_terminal_prefs";
    private static final String KEY_TEXT_SIZE = "text_size_sp";
    private static final String KEY_EXTRA_KEYS_VISIBLE = "extra_keys_visible";

    // Palette
    private static final String BG_TERMINAL = "#0B0F17";
    private static final String BG_SURFACE = "#121824";
    private static final String BG_DIALOG = "#161D2B";
    private static final String BG_KEY = "#1C2433";
    private static final String BG_PILL = "#1E2738";
    private static final String BG_ACTIVE = "#3B2B11";
    private static final String BORDER = "#242F42";
    private static final String BORDER_KEY = "#2D3A50";
    private static final String BORDER_GOLD = "#B88424";
    private static final String TEXT_PRIMARY = "#F1F5F9";
    private static final String TEXT_SECONDARY = "#94A3B8";
    private static final String TEXT_HINT = "#64748B";
    private static final String TEXT_GOLD = "#F5C96B";
    private static final String TEXT_DANGER = "#FCA5A5";
    private static final String RIPPLE_COLOR = "#2AFFFFFF";

    private static final String BG_SH = "#1A2538";
    private static final String FG_SH = "#93C5FD";
    private static final String STROKE_SH = "#2F4364";
    private static final String DOT_SH = "#60A5FA";

    private static final String BG_BASH = "#0F2E24";
    private static final String FG_BASH = "#6EE7B7";
    private static final String STROKE_BASH = "#1F5A45";
    private static final String DOT_BASH = "#34D399";

    private LinearLayout root;
    private LinearLayout toolbar;
    private FrameLayout terminalContainer;
    private TerminalView terminalView;
    private LinearLayout keysPanel;
    private View keysDivider;
    private TextView zoomHud;
    private TextView pathLabel;
    private LinearLayout modeBadge;
    private View modeDot;
    private TextView modeText;
    private TextView btnBootstrap;

    private FrameLayout keyCtrl;
    private TextView lblCtrl;
    private FrameLayout keyAlt;
    private TextView lblAlt;

    private TerminalSession session;
    private File currentWorkDir;
    private SharedPreferences prefs;

    private boolean ctrlPressed = false;
    private boolean altPressed = false;
    private boolean extraKeysVisible = true;
    private float textSizeSp = 12f;

    private final Runnable hideZoomHud = () -> {
        if (zoomHud != null) {
            zoomHud.animate().alpha(0f).setDuration(180)
                    .withEndAction(() -> zoomHud.setVisibility(View.GONE))
                    .start();
        }
    };

    private final Runnable showKbRunnable = () -> {
        if (!isFinishing() && !isDestroyed()) {
            showKeyboard();
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        textSizeSp = clampTextSize(prefs.getFloat(KEY_TEXT_SIZE, 12f));
        extraKeysVisible = prefs.getBoolean(KEY_EXTRA_KEYS_VISIBLE, true);

        configureWindowBars();

        String scId = getIntent().getStringExtra(EXTRA_SC_ID);
        currentWorkDir = resolveWorkDir(scId);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(BG_TERMINAL));

        buildToolbar();
        root.addView(toolbar);
        root.addView(divider(BORDER));

        buildTerminalCanvas();
        root.addView(terminalContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        keysDivider = divider(BORDER);
        root.addView(keysDivider);

        buildExtraKeysPanel();
        root.addView(keysPanel);
        updateExtraKeysVisibility(false);

        setContentView(root);
        applyInsetsIfNeeded();

        startSession(currentWorkDir);
        terminalView.postDelayed(showKbRunnable, 220);
    }

    private void configureWindowBars() {
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
            setSystemBarColors(Color.TRANSPARENT, Color.TRANSPARENT);
            getWindow().setNavigationBarContrastEnforced(false);
        } else {
            int barColor = Color.parseColor(BG_SURFACE);
            setSystemBarColors(barColor, barColor);
        }
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }
    }

    @SuppressWarnings("deprecation")
    private void setSystemBarColors(int statusColor, int navColor) {
        getWindow().setStatusBarColor(statusColor);
        getWindow().setNavigationBarColor(navColor);
    }

    private void applyInsetsIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return;
        }
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets sysBars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(sysBars.bottom, ime.bottom);

            toolbar.setPadding(
                    dp(8) + sysBars.left,
                    dp(8) + sysBars.top,
                    dp(10) + sysBars.right,
                    dp(8));

            if (extraKeysVisible) {
                terminalContainer.setPadding(
                        dp(8) + sysBars.left, dp(4), dp(8) + sysBars.right, dp(2));
                keysPanel.setPadding(
                        dp(6) + sysBars.left, dp(6), dp(6) + sysBars.right, dp(6) + bottomInset);
            } else {
                terminalContainer.setPadding(
                        dp(8) + sysBars.left, dp(4), dp(8) + sysBars.right, dp(4) + bottomInset);
                keysPanel.setPadding(dp(6), dp(6), dp(6), dp(6));
            }
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void buildToolbar() {
        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.parseColor(BG_SURFACE));
        toolbar.setPadding(dp(8), dp(8), dp(10), dp(8));

        TextView btnBack = makeIconButton("←", 19f, 36);
        btnBack.setContentDescription("Back");
        btnBack.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        backLp.setMarginEnd(dp(6));
        toolbar.addView(btnBack, backLp);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("KHStudio Terminal");
        title.setTextColor(Color.parseColor(TEXT_PRIMARY));
        title.setTextSize(13.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        modeBadge = new LinearLayout(this);
        modeBadge.setOrientation(LinearLayout.HORIZONTAL);
        modeBadge.setGravity(Gravity.CENTER_VERTICAL);
        modeBadge.setPadding(dp(6), dp(2), dp(6), dp(2));

        modeDot = new View(this);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(5), dp(5));
        dotLp.setMarginEnd(dp(4));
        modeBadge.addView(modeDot, dotLp);

        modeText = new TextView(this);
        modeText.setTextSize(9.5f);
        modeText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        modeBadge.addView(modeText);

        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.setMarginStart(dp(6));
        titleRow.addView(modeBadge, badgeLp);

        pathLabel = new TextView(this);
        pathLabel.setText(formatDisplayPath(currentWorkDir.getAbsolutePath()));
        pathLabel.setTextColor(Color.parseColor(TEXT_SECONDARY));
        pathLabel.setTextSize(10.5f);
        pathLabel.setTypeface(Typeface.MONOSPACE);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        pathLabel.setPadding(0, dp(1), 0, 0);

        titleBox.addView(titleRow);
        titleBox.addView(pathLabel);

        LinearLayout.LayoutParams titleBoxLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleBoxLp.setMarginEnd(dp(6));
        toolbar.addView(titleBox, titleBoxLp);

        if (!KhStudioBootstrapManager.isInstalled(this)) {
            btnBootstrap = makeActionPill("Linux", BG_ACTIVE, TEXT_GOLD, BORDER_GOLD);
            btnBootstrap.setOnClickListener(v -> confirmInstallBootstrap());
            LinearLayout.LayoutParams bsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            bsLp.setMarginEnd(dp(6));
            toolbar.addView(btnBootstrap, bsLp);
        }

        TextView btnKeyboard = makeActionPill("KB", BG_PILL, TEXT_PRIMARY, BORDER_KEY);
        btnKeyboard.setOnClickListener(v -> toggleKeyboard());
        LinearLayout.LayoutParams kbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
        kbLp.setMarginEnd(dp(6));
        toolbar.addView(btnKeyboard, kbLp);

        TextView btnMore = makeIconButton("⋮", 18f, 32);
        btnMore.setContentDescription("More options");
        btnMore.setBackground(rippleRoundRect(BG_PILL, BORDER_KEY, 1, 8));
        btnMore.setOnClickListener(v -> showMenuDialog());
        toolbar.addView(btnMore, new LinearLayout.LayoutParams(dp(32), dp(30)));
    }

    private void buildTerminalCanvas() {
        terminalContainer = new FrameLayout(this);
        terminalContainer.setBackgroundColor(Color.parseColor(BG_TERMINAL));
        terminalContainer.setPadding(dp(8), dp(4), dp(8), dp(2));

        terminalView = new TerminalView(this, null);
        terminalView.setBackgroundColor(Color.parseColor(BG_TERMINAL));
        terminalView.setTextSize(Math.round(textSizeSp * getResources().getDisplayMetrics().scaledDensity));
        terminalView.setTerminalViewClient(this);
        terminalView.setFocusable(true);
        terminalView.setFocusableInTouchMode(true);
        terminalView.setKeepScreenOn(true);

        terminalContainer.addView(terminalView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        zoomHud = new TextView(this);
        zoomHud.setTextColor(Color.parseColor(TEXT_GOLD));
        zoomHud.setTextSize(11.5f);
        zoomHud.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        zoomHud.setPadding(dp(10), dp(4), dp(10), dp(4));
        zoomHud.setBackground(roundRect(BG_DIALOG, BORDER_GOLD, 1, 99));
        zoomHud.setVisibility(View.GONE);
        zoomHud.setAlpha(0f);

        FrameLayout.LayoutParams hudLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        hudLp.topMargin = dp(8);
        hudLp.rightMargin = dp(8);
        terminalContainer.addView(zoomHud, hudLp);
    }

    private void buildExtraKeysPanel() {
        keysPanel = new LinearLayout(this);
        keysPanel.setOrientation(LinearLayout.VERTICAL);
        keysPanel.setBackgroundColor(Color.parseColor(BG_SURFACE));
        keysPanel.setPadding(dp(6), dp(6), dp(6), dp(6));

        // Row 1
        LinearLayout row1 = makeKeyRow();
        row1.addView(makeKeycap("ESC", "^C", TEXT_PRIMARY,
                () -> sendKey("\u001b"),
                () -> sendKey("\u0003")), keyLp(true));
        row1.addView(makeKeycap("/", "\\", TEXT_SECONDARY,
                () -> sendKey("/"),
                () -> sendKey("\\")), keyLp(true));
        row1.addView(makeKeycap("-", "_", TEXT_SECONDARY,
                () -> sendKey("-"),
                () -> sendKey("_")), keyLp(true));
        row1.addView(makeKeycap("HOME", null, TEXT_PRIMARY,
                () -> sendKey("\u001b[H"), null), keyLp(true));
        row1.addView(makeKeycap("↑", null, TEXT_PRIMARY,
                () -> sendKey("\u001b[A"), null), keyLp(true));
        row1.addView(makeKeycap("END", null, TEXT_PRIMARY,
                () -> sendKey("\u001b[F"), null), keyLp(true));
        row1.addView(makeKeycap("PGUP", "|", TEXT_PRIMARY,
                () -> sendKey("\u001b[5~"),
                () -> sendKey("|")), keyLp(false));

        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r1Lp.bottomMargin = dp(5);
        keysPanel.addView(row1, r1Lp);

        // Row 2
        LinearLayout row2 = makeKeyRow();
        row2.addView(makeKeycap("TAB", "⇧", TEXT_PRIMARY,
                () -> sendKey("\t"),
                () -> sendKey("\u001b[Z")), keyLp(true));

        keyCtrl = makeKeycap("CTRL", null, TEXT_PRIMARY, () -> {
            ctrlPressed = !ctrlPressed;
            updateModifierUi();
        }, null);
        lblCtrl = (TextView) keyCtrl.getChildAt(0);
        row2.addView(keyCtrl, keyLp(true));

        keyAlt = makeKeycap("ALT", null, TEXT_PRIMARY, () -> {
            altPressed = !altPressed;
            updateModifierUi();
        }, null);
        lblAlt = (TextView) keyAlt.getChildAt(0);
        row2.addView(keyAlt, keyLp(true));

        row2.addView(makeKeycap("←", null, TEXT_PRIMARY,
                () -> sendKey("\u001b[D"), null), keyLp(true));
        row2.addView(makeKeycap("↓", null, TEXT_PRIMARY,
                () -> sendKey("\u001b[B"), null), keyLp(true));
        row2.addView(makeKeycap("→", null, TEXT_PRIMARY,
                () -> sendKey("\u001b[C"), null), keyLp(true));
        row2.addView(makeKeycap("PGDN", "~", TEXT_PRIMARY,
                () -> sendKey("\u001b[6~"),
                () -> sendKey("~")), keyLp(false));

        keysPanel.addView(row2, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private LinearLayout makeKeyRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private LinearLayout.LayoutParams keyLp(boolean hasEndMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        if (hasEndMargin) {
            lp.setMarginEnd(dp(4));
        }
        return lp;
    }

    private FrameLayout makeKeycap(String label, @Nullable String subHint, String fgColor,
                                   Runnable onTap, @Nullable Runnable onLongTap) {
        FrameLayout key = new FrameLayout(this);
        key.setBackground(rippleRoundRect(BG_KEY, BORDER_KEY, 1, 7));
        key.setClickable(true);
        key.setFocusable(false);

        TextView main = new TextView(this);
        main.setText(label);
        main.setTextColor(Color.parseColor(fgColor));
        main.setTextSize(label.length() > 3 ? 9.5f : (label.length() == 1 ? 13f : 10.5f));
        main.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        main.setGravity(Gravity.CENTER);
        main.setSingleLine(true);
        key.addView(main, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER));

        if (subHint != null) {
            TextView hint = new TextView(this);
            hint.setText(subHint);
            hint.setTextColor(Color.parseColor(TEXT_HINT));
            hint.setTextSize(7.5f);
            hint.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            hint.setPadding(0, dp(2), dp(4), 0);
            key.addView(hint, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.END));
        }

        key.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            onTap.run();
        });
        if (onLongTap != null) {
            key.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                onLongTap.run();
                return true;
            });
        }
        return key;
    }

    private void updateSessionBadge(boolean hasLinux) {
        modeBadge.setBackground(roundRect(
                hasLinux ? BG_BASH : BG_SH,
                hasLinux ? STROKE_BASH : STROKE_SH,
                1, 99));
        modeDot.setBackground(oval(hasLinux ? DOT_BASH : DOT_SH));
        modeText.setText(hasLinux ? "bash" : "sh");
        modeText.setTextColor(Color.parseColor(hasLinux ? FG_BASH : FG_SH));
    }

    private void startSession(File workDir) {
        TerminalSession oldSession = session;

        String cwd = (workDir != null && workDir.exists())
                ? workDir.getAbsolutePath()
                : Environment.getExternalStorageDirectory().getAbsolutePath();

        boolean hasLinux = KhStudioBootstrapManager.isInstalled(this);
        if (hasLinux) {
            KhStudioBootstrapManager.ensureRuntimeConfig(this);
        }
        String prefix = KhStudioBootstrapManager.getPrefixDir(this).getAbsolutePath();
        String home = KhStudioBootstrapManager.getHomeDir(this).getAbsolutePath();
        String shell = hasLinux ? KhStudioBootstrapManager.getBashFile(this).getAbsolutePath() : "/system/bin/sh";

        String[] env = hasLinux
                ? new String[]{
                        "HOME=" + home,
                        "PREFIX=" + prefix,
                        "APT_CONFIG=" + prefix + "/etc/apt/khstudio-apt.conf",
                        "TMPDIR=" + prefix + "/tmp",
                        "SSL_CERT_FILE=" + prefix + "/etc/tls/cert.pem",
                        "CURL_CA_BUNDLE=" + prefix + "/etc/tls/cert.pem",
                        "SSL_CERT_DIR=" + prefix + "/etc/tls/certs",
                        "LD_LIBRARY_PATH=" + prefix + "/lib",
                        "PATH=" + prefix + "/bin:" + prefix + "/bin/applets:/system/bin:/system/xbin",
                        "TERM=xterm-256color",
                        "LANG=en_US.UTF-8",
                        "PWD=" + cwd
                }
                : new String[]{
                        "HOME=" + getFilesDir().getAbsolutePath(),
                        "TERM=xterm-256color",
                        "PATH=/sbin:/system/sbin:/system/bin:/system/xbin:/vendor/bin",
                        "PWD=" + cwd
                };

        String[] args = hasLinux ? new String[]{"-l"} : new String[]{};
        session = new TerminalSession(shell, cwd, args, env, 2000, this);
        terminalView.attachSession(session);
        updateSessionBadge(hasLinux);
        pathLabel.setText(formatDisplayPath(cwd));

        if (oldSession != null) {
            oldSession.finishIfRunning();
        }
    }

    private void showMenuDialog() {
        final AlertDialog[] dialogRef = new AlertDialog[1];

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(BG_DIALOG, BORDER, 1, 16));
        card.setPadding(dp(14), dp(14), dp(14), dp(12));

        TextView heading = new TextView(this);
        heading.setText("Terminal Options");
        heading.setTextColor(Color.parseColor(TEXT_PRIMARY));
        heading.setTextSize(15f);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setPadding(dp(6), dp(2), dp(6), dp(10));
        card.addView(heading);

        // Font size row
        LinearLayout zoomRow = new LinearLayout(this);
        zoomRow.setOrientation(LinearLayout.HORIZONTAL);
        zoomRow.setGravity(Gravity.CENTER_VERTICAL);
        zoomRow.setBackground(roundRect(BG_KEY, BORDER_KEY, 1, 10));
        zoomRow.setPadding(dp(10), dp(7), dp(8), dp(7));

        TextView zoomLabel = new TextView(this);
        zoomLabel.setText("Font size");
        zoomLabel.setTextColor(Color.parseColor(TEXT_SECONDARY));
        zoomLabel.setTextSize(12.5f);
        zoomRow.addView(zoomLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView zoomValue = new TextView(this);
        zoomValue.setText(Math.round(textSizeSp) + "sp");
        zoomValue.setTextColor(Color.parseColor(TEXT_GOLD));
        zoomValue.setTextSize(12f);
        zoomValue.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        zoomValue.setPadding(dp(8), 0, dp(8), 0);

        TextView btnMinus = makeActionPill("A−", BG_PILL, TEXT_PRIMARY, BORDER_KEY);
        btnMinus.setOnClickListener(v -> {
            applyTextSize(textSizeSp - 1f, false);
            zoomValue.setText(Math.round(textSizeSp) + "sp");
        });
        TextView btnPlus = makeActionPill("A+", BG_PILL, TEXT_PRIMARY, BORDER_KEY);
        btnPlus.setOnClickListener(v -> {
            applyTextSize(textSizeSp + 1f, false);
            zoomValue.setText(Math.round(textSizeSp) + "sp");
        });
        TextView btnResetZoom = makeActionPill("12", BG_PILL, TEXT_SECONDARY, BORDER_KEY);
        btnResetZoom.setOnClickListener(v -> {
            applyTextSize(12f, false);
            zoomValue.setText(Math.round(textSizeSp) + "sp");
        });

        LinearLayout.LayoutParams zBtnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
        zBtnLp.setMarginStart(dp(5));

        zoomRow.addView(zoomValue);
        zoomRow.addView(btnMinus, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)));
        zoomRow.addView(btnResetZoom, zBtnLp);
        zoomRow.addView(btnPlus, zBtnLp);

        LinearLayout.LayoutParams zrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zrLp.bottomMargin = dp(8);
        card.addView(zoomRow, zrLp);

        addMenuItem(card, "Clear Screen", TEXT_PRIMARY, () -> {
            dismissSafely(dialogRef[0]);
            sendKey("clear\n");
        });
        addMenuItem(card, "Send Ctrl+C", TEXT_DANGER, () -> {
            dismissSafely(dialogRef[0]);
            sendKey("\u0003");
        });
        addMenuItem(card, "Paste Clipboard", TEXT_PRIMARY, () -> {
            dismissSafely(dialogRef[0]);
            pasteFromClipboard(session, true);
        });
        addMenuItem(card, extraKeysVisible ? "Hide Extra Keys" : "Show Extra Keys", TEXT_PRIMARY, () -> {
            dismissSafely(dialogRef[0]);
            extraKeysVisible = !extraKeysVisible;
            prefs.edit().putBoolean(KEY_EXTRA_KEYS_VISIBLE, extraKeysVisible).apply();
            updateExtraKeysVisibility(true);
        });
        addMenuItem(card, "Restart Session", TEXT_PRIMARY, () -> {
            dismissSafely(dialogRef[0]);
            ctrlPressed = false;
            altPressed = false;
            updateModifierUi();
            startSession(currentWorkDir);
            Toast.makeText(this, "Session restarted", Toast.LENGTH_SHORT).show();
        });
        if (!KhStudioBootstrapManager.isInstalled(this)) {
            addMenuItem(card, "Install Linux Environment (bash)", TEXT_GOLD, () -> {
                dismissSafely(dialogRef[0]);
                confirmInstallBootstrap();
            });
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(card)
                .create();
        dialogRef[0] = dialog;
        showTransparentWindowDialog(dialog);
    }

    private void addMenuItem(LinearLayout parent, String label, String textColor, Runnable action) {
        TextView item = new TextView(this);
        item.setText(label);
        item.setTextColor(Color.parseColor(textColor));
        item.setTextSize(13.5f);
        item.setPadding(dp(12), dp(11), dp(12), dp(11));
        item.setBackground(rippleRoundRect("#00000000", "#00000000", 0, 10));
        item.setOnClickListener(v -> action.run());
        parent.addView(item, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void confirmInstallBootstrap() {
        String arch = KhStudioBootstrapManager.detectArch();
        LinearLayout card = makeDialogCard(
                "Install Linux Environment",
                "Download & ekstrak bootstrap-" + arch + ".zip ke KHStudio Code?\n\nSetelah selesai, terminal otomatis pakai bash lengkap di dalam aplikasi (tanpa Termux).");

        final AlertDialog[] ref = new AlertDialog[1];
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        actions.setPadding(0, dp(16), 0, 0);

        TextView btnCancel = makeActionPill("Batal", BG_KEY, TEXT_SECONDARY, BORDER_KEY);
        btnCancel.setPadding(dp(16), 0, dp(16), 0);
        btnCancel.setOnClickListener(v -> dismissSafely(ref[0]));

        TextView btnInstall = makeActionPill("Install", BG_ACTIVE, TEXT_GOLD, BORDER_GOLD);
        btnInstall.setPadding(dp(18), 0, dp(18), 0);
        btnInstall.setOnClickListener(v -> {
            dismissSafely(ref[0]);
            runBootstrapInstall();
        });

        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        btnLp.setMarginStart(dp(8));
        actions.addView(btnCancel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        actions.addView(btnInstall, btnLp);
        card.addView(actions);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(card).create();
        ref[0] = dialog;
        showTransparentWindowDialog(dialog);
    }

    private void runBootstrapInstall() {
        LinearLayout card = makeDialogCard("Installing Linux...", "Menyiapkan download...");
        TextView msg = (TextView) card.getChildAt(1);

        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        pb.setProgressTintList(ColorStateList.valueOf(Color.parseColor(TEXT_GOLD)));
        pb.setProgressBackgroundTintList(ColorStateList.valueOf(Color.parseColor(BORDER_KEY)));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.topMargin = dp(14);
        card.addView(pb, pbLp);

        AlertDialog progressDialog = new AlertDialog.Builder(this)
                .setView(card)
                .setCancelable(false)
                .create();
        showTransparentWindowDialog(progressDialog);

        new Thread(() -> {
            try {
                KhStudioBootstrapManager.install(getApplicationContext(), (text, percent) ->
                        runOnUiThread(() -> {
                            msg.setText(text);
                            pb.setProgress(percent);
                        }));
                runOnUiThread(() -> {
                    dismissSafely(progressDialog);
                    if (btnBootstrap != null) {
                        btnBootstrap.setVisibility(View.GONE);
                    }
                    Toast.makeText(this, "Linux environment siap! Memuat bash...", Toast.LENGTH_SHORT).show();
                    startSession(currentWorkDir);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dismissSafely(progressDialog);
                    showErrorDialog("Install Gagal",
                            e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
                });
            }
        }).start();
    }

    private void showErrorDialog(String title, String message) {
        LinearLayout card = makeDialogCard(title, message);
        final AlertDialog[] ref = new AlertDialog[1];

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END);
        actions.setPadding(0, dp(16), 0, 0);

        TextView btnOk = makeActionPill("OK", BG_PILL, TEXT_PRIMARY, BORDER_KEY);
        btnOk.setPadding(dp(20), 0, dp(20), 0);
        btnOk.setOnClickListener(v -> dismissSafely(ref[0]));
        actions.addView(btnOk, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        card.addView(actions);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(card).create();
        ref[0] = dialog;
        showTransparentWindowDialog(dialog);
    }

    private LinearLayout makeDialogCard(String title, String body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(BG_DIALOG, BORDER, 1, 16));
        card.setPadding(dp(20), dp(18), dp(20), dp(16));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(Color.parseColor(TEXT_PRIMARY));
        tvTitle.setTextSize(15.5f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(tvTitle);

        TextView tvBody = new TextView(this);
        tvBody.setText(body);
        tvBody.setTextColor(Color.parseColor(TEXT_SECONDARY));
        tvBody.setTextSize(13f);
        tvBody.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(8);
        card.addView(tvBody, bodyLp);
        return card;
    }

    private void showTransparentWindowDialog(AlertDialog dialog) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(roundRect("#00000000", "#00000000", 0, 0));
        }
    }

    private void dismissSafely(@Nullable AlertDialog dialog) {
        if (dialog != null && dialog.isShowing() && !isFinishing() && !isDestroyed()) {
            dialog.dismiss();
        }
    }

    private void sendKey(String text) {
        if (session != null && session.isRunning()) {
            session.write(text);
        }
    }

    private void updateModifierUi() {
        keyCtrl.setBackground(rippleRoundRect(
                ctrlPressed ? BG_ACTIVE : BG_KEY,
                ctrlPressed ? BORDER_GOLD : BORDER_KEY, 1, 7));
        lblCtrl.setTextColor(Color.parseColor(ctrlPressed ? TEXT_GOLD : TEXT_PRIMARY));

        keyAlt.setBackground(rippleRoundRect(
                altPressed ? BG_ACTIVE : BG_KEY,
                altPressed ? BORDER_GOLD : BORDER_KEY, 1, 7));
        lblAlt.setTextColor(Color.parseColor(altPressed ? TEXT_GOLD : TEXT_PRIMARY));
    }

    private void updateExtraKeysVisibility(boolean reapplyInsets) {
        int vis = extraKeysVisible ? View.VISIBLE : View.GONE;
        keysPanel.setVisibility(vis);
        keysDivider.setVisibility(vis);
        if (reapplyInsets && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ViewCompat.requestApplyInsets(root);
        }
    }

    private void applyTextSize(float newSizeSp, boolean showHud) {
        textSizeSp = clampTextSize(newSizeSp);
        prefs.edit().putFloat(KEY_TEXT_SIZE, textSizeSp).apply();
        terminalView.setTextSize(Math.round(textSizeSp * getResources().getDisplayMetrics().scaledDensity));

        if (showHud && zoomHud != null) {
            zoomHud.setText(Math.round(textSizeSp) + "sp");
            zoomHud.animate().cancel();
            zoomHud.setVisibility(View.VISIBLE);
            zoomHud.setAlpha(1f);
            zoomHud.removeCallbacks(hideZoomHud);
            zoomHud.postDelayed(hideZoomHud, 850);
        }
    }

    private float clampTextSize(float sp) {
        return Math.max(8f, Math.min(24f, sp));
    }

    private void toggleKeyboard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
            if (insets != null && insets.isVisible(WindowInsetsCompat.Type.ime())) {
                hideKeyboard();
                return;
            }
        }
        showKeyboard();
    }

    private void showKeyboard() {
        terminalView.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(terminalView, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(terminalView.getWindowToken(), 0);
        }
    }

    private void pasteFromClipboard(@Nullable TerminalSession target, boolean showEmptyToast) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (!TextUtils.isEmpty(cs) && target != null && target.isRunning()) {
                target.write(cs.toString());
                return;
            }
        }
        if (showEmptyToast) {
            Toast.makeText(this, "Clipboard kosong", Toast.LENGTH_SHORT).show();
        }
    }

    private String formatDisplayPath(String path) {
        String ext = Environment.getExternalStorageDirectory().getAbsolutePath();
        if (path.equals(ext)) {
            return "sdcard";
        }
        if (path.startsWith(ext + "/")) {
            return "sdcard/" + path.substring(ext.length() + 1);
        }
        return path;
    }

    private File resolveWorkDir(@Nullable String scId) {
        File ext = Environment.getExternalStorageDirectory();
        if (TextUtils.isEmpty(scId)) {
            return ext;
        }
        File[] candidates = new File[]{
                new File(ext, ".khstudio/mysc/" + scId),
                new File(ext, ".khstudio/data/" + scId),
                new File(ext, ".sketchware/mysc/" + scId),
                new File(ext, ".sketchware/data/" + scId)
        };
        for (File c : candidates) {
            if (c.exists() && c.isDirectory()) {
                return c;
            }
        }
        return ext;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (terminalView != null) {
            terminalView.removeCallbacks(showKbRunnable);
        }
        if (zoomHud != null) {
            zoomHud.removeCallbacks(hideZoomHud);
        }
        TerminalSession old = session;
        session = null;
        if (old != null) {
            old.finishIfRunning();
        }
    }

    // === UI helpers ===

    private TextView makeIconButton(String glyph, float sizeSp, int sizeDp) {
        TextView tv = new TextView(this);
        tv.setText(glyph);
        tv.setTextColor(Color.parseColor(TEXT_PRIMARY));
        tv.setTextSize(sizeSp);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(rippleRoundRect("#00000000", "#00000000", 0, 8));
        tv.setClickable(true);
        tv.setFocusable(false);
        tv.setMinWidth(dp(sizeDp));
        tv.setMinHeight(dp(sizeDp));
        return tv;
    }

    private TextView makeActionPill(String text, String bg, String fg, String stroke) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(fg));
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setPadding(dp(10), 0, dp(10), 0);
        tv.setBackground(rippleRoundRect(bg, stroke, 1, 8));
        tv.setClickable(true);
        tv.setFocusable(false);
        return tv;
    }

    private RippleDrawable rippleRoundRect(String bg, String stroke, int strokeDp, int radiusDp) {
        GradientDrawable content = roundRect(bg, stroke, strokeDp, radiusDp);
        GradientDrawable mask = roundRect("#FFFFFF", "#FFFFFF", 0, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(Color.parseColor(RIPPLE_COLOR)), content, mask);
    }

    private GradientDrawable roundRect(String bg, String stroke, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(bg));
        if (strokeDp > 0) {
            d.setStroke(dp(strokeDp), Color.parseColor(stroke));
        }
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable oval(String color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(Color.parseColor(color));
        return d;
    }

    private View divider(String color) {
        View v = new View(this);
        v.setBackgroundColor(Color.parseColor(color));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // === TerminalViewClient ===

    @Override
    public float onScale(float scale) {
        if (scale < 0.9f || scale > 1.1f) {
            applyTextSize(textSizeSp + (scale > 1.0f ? 1f : -1f), true);
            return 1.0f;
        }
        return scale;
    }

    @Override
    public void onSingleTapUp(MotionEvent e) {
        showKeyboard();
    }

    @Override
    public boolean shouldBackButtonBeMappedToEscape() {
        return false;
    }

    @Override
    public boolean shouldEnforceCharBasedInput() {
        return true;
    }

    @Override
    public boolean shouldUseCtrlSpaceWorkaround() {
        return false;
    }

    @Override
    public boolean isTerminalViewSelected() {
        return true;
    }

    @Override
    public void copyModeChanged(boolean copyMode) {
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent e, TerminalSession currentSession) {
        return false;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent e) {
        return false;
    }

    @Override
    public boolean onLongPress(MotionEvent event) {
        return false;
    }

    @Override
    public boolean readControlKey() {
        boolean val = ctrlPressed;
        if (ctrlPressed) {
            ctrlPressed = false;
            runOnUiThread(this::updateModifierUi);
        }
        return val;
    }

    @Override
    public boolean readAltKey() {
        boolean val = altPressed;
        if (altPressed) {
            altPressed = false;
            runOnUiThread(this::updateModifierUi);
        }
        return val;
    }

    @Override
    public boolean readShiftKey() {
        return false;
    }

    @Override
    public boolean readFnKey() {
        return false;
    }

    @Override
    public boolean onCodePoint(int codePoint, boolean ctrlDown, TerminalSession currentSession) {
        return false;
    }

    @Override
    public void onEmulatorSet() {
    }

    // === TerminalSessionClient ===

    @Override
    public void onTextChanged(@NonNull TerminalSession changedSession) {
        terminalView.onScreenUpdated();
    }

    @Override
    public void onTitleChanged(@NonNull TerminalSession changedSession) {
        String t = changedSession.getTitle();
        if (!TextUtils.isEmpty(t)) {
            runOnUiThread(() -> pathLabel.setText(t));
        }
    }

    @Override
    public void onSessionFinished(@NonNull TerminalSession finishedSession) {
        if (finishedSession != session) {
            return;
        }
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) {
                Toast.makeText(this, "Terminal session finished", Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    @Override
    public void onCopyTextToClipboard(@NonNull TerminalSession session, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && text != null) {
            cm.setPrimaryClip(ClipData.newPlainText("KHStudio Terminal", text));
            runOnUiThread(() -> Toast.makeText(this, "Disalin ke clipboard", Toast.LENGTH_SHORT).show());
        }
    }

    @Override
    public void onPasteTextFromClipboard(@Nullable TerminalSession session) {
        pasteFromClipboard(session, false);
    }

    @Override
    public void onBell(@NonNull TerminalSession session) {
    }

    @Override
    public void onColorsChanged(@NonNull TerminalSession session) {
        terminalView.onScreenUpdated();
    }

    @Override
    public void onTerminalCursorStateChange(boolean state) {
    }

    @Override
    public Integer getTerminalCursorStyle() {
        return 0;
    }

    // === Logging ===

    @Override public void logError(String tag, String message) {}
    @Override public void logWarn(String tag, String message) {}
    @Override public void logInfo(String tag, String message) {}
    @Override public void logDebug(String tag, String message) {}
    @Override public void logVerbose(String tag, String message) {}
    @Override public void logStackTraceWithMessage(String tag, String message, Exception e) {}
    @Override public void logStackTrace(String tag, Exception e) {}
}
