package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.ViewGroup;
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

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#12161F"));
        int pad = dp(activity, 14);
        root.setPadding(pad, pad, pad, pad);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText("cwd: " + workDir.getAbsolutePath());
        pathLabel.setTextColor(Color.parseColor("#94A3B8"));
        pathLabel.setTextSize(11f);
        pathLabel.setPadding(0, 0, 0, dp(activity, 8));
        root.addView(pathLabel);

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(Color.parseColor("#0D1117"));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 260));
        TextView output = new TextView(activity);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextSize(11.5f);
        output.setTextColor(Color.parseColor("#86EFAC"));
        output.setTextIsSelectable(true);
        int outPad = dp(activity, 10);
        output.setPadding(outPad, outPad, outPad, outPad);
        output.setText("KHStudio Shell ready.\nType a command or tap a quick chip below.\n\n");
        scroll.addView(output);
        root.addView(scroll, scrollLp);

        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(activity);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(activity, 8), 0, dp(activity, 8));

        LinearLayout inputRow = new LinearLayout(activity);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);

        EditText cmdInput = new EditText(activity);
        cmdInput.setHint("e.g. ls -la");
        cmdInput.setHintTextColor(Color.parseColor("#64748B"));
        cmdInput.setTextColor(Color.parseColor("#F3F6FA"));
        cmdInput.setBackgroundColor(Color.parseColor("#1B2230"));
        cmdInput.setTypeface(Typeface.MONOSPACE);
        cmdInput.setTextSize(12f);
        cmdInput.setSingleLine(true);
        cmdInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        int inPad = dp(activity, 10);
        cmdInput.setPadding(inPad, dp(activity, 8), inPad, dp(activity, 8));
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inLp.setMarginEnd(dp(activity, 8));

        Button runBtn = new Button(activity);
        runBtn.setText("Run");
        runBtn.setAllCaps(false);
        runBtn.setTextColor(Color.parseColor("#F3F6FA"));
        runBtn.setBackgroundColor(Color.parseColor("#2563EB"));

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

        runBtn.setOnClickListener(v -> execute.run());
        cmdInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                execute.run();
                return true;
            }
            return false;
        });

        inputRow.addView(cmdInput, inLp);
        inputRow.addView(runBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addChip(activity, chips, "ls -la", () -> {
            cmdInput.setText("ls -la");
            execute.run();
        });
        addChip(activity, chips, "pwd", () -> {
            cmdInput.setText("pwd");
            execute.run();
        });
        addChip(activity, chips, "du -sh", () -> {
            cmdInput.setText("du -sh .");
            execute.run();
        });
        addChip(activity, chips, "Java Files", () -> {
            cmdInput.setText("find . -maxdepth 5 -name '*.java'");
            execute.run();
        });
        addChip(activity, chips, "Clear", () -> output.setText(""));

        hsv.addView(chips);
        root.addView(hsv);
        root.addView(inputRow);

        new AlertDialog.Builder(activity)
                .setTitle("KHStudio Shell")
                .setView(root)
                .setNegativeButton("Tutup", null)
                .show();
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
                if (lines >= 300) {
                    sb.append("... (output truncated at 300 lines)\n");
                }
            }
            int code = process.waitFor();
            if (sb.length() == 0) {
                sb.append("(exit ").append(code).append(")\n");
            }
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
        Button b = new Button(activity);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(11f);
        b.setTextColor(Color.parseColor("#F3F6FA"));
        b.setBackgroundColor(Color.parseColor("#232C3D"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 34));
        lp.setMarginEnd(dp(activity, 6));
        b.setOnClickListener(v -> onClick.run());
        parent.addView(b, lp);
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
