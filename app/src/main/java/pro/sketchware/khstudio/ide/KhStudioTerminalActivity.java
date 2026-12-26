package pro.sketchware.khstudio.ide;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.app.AlertDialog;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

import java.io.File;

public class KhStudioTerminalActivity extends AppCompatActivity implements TerminalViewClient, TerminalSessionClient {

    public static final String EXTRA_SC_ID = "extra_sc_id";

    private TerminalView terminalView;
    private TerminalSession session;
    private boolean ctrlPressed = false;
    private boolean altPressed = false;
    private Button btnCtrl;
    private Button btnAlt;
    private Button btnBootstrap;
    private File currentWorkDir;
    private TextView pathLabel;
    private float textSizeSp = 12f;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(Color.parseColor("#181D27"));
        getWindow().setNavigationBarColor(Color.parseColor("#181D27"));

        String scId = getIntent().getStringExtra(EXTRA_SC_ID);
        File workDir = resolveWorkDir(scId);
        currentWorkDir = workDir;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));

        // Toolbar
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.parseColor("#181D27"));
        toolbar.setPadding(dp(10), dp(8), dp(10), dp(8));

        TextView btnBack = new TextView(this);
        btnBack.setText("←");
        btnBack.setTextColor(Color.parseColor("#E2E8F0"));
        btnBack.setTextSize(20f);
        btnBack.setPadding(dp(8), dp(4), dp(12), dp(4));
        btnBack.setOnClickListener(v -> finish());
        toolbar.addView(btnBack);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("KHStudio Terminal");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);

        pathLabel = new TextView(this);
        pathLabel.setText(workDir.getAbsolutePath());
        pathLabel.setTextColor(Color.parseColor("#94A3B8"));
        pathLabel.setTextSize(10.5f);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);

        titleBox.addView(title);
        titleBox.addView(pathLabel);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!KhStudioBootstrapManager.isInstalled(this)) {
            btnBootstrap = makeKeyBtn("Linux", "#3F2E14", "#E6C27A", "#B88424");
            btnBootstrap.setOnClickListener(v -> confirmInstallBootstrap());
            LinearLayout.LayoutParams bsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            bsLp.setMarginEnd(dp(6));
            toolbar.addView(btnBootstrap, bsLp);
        }

        Button btnKeyboard = makeKeyBtn("KB", "#232C3D", "#E2E8F0", "#334155");
        btnKeyboard.setOnClickListener(v -> showKeyboard());
        LinearLayout.LayoutParams kbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
        kbLp.setMarginEnd(dp(6));
        toolbar.addView(btnKeyboard, kbLp);

        Button btnReset = makeKeyBtn("Clear", "#232C3D", "#E2E8F0", "#334155");
        btnReset.setOnClickListener(v -> {
            if (session != null) {
                session.write("clear\n");
            }
        });
        toolbar.addView(btnReset, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)));

        root.addView(toolbar);
        root.addView(divider("#2E394D"));

        // Terminal View
        terminalView = new TerminalView(this, null);
        terminalView.setBackgroundColor(Color.parseColor("#0D1117"));
        terminalView.setTextSize(Math.round(textSizeSp * getResources().getDisplayMetrics().scaledDensity));
        terminalView.setTerminalViewClient(this);
        terminalView.setFocusable(true);
        terminalView.setFocusableInTouchMode(true);
        terminalView.setKeepScreenOn(true);

        root.addView(terminalView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(divider("#2E394D"));

        // Extra Keys Row
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#181D27"));

        LinearLayout keysRow = new LinearLayout(this);
        keysRow.setOrientation(LinearLayout.HORIZONTAL);
        keysRow.setPadding(dp(8), dp(6), dp(8), dp(6));

        addKey(keysRow, "ESC", () -> sendKey("\u001b"));
        addKey(keysRow, "TAB", () -> sendKey("\t"));

        btnCtrl = makeKeyBtn("CTRL", "#232C3D", "#E2E8F0", "#334155");
        btnCtrl.setOnClickListener(v -> {
            ctrlPressed = !ctrlPressed;
            updateModifierUi();
        });
        keysRow.addView(btnCtrl, keyLp());

        btnAlt = makeKeyBtn("ALT", "#232C3D", "#E2E8F0", "#334155");
        btnAlt.setOnClickListener(v -> {
            altPressed = !altPressed;
            updateModifierUi();
        });
        keysRow.addView(btnAlt, keyLp());

        addKey(keysRow, "↑", () -> sendKey("\u001b[A"));
        addKey(keysRow, "↓", () -> sendKey("\u001b[B"));
        addKey(keysRow, "←", () -> sendKey("\u001b[D"));
        addKey(keysRow, "→", () -> sendKey("\u001b[C"));
        addKey(keysRow, "/", () -> sendKey("/"));
        addKey(keysRow, "-", () -> sendKey("-"));
        addKey(keysRow, "|", () -> sendKey("|"));
        addKey(keysRow, "HOME", () -> sendKey("\u001b[H"));
        addKey(keysRow, "END", () -> sendKey("\u001b[F"));

        hsv.addView(keysRow);
        root.addView(hsv);

        setContentView(root);

        startSession(workDir);
        terminalView.postDelayed(this::showKeyboard, 200);
    }

    private void startSession(File workDir) {
        if (session != null) {
            session.finishIfRunning();
        }
        String cwd = (workDir != null && workDir.exists())
                ? workDir.getAbsolutePath()
                : Environment.getExternalStorageDirectory().getAbsolutePath();

        boolean hasLinux = KhStudioBootstrapManager.isInstalled(this);
        String prefix = KhStudioBootstrapManager.getPrefixDir(this).getAbsolutePath();
        String home = KhStudioBootstrapManager.getHomeDir(this).getAbsolutePath();
        String shell = hasLinux ? KhStudioBootstrapManager.getBashFile(this).getAbsolutePath() : "/system/bin/sh";

        String[] env = hasLinux
                ? new String[]{
                        "HOME=" + home,
                        "PREFIX=" + prefix,
                        "APT_CONFIG=" + prefix + "/etc/apt/khstudio-apt.conf",
                        "TMPDIR=" + prefix + "/tmp",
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
        pathLabel.setText((hasLinux ? "bash • " : "sh • ") + cwd);
    }

    private void confirmInstallBootstrap() {
        String arch = KhStudioBootstrapManager.detectArch();
        new AlertDialog.Builder(this)
                .setTitle("Install Linux Environment")
                .setMessage("Download & ekstrak bootstrap-" + arch + ".zip ke KHStudio Code?\n\nSetelah selesai, terminal otomatis pakai bash lengkap (di dalam aplikasi, tanpa Termux).")
                .setPositiveButton("Install", (d, w) -> runBootstrapInstall())
                .setNegativeButton("Batal", null)
                .show();
    }

    private void runBootstrapInstall() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(20), dp(16), dp(20), dp(12));

        TextView msg = new TextView(this);
        msg.setText("Menyiapkan download...");
        wrap.addView(msg);

        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.topMargin = dp(12);
        wrap.addView(pb, pbLp);

        AlertDialog progressDialog = new AlertDialog.Builder(this)
                .setTitle("Installing Linux...")
                .setView(wrap)
                .setCancelable(false)
                .show();

        new Thread(() -> {
            try {
                KhStudioBootstrapManager.install(getApplicationContext(), (text, percent) ->
                        runOnUiThread(() -> {
                            msg.setText(text);
                            pb.setProgress(percent);
                        }));
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    if (btnBootstrap != null) btnBootstrap.setVisibility(View.GONE);
                    Toast.makeText(this, "Linux environment siap! Memuat bash...", Toast.LENGTH_SHORT).show();
                    startSession(currentWorkDir);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    new AlertDialog.Builder(this)
                            .setTitle("Install Gagal")
                            .setMessage(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName())
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        }).start();
    }

    private void sendKey(String text) {
        if (session != null && session.isRunning()) {
            session.write(text);
        }
    }

    private void updateModifierUi() {
        styleKeyBtn(btnCtrl,
                ctrlPressed ? "#3F2E14" : "#232C3D",
                ctrlPressed ? "#E6C27A" : "#E2E8F0",
                ctrlPressed ? "#B88424" : "#334155");
        styleKeyBtn(btnAlt,
                altPressed ? "#3F2E14" : "#232C3D",
                altPressed ? "#E6C27A" : "#E2E8F0",
                altPressed ? "#B88424" : "#334155");
    }

    private void showKeyboard() {
        terminalView.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(terminalView, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private File resolveWorkDir(@Nullable String scId) {
        File ext = Environment.getExternalStorageDirectory();
        if (TextUtils.isEmpty(scId)) return ext;
        File[] candidates = new File[]{
                new File(ext, ".khstudio/mysc/" + scId),
                new File(ext, ".khstudio/data/" + scId),
                new File(ext, ".sketchware/mysc/" + scId),
                new File(ext, ".sketchware/data/" + scId)
        };
        for (File c : candidates) {
            if (c.exists() && c.isDirectory()) return c;
        }
        return ext;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (session != null) {
            session.finishIfRunning();
        }
    }

    // === UI helpers ===

    private void addKey(LinearLayout row, String label, Runnable action) {
        Button b = makeKeyBtn(label, "#232C3D", "#E2E8F0", "#334155");
        b.setOnClickListener(v -> action.run());
        row.addView(b, keyLp());
    }

    private LinearLayout.LayoutParams keyLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
        lp.setMarginEnd(dp(6));
        return lp;
    }

    private Button makeKeyBtn(String text, String bg, String fg, String stroke) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(11.5f);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(11), 0, dp(11), 0);
        styleKeyBtn(b, bg, fg, stroke);
        b.setStateListAnimator(null);
        return b;
    }

    private void styleKeyBtn(Button b, String bg, String fg, String stroke) {
        b.setTextColor(Color.parseColor(fg));
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(bg));
        d.setStroke(dp(1), Color.parseColor(stroke));
        d.setCornerRadius(dp(6));
        b.setBackground(d);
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
            boolean up = scale > 1.0f;
            textSizeSp = Math.max(8f, Math.min(24f, textSizeSp + (up ? 1f : -1f)));
            terminalView.setTextSize(Math.round(textSizeSp * getResources().getDisplayMetrics().scaledDensity));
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
        runOnUiThread(() -> {
            Toast.makeText(this, "Terminal session finished", Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    @Override
    public void onCopyTextToClipboard(@NonNull TerminalSession session, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && text != null) {
            cm.setPrimaryClip(ClipData.newPlainText("KHStudio Terminal", text));
        }
    }

    @Override
    public void onPasteTextFromClipboard(@Nullable TerminalSession session) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (!TextUtils.isEmpty(cs) && session != null && session.isRunning()) {
                session.write(cs.toString());
            }
        }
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
