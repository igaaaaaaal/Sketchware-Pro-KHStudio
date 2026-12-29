package pro.sketchware.khstudio.ide;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.Spannable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class KhStudioCppEditorActivity extends AppCompatActivity {

    public static final String EXTRA_SC_ID = "sc_id";
    public static final String EXTRA_FILE_NAME = "file_name";

    private static final Pattern PATTERN_CPP_COMMENT = Pattern.compile("//.*|/\\*[\\s\\S]*?\\*/");
    private static final Pattern PATTERN_HASH_COMMENT = Pattern.compile("#.*");
    private static final Pattern PATTERN_STRING = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'");
    private static final Pattern PATTERN_PREPROC = Pattern.compile("^\\s*#\\s*(?:include|define|ifdef|ifndef|endif|pragma|if|else|elif|undef)\\b", Pattern.MULTILINE);
    private static final Pattern PATTERN_KEYWORDS = Pattern.compile("\\b(?:int|void|char|bool|float|double|long|short|unsigned|signed|const|static|extern|inline|return|if|else|for|while|do|switch|case|break|continue|class|struct|namespace|using|public|private|protected|new|delete|nullptr|true|false|auto|typedef|template|typename|sizeof|JNIEXPORT|JNICALL|cmake_minimum_required|project|add_library|find_library|target_link_libraries|set|endif|SHARED|STATIC|VERSION)\\b");
    private static final Pattern PATTERN_TYPES = Pattern.compile("\\b(?:JNIEnv|jobject|jstring|jint|jlong|jboolean|jfloat|jdouble|jbyteArray|jintArray|jclass|jmethodID|jfieldID|std|string|vector|map|size_t|uint8_t|uint32_t|int32_t|int64_t)\\b");
    private static final Pattern PATTERN_NUMBER = Pattern.compile("\\b(?:0x[0-9a-fA-F]+|\\d+(?:\\.\\d+)?f?)\\b");
    private static final Pattern PATTERN_FUNC = Pattern.compile("\\b([a-zA-Z_][a-zA-Z0-9_]*)\\s*(?=\\()");

    private static final List<String> AUTOCOMPLETE_WORDS = Arrays.asList(
            "JNIEXPORT", "JNICALL", "JNIEnv*", "jobject", "jstring", "jint", "jlong", "jboolean",
            "jfloat", "jdouble", "jclass", "jbyteArray", "jintArray", "NewStringUTF",
            "GetStringUTFChars", "ReleaseStringUTFChars", "std::string", "std::vector",
            "extern \"C\"", "#include <jni.h>", "#include <string>", "#include <android/log.h>",
            "__android_log_print", "nullptr", "return", "sizeof", "static", "const", "inline",
            "unsigned", "struct", "class", "namespace", "template", "auto", "void", "char*",
            "int32_t", "uint8_t", "cmake_minimum_required", "add_library", "find_library",
            "target_link_libraries", "SHARED", "STATIC"
    );

    private static final String[] QUICK_SYMBOLS = {"{", "}", "(", ")", ";", "<", ">", "*", "&", "->", "::", "\""};

    private File cppDir;
    private File currentFile;
    private String scId;
    private boolean isDirty = false;
    private boolean suppressWatcher = false;

    private TextView subtitleView;
    private TextView lineNumbersView;
    private TextView cursorStatusView;
    private EditText codeEditor;
    private LinearLayout tabsRow;
    private LinearLayout suggestRow;
    private HorizontalScrollView suggestScroll;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable highlightTask;

    public static void start(Context context, String scId, String fileName) {
        Intent intent = new Intent(context, KhStudioCppEditorActivity.class);
        intent.putExtra(EXTRA_SC_ID, scId);
        if (!TextUtils.isEmpty(fileName)) {
            intent.putExtra(EXTRA_FILE_NAME, fileName);
        }
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        scId = getIntent().getStringExtra(EXTRA_SC_ID);
        if (TextUtils.isEmpty(scId)) scId = "000";
        String initialFile = getIntent().getStringExtra(EXTRA_FILE_NAME);

        cppDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + scId + "/files/cpp");
        if (!cppDir.exists()) {
            cppDir.mkdirs();
        }

        int bgColor = KhStudioTheme.bg(this);
        int surfaceColor = KhStudioTheme.surface(this);
        int surfaceAltColor = KhStudioTheme.surfaceAlt(this);
        int borderColor = KhStudioTheme.border(this);
        int textColor = KhStudioTheme.textPrimary(this);
        int secondaryColor = KhStudioTheme.textSecondary(this);
        int mutedColor = KhStudioTheme.textMuted(this);
        int accentColor = KhStudioTheme.accent(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bgColor);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        // Header Toolbar
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(surfaceColor);
        toolbar.setPadding(dp(8), dp(8), dp(12), dp(8));

        TextView btnBack = new TextView(this);
        btnBack.setText("←");
        btnBack.setTextColor(textColor);
        btnBack.setTextSize(19f);
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setBackground(KhStudioTheme.rippleRect(this, Color.TRANSPARENT, 0, 0, dp(18)));
        btnBack.setOnClickListener(v -> finish());
        toolbar.addView(btnBack, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        titleWrap.setPadding(dp(6), 0, dp(8), 0);

        TextView titleView = new TextView(this);
        titleView.setText("C/C++ Studio Editor");
        titleView.setTextColor(textColor);
        titleView.setTextSize(15f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);

        subtitleView = new TextView(this);
        subtitleView.setText("Project #" + scId);
        subtitleView.setTextColor(secondaryColor);
        subtitleView.setTextSize(11f);
        titleWrap.addView(titleView);
        titleWrap.addView(subtitleView);
        toolbar.addView(titleWrap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnNew = makePillButton("+ File", surfaceAltColor, textColor, borderColor);
        LinearLayout.LayoutParams lpNew = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        lpNew.setMarginEnd(dp(6));
        toolbar.addView(btnNew, lpNew);

        Button btnSave = makePillButton("Save", accentColor, Color.WHITE, accentColor);
        toolbar.addView(btnSave, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));

        root.addView(toolbar);

        // File Tabs Strip
        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        tabsScroll.setBackgroundColor(surfaceColor);
        tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setPadding(dp(10), dp(4), dp(10), dp(8));
        tabsScroll.addView(tabsRow);
        root.addView(tabsScroll);
        root.addView(KhStudioTheme.divider(this));

        // Code Editor Area
        ScrollView vScroll = new ScrollView(this);
        vScroll.setFillViewport(true);
        vScroll.setBackgroundColor(bgColor);

        LinearLayout editorRow = new LinearLayout(this);
        editorRow.setOrientation(LinearLayout.HORIZONTAL);
        editorRow.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        lineNumbersView = new TextView(this);
        lineNumbersView.setTypeface(Typeface.MONOSPACE);
        lineNumbersView.setTextSize(13f);
        lineNumbersView.setTextColor(mutedColor);
        lineNumbersView.setBackgroundColor(KhStudioTheme.consoleBg(this));
        lineNumbersView.setGravity(Gravity.END | Gravity.TOP);
        lineNumbersView.setPadding(dp(10), dp(12), dp(8), dp(24));
        lineNumbersView.setMinWidth(dp(40));
        lineNumbersView.setLineSpacing(dp(4), 1f);
        lineNumbersView.setText("1");
        editorRow.addView(lineNumbersView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View gutterBorder = new View(this);
        gutterBorder.setBackgroundColor(borderColor);
        editorRow.addView(gutterBorder, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));

        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.setFillViewport(true);
        hScroll.setHorizontalScrollBarEnabled(true);

        codeEditor = new EditText(this);
        codeEditor.setTypeface(Typeface.MONOSPACE);
        codeEditor.setTextSize(13f);
        codeEditor.setTextColor(textColor);
        codeEditor.setHint("Write C/C++ or CMake code here...");
        codeEditor.setHintTextColor(mutedColor);
        codeEditor.setBackground(null);
        codeEditor.setGravity(Gravity.TOP | Gravity.START);
        codeEditor.setPadding(dp(12), dp(12), dp(24), dp(24));
        codeEditor.setLineSpacing(dp(4), 1f);
        codeEditor.setHorizontallyScrolling(true);
        codeEditor.setTextIsSelectable(true);

        hScroll.addView(codeEditor, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        editorRow.addView(hScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        vScroll.addView(editorRow);
        root.addView(vScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Autocomplete Strip
        suggestScroll = new HorizontalScrollView(this);
        suggestScroll.setHorizontalScrollBarEnabled(false);
        suggestScroll.setBackgroundColor(surfaceColor);
        suggestScroll.setVisibility(View.GONE);
        suggestRow = new LinearLayout(this);
        suggestRow.setOrientation(LinearLayout.HORIZONTAL);
        suggestRow.setPadding(dp(8), dp(6), dp(8), dp(2));
        suggestScroll.addView(suggestRow);
        root.addView(suggestScroll);

        root.addView(KhStudioTheme.divider(this));

        // Quick Symbols Bar
        HorizontalScrollView symScroll = new HorizontalScrollView(this);
        symScroll.setHorizontalScrollBarEnabled(false);
        symScroll.setBackgroundColor(surfaceColor);
        LinearLayout symRow = new LinearLayout(this);
        symRow.setOrientation(LinearLayout.HORIZONTAL);
        symRow.setPadding(dp(8), dp(6), dp(8), dp(6));
        for (String sym : QUICK_SYMBOLS) {
            TextView key = new TextView(this);
            key.setText(sym);
            key.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            key.setTextSize(12.5f);
            key.setTextColor(textColor);
            key.setBackground(KhStudioTheme.rippleRect(this, surfaceAltColor, borderColor, dp(1), dp(7)));
            key.setPadding(dp(11), dp(5), dp(11), dp(5));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            key.setOnClickListener(v -> insertAtCursor(sym));
            symRow.addView(key, lp);
        }
        symScroll.addView(symRow);
        root.addView(symScroll);

        // Status Bar
        LinearLayout statusBar = new LinearLayout(this);
        statusBar.setOrientation(LinearLayout.HORIZONTAL);
        statusBar.setGravity(Gravity.CENTER_VERTICAL);
        statusBar.setBackgroundColor(surfaceColor);
        statusBar.setPadding(dp(12), dp(2), dp(12), dp(6));

        cursorStatusView = new TextView(this);
        cursorStatusView.setText("Ln 1, Col 1  •  1 lines");
        cursorStatusView.setTextColor(secondaryColor);
        cursorStatusView.setTextSize(11f);
        cursorStatusView.setTypeface(Typeface.MONOSPACE);
        statusBar.addView(cursorStatusView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(statusBar);

        setContentView(root);
        KhStudioTheme.applySystemBars(getWindow(), this);

        // Listeners
        btnSave.setOnClickListener(v -> saveCurrentFile());
        btnNew.setOnClickListener(v -> showNewFileDialog());

        highlightTask = this::applySyntaxHighlighting;
        codeEditor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (suppressWatcher) return;
                isDirty = true;
                updateSubtitle();
                updateLineNumbersAndStatus();
                updateAutocomplete();
                handler.removeCallbacks(highlightTask);
                handler.postDelayed(highlightTask, 120);
            }
        });

        codeEditor.setOnClickListener(v -> {
            updateLineNumbersAndStatus();
            updateAutocomplete();
        });

        loadTabsAndOpen(initialFile);
    }

    private void loadTabsAndOpen(String targetName) {
        tabsRow.removeAllViews();
        File[] files = cppDir.listFiles(File::isFile);
        if (files == null || files.length == 0) {
            currentFile = null;
            codeEditor.setText("");
            updateSubtitle();
            updateLineNumbersAndStatus();
            return;
        }
        Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

        File toOpen = null;
        for (File f : files) {
            if (targetName != null && f.getName().equals(targetName)) {
                toOpen = f;
            }
        }
        if (toOpen == null) {
            toOpen = currentFile != null && currentFile.exists() ? currentFile : files[0];
        }

        for (File f : files) {
            boolean active = f.getAbsolutePath().equals(toOpen.getAbsolutePath());
            TextView tab = new TextView(this);
            tab.setText(f.getName());
            tab.setTextSize(12f);
            tab.setTypeface(Typeface.MONOSPACE, active ? Typeface.BOLD : Typeface.NORMAL);
            tab.setTextColor(active ? KhStudioTheme.blueText(this) : KhStudioTheme.textSecondary(this));
            tab.setPadding(dp(12), dp(6), dp(12), dp(6));
            tab.setBackground(KhStudioTheme.rippleRect(
                    this,
                    active ? KhStudioTheme.blueBg(this) : KhStudioTheme.surfaceAlt(this),
                    active ? KhStudioTheme.blueBorder(this) : KhStudioTheme.border(this),
                    dp(1),
                    dp(16)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            tab.setOnClickListener(v -> {
                if (isDirty && currentFile != null) {
                    saveCurrentFile();
                }
                loadTabsAndOpen(f.getName());
            });
            tabsRow.addView(tab, lp);
        }

        openFile(toOpen);
    }

    private void openFile(File file) {
        currentFile = file;
        String content = readText(file);
        suppressWatcher = true;
        codeEditor.setText(content);
        codeEditor.setSelection(0);
        suppressWatcher = false;
        isDirty = false;
        updateSubtitle();
        updateLineNumbersAndStatus();
        applySyntaxHighlighting();
        suggestScroll.setVisibility(View.GONE);
    }

    private void saveCurrentFile() {
        if (currentFile == null) {
            Toast.makeText(this, "Belum ada file yang dipilih", Toast.LENGTH_SHORT).show();
            return;
        }
        try (FileOutputStream fos = new FileOutputStream(currentFile)) {
            fos.write(codeEditor.getText().toString().getBytes(StandardCharsets.UTF_8));
            isDirty = false;
            updateSubtitle();
            Toast.makeText(this, "Tersimpan: " + currentFile.getName(), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Gagal simpan: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showNewFileDialog() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(20), dp(8), dp(20), dp(4));

        EditText input = new EditText(this);
        input.setHint("contoh: helper.cpp atau helper.h");
        input.setSingleLine(true);
        wrap.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Buat File C/C++ Baru")
                .setView(wrap)
                .setPositiveButton("Buat", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (TextUtils.isEmpty(name)) return;
                    File newFile = new File(cppDir, name);
                    if (!newFile.exists()) {
                        try (FileOutputStream fos = new FileOutputStream(newFile)) {
                            String starter = name.endsWith(".h")
                                    ? "#pragma once\n\n"
                                    : "#include <jni.h>\n\n";
                            fos.write(starter.getBytes(StandardCharsets.UTF_8));
                        } catch (Exception e) {
                            Toast.makeText(this, "Gagal buat file: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            return;
                        }
                    }
                    loadTabsAndOpen(newFile.getName());
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void updateSubtitle() {
        String name = currentFile == null ? "-" : currentFile.getName();
        subtitleView.setText("Project #" + scId + "  •  " + name + (isDirty ? " •" : ""));
    }

    private void updateLineNumbersAndStatus() {
        Editable text = codeEditor.getText();
        int lines = Math.max(1, codeEditor.getLineCount());
        int nl = 1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') nl++;
        }
        lines = Math.max(lines, nl);

        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= lines; i++) {
            sb.append(i);
            if (i < lines) sb.append('\n');
        }
        lineNumbersView.setText(sb.toString());

        int pos = Math.max(0, codeEditor.getSelectionStart());
        int ln = 1;
        int col = 1;
        for (int i = 0; i < pos && i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                ln++;
                col = 1;
            } else {
                col++;
            }
        }
        String ext = "TEXT";
        if (currentFile != null) {
            String n = currentFile.getName().toLowerCase(Locale.ROOT);
            if (n.endsWith(".cpp") || n.endsWith(".cc") || n.endsWith(".c") || n.endsWith(".h")) ext = "C/C++";
            else if (n.endsWith(".txt")) ext = "CMake";
            else if (n.endsWith(".yml") || n.endsWith(".yaml")) ext = "YAML";
        }
        cursorStatusView.setText("Ln " + ln + ", Col " + col + "  •  " + lines + " lines  •  " + ext);
    }

    private void applySyntaxHighlighting() {
        Editable text = codeEditor.getText();
        if (text == null || text.length() == 0) return;
        String src = text.toString();

        suppressWatcher = true;
        ForegroundColorSpan[] oldSpans = text.getSpans(0, text.length(), ForegroundColorSpan.class);
        for (ForegroundColorSpan span : oldSpans) {
            text.removeSpan(span);
        }

        boolean isHashLang = currentFile != null &&
                (currentFile.getName().endsWith(".txt") || currentFile.getName().endsWith(".yml") || currentFile.getName().endsWith(".yaml"));

        applyPattern(text, src, PATTERN_NUMBER, KhStudioTheme.synNumber(this));
        applyPattern(text, src, PATTERN_FUNC, KhStudioTheme.synFunc(this), 1);
        applyPattern(text, src, PATTERN_KEYWORDS, KhStudioTheme.synKeyword(this));
        applyPattern(text, src, PATTERN_TYPES, KhStudioTheme.synBuiltin(this));
        if (!isHashLang) {
            applyPattern(text, src, PATTERN_PREPROC, KhStudioTheme.synDecorator(this));
        }
        applyPattern(text, src, PATTERN_STRING, KhStudioTheme.synString(this));
        applyPattern(text, src, isHashLang ? PATTERN_HASH_COMMENT : PATTERN_CPP_COMMENT, KhStudioTheme.synComment(this));

        suppressWatcher = false;
    }

    private void applyPattern(Editable text, String src, Pattern p, int color) {
        applyPattern(text, src, p, color, 0);
    }

    private void applyPattern(Editable text, String src, Pattern p, int color, int group) {
        Matcher m = p.matcher(src);
        while (m.find()) {
            int s = m.start(group);
            int e = m.end(group);
            if (s >= 0 && e > s && e <= text.length()) {
                text.setSpan(new ForegroundColorSpan(color), s, e, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    private void updateAutocomplete() {
        int pos = codeEditor.getSelectionStart();
        if (pos <= 0) {
            suggestScroll.setVisibility(View.GONE);
            return;
        }
        String text = codeEditor.getText().toString();
        int start = pos;
        while (start > 0) {
            char c = text.charAt(start - 1);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '#' || c == ':') {
                start--;
            } else {
                break;
            }
        }
        String prefix = text.substring(start, pos);
        if (prefix.length() < 1) {
            suggestScroll.setVisibility(View.GONE);
            return;
        }

        List<String> matches = new ArrayList<>();
        String low = prefix.toLowerCase(Locale.ROOT);
        for (String w : AUTOCOMPLETE_WORDS) {
            if (w.toLowerCase(Locale.ROOT).startsWith(low) && !w.equals(prefix)) {
                matches.add(w);
                if (matches.size() >= 10) break;
            }
        }

        suggestRow.removeAllViews();
        if (matches.isEmpty()) {
            suggestScroll.setVisibility(View.GONE);
            return;
        }

        final int wordStart = start;
        for (String suggestion : matches) {
            TextView chip = new TextView(this);
            chip.setText(suggestion);
            chip.setTypeface(Typeface.MONOSPACE);
            chip.setTextSize(11.5f);
            chip.setTextColor(KhStudioTheme.blueText(this));
            chip.setBackground(KhStudioTheme.rippleRect(
                    this,
                    KhStudioTheme.blueBg(this),
                    KhStudioTheme.blueBorder(this),
                    dp(1),
                    dp(8)));
            chip.setPadding(dp(10), dp(4), dp(10), dp(4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            chip.setOnClickListener(v -> {
                int curPos = codeEditor.getSelectionStart();
                if (wordStart <= curPos && curPos <= codeEditor.getText().length()) {
                    codeEditor.getText().replace(wordStart, curPos, suggestion);
                    suggestScroll.setVisibility(View.GONE);
                }
            });
            suggestRow.addView(chip, lp);
        }
        suggestScroll.setVisibility(View.VISIBLE);
    }

    private void insertAtCursor(String s) {
        int start = Math.max(0, codeEditor.getSelectionStart());
        int end = Math.max(0, codeEditor.getSelectionEnd());
        codeEditor.getText().replace(Math.min(start, end), Math.max(start, end), s);
    }

    private String readText(File file) {
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buf = new byte[(int) file.length()];
            int read = fis.read(buf);
            if (read <= 0) return "";
            return new String(buf, 0, read, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private int dp(int v) {
        return KhStudioTheme.dp(this, v);
    }

    private Button makePillButton(String label, int bg, int fg, int stroke) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(fg);
        b.setStateListAnimator(null);
        b.setBackground(KhStudioTheme.rippleRect(this, bg, stroke, dp(1), dp(8)));
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    @Override
    protected void onDestroy() {
        if (highlightTask != null) {
            handler.removeCallbacks(highlightTask);
        }
        super.onDestroy();
    }
}
