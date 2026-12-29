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

        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        File projectDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/mysc/" + id);
        File tempDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/temp");
        Handler mainHandler = new Handler(Looper.getMainLooper());

        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));

        // Top Toolbar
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
        title.setText("KHStudio Project Tools");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Project ID: " + id + "  •  Search • Backup • Cache");
        subtitle.setTextColor(Color.parseColor("#94A3B8"));
        subtitle.setTextSize(10.5f);
        titleBox.addView(title);
        titleBox.addView(subtitle);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(toolbar);
        root.addView(divider(activity, "#2E394D"));

        // Quick Actions Card
        LinearLayout actionCard = new LinearLayout(activity);
        actionCard.setOrientation(LinearLayout.HORIZONTAL);
        actionCard.setBackgroundColor(Color.parseColor("#12161F"));
        actionCard.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));

        Button btnBackup = makeBtn(activity, "Snapshot", "#2563EB", "#FFFFFF", "#2563EB");
        Button btnNdk = makeBtn(activity, "C/C++ NDK", "#1E3A5F", "#93C5FD", "#2563EB");
        Button btnClean = makeBtn(activity, "Clean Cache", "#232C3D", "#FCA5A5", "#334155");

        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(0, dp(activity, 36), 1f);
        lpA.setMarginEnd(dp(activity, 6));
        LinearLayout.LayoutParams lpN = new LinearLayout.LayoutParams(0, dp(activity, 36), 1f);
        lpN.setMarginEnd(dp(activity, 6));
        LinearLayout.LayoutParams lpB = new LinearLayout.LayoutParams(0, dp(activity, 36), 1f);
        actionCard.addView(btnBackup, lpA);
        actionCard.addView(btnNdk, lpN);
        actionCard.addView(btnClean, lpB);
        btnNdk.setOnClickListener(v -> KhStudioNdkDialog.show(activity, id));
        Button btnPython = new Button(activity);
        btnPython.setText("Python (Chaquopy)");
        btnPython.setAllCaps(false);
        btnPython.setTextColor(Color.parseColor("#E2E8F0"));
        btnPython.setBackgroundColor(Color.parseColor("#1E293B"));
        btnPython.setOnClickListener(v -> KhStudioPythonDialog.show(activity, id));
        LinearLayout.LayoutParams lpPy = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpPy.topMargin = 12;
        if (btnNdk.getParent() instanceof View && btnNdk.getParent().getParent() instanceof LinearLayout) {
            View row = (View) btnNdk.getParent();
            LinearLayout container = (LinearLayout) row.getParent();
            int idx = container.indexOfChild(row);
            container.addView(btnPython, idx + 1, lpPy);
        }
        root.addView(actionCard);
        root.addView(divider(activity, "#2E394D"));

        // Search Row
        LinearLayout searchRow = new LinearLayout(activity);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setBackgroundColor(Color.parseColor("#181D27"));
        searchRow.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));

        EditText searchInput = new EditText(activity);
        searchInput.setHint("Search in Java & XML...");
        searchInput.setHintTextColor(Color.parseColor("#64748B"));
        searchInput.setTextColor(Color.parseColor("#F3F6FA"));
        searchInput.setTextSize(12.5f);
        searchInput.setSingleLine(true);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setBackground(roundRect(Color.parseColor("#0D1117"), Color.parseColor("#2E394D"), dp(activity, 1), dp(activity, 8)));
        searchInput.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8));

        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(activity, 38), 1f);
        sLp.setMarginEnd(dp(activity, 8));
        Button btnSearch = makeBtn(activity, "Find", "#232C3D", "#60A5FA", "#334155");

        searchRow.addView(searchInput, sLp);
        searchRow.addView(btnSearch, new LinearLayout.LayoutParams(dp(activity, 68), dp(activity, 38)));
        root.addView(searchRow);
        root.addView(divider(activity, "#2E394D"));

        // Output Console
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        TextView output = new TextView(activity);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextSize(11.5f);
        output.setTextColor(Color.parseColor("#CBD5E1"));
        output.setTextIsSelectable(true);
        int outPad = dp(activity, 14);
        output.setPadding(outPad, outPad, outPad, outPad);
        output.setText("Ready.\n• Project size: " + formatSize(getFolderSize(projectDir))
                + "\n• Temp cache size: " + formatSize(getFolderSize(tempDir)) + "\n\n"
                + "Type a keyword above to search across all .java and .xml files.");
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Runnable doSearch = () -> {
            String query = searchInput.getText() != null ? searchInput.getText().toString().trim() : "";
            if (TextUtils.isEmpty(query)) {
                Toast.makeText(activity, "Masukkan kata kunci pencarian", Toast.LENGTH_SHORT).show();
                return;
            }
            output.setText("Searching for \"" + query + "\"...\n");
            new Thread(() -> {
                StringBuilder res = new StringBuilder();
                int[] hits = new int[]{0};
                searchFiles(projectDir, projectDir.getAbsolutePath(), query.toLowerCase(Locale.ROOT), res, hits);
                String finalText = hits[0] == 0
                        ? "No matches found for \"" + query + "\"."
                        : "Found " + hits[0] + " match(es):\n\n" + res;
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

        btnBackup.setOnClickListener(v -> {
            if (!projectDir.exists()) {
                Toast.makeText(activity, "Folder proyek belum ada (build/save dulu)", Toast.LENGTH_SHORT).show();
                return;
            }
            output.setText("Creating snapshot backup...\n");
            new Thread(() -> {
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                File outDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/khstudio_backups/" + id);
                if (!outDir.exists()) outDir.mkdirs();
                File zipFile = new File(outDir, "backup_" + id + "_" + stamp + ".zip");
                boolean ok = zipFolder(projectDir, zipFile);
                mainHandler.post(() -> {
                    if (ok) {
                        output.setText("Snapshot saved:\n" + zipFile.getAbsolutePath()
                                + "\nSize: " + formatSize(zipFile.length()));
                        Toast.makeText(activity, "Backup berhasil!", Toast.LENGTH_SHORT).show();
                    } else {
                        output.setText("Failed to create snapshot backup.");
                        Toast.makeText(activity, "Backup gagal", Toast.LENGTH_SHORT).show();
                    }
                });
            }).start();
        });

        btnClean.setOnClickListener(v -> {
            long before = getFolderSize(tempDir);
            output.setText("Cleaning temp cache...\n");
            new Thread(() -> {
                deleteChildren(tempDir);
                long after = getFolderSize(tempDir);
                long freed = Math.max(0, before - after);
                mainHandler.post(() -> {
                    output.setText("Cache cleaned!\n• Freed: " + formatSize(freed)
                            + "\n• Current temp cache: " + formatSize(after));
                    Toast.makeText(activity, "Freed " + formatSize(freed), Toast.LENGTH_SHORT).show();
                });
            }).start();
        });

        dialog.setContentView(root);
        applyFullScreen(dialog);
        dialog.show();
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
                if (!name.endsWith(".java") && !name.endsWith(".xml") && !name.endsWith(".gradle")) continue;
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

    private static Button makeBtn(Activity a, String text, String bg, String fg, String stroke) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.parseColor(fg));
        b.setBackground(roundRect(Color.parseColor(bg), Color.parseColor(stroke), dp(a, 1), dp(a, 8)));
        b.setStateListAnimator(null);
        return b;
    }

    private static GradientDrawable roundRect(int fill, int stroke, int strokeW, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        if (strokeW > 0) d.setStroke(strokeW, stroke);
        d.setCornerRadius(radius);
        return d;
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
