package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

public class KhStudioFileExplorerDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        File rootDir = new File(Environment.getExternalStorageDirectory(), ".sketchware/mysc/" + id);
        if (!rootDir.exists()) {
            rootDir = new File(Environment.getExternalStorageDirectory(), ".sketchware/data/" + id);
        }

        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));

        // Toolbar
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
        title.setText("Project File Explorer");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText(rootDir.getAbsolutePath());
        pathLabel.setTextColor(Color.parseColor("#94A3B8"));
        pathLabel.setTextSize(10.5f);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);

        titleBox.addView(title);
        titleBox.addView(pathLabel);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(toolbar);
        root.addView(divider(activity, "#2E394D"));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 12);
        listContainer.setPadding(pad, pad, pad, pad);
        scroll.addView(listContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        File baseDir = rootDir;
        File[] currentDirHolder = new File[]{baseDir};
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            File current = currentDirHolder[0];
            listContainer.removeAllViews();
            pathLabel.setText(current.getAbsolutePath());

            if (!current.exists()) {
                TextView empty = new TextView(activity);
                empty.setText("Folder proyek belum ditemukan:\n" + current.getAbsolutePath());
                empty.setTextColor(Color.parseColor("#94A3B8"));
                empty.setTextSize(12.5f);
                empty.setPadding(dp(activity, 8), dp(activity, 16), dp(activity, 8), dp(activity, 16));
                listContainer.addView(empty);
                return;
            }

            if (!current.getAbsolutePath().equals(baseDir.getAbsolutePath()) && current.getParentFile() != null) {
                addRow(activity, listContainer, "↑", ".. (Up)", "Parent directory", "#60A5FA", () -> {
                    currentDirHolder[0] = current.getParentFile();
                    render[0].run();
                });
            }

            File[] files = current.listFiles();
            if (files == null || files.length == 0) {
                TextView empty = new TextView(activity);
                empty.setText("(Folder kosong)");
                empty.setTextColor(Color.parseColor("#64748B"));
                empty.setTextSize(12f);
                empty.setPadding(dp(activity, 8), dp(activity, 12), dp(activity, 8), dp(activity, 12));
                listContainer.addView(empty);
                return;
            }

            Arrays.sort(files, (a, b) -> {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            });

            for (File f : files) {
                if (f.isDirectory()) {
                    File[] children = f.listFiles();
                    int count = children != null ? children.length : 0;
                    addRow(activity, listContainer, "DIR", f.getName(), count + " items", "#FBBF24", () -> {
                        currentDirHolder[0] = f;
                        render[0].run();
                    });
                } else {
                    String badge = getBadge(f.getName());
                    String color = getBadgeColor(f.getName());
                    addRow(activity, listContainer, badge, f.getName(), formatSize(f.length()), color, () -> {
                        showFileViewer(activity, f);
                    });
                }
            }
        };

        render[0].run();

        dialog.setContentView(root);
        applyFullScreen(dialog);
        dialog.show();
    }

    private static void showFileViewer(Activity activity, File file) {
        if (file.length() > 512 * 1024) {
            Toast.makeText(activity, "File terlalu besar untuk quick view (>512 KB)", Toast.LENGTH_SHORT).show();
            return;
        }
        String content = readFile(file);
        Dialog d = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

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
        btnBack.setOnClickListener(v -> d.dismiss());
        toolbar.addView(btnBack);

        TextView title = new TextView(activity);
        title.setText(file.getName() + " (" + formatSize(file.length()) + ")");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(13.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(toolbar);
        root.addView(divider(activity, "#2E394D"));

        ScrollView vScroll = new ScrollView(activity);
        vScroll.setFillViewport(true);
        HorizontalScrollView hScroll = new HorizontalScrollView(activity);
        hScroll.setFillViewport(true);

        TextView code = new TextView(activity);
        code.setTypeface(Typeface.MONOSPACE);
        code.setTextSize(11.5f);
        code.setTextColor(Color.parseColor("#E6EDF3"));
        code.setTextIsSelectable(true);
        code.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 16), dp(activity, 24));
        code.setText(content, TextView.BufferType.EDITABLE);

        String lower = file.getName().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".xml")) {
            KhStudioSyntaxHighlighter.highlightXml((android.text.Editable) code.getText());
        } else if (lower.endsWith(".gradle")) {
            KhStudioSyntaxHighlighter.highlightGradle((android.text.Editable) code.getText());
        }

        hScroll.addView(code);
        vScroll.addView(hScroll);
        root.addView(vScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        d.setContentView(root);
        applyFullScreen(d);
        d.show();
    }

    private static void addRow(Activity a, LinearLayout parent, String badge, String name, String meta, String badgeColor, Runnable onClick) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(roundRect(Color.parseColor("#181D27"), Color.parseColor("#2E394D"), dp(a, 1), dp(a, 10)));
        row.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        row.setOnClickListener(v -> onClick.run());

        TextView b = new TextView(a);
        b.setText(badge);
        b.setTextColor(Color.parseColor(badgeColor));
        b.setTextSize(10f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(roundRect(Color.parseColor("#0D1117"), Color.parseColor("#334155"), dp(a, 1), dp(a, 6)));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(a, 42), dp(a, 28));
        bLp.setMarginEnd(dp(a, 10));
        row.addView(b, bLp);

        LinearLayout textCol = new LinearLayout(a);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView n = new TextView(a);
        n.setText(name);
        n.setTextColor(Color.parseColor("#F3F6FA"));
        n.setTextSize(12.5f);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.MIDDLE);

        TextView m = new TextView(a);
        m.setText(meta);
        m.setTextColor(Color.parseColor("#94A3B8"));
        m.setTextSize(10.5f);

        textCol.addView(n);
        textCol.addView(m);
        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(a, 7);
        parent.addView(row, lp);
    }

    private static String getBadge(String name) {
        String l = name.toLowerCase(Locale.ROOT);
        if (l.endsWith(".java") || l.endsWith(".kt")) return "JAVA";
        if (l.endsWith(".xml")) return "XML";
        if (l.endsWith(".gradle")) return "GRD";
        if (l.endsWith(".apk")) return "APK";
        if (l.endsWith(".json")) return "JSON";
        return "FILE";
    }

    private static String getBadgeColor(String name) {
        String l = name.toLowerCase(Locale.ROOT);
        if (l.endsWith(".java") || l.endsWith(".kt")) return "#79C0FF";
        if (l.endsWith(".xml")) return "#7EE787";
        if (l.endsWith(".gradle")) return "#FF7B72";
        if (l.endsWith(".apk")) return "#86EFAC";
        if (l.endsWith(".json")) return "#D2A8FF";
        return "#94A3B8";
    }

    private static String readFile(File file) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append("\n");
        } catch (Exception e) {
            return "Error reading file: " + e.getMessage();
        }
        return sb.toString();
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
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
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
