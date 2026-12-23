package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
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

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class KhStudioTerminalDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        File workDir = resolveWorkDir(scId);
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
        pathLabel.setText(workDir.getAbsolutePath());
        pathLabel.setTextColor(Color.parseColor("#94A3B8"));
        pathLabel.setTextSize(10.5f);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);

        titleBox.addView(title);
        titleBox.addView(pathLabel);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnClear = makeToolbarBtn(activity, "Clear", "#232C3D", "#CBD5E1", "#334155");
        toolbar.addView(btnClear, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32)));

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
        output.setText("KHStudio Shell ready.\ncwd: " + workDir.getAbsolutePath() + "\n\n");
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

        Runnable execute = () -> {
            String cmd = cmdInput.getText() != null ? cmdInput.getText().toString().trim() : "";
            if (TextUtils.isEmpty(cmd)) return;
            cmdInput.setText("");
            if ("clear".equalsIgnoreCase(cmd)) {
                output.setText("");
                return;
            }
            appendLine(output, scroll, "$ " + cmd, mainHandler);
            new Thread(() -> {
                String result = runShell(cmd, workDir);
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

        addChip(activity, chips, "ls -la", () -> { cmdInput.setText("ls -la"); execute.run(); });
        addChip(activity, chips, "pwd", () -> { cmdInput.setText("pwd"); execute.run(); });
        addChip(activity, chips, "du -sh", () -> { cmdInput.setText("du -sh ."); execute.run(); });
        addChip(activity, chips, "Java Files", () -> { cmdInput.setText("find . -maxdepth 5 -name '*.java'"); execute.run(); });
        addChip(activity, chips, "XML Files", () -> { cmdInput.setText("find . -maxdepth 5 -name '*.xml'"); execute.run(); });

        hsv.addView(chips);
        root.addView(hsv);
        root.addView(inputRow);

        dialog.setContentView(root);
        applyFullScreen(dialog);
        dialog.show();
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
        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        File mysc = new File(Environment.getExternalStorageDirectory(), ".sketchware/mysc/" + id);
        if (mysc.exists()) return mysc;
        File data = new File(Environment.getExternalStorageDirectory(), ".sketchware/data/" + id);
        if (data.exists()) return data;
        return Environment.getExternalStorageDirectory();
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
        b.setTextColor(Color.parseColor(fg));
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(bg));
        d.setStroke(dp(a, 1), Color.parseColor(stroke));
        d.setCornerRadius(dp(a, 8));
        b.setBackground(d);
        b.setStateListAnimator(null);
        return b;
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
