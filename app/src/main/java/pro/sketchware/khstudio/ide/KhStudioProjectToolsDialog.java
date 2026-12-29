package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class KhStudioProjectToolsDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        final String id = TextUtils.isEmpty(scId) ? "000" : scId;
        final File ext = Environment.getExternalStorageDirectory();
        final File dataDir = new File(ext, ".khstudio/data/" + id);
        final File myscDir = new File(ext, ".khstudio/mysc/" + id);
        final File cppDir = new File(dataDir, "files/cpp");
        final File pyDir = new File(dataDir, "files/python");
        final File tempDir = new File(ext, ".khstudio/temp");
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        final boolean dark = KhStudioTheme.isDark(activity);

        int themeRes = dark
                ? android.R.style.Theme_DeviceDefault_NoActionBar
                : android.R.style.Theme_DeviceDefault_Light_NoActionBar;
        Dialog dialog = new Dialog(activity, themeRes);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(KhStudioTheme.bg(activity));

        // ===== Top App Bar =====
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(KhStudioTheme.surface(activity));
        toolbar.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 14), dp(activity, 10));

        TextView btnBack = new TextView(activity);
        btnBack.setText("←");
        btnBack.setTextColor(KhStudioTheme.textPrimary(activity));
        btnBack.setTextSize(19f);
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setBackground(KhStudioTheme.rippleRect(activity, Color.TRANSPARENT, 0, 0, dp(activity, 18)));
        btnBack.setOnClickListener(v -> dialog.dismiss());
        toolbar.addView(btnBack, new LinearLayout.LayoutParams(dp(activity, 36), dp(activity, 36)));

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(activity, 6), 0, dp(activity, 8), 0);

        TextView title = new TextView(activity);
        title.setText("Project Tools");
        title.setTextColor(KhStudioTheme.textPrimary(activity));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Project #" + id + "  •  KHStudio Utilities");
        subtitle.setTextColor(KhStudioTheme.textSecondary(activity));
        subtitle.setTextSize(11.5f);
        titleBox.addView(title);
        titleBox.addView(subtitle);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView modeBadge = new TextView(activity);
        modeBadge.setText(dark ? "DARK" : "LIGHT");
        modeBadge.setTextColor(KhStudioTheme.textSecondary(activity));
        modeBadge.setTextSize(10f);
        modeBadge.setTypeface(Typeface.DEFAULT_BOLD);
        modeBadge.setPadding(dp(activity, 9), dp(activity, 4), dp(activity, 9), dp(activity, 4));
        modeBadge.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surfaceAlt(activity),
                KhStudioTheme.border(activity),
                dp(activity, 1),
                dp(activity, 12)));
        toolbar.addView(modeBadge);

        root.addView(toolbar);
        root.addView(KhStudioTheme.divider(activity));

        // ===== Body Container =====
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12));

        // Stats Strip (3 cards)
        LinearLayout statsRow = new LinearLayout(activity);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView statProjectVal = new TextView(activity);
        TextView statCacheVal = new TextView(activity);
        TextView statModulesVal = new TextView(activity);

        statsRow.addView(makeStatCard(activity, "PROJECT", statProjectVal, "..."), weightedLp(activity, 6));
        statsRow.addView(makeStatCard(activity, "TEMP CACHE", statCacheVal, "..."), weightedLp(activity, 6));
        statsRow.addView(makeStatCard(activity, "MODULES", statModulesVal, "..."), weightedLp(activity, 0));
        body.addView(statsRow);

        // Section Label: Workspace & Runtimes
        TextView secActions = makeSectionLabel(activity, "WORKSPACE & RUNTIMES");
        LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secLp.topMargin = dp(activity, 14);
        secLp.bottomMargin = dp(activity, 8);
        body.addView(secActions, secLp);

        // 2x2 Action Grid
        TextView ndkSub = new TextView(activity);
        TextView pySub = new TextView(activity);

        LinearLayout row1 = new LinearLayout(activity);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout cardBackup = makeActionCard(
                activity, "Snapshot", "Backup ZIP lokal", null,
                KhStudioTheme.blueBg(activity), KhStudioTheme.blueBorder(activity), KhStudioTheme.blueText(activity));
        LinearLayout cardClean = makeActionCard(
                activity, "Clean Cache", "Bersihkan temp", null,
                KhStudioTheme.redBg(activity), KhStudioTheme.redBorder(activity), KhStudioTheme.redText(activity));
        row1.addView(cardBackup, weightedLp(activity, 8));
        row1.addView(cardClean, weightedLp(activity, 0));
        body.addView(row1);

        LinearLayout row2 = new LinearLayout(activity);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams row2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row2Lp.topMargin = dp(activity, 8);
        LinearLayout cardNdk = makeActionCard(
                activity, "C/C++ NDK", "Memuat...", ndkSub,
                KhStudioTheme.cyanBg(activity), KhStudioTheme.cyanBorder(activity), KhStudioTheme.cyanText(activity));
        LinearLayout cardPython = makeActionCard(
                activity, "Python", "Memuat...", pySub,
                KhStudioTheme.greenBg(activity), KhStudioTheme.greenBorder(activity), KhStudioTheme.greenText(activity));
        row2.addView(cardNdk, weightedLp(activity, 8));
        row2.addView(cardPython, weightedLp(activity, 0));
        body.addView(row2, row2Lp);

        // Section Label: Code Search
        TextView secSearch = makeSectionLabel(activity, "CODE SEARCH");
        LinearLayout.LayoutParams secSearchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secSearchLp.topMargin = dp(activity, 14);
        secSearchLp.bottomMargin = dp(activity, 8);
        body.addView(secSearch, secSearchLp);

        // Search Bar Card
        LinearLayout searchCard = new LinearLayout(activity);
        searchCard.setOrientation(LinearLayout.HORIZONTAL);
        searchCard.setGravity(Gravity.CENTER_VERTICAL);
        searchCard.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(activity, 1),
                dp(activity, 12)));
        searchCard.setPadding(dp(activity, 12), dp(activity, 6), dp(activity, 6), dp(activity, 6));

        EditText searchInput = new EditText(activity);
        searchInput.setHint("Cari di Java, XML, C++, Python...");
        searchInput.setHintTextColor(KhStudioTheme.textMuted(activity));
        searchInput.setTextColor(KhStudioTheme.textPrimary(activity));
        searchInput.setTextSize(13f);
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setPadding(dp(activity, 2), dp(activity, 6), dp(activity, 8), dp(activity, 6));
        searchCard.addView(searchInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnSearch = new Button(activity);
        btnSearch.setText("Find");
        btnSearch.setAllCaps(false);
        btnSearch.setTextSize(12.5f);
        btnSearch.setTypeface(Typeface.DEFAULT_BOLD);
        btnSearch.setTextColor(Color.WHITE);
        btnSearch.setStateListAnimator(null);
        btnSearch.setBackground(KhStudioTheme.rippleRect(
                activity, KhStudioTheme.accent(activity), KhStudioTheme.accent(activity), 0, dp(activity, 9)));
        searchCard.addView(btnSearch, new LinearLayout.LayoutParams(dp(activity, 68), dp(activity, 36)));
        body.addView(searchCard);

        // Output Console Card
        LinearLayout consoleCard = new LinearLayout(activity);
        consoleCard.setOrientation(LinearLayout.VERTICAL);
        consoleCard.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(activity, 1),
                dp(activity, 12)));
        LinearLayout.LayoutParams consoleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        consoleLp.topMargin = dp(activity, 12);

        LinearLayout consoleHeader = new LinearLayout(activity);
        consoleHeader.setOrientation(LinearLayout.HORIZONTAL);
        consoleHeader.setGravity(Gravity.CENTER_VERTICAL);
        consoleHeader.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 10), dp(activity, 8));

        TextView consoleLabel = makeSectionLabel(activity, "OUTPUT LOG");
        consoleHeader.addView(consoleLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnClearLog = new TextView(activity);
        btnClearLog.setText("Clear");
        btnClearLog.setTextColor(KhStudioTheme.accent(activity));
        btnClearLog.setTextSize(11.5f);
        btnClearLog.setTypeface(Typeface.DEFAULT_BOLD);
        btnClearLog.setPadding(dp(activity, 8), dp(activity, 2), dp(activity, 8), dp(activity, 2));
        btnClearLog.setBackground(KhStudioTheme.rippleRect(activity, Color.TRANSPARENT, 0, 0, dp(activity, 6)));
        consoleHeader.addView(btnClearLog);

        consoleCard.addView(consoleHeader);
        consoleCard.addView(KhStudioTheme.divider(activity));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(KhStudioTheme.consoleBg(activity));

        TextView output = new TextView(activity);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextSize(11.5f);
        output.setLineSpacing(dp(activity, 2), 1f);
        output.setTextColor(KhStudioTheme.textPrimary(activity));
        output.setTextIsSelectable(true);
        int outPad = dp(activity, 12);
        output.setPadding(outPad, outPad, outPad, outPad);
        output.setText("Siap. Ketik kata kunci di atas untuk mencari kode, atau pilih aksi cepat di grid Workspace & Runtimes.");
        scroll.addView(output);
        consoleCard.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        body.addView(consoleCard, consoleLp);
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Async Stats Loader
        Runnable refreshStats = () -> new Thread(() -> {
            long projBytes = getFolderSize(myscDir) + getFolderSize(dataDir);
            long cacheBytes = getFolderSize(tempDir);
            int cppCount = countFiles(cppDir);
            int pyCount = countFiles(pyDir);
            mainHandler.post(() -> {
                statProjectVal.setText(formatSize(projBytes));
                statCacheVal.setText(formatSize(cacheBytes));
                statModulesVal.setText("C++ " + cppCount + " • Py " + pyCount);
                ndkSub.setText(cppCount + " file • Cloud .so");
                pySub.setText(pyCount + " file • Chaquopy");
            });
        }).start();

        // Click Handlers
        btnClearLog.setOnClickListener(v -> output.setText("Console dibersihkan.\n"));

        cardNdk.setOnClickListener(v -> KhStudioNdkDialog.show(activity, id));
        cardPython.setOnClickListener(v -> KhStudioPythonDialog.show(activity, id));

        Runnable doSearch = () -> {
            String query = searchInput.getText() != null ? searchInput.getText().toString().trim() : "";
            if (TextUtils.isEmpty(query)) {
                Toast.makeText(activity, "Masukkan kata kunci pencarian", Toast.LENGTH_SHORT).show();
                return;
            }
            output.setText("Mencari \"" + query + "\"...\n");
            new Thread(() -> {
                StringBuilder res = new StringBuilder();
                int[] hits = new int[]{0};
                String q = query.toLowerCase(Locale.ROOT);
                searchFiles(myscDir, myscDir.getAbsolutePath(), q, res, hits);
                searchFiles(new File(dataDir, "files"), dataDir.getAbsolutePath(), q, res, hits);
                String finalText = hits[0] == 0
                        ? "Tidak ditemukan hasil untuk \"" + query + "\"."
                        : "Ditemukan " + hits[0] + " hasil:\n\n" + res;
                mainHandler.post(() -> output.setText(finalText));
            }).start();
        };

        btnSearch.setOnClickListener(v -> doSearch.run());
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                doSearch.run();
                return true;
            }
            return false;
        });

        cardBackup.setOnClickListener(v -> {
            File targetDir = myscDir.exists() ? myscDir : dataDir;
            if (!targetDir.exists()) {
                Toast.makeText(activity, "Folder proyek belum ada (save/build dulu)", Toast.LENGTH_SHORT).show();
                return;
            }
            output.setText("Membuat snapshot dari " + targetDir.getName() + "...\n");
            new Thread(() -> {
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                File outDir = new File(ext, ".khstudio/khstudio_backups/" + id);
                if (!outDir.exists()) outDir.mkdirs();
                File zipFile = new File(outDir, "backup_" + id + "_" + stamp + ".zip");
                boolean ok = zipFolder(targetDir, zipFile);
                mainHandler.post(() -> {
                    if (ok) {
                        output.setText("Snapshot tersimpan:\n" + zipFile.getAbsolutePath()
                                + "\nSumber: " + targetDir.getAbsolutePath()
                                + "\nUkuran: " + formatSize(zipFile.length()));
                        Toast.makeText(activity, "Snapshot berhasil!", Toast.LENGTH_SHORT).show();
                    } else {
                        output.setText("Gagal membuat snapshot backup.");
                        Toast.makeText(activity, "Backup gagal", Toast.LENGTH_SHORT).show();
                    }
                });
            }).start();
        });

        cardClean.setOnClickListener(v -> {
            long before = getFolderSize(tempDir);
            output.setText("Membersihkan temp cache...\n");
            new Thread(() -> {
                deleteChildren(tempDir);
                long after = getFolderSize(tempDir);
                long freed = Math.max(0, before - after);
                mainHandler.post(() -> {
                    output.setText("Cache bersih!\n• Ruang dibebaskan: " + formatSize(freed)
                            + "\n• Sisa temp cache: " + formatSize(after));
                    Toast.makeText(activity, "Freed " + formatSize(freed), Toast.LENGTH_SHORT).show();
                    refreshStats.run();
                });
            }).start();
        });

        // Window Insets (Edge-to-Edge & Keyboard safe)
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        dialog.setContentView(root);
        applyFullScreen(dialog, activity);
        dialog.show();
        refreshStats.run();
    }

    private static LinearLayout makeStatCard(Activity a, String label, TextView valueOut, String initialVal) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(a),
                KhStudioTheme.border(a),
                dp(a, 1),
                dp(a, 11)));
        card.setPadding(dp(a, 10), dp(a, 8), dp(a, 10), dp(a, 8));

        TextView lbl = new TextView(a);
        lbl.setText(label);
        lbl.setTextColor(KhStudioTheme.textMuted(a));
        lbl.setTextSize(9.5f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(lbl);

        valueOut.setText(initialVal);
        valueOut.setTextColor(KhStudioTheme.textPrimary(a));
        valueOut.setTextSize(12.5f);
        valueOut.setTypeface(Typeface.DEFAULT_BOLD);
        valueOut.setSingleLine(true);
        valueOut.setPadding(0, dp(a, 2), 0, 0);
        card.addView(valueOut);
        return card;
    }

    private static LinearLayout makeActionCard(
            Activity a, String titleText, String subText, TextView subOut,
            int bg, int stroke, int accentText) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setFocusable(true);
        card.setBackground(KhStudioTheme.rippleRect(a, bg, stroke, dp(a, 1), dp(a, 12)));
        card.setPadding(dp(a, 12), dp(a, 11), dp(a, 12), dp(a, 11));

        TextView title = new TextView(a);
        title.setText(titleText);
        title.setTextColor(accentText);
        title.setTextSize(13.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        TextView sub = subOut != null ? subOut : new TextView(a);
        sub.setText(subText);
        sub.setTextColor(KhStudioTheme.textSecondary(a));
        sub.setTextSize(11f);
        sub.setSingleLine(true);
        sub.setPadding(0, dp(a, 3), 0, 0);
        card.addView(sub);
        return card;
    }

    private static TextView makeSectionLabel(Activity a, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(KhStudioTheme.textMuted(a));
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.06f);
        return tv;
    }

    private static LinearLayout.LayoutParams weightedLp(Activity a, int endMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (endMarginDp > 0) lp.setMarginEnd(dp(a, endMarginDp));
        return lp;
    }

    private static void searchFiles(File dir, String rootPath, String queryLower, StringBuilder out, int[] hits) {
        if (dir == null || !dir.exists() || hits[0] >= 120) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (hits[0] >= 120) return;
            if (f.isDirectory()) {
                searchFiles(f, rootPath, queryLower, out, hits);
            } else {
                String name = f.getName().toLowerCase(Locale.ROOT);
                if (!name.endsWith(".java") && !name.endsWith(".xml") && !name.endsWith(".gradle")
                        && !name.endsWith(".cpp") && !name.endsWith(".h") && !name.endsWith(".py")
                        && !name.endsWith(".txt") && !name.endsWith(".yml")) continue;
                try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                    String line;
                    int ln = 0;
                    while ((line = br.readLine()) != null && hits[0] < 120) {
                        ln++;
                        if (line.toLowerCase(Locale.ROOT).contains(queryLower)) {
                            String rel = f.getAbsolutePath().replace(rootPath, "");
                            if (rel.startsWith("/")) rel = rel.substring(1);
                            String snippet = line.trim();
                            if (snippet.length() > 90) snippet = snippet.substring(0, 90) + "...";
                            out.append(rel).append(":").append(ln).append("\n  ").append(snippet).append("\n\n");
                            hits[0]++;
                        }
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    private static boolean zipFolder(File sourceDir, File zipFile) {
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
            zipRecursive(sourceDir, sourceDir.getAbsolutePath(), zos);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void zipRecursive(File current, String rootPath, ZipOutputStream zos) throws Exception {
        File[] files = current.listFiles();
        if (files == null) return;
        byte[] buf = new byte[4096];
        for (File f : files) {
            if (f.isDirectory()) {
                zipRecursive(f, rootPath, zos);
            } else {
                String entryName = f.getAbsolutePath().substring(rootPath.length() + 1);
                zos.putNextEntry(new ZipEntry(entryName));
                try (FileInputStream fis = new FileInputStream(f)) {
                    int len;
                    while ((len = fis.read(buf)) > 0) zos.write(buf, 0, len);
                }
                zos.closeEntry();
            }
        }
    }

    private static int countFiles(File dir) {
        if (dir == null || !dir.isDirectory()) return 0;
        File[] files = dir.listFiles(File::isFile);
        return files == null ? 0 : files.length;
    }

    private static long getFolderSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        if (dir.isFile()) return dir.length();
        long total = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) total += getFolderSize(f);
        }
        return total;
    }

    private static void deleteChildren(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) deleteChildren(f);
            f.delete();
        }
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private static void applyFullScreen(Dialog dialog, Activity activity) {
        Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(KhStudioTheme.bg(activity)));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        KhStudioTheme.applySystemBars(w, activity);
    }

    private static int dp(Activity activity, int value) {
        return KhStudioTheme.dp(activity, value);
    }
}
