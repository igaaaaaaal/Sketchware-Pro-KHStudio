package pro.sketchware.khstudio.ide;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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

    private static final int COLOR_BG = Color.parseColor("#0D1117");
    private static final int COLOR_SURFACE = Color.parseColor("#161B22");
    private static final int COLOR_SURFACE_ALT = Color.parseColor("#1C222D");
    private static final int COLOR_BORDER = Color.parseColor("#2A3342");
    private static final int COLOR_TEXT = Color.parseColor("#E6EDF3");
    private static final int COLOR_MUTED = Color.parseColor("#8B949E");
    private static final int COLOR_ACCENT = Color.parseColor("#3B82F6");

    // Syntax colors (GitHub Dark / Tokyo Night style)
    private static final int SYN_KEYWORD = Color.parseColor("#FF7B72");
    private static final int SYN_TYPE = Color.parseColor("#79C0FF");
    private static final int SYN_PREPROC = Color.parseColor("#D2A8FF");
    private static final int SYN_STRING = Color.parseColor("#A5D6FF");
    private static final int SYN_NUMBER = Color.parseColor("#79C0FF");
    private static final int SYN_COMMENT = Color.parseColor("#6E7681");
    private static final int SYN_FUNC = Color.parseColor("#D2A8FF");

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

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        // Header Toolbar
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(COLOR_SURFACE);
        toolbar.setPadding(dp(8), dp(8), dp(12), dp(8));

        TextView btnBack = new TextView(this);
        btnBack.setText("←");
        btnBack.setTextColor(COLOR_TEXT);
        btnBack.setTextSize(20f);
        btnBack.setPadding(dp(10), dp(4), dp(10), dp(4));
        btnBack.setOnClickListener(v -> finish());
        toolbar.addView(btnBack);

        LinearLayout titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = new TextView(this);
        titleView.setText("C/C++ Studio Editor");
        titleView.setTextColor(COLOR_TEXT);
        titleView.setTextSize(14.5f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);

        subtitleView = new TextView(this);
        subtitleView.setText("Project " + scId);
        subtitleView.setTextColor(COLOR_MUTED);
        subtitleView.setTextSize(10.5f);
        titleWrap.addView(titleView);
        titleWrap.addView(subtitleView);
        toolbar.addView(titleWrap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnNew = makePillButton("+ File", "#1E293B", "#CBD5E1", "#334155");
        LinearLayout.LayoutParams lpNew = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
        lpNew.setMarginEnd(dp(6));
        toolbar.addView(btnNew, lpNew);

        Button btnSave = makePillButton("Save", "#2563EB", "#FFFFFF", "#2563EB");
        toolbar.addView(btnSave, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));

        root.addView(toolbar);
        root.addView(divider());

        // File Tabs Strip
        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        tabsScroll.setBackgroundColor(Color.parseColor("#11161E"));
        tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setPadding(dp(8), dp(6), dp(8), dp(6));
        tabsScroll.addView(tabsRow);
        root.addView(tabsScroll);
        root.addView(divider());

        // Code Editor Area (Vertical Scroll -> Line Numbers + Horizontal Scroll EditText)
        ScrollView vScroll = new ScrollView(this);
        vScroll.setFillViewport(true);
        vScroll.setBackgroundColor(COLOR_BG);

        LinearLayout editorRow = new LinearLayout(this);
        editorRow.setOrientation(LinearLayout.HORIZONTAL);
        editorRow.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        lineNumbersView = new TextView(this);
        lineNumbersView.setTypeface(Typeface.MONOSPACE);
        lineNumbersView.setTextSize(13f);
        lineNumbersView.setTextColor(Color.parseColor("#545D68"));
        lineNumbersView.setBackgroundColor(Color.parseColor("#0F141C"));
        lineNumbersView.setGravity(Gravity.END | Gravity.TOP);
        lineNumbersView.setPadding(dp(10), dp(12), dp(8), dp(24));
        lineNumbersView.setMinWidth(dp(42));
        lineNumbersView.setLineSpacing(dp(4), 1f);
        lineNumbersView.setText("1");
        editorRow.addView(lineNumbersView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View gutterBorder = new View(this);
        gutterBorder.setBackgroundColor(COLOR_BORDER);
        editorRow.addView(gutterBorder, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));

        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.setFillViewport(true);
        hScroll.setHorizontalScrollBarEnabled(true);

        codeEditor = new EditText(this);
        codeEditor.setTypeface(Typeface.MONOSPACE);
        codeEditor.setTextSize(13f);
        codeEditor.setTextColor(COLOR_TEXT);
        codeEditor.setHint("Write C/C++ or CMake code here...");
        codeEditor.setHintTextColor(Color.parseColor("#484F58"));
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
        suggestScroll.setBackgroundColor(Color.parseColor("#161B22"));
        suggestScroll.setVisibility(View.GONE);
        suggestRow = new LinearLayout(this);
        suggestRow.setOrientation(LinearLayout.HORIZONTAL);
        suggestRow.setPadding(dp(8), dp(5), dp(8), dp(5));
        suggestScroll.addView(suggestRow);
        root.addView(suggestScroll);

        root.addView(divider());

        // Quick Symbols Bar
        HorizontalScrollView symScroll = new HorizontalScrollView(this);
        symScroll.setHorizontalScrollBarEnabled(false);
        symScroll.setBackgroundColor(COLOR_SURFACE_ALT);
        LinearLayout symRow = new LinearLayout(this);
        symRow.setOrientation(LinearLayout.HORIZONTAL);
        symRow.setPadding(dp(8), dp(5), dp(8), dp(5));
        for (String sym : QUICK_SYMBOLS) {
            TextView key = new TextView(this);
            key.setText(sym);
            key.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            key.setTextSize(13f);
            key.setTextColor(Color.parseColor("#CBD5E1"));
            key.setBackground(roundRect(Color.parseColor("#252E3D"), COLOR_BORDER, dp(1), dp(6)));
            key.setPadding(dp(11), dp(4), dp(11), dp(4));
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
        statusBar.setBackgroundColor(Color.parseColor("#0B0F14"));
        statusBar.setPadding(dp(12), dp(5), dp(12), dp(5));

        cursorStatusView = new TextView(this);
        cursorStatusView.setText("Ln 1, Col 1  •  1 lines");
        cursorStatusView.setTextColor(COLOR_MUTED);
        cursorStatusView.setTextSize(10.5f);
        cursorStatusView.setTypeface(Typeface.MONOSPACE);
        statusBar.addView(cursorStatusView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(statusBar);

        setContentView(root);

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
            tab.setTextSize(11.5f);
            tab.setTypeface(Typeface.MONOSPACE, active ? Typeface.BOLD : Typeface.NORMAL);
            tab.setTextColor(active ? COLOR_TEXT : COLOR_MUTED);
            tab.setPadding(dp(12), dp(6), dp(12), dp(6));
            tab.setBackground(roundRect(
                    active ? Color.parseColor("#1F2937") : Color.TRANSPARENT,
                    active ? COLOR_ACCENT : COLOR_BORDER,
                    dp(1), dp(8)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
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
        EditText input = new EditText(this);
        input.setHint("contoh: helper.cpp atau helper.h");
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Buat File C/C++ Baru")
                .setView(input)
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
        subtitleView.setText("Project " + scId + "  •  " + name + (isDirty ? " •" : ""));
    }

    private void updateLineNumbersAndStatus() {
        Editable text = codeEditor.getText();
        int lines = Math.max(1, codeEditor.getLineCount());
        // Accurate newline count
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

        applyPattern(text, src, PATTERN_NUMBER, SYN_NUMBER);
        applyPattern(text, src, PATTERN_FUNC, SYN_FUNC, 1);
        applyPattern(text, src, PATTERN_KEYWORDS, SYN_KEYWORD);
        applyPattern(text, src, PATTERN_TYPES, SYN_TYPE);
        if (!isHashLang) {
            applyPattern(text, src, PATTERN_PREPROC, SYN_PREPROC);
        }
        applyPattern(text, src, PATTERN_STRING, SYN_STRING);
        applyPattern(text, src, isHashLang ? PATTERN_HASH_COMMENT : PATTERN_CPP_COMMENT, SYN_COMMENT);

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
            chip.setTextColor(Color.parseColor("#93C5FD"));
            chip.setBackground(roundRect(Color.parseColor("#1E293B"), COLOR_ACCENT, dp(1), dp(8)));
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
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(COLOR_BORDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private GradientDrawable roundRect(int fill, int stroke, int strokeW, int radius) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setStroke(strokeW, stroke);
        gd.setCornerRadius(radius);
        return gd;
    }

    private Button makePillButton(String label, String bg, String fg, String stroke) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(11.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.parseColor(fg));
        b.setBackground(roundRect(Color.parseColor(bg), Color.parseColor(stroke), dp(1), dp(8)));
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(highlightTask);
        super.onDestroy();
    }
}
