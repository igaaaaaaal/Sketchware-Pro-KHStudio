package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import pro.sketchware.khstudio.ai.AiLogHelper;

public class KhStudioProblemsDialog {

    public static class ProblemItem {
        public final String fileName;
        public final int line;
        public final String message;
        public final String rawLine;

        public ProblemItem(String fileName, int line, String message, String rawLine) {
            this.fileName = fileName;
            this.line = line;
            this.message = message;
            this.rawLine = rawLine;
        }
    }

    private static final Pattern FILE_LINE_PATTERN =
            Pattern.compile("([A-Za-z0-9_$-]+\\.(?:java|kt|xml)):(\\d+):\\s*(.*)");

    public static List<ProblemItem> parseLog(String rawLog) {
        List<ProblemItem> out = new ArrayList<>();
        if (TextUtils.isEmpty(rawLog)) {
            return out;
        }
        String[] lines = rawLog.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            Matcher m = FILE_LINE_PATTERN.matcher(trimmed);
            if (m.find()) {
                String fileName = m.group(1);
                int lineNum = 0;
                try {
                    lineNum = Integer.parseInt(m.group(2));
                } catch (Exception ignored) {
                }
                String msg = m.group(3);
                out.add(new ProblemItem(fileName, lineNum, TextUtils.isEmpty(msg) ? trimmed : msg, trimmed));
            } else {
                String lower = trimmed.toLowerCase();
                if (lower.contains("error:") || lower.contains("exception") || lower.contains("cannot find symbol")) {
                    out.add(new ProblemItem("", 0, trimmed, trimmed));
                }
            }
        }
        return out;
    }

    public static void show(Activity activity, String projectId, String rawLog) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        List<ProblemItem> problems = parseLog(rawLog);
        if (problems.isEmpty()) {
            Toast.makeText(activity, "Tidak ada problem terdeteksi di log", Toast.LENGTH_SHORT).show();
            return;
        }

        List<String> labels = new ArrayList<>();
        for (ProblemItem p : problems) {
            if (!TextUtils.isEmpty(p.fileName)) {
                labels.add(p.fileName + (p.line > 0 ? ":" + p.line : "") + "  •  " + p.message);
            } else {
                labels.add(p.message);
            }
        }

        ListView listView = new ListView(activity);
        listView.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1, labels));

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Problems (" + problems.size() + ")")
                .setView(listView)
                .setNeutralButton("AI Explain All", (d, w) -> AiLogHelper.openExplainError(activity, rawLog))
                .setNegativeButton("Tutup", null)
                .create();

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= problems.size()) {
                return;
            }
            ProblemItem item = problems.get(position);
            dialog.dismiss();

            File found = !TextUtils.isEmpty(item.fileName) ? findFile(projectId, item.fileName) : null;
            if (found != null) {
                KhStudioRecentFilesManager.record(activity, projectId, found.getAbsolutePath());
                ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("KHStudio Target", found.getAbsolutePath() + ":" + item.line));
                }
                Toast.makeText(activity, "Ketemu: " + found.getName() + ":" + item.line, Toast.LENGTH_SHORT).show();
            } else {
                KhStudioQuickSwitcherDialog.show(activity, projectId, null);
            }
        });

        dialog.show();
    }

    private static File findFile(String projectId, String targetName) {
        if (TextUtils.isEmpty(projectId) || TextUtils.isEmpty(targetName)) {
            return null;
        }
        String[] roots = new String[] {
            "/sdcard/sketchware/data/" + projectId,
            "/storage/emulated/0/sketchware/data/" + projectId,
            "/sdcard/sketchware/mysc/" + projectId,
            "/storage/emulated/0/sketchware/mysc/" + projectId
        };
        for (String root : roots) {
            File dir = new File(root);
            if (dir.exists() && dir.isDirectory()) {
                File hit = searchRecursive(dir, targetName, 0, 5);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }

    private static File searchRecursive(File dir, String targetName, int depth, int maxDepth) {
        if (dir == null || depth > maxDepth) {
            return null;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return null;
        }
        for (File c : children) {
            if (c.isFile() && c.getName().equals(targetName)) {
                return c;
            }
        }
        for (File c : children) {
            if (c.isDirectory()) {
                File hit = searchRecursive(c, targetName, depth + 1, maxDepth);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }
}
