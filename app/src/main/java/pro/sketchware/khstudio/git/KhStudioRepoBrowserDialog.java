package pro.sketchware.khstudio.git;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class KhStudioRepoBrowserDialog {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private KhStudioRepoBrowserDialog() {
    }

    public static void show(Context ctx, String fullName, String branch, String token) {
        if (ctx == null || fullName == null || fullName.trim().isEmpty()) {
            return;
        }
        loadDirectory(ctx, fullName.trim(), branch == null ? "" : branch.trim(), "", token);
    }

    private static void loadDirectory(Context ctx, String fullName, String branch, String path, String token) {
        Toast.makeText(ctx, path.isEmpty() ? "Loading " + fullName + "..." : "Loading " + path + "...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                String encodedPath = encodePath(path);
                String apiUrl = "https://api.github.com/repos/" + fullName + "/contents"
                        + (encodedPath.isEmpty() ? "" : "/" + encodedPath)
                        + (branch.isEmpty() ? "" : "?ref=" + URLEncoder.encode(branch, "UTF-8"));

                String body = httpGet(apiUrl, token);
                JSONArray arr = new JSONArray(body);

                List<RepoItem> entries = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    String name = obj.optString("name", "");
                    String itemPath = obj.optString("path", name);
                    String type = obj.optString("type", "file");
                    long size = obj.optLong("size", 0);
                    entries.add(new RepoItem(name, itemPath, "dir".equals(type), size));
                }

                Collections.sort(entries, (a, b) -> {
                    if (a.isDir != b.isDir) return a.isDir ? -1 : 1;
                    return a.name.compareToIgnoreCase(b.name);
                });

                MAIN.post(() -> {
                    if (!isAlive(ctx)) return;
                    showDirectoryDialog(ctx, fullName, branch, path, entries, token);
                });
            } catch (Throwable t) {
                MAIN.post(() -> {
                    if (!isAlive(ctx)) return;
                    String msg = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
                    if (msg.contains("404")) {
                        Toast.makeText(ctx, "Repo masih kosong atau branch belum ada commit di GitHub. Push file pertama dulu (atau jalankan Build .so Cloud).", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(ctx, "Failed to load repo: " + msg, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private static void showDirectoryDialog(
            Context ctx,
            String fullName,
            String branch,
            String path,
            List<RepoItem> entries,
            String token
    ) {
        List<String> labels = new ArrayList<>();
        boolean hasParent = !path.isEmpty();
        if (hasParent) {
            labels.add("⬆  .. (Back)");
        }
        for (RepoItem item : entries) {
            if (item.isDir) {
                labels.add("📁  " + item.name + "/");
            } else {
                labels.add("📄  " + item.name + formatSize(item.size));
            }
        }

        String title = fullName + (branch.isEmpty() ? "" : " [" + branch + "]")
                + (path.isEmpty() ? "" : "\n/" + path);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle(title)
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    if (hasParent && which == 0) {
                        int slash = path.lastIndexOf('/');
                        String parent = slash >= 0 ? path.substring(0, slash) : "";
                        loadDirectory(ctx, fullName, branch, parent, token);
                        return;
                    }
                    RepoItem selected = entries.get(hasParent ? which - 1 : which);
                    if (selected.isDir) {
                        loadDirectory(ctx, fullName, branch, selected.path, token);
                    } else {
                        loadFile(ctx, fullName, branch, selected.path, selected.name, token);
                    }
                })
                .setNeutralButton("Branch", (d, w) -> loadBranches(ctx, fullName, path, token))
                .setNegativeButton("Close", null)
                .show();
    }

    private static void loadBranches(Context ctx, String fullName, String path, String token) {
        Toast.makeText(ctx, "Loading branches...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                String body = httpGet("https://api.github.com/repos/" + fullName + "/branches?per_page=100", token);
                JSONArray arr = new JSONArray(body);
                List<String> branches = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    String name = arr.getJSONObject(i).optString("name", "");
                    if (!name.isEmpty()) branches.add(name);
                }
                MAIN.post(() -> {
                    if (!isAlive(ctx)) return;
                    if (branches.isEmpty()) {
                        Toast.makeText(ctx, "No branches found", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    new MaterialAlertDialogBuilder(ctx)
                            .setTitle("Select Branch")
                            .setItems(branches.toArray(new String[0]), (d, which) ->
                                    loadDirectory(ctx, fullName, branches.get(which), path, token))
                            .setNegativeButton("Cancel", null)
                            .show();
                });
            } catch (Throwable t) {
                MAIN.post(() -> {
                    if (!isAlive(ctx)) return;
                    Toast.makeText(ctx, "Failed to load branches: " + t.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private static void loadFile(Context ctx, String fullName, String branch, String path, String name, String token) {
        Toast.makeText(ctx, "Opening " + name + "...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                String apiUrl = "https://api.github.com/repos/" + fullName + "/contents/" + encodePath(path)
                        + (branch.isEmpty() ? "" : "?ref=" + URLEncoder.encode(branch, "UTF-8"));
                String body = httpGet(apiUrl, token);
                JSONObject obj = new JSONObject(body);
                String encoding = obj.optString("encoding", "");
                String raw = obj.optString("content", "");
                long size = obj.optLong("size", 0);

                String text;
                if ("base64".equalsIgnoreCase(encoding) && !raw.isEmpty()) {
                    byte[] decoded = Base64.decode(raw.replaceAll("\\s+", ""), Base64.DEFAULT);
                    text = new String(decoded, StandardCharsets.UTF_8);
                } else if (size > 1024 * 1024) {
                    text = "[File too large to preview in-app: " + formatSize(size).trim() + "]";
                } else {
                    text = "[No text preview available for this file]";
                }

                MAIN.post(() -> {
                    if (!isAlive(ctx)) return;
                    showFileDialog(ctx, fullName, branch, path, name, text, token);
                });
            } catch (Throwable t) {
                MAIN.post(() -> {
                    if (!isAlive(ctx)) return;
                    Toast.makeText(ctx, "Failed to open file: " + t.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private static void showFileDialog(
            Context ctx,
            String fullName,
            String branch,
            String path,
            String name,
            String content,
            String token
    ) {
        int pad = (int) (16 * ctx.getResources().getDisplayMetrics().density);
        ScrollView vScroll = new ScrollView(ctx);
        HorizontalScrollView hScroll = new HorizontalScrollView(ctx);
        TextView tv = new TextView(ctx);
        tv.setText(content);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setPadding(pad, pad / 2, pad, pad);
        tv.setTextIsSelectable(true);
        hScroll.addView(tv, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        vScroll.addView(hScroll);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle(name)
                .setView(vScroll)
                .setPositiveButton("Copy", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText(name, content));
                        Toast.makeText(ctx, "Copied " + name, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Back", (d, w) -> {
                    int slash = path.lastIndexOf('/');
                    String parent = slash >= 0 ? path.substring(0, slash) : "";
                    loadDirectory(ctx, fullName, branch, parent, token);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private static String httpGet(String urlStr, String token) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "KHStudio-Code");
            if (token != null && !token.trim().isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + token.trim());
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line).append('\n');
                    }
                }
            }
            if (code < 200 || code >= 300) {
                throw new Exception("HTTP " + code);
            }
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    private static String encodePath(String path) throws Exception {
        if (path == null || path.isEmpty()) return "";
        String[] parts = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(URLEncoder.encode(parts[i], "UTF-8").replace("+", "%20"));
        }
        return sb.toString();
    }

    private static String formatSize(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024) return "  (" + bytes + " B)";
        if (bytes < 1024 * 1024) return "  (" + (bytes / 1024) + " KB)";
        return String.format("  (%.1f MB)", bytes / (1024f * 1024f));
    }

    private static boolean isAlive(Context ctx) {
        if (ctx instanceof Activity) {
            Activity a = (Activity) ctx;
            return !a.isFinishing() && !a.isDestroyed();
        }
        return true;
    }

    private static final class RepoItem {
        final String name;
        final String path;
        final boolean isDir;
        final long size;

        RepoItem(String name, String path, boolean isDir, long size) {
            this.name = name;
            this.path = path;
            this.isDir = isDir;
            this.size = size;
        }
    }
}
