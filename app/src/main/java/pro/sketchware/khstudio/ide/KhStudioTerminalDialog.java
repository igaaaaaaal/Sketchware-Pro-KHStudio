package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class KhStudioTerminalDialog {

    private static final String TERMUX_PKG = "com.termux";
    private static final String TERMUX_SERVICE = "com.termux.app.RunCommandService";
    private static final String ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND";
    private static final String EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH";
    private static final String EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS";
    private static final String EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR";
    private static final String EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND";

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        final File[] currentDir = new File[]{resolveWorkDir(scId)};
        final boolean[] termuxMode = new boolean[]{false};
        final List<String> history = new ArrayList<>();
        final int[] historyIndex = new int[]{-1};
        Handler mainHandler = new Handler(Looper.getMainLooper());

        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));

        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.parseColor("#181D27"));
        toolbar.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 12), dp(activity, 10));

        TextView btnBack = new TextView(activity);
        btnBack.setText("←");
        btnBack.setTextColor(Color.parseColor("#E2E8F0"));
        btnBack.setTextSize(20f);
        btnBack.setPadding(dp(activity, 8), dp(activity, 4), dp(activity, 12), dp(activity, 4));
        btnBack.setOnClickListener(v -> dialog.dismiss());
        toolbar.addView(btnBack);

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        title.setText("KHStudio Shell");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText(currentDir[0].getAbsolutePath());
        pathLabel.setTextColor(Color.parseColor("#94A3B8"));
        pathLabel.setTextSize(10.5f);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);

        titleBox.addView(title);
        titleBox.addView(pathLabel);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnMode = makeToolbarBtn(activity, "Local", "#1F2937", "#93C5FD", "#334155");
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32));
        modeLp.setMarginEnd(dp(activity, 6));
        toolbar.addView(btnMode, modeLp);

        Button btnClear = makeToolbarBtn(activity, "Clear", "#232C3D", "#CBD5E1", "#334155");
        toolbar.addView(btnClear, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32)));

        root.addView(toolbar);
        root.addView(divider(activity, "#2E394D"));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.parseColor("#0D1117"));

        TextView output = new TextView(activity);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextSize(12f);
        output.setTextColor(Color.parseColor("#86EFAC"));
        output.setTextIsSelectable(true);
        int outPad = dp(activity, 14);
        output.setPadding(outPad, outPad, outPad, outPad);
        output.setText("KHStudio Shell ready (Local mode).\ncwd: " + currentDir[0].getAbsolutePath()
                + "\nTip: Tap 'Local' to switch to Termux Bridge (git/python/node/pkg).\n\n");
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(divider(activity, "#2E394D"));

        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Color.parseColor("#181D27"));
        LinearLayout chips = new LinearLayout(activity);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 6));

        LinearLayout inputRow = new LinearLayout(activity);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.setBackgroundColor(Color.parseColor("#12161F"));
        inputRow.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 10));

        TextView prompt = new TextView(activity);
        prompt.setText("$ ");
        prompt.setTypeface(Typeface.MONOSPACE);
        prompt.setTextColor(Color.parseColor("#60A5FA"));
        prompt.setTextSize(14f);
        inputRow.addView(prompt);

        EditText cmdInput = new EditText(activity);
        cmdInput.setHint("ls -la");
        cmdInput.setHintTextColor(Color.parseColor("#64748B"));
        cmdInput.setTextColor(Color.parseColor("#F3F6FA"));
        cmdInput.setBackgroundColor(Color.TRANSPARENT);
        cmdInput.setTypeface(Typeface.MONOSPACE);
        cmdInput.setTextSize(13f);
        cmdInput.setSingleLine(true);
        cmdInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        inputRow.addView(cmdInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button runBtn = makeToolbarBtn(activity, "Run", "#2563EB", "#FFFFFF", "#2563EB");
        inputRow.addView(runBtn, new LinearLayout.LayoutParams(dp(activity, 64), dp(activity, 34)));

        btnMode.setOnClickListener(v -> {
            termuxMode[0] = !termuxMode[0];
            if (termuxMode[0]) {
                btnMode.setText("Termux");
                styleToolbarBtn(activity, btnMode, "#3F2E14", "#E6C27A", "#B88424");
                prompt.setText("tx> ");
                prompt.setTextColor(Color.parseColor("#E6C27A"));
                cmdInput.setHint("git status");
                appendLine(output, scroll, "[Mode switched to Termux Bridge]\n", mainHandler);
            } else {
                btnMode.setText("Local");
                styleToolbarBtn(activity, btnMode, "#1F2937", "#93C5FD", "#334155");
                prompt.setText("$ ");
                prompt.setTextColor(Color.parseColor("#60A5FA"));
                cmdInput.setHint("ls -la");
                appendLine(output, scroll, "[Mode switched to Local Shell]\n", mainHandler);
            }
        });

        Runnable execute = () -> {
            String cmd = cmdInput.getText() != null ? cmdInput.getText().toString().trim() : "";
            if (TextUtils.isEmpty(cmd)) return;

            history.add(cmd);
            historyIndex[0] = history.size();
            cmdInput.setText("");

            if ("clear".equalsIgnoreCase(cmd)) {
                output.setText("");
                return;
            }

            if (termuxMode[0]) {
                appendLine(output, scroll, "tx> " + cmd, mainHandler);
                String status = sendToTermux(activity, cmd, currentDir[0]);
                appendLine(output, scroll, status + "\n", mainHandler);
                return;
            }

            // Handle persistent cd locally
            if (cmd.equals("cd") || cmd.startsWith("cd ")) {
                String targetPath = cmd.equals("cd")
                        ? Environment.getExternalStorageDirectory().getAbsolutePath()
                        : cmd.substring(3).trim();
                File next = targetPath.startsWith("/")
                        ? new File(targetPath)
                        : new File(currentDir[0], targetPath);
                try {
                    File resolved = next.getCanonicalFile();
                    if (resolved.exists() && resolved.isDirectory()) {
                        currentDir[0] = resolved;
                        pathLabel.setText(resolved.getAbsolutePath());
                        appendLine(output, scroll, "$ " + cmd + "\n" + resolved.getAbsolutePath() + "\n", mainHandler);
                    } else {
                        appendLine(output, scroll, "$ " + cmd + "\ncd: directory not found: " + targetPath + "\n", mainHandler);
                    }
                } catch (Exception e) {
                    appendLine(output, scroll, "$ " + cmd + "\nError: " + e.getMessage() + "\n", mainHandler);
                }
                return;
            }

            appendLine(output, scroll, "$ " + cmd, mainHandler);
            final File runDir = currentDir[0];
            new Thread(() -> {
                String result = runShell(cmd, runDir);
                appendLine(output, scroll, result + "\n", mainHandler);
            }).start();
        };

        btnClear.setOnClickListener(v -> output.setText(""));
        runBtn.setOnClickListener(v -> execute.run());
        cmdInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                execute.run();
                return true;
            }
            return false;
        });

        addChip(activity, chips, "↑", () -> {
            if (history.isEmpty()) return;
            historyIndex[0] = Math.max(0, historyIndex[0] - 1);
            cmdInput.setText(history.get(historyIndex[0]));
            cmdInput.setSelection(cmdInput.getText().length());
        });
        addChip(activity, chips, "↓", () -> {
            if (history.isEmpty()) return;
            historyIndex[0] = Math.min(history.size(), historyIndex[0] + 1);
            if (historyIndex[0] >= history.size()) {
                cmdInput.setText("");
            } else {
                cmdInput.setText(history.get(historyIndex[0]));
                cmdInput.setSelection(cmdInput.getText().length());
            }
        });
        addChip(activity, chips, "ls -la", () -> { cmdInput.setText("ls -la"); execute.run(); });
        addChip(activity, chips, "pwd", () -> { cmdInput.setText("pwd"); execute.run(); });
        addChip(activity, chips, "cd ..", () -> { cmdInput.setText("cd .."); execute.run(); });
        addChip(activity, chips, "du -sh", () -> { cmdInput.setText("du -sh ."); execute.run(); });
        addChip(activity, chips, "Java Files", () -> { cmdInput.setText("find . -maxdepth 5 -name '*.java'"); execute.run(); });
        addChip(activity, chips, "XML Files", () -> { cmdInput.setText("find . -maxdepth 5 -name '*.xml'"); execute.run(); });
        addChip(activity, chips, "git status", () -> {
            if (!termuxMode[0]) btnMode.performClick();
            cmdInput.setText("git status");
            execute.run();
        });

        hsv.addView(chips);
        root.addView(hsv);
        root.addView(inputRow);

        dialog.setContentView(root);
        applyFullScreen(dialog);
        dialog.show();
    }

    private static String sendToTermux(Activity activity, String command, File workDir) {
        try {
            Intent intent = new Intent();
            intent.setClassName(TERMUX_PKG, TERMUX_SERVICE);
            intent.setAction(ACTION_RUN_COMMAND);
            intent.putExtra(EXTRA_COMMAND_PATH, "/data/data/com.termux/files/usr/bin/bash");
            intent.putExtra(EXTRA_ARGUMENTS, new String[]{"-lc", command + "; echo ''; read -p '[Enter to close]' _"});
            if (workDir != null && workDir.exists()) {
                intent.putExtra(EXTRA_WORKDIR, workDir.getAbsolutePath());
            }
            intent.putExtra(EXTRA_BACKGROUND, false);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activity.startForegroundService(intent);
            } else {
                activity.startService(intent);
            }
            return "Sent to Termux (cwd: " + (workDir != null ? workDir.getAbsolutePath() : "default") + ")";
        } catch (SecurityException se) {
            Toast.makeText(activity, "Izinkan external apps di Termux dulu", Toast.LENGTH_LONG).show();
            return "Permission denied. Aktifkan di Termux: allow-external-apps = true (~/.termux/termux.properties)";
        } catch (Exception e) {
            return "Gagal membuka Termux: " + e.getMessage()
                    + "\nPastikan Termux terpasang & allow-external-apps = true aktif.";
        }
    }

    private static String runShell(String command, File workDir) {
        StringBuilder sb = new StringBuilder();
        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", command);
            if (workDir != null && workDir.exists() && workDir.isDirectory()) {
                pb.directory(workDir);
            }
            pb.redirectErrorStream(true);
            Process process = pb.start();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                int lines = 0;
                while ((line = br.readLine()) != null && lines < 300) {
                    sb.append(line).append("\n");
                    lines++;
                }
                if (lines >= 300) sb.append("... (output truncated at 300 lines)\n");
            }
            int code = process.waitFor();
            if (sb.length() == 0) sb.append("(exit ").append(code).append(")\n");
        } catch (Exception e) {
            sb.append("Error: ").append(e.getMessage()).append("\n");
        }
        return sb.toString();
    }

    private static void appendLine(TextView output, ScrollView scroll, String text, Handler handler) {
        handler.post(() -> {
            output.append(text);
            if (!text.endsWith("\n")) output.append("\n");
            scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

    private static File resolveWorkDir(String scId) {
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

    private static void addChip(Activity activity, LinearLayout parent, String label, Runnable onClick) {
        Button b = makeToolbarBtn(activity, label, "#232C3D", "#E2E8F0", "#334155");
        b.setTextSize(11f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 30));
        lp.setMarginEnd(dp(activity, 6));
        b.setOnClickListener(v -> onClick.run());
        parent.addView(b, lp);
    }

    private static Button makeToolbarBtn(Activity a, String text, String bg, String fg, String stroke) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        styleToolbarBtn(a, b, bg, fg, stroke);
        b.setStateListAnimator(null);
        return b;
    }

    private static void styleToolbarBtn(Activity a, Button b, String bg, String fg, String stroke) {
        b.setTextColor(Color.parseColor(fg));
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(bg));
        d.setStroke(dp(a, 1), Color.parseColor(stroke));
        d.setCornerRadius(dp(a, 8));
        b.setBackground(d);
    }

    private static View divider(Activity a, String color) {
        View v = new View(a);
        v.setBackgroundColor(Color.parseColor(color));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1)));
        return v;
    }

    private static void applyFullScreen(Dialog dialog) {
        Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.parseColor("#0D1117")));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
