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
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class KhStudioGradleEditorDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        File gradleFile = resolveGradleFile(scId);
        String initialContent = readFile(gradleFile);
        if (TextUtils.isEmpty(initialContent)) {
            initialContent = "repositories {\n"
                    + "    mavenCentral()\n"
                    + "    maven { url 'https://jitpack.io' }\n"
                    + "}\n\n"
                    + "dependencies {\n"
                    + "    implementation 'com.google.code.gson:gson:2.10.1'\n"
                    + "}\n";
        }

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
        title.setText("build.gradle");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText(gradleFile.getAbsolutePath());
        pathLabel.setTextColor(Color.parseColor("#94A3B8"));
        pathLabel.setTextSize(10.5f);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);

        titleBox.addView(title);
        titleBox.addView(pathLabel);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnCheck = makeToolbarBtn(activity, "Check", "#232C3D", "#60A5FA", "#334155");
        LinearLayout.LayoutParams chkLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32));
        chkLp.setMarginEnd(dp(activity, 6));
        toolbar.addView(btnCheck, chkLp);

        Button btnSave = makeToolbarBtn(activity, "Save", "#2563EB", "#FFFFFF", "#2563EB");
        toolbar.addView(btnSave, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32)));

        root.addView(toolbar);
        root.addView(divider(activity, "#2E394D"));

        ScrollView vScroll = new ScrollView(activity);
        vScroll.setFillViewport(true);
        vScroll.setBackgroundColor(Color.parseColor("#0D1117"));

        LinearLayout codeRow = new LinearLayout(activity);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView lineNumbers = new TextView(activity);
        lineNumbers.setTypeface(Typeface.MONOSPACE);
        lineNumbers.setTextSize(12f);
        lineNumbers.setTextColor(Color.parseColor("#4B5563"));
        lineNumbers.setBackgroundColor(Color.parseColor("#10151D"));
        lineNumbers.setGravity(Gravity.END | Gravity.TOP);
        lineNumbers.setPadding(dp(activity, 10), dp(activity, 12), dp(activity, 8), dp(activity, 24));
        lineNumbers.setMinWidth(dp(activity, 40));

        View gutterLine = new View(activity);
        gutterLine.setBackgroundColor(Color.parseColor("#1F2937"));

        HorizontalScrollView hScroll = new HorizontalScrollView(activity);
        hScroll.setFillViewport(true);

        EditText editor = new EditText(activity);
        editor.setText(initialContent);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(12f);
        editor.setTextColor(Color.parseColor("#E6EDF3"));
        editor.setBackgroundColor(Color.TRANSPARENT);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setPadding(dp(activity, 10), dp(activity, 12), dp(activity, 16), dp(activity, 24));
        editor.setHorizontallyScrolling(true);
        editor.setLineSpacing(dp(activity, 3), 1f);
        lineNumbers.setLineSpacing(dp(activity, 3), 1f);

        hScroll.addView(editor, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        codeRow.addView(lineNumbers, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        codeRow.addView(gutterLine, new LinearLayout.LayoutParams(dp(activity, 1), ViewGroup.LayoutParams.MATCH_PARENT));
        codeRow.addView(hScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        vScroll.addView(codeRow);
        root.addView(vScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(divider(activity, "#2E394D"));
        HorizontalScrollView chipScroll = new HorizontalScrollView(activity);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setBackgroundColor(Color.parseColor("#181D27"));

        LinearLayout chips = new LinearLayout(activity);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8));

        addChip(activity, chips, "+ JitPack", editor, "    maven { url 'https://jitpack.io' }\n");
        addChip(activity, chips, "+ OkHttp", editor, "    implementation 'com.squareup.okhttp3:okhttp:4.12.0'\n");
        addChip(activity, chips, "+ Gson", editor, "    implementation 'com.google.code.gson:gson:2.10.1'\n");
        addChip(activity, chips, "+ Glide", editor, "    implementation 'com.github.bumptech.glide:glide:4.16.0'\n");
        addChip(activity, chips, "+ RootEncoder", editor, "    implementation 'com.github.pedroSG94.RootEncoder:library:2.8.2'\n");

        chipScroll.addView(chips);
        root.addView(chipScroll);

        TextView statusBar = new TextView(activity);
        statusBar.setBackgroundColor(Color.parseColor("#12161F"));
        statusBar.setTextColor(Color.parseColor("#64748B"));
        statusBar.setTextSize(10.5f);
        statusBar.setPadding(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 5));
        root.addView(statusBar);

        Runnable syncLines = () -> {
            String txt = editor.getText() != null ? editor.getText().toString() : "";
            int count = countLines(txt);
            int deps = countDependencies(txt);
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i <= count; i++) {
                sb.append(i);
                if (i < count) sb.append('\n');
            }
            lineNumbers.setText(sb.toString());
            statusBar.setText("GRADLE  •  UTF-8  •  " + count + " lines  •  " + deps + " deps");
        };
        Handler hlHandler = new Handler(Looper.getMainLooper());
        Runnable hlRunnable = () -> KhStudioSyntaxHighlighter.highlightGradle(editor.getText());
        syncLines.run();
        hlRunnable.run();

        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                syncLines.run();
                hlHandler.removeCallbacks(hlRunnable);
                hlHandler.postDelayed(hlRunnable, 180);
            }
        });

        btnCheck.setOnClickListener(v -> {
            int count = countDependencies(editor.getText().toString());
            Toast.makeText(activity, count + " dependency terdeteksi", Toast.LENGTH_SHORT).show();
        });

        btnSave.setOnClickListener(v -> {
            if (writeFile(gradleFile, editor.getText().toString())) {
                Toast.makeText(activity, "Tersimpan ke " + gradleFile.getName(), Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            } else {
                Toast.makeText(activity, "Gagal menyimpan file", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.setContentView(root);
        applyFullScreen(dialog);
        dialog.show();
    }

    private static int countLines(String s) {
        if (TextUtils.isEmpty(s)) return 1;
        int n = 1;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '\n') n++;
        }
        return n;
    }

    private static int countDependencies(String text) {
        if (TextUtils.isEmpty(text)) return 0;
        int count = 0;
        for (String line : text.split("\n")) {
            String t = line.trim();
            if (t.startsWith("implementation ") || t.startsWith("api ") || t.startsWith("compileOnly ")) {
                count++;
            }
        }
        return count;
    }

    private static File resolveGradleFile(String scId) {
        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        File base = new File(Environment.getExternalStorageDirectory(), ".sketchware/mysc/" + id + "/app/build.gradle");
        if (base.exists()) return base;
        return new File(Environment.getExternalStorageDirectory(), ".sketchware/data/" + id + "/dependencies_khstudio.gradle");
    }

    private static void addChip(Activity activity, LinearLayout parent, String label, EditText target, String snippet) {
        Button b = makeToolbarBtn(activity, label, "#232C3D", "#E2E8F0", "#334155");
        b.setTextSize(11f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 30));
        lp.setMarginEnd(dp(activity, 6));
        b.setOnClickListener(v -> {
            int pos = Math.max(target.getSelectionStart(), 0);
            target.getText().insert(pos, snippet);
        });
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

    private static String readFile(File file) {
        if (file == null || !file.exists()) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append("\n");
        } catch (Exception ignored) {}
        return sb.toString();
    }

    private static boolean writeFile(File file, String content) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (FileOutputStream fos = new FileOutputStream(file, false)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Exception ignored) { return false; }
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
