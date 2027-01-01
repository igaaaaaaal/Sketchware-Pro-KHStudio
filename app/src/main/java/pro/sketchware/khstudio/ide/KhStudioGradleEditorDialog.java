package pro.sketchware.khstudio.ide;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.widget.FrameLayout;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
        boolean isDraft = "dependencies_khstudio.gradle".equals(gradleFile.getName());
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

        int bg = KhStudioTheme.bg(activity);
        int surface = KhStudioTheme.surface(activity);
        int surfaceAlt = KhStudioTheme.surfaceAlt(activity);
        int border = KhStudioTheme.border(activity);
        int textPrimary = KhStudioTheme.textPrimary(activity);
        int textSecondary = KhStudioTheme.textSecondary(activity);
        int textMuted = KhStudioTheme.textMuted(activity);
        int accent = KhStudioTheme.accent(activity);
        int greenColor = darkOr(bg, 0xFF34D399, 0xFF15803D);
        int amberColor = darkOr(bg, 0xFFFBBF24, 0xFFB45309);
        int redColor = darkOr(bg, 0xFFF87171, 0xFFDC2626);
        int onAccent = isDarkColor(accent) ? Color.WHITE : 0xFF0F172A;
        boolean dark = isDarkColor(bg);
        int d1 = Math.max(dp(activity, 1), 1);

        Dialog dialog = new Dialog(activity,
                dark ? android.R.style.Theme_Black_NoTitleBar : android.R.style.Theme_Light_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);

        // Header Toolbar
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(surface);
        toolbar.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));

        TextView btnBack = new TextView(activity);
        btnBack.setText("←");
        btnBack.setTextColor(textPrimary);
        btnBack.setTextSize(18f);
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setBackground(roundBox(surfaceAlt, border, d1, dp(activity, 10)));
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(activity, 36), dp(activity, 36));
        backLp.setMarginEnd(dp(activity, 10));
        btnBack.setOnClickListener(v -> dialog.dismiss());
        toolbar.addView(btnBack, backLp);

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(activity);
        title.setText("build.gradle");
        title.setTextColor(textPrimary);
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        titleRow.addView(title);

        int badgeColor = greenColor;
        int badgeStroke = KhStudioTheme.greenBorder(activity);
        TextView badge = makePillBadge(activity, "Auto-merge",
                withAlpha(badgeColor, 0x1A), badgeColor, badgeStroke, d1);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.setMarginStart(dp(activity, 6));
        titleRow.addView(badge, badgeLp);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText(shortenPath(gradleFile));
        pathLabel.setTextColor(textMuted);
        pathLabel.setTextSize(10.5f);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        pathLabel.setPadding(0, dp(activity, 1), 0, 0);

        titleBox.addView(titleRow);
        titleBox.addView(pathLabel);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnCheck = makePillButton(activity, "Check", surfaceAlt, accent, border, d1, dp(activity, 10));
        LinearLayout.LayoutParams chkLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32));
        chkLp.setMarginStart(dp(activity, 6));
        chkLp.setMarginEnd(dp(activity, 6));
        toolbar.addView(btnCheck, chkLp);

        Button btnSave = makePillButton(activity, "Save", accent, onAccent, accent, 0, dp(activity, 10));
        toolbar.addView(btnSave, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32)));

        root.addView(toolbar);
        root.addView(divider(activity, border));

        // Utility Strip (live brace/dep check + Wrap + Copy)
        LinearLayout utilBar = new LinearLayout(activity);
        utilBar.setOrientation(LinearLayout.HORIZONTAL);
        utilBar.setGravity(Gravity.CENTER_VERTICAL);
        utilBar.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 6));

        TextView liveStatus = new TextView(activity);
        liveStatus.setText("● Checking...");
        liveStatus.setTextSize(11f);
        liveStatus.setTypeface(Typeface.DEFAULT_BOLD);
        liveStatus.setTextColor(textMuted);
        liveStatus.setSingleLine(true);
        liveStatus.setEllipsize(TextUtils.TruncateAt.END);
        utilBar.addView(liveStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnWrap = makePillButton(activity, "Wrap", surfaceAlt, textSecondary, border, d1, dp(activity, 9));
        btnWrap.setTextSize(11f);
        btnWrap.setPadding(dp(activity, 10), 0, dp(activity, 10), 0);
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 28));
        wrapLp.setMarginStart(dp(activity, 8));
        wrapLp.setMarginEnd(dp(activity, 6));
        utilBar.addView(btnWrap, wrapLp);

        Button btnCopy = makePillButton(activity, "Copy", surfaceAlt, textSecondary, border, d1, dp(activity, 9));
        btnCopy.setTextSize(11f);
        btnCopy.setPadding(dp(activity, 10), 0, dp(activity, 10), 0);
        utilBar.addView(btnCopy, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 28)));

        root.addView(utilBar);

        // Code Editor Card
        LinearLayout editorCard = new LinearLayout(activity);
        editorCard.setOrientation(LinearLayout.VERTICAL);
        editorCard.setBackground(roundBox(surface, border, d1, dp(activity, 14)));
        editorCard.setPadding(d1, d1, d1, d1);

        ScrollView vScroll = new ScrollView(activity);
        vScroll.setFillViewport(true);

        LinearLayout codeRow = new LinearLayout(activity);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);

        float innerR = dp(activity, 13);
        GradientDrawable gutterBg = new GradientDrawable();
        gutterBg.setColor(surfaceAlt);
        gutterBg.setCornerRadii(new float[]{innerR, innerR, 0f, 0f, 0f, 0f, innerR, innerR});

        TextView lineNumbers = new TextView(activity);
        lineNumbers.setTypeface(Typeface.MONOSPACE);
        lineNumbers.setTextSize(12f);
        lineNumbers.setTextColor(textMuted);
        lineNumbers.setBackground(gutterBg);
        lineNumbers.setGravity(Gravity.END | Gravity.TOP);
        lineNumbers.setPadding(dp(activity, 10), dp(activity, 12), dp(activity, 8), dp(activity, 24));
        lineNumbers.setMinWidth(dp(activity, 38));

        View gutterLine = new View(activity);
        gutterLine.setBackgroundColor(border);

        HorizontalScrollView hScroll = new HorizontalScrollView(activity);
        hScroll.setFillViewport(true);

        EditText editor = new EditText(activity);
        editor.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(12f);
        editor.setTextColor(textPrimary);
        editor.setHintTextColor(textMuted);
        editor.setBackgroundColor(Color.TRANSPARENT);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 16), dp(activity, 28));
        editor.setHorizontallyScrolling(true);
        editor.setLineSpacing(dp(activity, 4), 1f);
        lineNumbers.setLineSpacing(dp(activity, 4), 1f);
        editor.setText(initialContent);

        hScroll.addView(editor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        codeRow.addView(lineNumbers, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        codeRow.addView(gutterLine, new LinearLayout.LayoutParams(d1, ViewGroup.LayoutParams.MATCH_PARENT));
        codeRow.addView(hScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        vScroll.addView(codeRow);
        editorCard.addView(vScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        cardLp.setMargins(dp(activity, 10), 0, dp(activity, 10), dp(activity, 8));
        root.addView(editorCard, cardLp);

        // Quick-Insert Chip Panel
        root.addView(divider(activity, border));
        HorizontalScrollView chipScroll = new HorizontalScrollView(activity);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setBackgroundColor(surface);

        LinearLayout chips = new LinearLayout(activity);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8));

        addChip(activity, chips, "+ JitPack", editor, "    maven { url 'https://jitpack.io' }\n", surfaceAlt, border, textPrimary, accent, d1);
        addChip(activity, chips, "+ OkHttp", editor, "    implementation 'com.squareup.okhttp3:okhttp:4.12.0'\n", surfaceAlt, border, textPrimary, accent, d1);
        addChip(activity, chips, "+ Gson", editor, "    implementation 'com.google.code.gson:gson:2.10.1'\n", surfaceAlt, border, textPrimary, accent, d1);
        addChip(activity, chips, "+ Glide", editor, "    implementation 'com.github.bumptech.glide:glide:4.16.0'\n", surfaceAlt, border, textPrimary, accent, d1);
        addChip(activity, chips, "+ RootEncoder", editor, "    implementation 'com.github.pedroSG94.RootEncoder:library:2.8.2'\n", surfaceAlt, border, textPrimary, accent, d1);

        chipScroll.addView(chips);
        root.addView(chipScroll);

        // Status Bar
        TextView statusBar = new TextView(activity);
        statusBar.setBackgroundColor(surfaceAlt);
        statusBar.setTextColor(textMuted);
        statusBar.setTextSize(10.5f);
        statusBar.setSingleLine(true);
        statusBar.setEllipsize(TextUtils.TruncateAt.END);
        statusBar.setPadding(dp(activity, 12), dp(activity, 5), dp(activity, 12), dp(activity, 6));
        root.addView(statusBar);

        final boolean[] ready = {false};
        final boolean[] dirty = {false};
        final boolean[] wrapEnabled = {false};
        final String[] lastError = {null};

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
            statusBar.setText("GRADLE  •  UTF-8  •  " + count + " lines  •  " + deps + " deps"
                    + "  •  Auto-merge"
                    + (dirty[0] ? "  •  Unsaved" : ""));
        };

        Runnable refreshLiveCheck = () -> {
            String txt = editor.getText() != null ? editor.getText().toString() : "";
            String err = checkGradleBalance(txt);
            int deps = countDependencies(txt);
            lastError[0] = err;
            if (err == null) {
                liveStatus.setText("● " + deps + " deps  •  Syntax OK");
                liveStatus.setTextColor(greenColor);
            } else {
                liveStatus.setText("● " + err);
                liveStatus.setTextColor(redColor);
            }
        };

        liveStatus.setOnClickListener(v -> {
            String txt = editor.getText() != null ? editor.getText().toString() : "";
            int deps = countDependencies(txt);
            if (lastError[0] != null) {
                Toast.makeText(activity, lastError[0], Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(activity, deps + " dependency terdeteksi, kurung {} seimbang", Toast.LENGTH_SHORT).show();
            }
        });

        Handler hlHandler = new Handler(Looper.getMainLooper());
        Runnable hlRunnable = () -> {
            if (editor.getText() != null) {
                applySyntaxGradle(editor.getText(), dark);
            }
            refreshLiveCheck.run();
        };

        syncLines.run();
        hlRunnable.run();
        ready[0] = true;

        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (ready[0]) dirty[0] = true;
                syncLines.run();
                hlHandler.removeCallbacks(hlRunnable);
                hlHandler.postDelayed(hlRunnable, 180);
            }
        });

        hScroll.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (wrapEnabled[0]) {
                int w = right - left;
                if (w > 0 && editor.getMaxWidth() != w) {
                    editor.setMaxWidth(w);
                    ViewGroup.LayoutParams elp = editor.getLayoutParams();
                    if (elp != null && elp.width != w) {
                        elp.width = w;
                        editor.setLayoutParams(elp);
                    }
                }
            }
        });

        btnWrap.setOnClickListener(v -> {
            wrapEnabled[0] = !wrapEnabled[0];
            boolean wrap = wrapEnabled[0];
            lineNumbers.setVisibility(wrap ? View.GONE : View.VISIBLE);
            gutterLine.setVisibility(wrap ? View.GONE : View.VISIBLE);
            editor.setHorizontallyScrolling(!wrap);
            if (wrap) {
                int w = Math.max(hScroll.getWidth(), codeRow.getWidth() - d1);
                if (w <= 0) w = activity.getResources().getDisplayMetrics().widthPixels - dp(activity, 24);
                editor.setMaxWidth(w);
                ViewGroup.LayoutParams elp = editor.getLayoutParams();
                if (elp != null) {
                    elp.width = w;
                    editor.setLayoutParams(elp);
                }
                hScroll.scrollTo(0, 0);
            } else {
                editor.setMaxWidth(Integer.MAX_VALUE);
                ViewGroup.LayoutParams elp = editor.getLayoutParams();
                if (elp != null) {
                    elp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                    editor.setLayoutParams(elp);
                }
            }
            styleToggleButton(btnWrap, wrap, accent, surfaceAlt, border, textSecondary, d1, dp(activity, 9));
            btnWrap.setText(wrap ? "Wrap ✓" : "Wrap");
        });

        btnCopy.setOnClickListener(v -> copyText(activity, "build.gradle",
                editor.getText() != null ? editor.getText().toString() : ""));

        btnCheck.setOnClickListener(v -> {
            refreshLiveCheck.run();
            String txt = editor.getText() != null ? editor.getText().toString() : "";
            int count = countDependencies(txt);
            if (lastError[0] == null) {
                Toast.makeText(activity, count + " dependency terdeteksi (kurung {} OK)", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(activity, lastError[0], Toast.LENGTH_LONG).show();
            }
        });

        btnSave.setOnClickListener(v -> {
            String content = editor.getText() != null ? editor.getText().toString() : "";
            if (writeFile(gradleFile, content)) {
                dirty[0] = false;
                Toast.makeText(activity, "Tersimpan (otomatis di-merge saat build)", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            } else {
                Toast.makeText(activity, "Gagal menyimpan file", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.setOnDismissListener(d -> hlHandler.removeCallbacks(hlRunnable));
        dialog.setContentView(root);
        applyFullScreen(dialog, bg, surface, dark);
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
        return new File(Environment.getExternalStorageDirectory(),
                ".khstudio/data/" + id + "/dependencies_khstudio.gradle");
    }

    public static String mergeOverlay(String scId, String baseGradle) {
        if (TextUtils.isEmpty(baseGradle) || TextUtils.isEmpty(scId)) return baseGradle;
        File overlayFile = resolveGradleFile(scId);
        if (!overlayFile.isFile()) return baseGradle;
        String overlay = readFile(overlayFile);
        if (TextUtils.isEmpty(overlay.trim())) return baseGradle;

        try {
            java.util.List<String> repoLines = extractBlockLines(overlay, "repositories");
            java.util.List<String> depLines = extractBlockLines(overlay, "dependencies");
            if (repoLines.isEmpty() && depLines.isEmpty()) return baseGradle;

            String result = baseGradle;
            if (!repoLines.isEmpty()) {
                result = injectIntoBlock(result, "repositories", "KHStudio Gradle Repositories", repoLines);
            }
            if (!depLines.isEmpty()) {
                result = injectIntoBlock(result, "dependencies", "KHStudio Gradle Dependencies", depLines);
            }
            return result;
        } catch (Throwable t) {
            android.util.Log.w("KHGradleOverlay", "Skip invalid overlay: " + t.getMessage());
            return baseGradle;
        }
    }

    private static java.util.List<String> extractBlockLines(String src, String blockName) {
        java.util.List<String> out = new java.util.ArrayList<>();
        Matcher m = Pattern.compile("\\b" + Pattern.quote(blockName) + "\\s*\\{").matcher(src);
        while (m.find()) {
            int open = m.end() - 1;
            int depth = 1;
            int i = open + 1;
            while (i < src.length() && depth > 0) {
                char c = src.charAt(i);
                if (c == '{') depth++;
                else if (c == '}') depth--;
                i++;
            }
            if (depth == 0) {
                String body = src.substring(open + 1, i - 1);
                for (String raw : body.split("\n")) {
                    String t = raw.trim();
                    if (!t.isEmpty() && !t.startsWith("//")) {
                        out.add(t);
                    }
                }
            }
        }
        return out;
    }

    private static String injectIntoBlock(String base, String blockName, String label, java.util.List<String> lines) {
        java.util.List<String> toAdd = new java.util.ArrayList<>();
        String compactBase = base.replaceAll("\\s+", "");
        for (String line : lines) {
            String compactLine = line.replaceAll("\\s+", "");
            if (!compactBase.contains(compactLine)) {
                toAdd.add(line);
            }
        }
        if (toAdd.isEmpty()) return base;

        StringBuilder block = new StringBuilder();
        block.append("    // ").append(label).append("\n");
        for (String line : toAdd) {
            block.append("    ").append(line).append("\n");
        }
        block.append("    // /").append(label).append("\n");

        Matcher m = Pattern.compile("\\b" + Pattern.quote(blockName) + "\\s*\\{").matcher(base);
        if (m.find()) {
            int open = m.end() - 1;
            int depth = 1;
            int i = open + 1;
            while (i < base.length() && depth > 0) {
                char c = base.charAt(i);
                if (c == '{') depth++;
                else if (c == '}') depth--;
                i++;
            }
            if (depth == 0) {
                int closePos = i - 1;
                return base.substring(0, closePos) + "\n" + block + base.substring(closePos);
            }
        }
        return base + "\n" + blockName + " {\n" + block + "}\n";
    }

    private static void addChip(Activity activity, LinearLayout parent, String label, EditText target,
            String snippet, int bg, int border, int textColor, int accent, int strokePx) {
        Button b = makePillButton(activity, label, bg, textColor, border, strokePx, dp(activity, 999));
        if (label.startsWith("+")) {
            SpannableString ss = new SpannableString(label);
            ss.setSpan(new ForegroundColorSpan(accent), 0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setText(ss);
        }
        b.setTextSize(11f);
        b.setPadding(dp(activity, 12), 0, dp(activity, 12), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 31));
        lp.setMarginEnd(dp(activity, 6));
        b.setOnClickListener(v -> {
            int pos = Math.max(target.getSelectionStart(), 0);
            if (target.getText() != null) {
                target.getText().insert(pos, snippet);
            }
        });
        parent.addView(b, lp);
    }

    private static TextView makePillBadge(Activity a, String text, int bg, int fg, int stroke, int strokePx) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(10f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(fg);
        tv.setPadding(dp(a, 7), dp(a, 2), dp(a, 7), dp(a, 2));
        tv.setBackground(roundBox(bg, stroke, strokePx, dp(a, 999)));
        return tv;
    }

    private static Button makePillButton(Activity a, String text, int bg, int fg, int stroke, int strokePx, int radiusPx) {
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
        b.setTextColor(fg);
        b.setBackground(roundBox(bg, stroke, strokePx, radiusPx));
        b.setStateListAnimator(null);
        return b;
    }

    private static void styleToggleButton(Button b, boolean active, int accent,
            int surfaceAlt, int border, int textSecondary, int strokePx, int radiusPx) {
        if (active) {
            b.setBackground(roundBox(withAlpha(accent, 0x1A), accent, strokePx, radiusPx));
            b.setTextColor(accent);
        } else {
            b.setBackground(roundBox(surfaceAlt, border, strokePx, radiusPx));
            b.setTextColor(textSecondary);
        }
    }

    private static GradientDrawable roundBox(int bg, int stroke, int strokePx, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        if (strokePx > 0) d.setStroke(strokePx, stroke);
        d.setCornerRadius(radiusPx);
        return d;
    }

    private static View divider(Activity a, int color) {
        View v = new View(a);
        v.setBackgroundColor(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(dp(a, 1), 1)));
        return v;
    }

    private static void applyFullScreen(Dialog dialog, int bg, int barColor, boolean dark) {
        Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(bg));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            w.setStatusBarColor(barColor);
            w.setNavigationBarColor(barColor);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            View decor = w.getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                else flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    private static String checkGradleBalance(String text) {
        if (TextUtils.isEmpty(text)) return null;
        int braces = 0;
        boolean inSingle = false;
        boolean inDouble = false;
        boolean inLineComment = false;
        boolean inBlockComment = false;
        int n = text.length();
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            char next = (i + 1 < n) ? text.charAt(i + 1) : '\0';
            if (inLineComment) {
                if (c == '\n') inLineComment = false;
                continue;
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false;
                    i++;
                }
                continue;
            }
            if (inSingle) {
                if (c == '\\' && i + 1 < n) { i++; continue; }
                if (c == '\'') inSingle = false;
                continue;
            }
            if (inDouble) {
                if (c == '\\' && i + 1 < n) { i++; continue; }
                if (c == '"') inDouble = false;
                continue;
            }
            if (c == '/' && next == '/') { inLineComment = true; i++; continue; }
            if (c == '/' && next == '*') { inBlockComment = true; i++; continue; }
            if (c == '\'') { inSingle = true; continue; }
            if (c == '"') { inDouble = true; continue; }
            if (c == '{') braces++;
            else if (c == '}') {
                braces--;
                if (braces < 0) return "Kurung '}' berlebih";
            }
        }
        if (inSingle || inDouble) return "Tanda kutip belum ditutup";
        if (inBlockComment) return "Komentar /* belum ditutup";
        if (braces != 0) return "Kurung '{' belum ditutup (" + braces + ")";
        return null;
    }

    private static void applySyntaxGradle(Editable text, boolean dark) {
        if (text == null || text.length() == 0) return;
        int len = text.length();
        for (ForegroundColorSpan span : text.getSpans(0, len, ForegroundColorSpan.class)) {
            text.removeSpan(span);
        }
        int cBlock = dark ? 0xFFD2A8FF : 0xFF8250DF;
        int cConfig = dark ? 0xFF79C0FF : 0xFF0550AE;
        int cKeyword = dark ? 0xFFFF7B72 : 0xFFCF222E;
        int cString = dark ? 0xFFA5D6FF : 0xFF116329;
        int cComment = dark ? 0xFF8B949E : 0xFF6E7781;

        applyPattern(text, len, Pattern.compile("\\b(plugins|android|repositories|dependencies|buildTypes|defaultConfig|compileOptions|sourceSets|packagingOptions|packaging|allprojects|subprojects|ext|task|maven|google|mavenCentral|gradlePluginPortal)\\b"), cBlock);
        applyPattern(text, len, Pattern.compile("\\b(implementation|api|compileOnly|runtimeOnly|testImplementation|androidTestImplementation|annotationProcessor|kapt|ksp|coreLibraryDesugaring|classpath|id|apply|plugin|url|def|true|false)\\b"), cConfig);
        applyPattern(text, len, Pattern.compile("\\b(minSdk|minSdkVersion|targetSdk|targetSdkVersion|compileSdk|compileSdkVersion|versionCode|versionName|applicationId|namespace|minifyEnabled|shrinkResources|proguardFiles)\\b"), cKeyword);
        applyPattern(text, len, Pattern.compile("'[^']*'|\"[^\"]*\""), cString);
        applyPattern(text, len, Pattern.compile("//[^\\n]*|/\\*[\\s\\S]*?\\*/"), cComment);
    }

    private static void applyPattern(Editable text, int len, Pattern pattern, int color) {
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            int start = m.start();
            int end = m.end();
            if (start >= 0 && end <= len && start < end) {
                text.setSpan(new ForegroundColorSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    private static void copyText(Activity activity, String label, String value) {
        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value));
            Toast.makeText(activity, "Disalin ke clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    private static String shortenPath(File file) {
        String path = file.getAbsolutePath();
        String root = Environment.getExternalStorageDirectory().getAbsolutePath();
        if (path.startsWith(root + File.separator)) {
            return path.substring(root.length() + 1);
        }
        return path;
    }

    private static boolean isDarkColor(int color) {
        double lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color);
        return lum < 128.0;
    }

    private static int darkOr(int bg, int darkVal, int lightVal) {
        return isDarkColor(bg) ? darkVal : lightVal;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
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
