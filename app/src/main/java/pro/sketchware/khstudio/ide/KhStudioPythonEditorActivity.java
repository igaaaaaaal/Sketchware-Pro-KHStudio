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
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class KhStudioPythonEditorActivity extends AppCompatActivity {

    public static final String EXTRA_SC_ID = "sc_id";
    public static final String EXTRA_FILE_NAME = "file_name";

    private static final Pattern PATTERN_COMMENT = Pattern.compile("#.*");
    private static final Pattern PATTERN_STRING = Pattern.compile("\"\"\"[\\s\\S]*?\"\"\"|'''[\\s\\S]*?'''|\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'");
    private static final Pattern PATTERN_DECORATOR = Pattern.compile("^\\s*@[a-zA-Z_][a-zA-Z0-9_\\.]*", Pattern.MULTILINE);
    private static final Pattern PATTERN_KEYWORDS = Pattern.compile("\\b(?:def|class|import|from|as|return|if|elif|else|for|while|break|continue|pass|try|except|finally|raise|with|yield|lambda|and|or|not|in|is|None|True|False|global|nonlocal|async|await)\\b");
    private static final Pattern PATTERN_BUILTINS = Pattern.compile("\\b(?:print|len|range|str|int|float|bool|list|dict|set|tuple|enumerate|zip|map|filter|sum|min|max|abs|round|open|isinstance|type|self|cls)\\b");
    private static final Pattern PATTERN_NUMBER = Pattern.compile("\\b(?:0x[0-9a-fA-F]+|\\d+(?:\\.\\d+)?)\\b");
    private static final Pattern PATTERN_FUNC = Pattern.compile("\\b([a-zA-Z_][a-zA-Z0-9_]*)\\s*(?=\\()");

    private static final String[] SHORTCUTS = {
            "    ", ":", "(", ")", "[", "]", "=", "\"", "#", "def ", "import ", "return "
    };

    private String scId;
    private File pythonDir;
    private File currentFile;

    private TextView subtitleView;
    private TextView lineNumbersView;
    private TextView statusBarView;
    private LinearLayout tabsContainer;
    private EditText codeEditor;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable highlightTask;
    private boolean isUpdatingText = false;

    public static void start(Context context, String scId, String fileName) {
        Intent intent = new Intent(context, KhStudioPythonEditorActivity.class);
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
        String requestedFile = getIntent().getStringExtra(EXTRA_FILE_NAME);

        File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + scId + "/files");
        pythonDir = new File(filesDir, "python");
        if (!pythonDir.exists()) {
            pythonDir.mkdirs();
        }

        LinearLayout root = buildUi();
        setContentView(root);
        KhStudioTheme.applySystemBars(getWindow(), this);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        ensureDefaultFile();
        refreshTabs();

        File initial = !TextUtils.isEmpty(requestedFile) ? new File(pythonDir, requestedFile) : new File(pythonDir, "main.py");
        if (!initial.exists()) {
            File[] list = pythonDir.listFiles(File::isFile);
            if (list != null && list.length > 0) initial = list[0];
        }
        if (initial.exists()) {
            openFile(initial);
        }
    }

    private LinearLayout buildUi() {
        int bgColor = KhStudioTheme.bg(this);
        int surfaceColor = KhStudioTheme.surface(this);
        int surfaceAltColor = KhStudioTheme.surfaceAlt(this);
        int borderColor = KhStudioTheme.border(this);
        int textColor = KhStudioTheme.textPrimary(this);
        int mutedColor = KhStudioTheme.textSecondary(this);
        int accentColor = KhStudioTheme.accent(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bgColor);

        // Top Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(surfaceColor);
        header.setPadding(dp(8), dp(8), dp(12), dp(8));

        TextView btnBack = new TextView(this);
        btnBack.setText("←");
        btnBack.setTextColor(textColor);
        btnBack.setTextSize(19f);
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setBackground(KhStudioTheme.rippleRect(this, Color.TRANSPARENT, 0, 0, dp(18)));
        btnBack.setOnClickListener(v -> finish());
        header.addView(btnBack, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(6), 0, dp(8), 0);
        TextView title = new TextView(this);
        title.setText("Python Studio Editor");
        title.setTextColor(textColor);
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleBox.addView(title);

        subtitleView = new TextView(this);
        subtitleView.setText("Project #" + scId);
        subtitleView.setTextColor(mutedColor);
        subtitleView.setTextSize(11f);
        titleBox.addView(subtitleView);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnNew = makeTopBtn("+ File", surfaceAltColor, textColor, borderColor);
        btnNew.setOnClickListener(v -> showNewFileDialog());
        header.addView(btnNew);

        Button btnSave = makeTopBtn("Save", accentColor, Color.WHITE, accentColor);
        LinearLayout.LayoutParams lpSave = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        lpSave.leftMargin = dp(6);
        btnSave.setOnClickListener(v -> saveCurrentFile(true));
        header.addView(btnSave, lpSave);

        root.addView(header);

        // Tabs Bar
        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        tabsScroll.setBackgroundColor(surfaceColor);
        tabsScroll.setPadding(dp(10), dp(4), dp(10), dp(8));

        tabsContainer = new LinearLayout(this);
        tabsContainer.setOrientation(LinearLayout.HORIZONTAL);
        tabsScroll.addView(tabsContainer);
        root.addView(tabsScroll);
        root.addView(KhStudioTheme.divider(this));

        // Editor Area
        ScrollView vScroll = new ScrollView(this);
        vScroll.setFillViewport(true);
        vScroll.setBackgroundColor(bgColor);

        LinearLayout editorRow = new LinearLayout(this);
        editorRow.setOrientation(LinearLayout.HORIZONTAL);

        lineNumbersView = new TextView(this);
        lineNumbersView.setTypeface(Typeface.MONOSPACE);
        lineNumbersView.setTextSize(13f);
        lineNumbersView.setTextColor(KhStudioTheme.textMuted(this));
        lineNumbersView.setGravity(Gravity.END);
        lineNumbersView.setPadding(dp(8), dp(12), dp(8), dp(12));
        lineNumbersView.setMinWidth(dp(38));
        lineNumbersView.setBackgroundColor(KhStudioTheme.consoleBg(this));
        editorRow.addView(lineNumbersView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View gutterLine = new View(this);
        gutterLine.setBackgroundColor(borderColor);
        editorRow.addView(gutterLine, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));

        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.setFillViewport(true);
        codeEditor = new EditText(this);
        codeEditor.setBackgroundColor(bgColor);
        codeEditor.setTextColor(textColor);
        codeEditor.setTextSize(13f);
        codeEditor.setTypeface(Typeface.MONOSPACE);
        codeEditor.setGravity(Gravity.TOP | Gravity.START);
        codeEditor.setPadding(dp(10), dp(12), dp(24), dp(48));
        codeEditor.setHorizontallyScrolling(true);
        codeEditor.setIncludeFontPadding(false);
        codeEditor.setOnClickListener(v -> updateStatusBar());
        hScroll.addView(codeEditor, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        editorRow.addView(hScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        vScroll.addView(editorRow);
        root.addView(vScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(KhStudioTheme.divider(this));

        // Shortcut Toolbar
        HorizontalScrollView barScroll = new HorizontalScrollView(this);
        barScroll.setHorizontalScrollBarEnabled(false);
        barScroll.setBackgroundColor(surfaceColor);
        barScroll.setPadding(dp(8), dp(6), dp(8), dp(6));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        for (String sym : SHORTCUTS) {
            TextView chip = new TextView(this);
            chip.setText(sym.equals("    ") ? "TAB" : sym.trim());
            chip.setTextColor(textColor);
            chip.setTextSize(12f);
            chip.setTypeface(Typeface.MONOSPACE);
            chip.setPadding(dp(11), dp(5), dp(11), dp(5));
            chip.setBackground(KhStudioTheme.rippleRect(this, surfaceAltColor, borderColor, dp(1), dp(7)));
            chip.setOnClickListener(v -> insertText(sym));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            bar.addView(chip, lp);
        }
        barScroll.addView(bar);
        root.addView(barScroll);

        // Status Bar
        statusBarView = new TextView(this);
        statusBarView.setBackgroundColor(surfaceColor);
        statusBarView.setTextColor(mutedColor);
        statusBarView.setTextSize(11f);
        statusBarView.setPadding(dp(12), dp(2), dp(12), dp(6));
        statusBarView.setText("Ln 1, Col 1  •  0 lines  •  Python");
        root.addView(statusBarView);

        codeEditor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (isUpdatingText) return;
                updateLineNumbers();
                updateStatusBar();
                scheduleHighlight();
            }
        });

        return root;
    }

    private void ensureDefaultFile() {
        File mainPy = new File(pythonDir, "main.py");
        if (!mainPy.exists()) {
            writeText(mainPy,
                    "def hello(name=\"KHStudio\"):\n"
                            + "    return f\"Hello from Python, {name}!\"\n"
                            + "\n"
                            + "def add(a, b):\n"
                            + "    return a + b\n");
        }
    }

    private void refreshTabs() {
        tabsContainer.removeAllViews();
        File[] raw = pythonDir.listFiles(File::isFile);
        List<File> files = new ArrayList<>();
        if (raw != null) files.addAll(Arrays.asList(raw));
        Collections.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

        for (File f : files) {
            boolean active = currentFile != null && f.getAbsolutePath().equals(currentFile.getAbsolutePath());
            TextView tab = new TextView(this);
            tab.setText(f.getName());
            tab.setTextSize(12f);
            tab.setTextColor(active ? KhStudioTheme.blueText(this) : KhStudioTheme.textSecondary(this));
            tab.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tab.setPadding(dp(12), dp(6), dp(12), dp(6));

            tab.setBackground(KhStudioTheme.rippleRect(
                    this,
                    active ? KhStudioTheme.blueBg(this) : KhStudioTheme.surfaceAlt(this),
                    active ? KhStudioTheme.blueBorder(this) : KhStudioTheme.border(this),
                    dp(1),
                    dp(16)));

            tab.setOnClickListener(v -> {
                if (currentFile != null && !f.equals(currentFile)) {
                    saveCurrentFile(false);
                }
                openFile(f);
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            tabsContainer.addView(tab, lp);
        }
    }

    private void openFile(File file) {
        currentFile = file;
        subtitleView.setText("Project #" + scId + "  •  " + file.getName());
        String content = readText(file);
        isUpdatingText = true;
        codeEditor.setText(content);
        codeEditor.setSelection(0);
        isUpdatingText = false;
        updateLineNumbers();
        updateStatusBar();
        applyHighlight();
        refreshTabs();
    }

    private void saveCurrentFile(boolean showToast) {
        if (currentFile == null) return;
        writeText(currentFile, codeEditor.getText().toString());
        if (showToast) {
            Toast.makeText(this, "Saved: " + currentFile.getName(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showNewFileDialog() {
        EditText input = new EditText(this);
        input.setHint("contoh: utils.py atau requirements.txt");
        input.setSingleLine(true);

        new AlertDialog.Builder(this)
                .setTitle("New Python File")
                .setView(input)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    if (!name.contains(".")) name += ".py";
                    File f = new File(pythonDir, name);
                    if (!f.exists()) {
                        String tpl = name.equals("requirements.txt")
                                ? "# Tambahkan package pip di sini (1 per baris)\n# contoh:\n# requests\n"
                                : "# " + name + "\n\ndef run():\n    return \"OK\"\n";
                        writeText(f, tpl);
                    }
                    openFile(f);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void insertText(String txt) {
        int start = Math.max(codeEditor.getSelectionStart(), 0);
        int end = Math.max(codeEditor.getSelectionEnd(), 0);
        codeEditor.getText().replace(Math.min(start, end), Math.max(start, end), txt);
    }

    private void updateLineNumbers() {
        int count = Math.max(1, codeEditor.getLineCount());
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            sb.append(i);
            if (i < count) sb.append('\n');
        }
        lineNumbersView.setText(sb.toString());
    }

    private void updateStatusBar() {
        String text = codeEditor.getText().toString();
        int lines = Math.max(1, text.split("\n", -1).length);
        int sel = Math.max(0, codeEditor.getSelectionStart());
        int ln = 1;
        int col = 1;
        for (int i = 0; i < sel && i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                ln++;
                col = 1;
            } else {
                col++;
            }
        }
        String mode = (currentFile != null && currentFile.getName().endsWith(".txt")) ? "Pip" : "Python";
        statusBarView.setText(String.format(Locale.US, "Ln %d, Col %d  •  %d lines  •  %s", ln, col, lines, mode));
    }

    private void scheduleHighlight() {
        if (highlightTask != null) handler.removeCallbacks(highlightTask);
        highlightTask = this::applyHighlight;
        handler.postDelayed(highlightTask, 120);
    }

    private void applyHighlight() {
        Editable s = codeEditor.getText();
        if (s == null) return;
        isUpdatingText = true;
        ForegroundColorSpan[] old = s.getSpans(0, s.length(), ForegroundColorSpan.class);
        for (ForegroundColorSpan sp : old) s.removeSpan(sp);

        colorize(s, PATTERN_NUMBER, KhStudioTheme.synNumber(this));
        colorize(s, PATTERN_FUNC, KhStudioTheme.synFunc(this));
        colorize(s, PATTERN_BUILTINS, KhStudioTheme.synBuiltin(this));
        colorize(s, PATTERN_KEYWORDS, KhStudioTheme.synKeyword(this));
        colorize(s, PATTERN_DECORATOR, KhStudioTheme.synDecorator(this));
        colorize(s, PATTERN_STRING, KhStudioTheme.synString(this));
        colorize(s, PATTERN_COMMENT, KhStudioTheme.synComment(this));
        isUpdatingText = false;
    }

    private void colorize(Spannable s, Pattern pattern, int color) {
        Matcher m = pattern.matcher(s);
        while (m.find()) {
            int start = m.groupCount() >= 1 && m.start(1) >= 0 ? m.start(1) : m.start();
            int end = m.groupCount() >= 1 && m.end(1) >= 0 ? m.end(1) : m.end();
            s.setSpan(new ForegroundColorSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private Button makeTopBtn(String label, int bgColor, int textColor, int borderColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(textColor);
        b.setStateListAnimator(null);
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setBackground(KhStudioTheme.rippleRect(this, bgColor, borderColor, dp(1), dp(8)));
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        return b;
    }

    private String readText(File f) {
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] data = new byte[(int) f.length()];
            int n = fis.read(data);
            return n > 0 ? new String(data, 0, n, StandardCharsets.UTF_8) : "";
        } catch (Exception e) {
            return "";
        }
    }

    private void writeText(File f, String text) {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private int dp(int v) {
        return KhStudioTheme.dp(this, v);
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveCurrentFile(false);
    }
}
