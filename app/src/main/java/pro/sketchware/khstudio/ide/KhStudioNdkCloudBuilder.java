package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class KhStudioNdkCloudBuilder {

    private static final String GLOBAL_PREFS = "khstudio_settings";
    private static final String GIT_PREFS = "khstudio_git_projects";
    private static final String KEY_TOKEN = "git_token";
    private static final String WORKFLOW_FILE = "ndk-build.yml";
    private static final String WORKFLOW_PATH = ".github/workflows/" + WORKFLOW_FILE;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void startBuild(Activity activity, String scId, Runnable onFinished) {
        if (activity == null || activity.isFinishing()) return;

        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        SharedPreferences globalPrefs = activity.getSharedPreferences(GLOBAL_PREFS, Context.MODE_PRIVATE);
        SharedPreferences gitPrefs = activity.getSharedPreferences(GIT_PREFS, Context.MODE_PRIVATE);

        String token = globalPrefs.getString(KEY_TOKEN, "").trim();
        String repo = gitPrefs.getString("ndk_repo_" + id, "").trim();
        String branch = gitPrefs.getString("ndk_branch_" + id, "main").trim();
        if (branch.isEmpty()) branch = "main";

        // Skema 2: Guided Onboarding jika akun GitHub / repo belum ditautkan
        if (token.isEmpty() || !repo.contains("/")) {
            showOnboardingDialog(activity, id, token, repo, branch, onFinished);
            return;
        }

        File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + id + "/files");
        File cppDir = new File(filesDir, "cpp");
        File nativeLibsDir = new File(filesDir, "native_libs");

        if (!cppDir.exists() || cppDir.listFiles(File::isFile) == null || cppDir.listFiles(File::isFile).length == 0) {
            Toast.makeText(activity, "Folder cpp/ kosong. Tap 'Generate NDK' dulu.", Toast.LENGTH_LONG).show();
            return;
        }

        showProgressAndRun(activity, id, repo, branch, token, cppDir, nativeLibsDir, onFinished);
    }

    private static void showOnboardingDialog(
            Activity activity,
            String scId,
            String currentToken,
            String currentRepo,
            String currentBranch,
            Runnable onFinished
    ) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(activity, 20), dp(activity, 12), dp(activity, 20), dp(activity, 8));

        TextView desc = new TextView(activity);
        desc.setText("Hubungkan akun GitHub untuk compile C/C++ (.cpp -> .so) otomatis via GitHub Actions.\n"
                + "Token disimpan bersama di Settings -> Git & GitHub.\n"
                + "Project Java/Kotlin murni tetap bisa di-Run offline.");
        desc.setTextSize(12.5f);
        desc.setTextColor(Color.parseColor("#64748B"));
        box.addView(desc);

        EditText inputToken = new EditText(activity);
        inputToken.setHint("GitHub Token (PAT: repo + workflow)");
        inputToken.setText(currentToken);
        inputToken.setSingleLine(true);
        inputToken.setTextSize(13f);
        box.addView(inputToken);

        EditText inputRepo = new EditText(activity);
        inputRepo.setHint("Repo target (contoh: username/kh-ndk-build)");
        inputRepo.setText(currentRepo);
        inputRepo.setSingleLine(true);
        inputRepo.setTextSize(13f);
        box.addView(inputRepo);

        EditText inputBranch = new EditText(activity);
        inputBranch.setHint("Branch (default: main)");
        inputBranch.setText(currentBranch);
        inputBranch.setSingleLine(true);
        inputBranch.setTextSize(13f);
        box.addView(inputBranch);

        new AlertDialog.Builder(activity)
                .setTitle("Tautkan GitHub (NDK Cloud)")
                .setView(box)
                .setPositiveButton("Simpan & Build", (d, w) -> {
                    String newToken = inputToken.getText().toString().trim();
                    String newRepo = inputRepo.getText().toString().trim();
                    String newBranch = inputBranch.getText().toString().trim();
                    if (newBranch.isEmpty()) newBranch = "main";

                    if (newToken.isEmpty() || !newRepo.contains("/")) {
                        Toast.makeText(activity, "Token dan format repo (owner/repo) wajib diisi.", Toast.LENGTH_LONG).show();
                        return;
                    }

                    activity.getSharedPreferences(GLOBAL_PREFS, Context.MODE_PRIVATE)
                            .edit().putString(KEY_TOKEN, newToken).apply();
                    activity.getSharedPreferences(GIT_PREFS, Context.MODE_PRIVATE)
                            .edit()
                            .putString("ndk_repo_" + scId, newRepo)
                            .putString("ndk_branch_" + scId, newBranch)
                            .apply();

                    startBuild(activity, scId, onFinished);
                })
                .setNegativeButton("Pakai Mode Offline", (d, w) ->
                        Toast.makeText(activity, "Mode offline aktif: .so yang ada di native_libs/ tetap dipakai.", Toast.LENGTH_SHORT).show())
                .show();
    }

    private static void showProgressAndRun(
            Activity activity,
            String scId,
            String repo,
            String branch,
            String token,
            File cppDir,
            File nativeLibsDir,
            Runnable onFinished
    ) {
        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));
        root.setPadding(dp(activity, 14), dp(activity, 14), dp(activity, 14), dp(activity, 14));

        TextView title = new TextView(activity);
        title.setText("Cloud NDK Build (.cpp → .so)");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(activity);
        sub.setText(repo + " (" + branch + ")  •  Project " + scId);
        sub.setTextColor(Color.parseColor("#94A3B8"));
        sub.setTextSize(11f);
        sub.setPadding(0, dp(activity, 2), 0, dp(activity, 10));
        root.addView(sub);

        ScrollView scroll = new ScrollView(activity);
        TextView logView = new TextView(activity);
        logView.setTextColor(Color.parseColor("#CBD5E1"));
        logView.setTextSize(11.5f);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#161B22"));
        bg.setStroke(dp(activity, 1), Color.parseColor("#2A3342"));
        bg.setCornerRadius(dp(activity, 8));
        scroll.setBackground(bg);
        scroll.addView(logView);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button btnClose = new Button(activity);
        btnClose.setText("Sedang berjalan...");
        btnClose.setEnabled(false);
        btnClose.setAllCaps(false);
        btnClose.setTextColor(Color.parseColor("#FFFFFF"));
        btnClose.setBackgroundColor(Color.parseColor("#2563EB"));
        LinearLayout.LayoutParams lpBtn = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
        lpBtn.topMargin = dp(activity, 12);
        btnClose.setOnClickListener(v -> dialog.dismiss());
        root.addView(btnClose, lpBtn);

        dialog.setContentView(root);
        dialog.show();

        LogSink log = msg -> MAIN.post(() -> {
            logView.append(msg + "\n");
            scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        });

        new Thread(() -> {
            boolean success = false;
            try {
                log.append("[1/4] Upload file cpp/ ke " + repo + "...");
                File[] files = cppDir.listFiles(File::isFile);
                if (files != null) {
                    for (File f : files) {
                        String name = f.getName();
                        byte[] data = readBytes(f);
                        if (name.equals(WORKFLOW_FILE)) {
                            uploadContent(repo, branch, token, WORKFLOW_PATH, data, "chore(ndk): update workflow");
                            log.append("  ✓ " + WORKFLOW_PATH);
                        } else {
                            uploadContent(repo, branch, token, "cpp/" + name, data, "chore(ndk): update " + name);
                            log.append("  ✓ cpp/" + name);
                        }
                    }
                }

                // Pastikan workflow sudah ada di repo
                File wfLocal = new File(cppDir, WORKFLOW_FILE);
                if (!wfLocal.exists()) {
                    throw new Exception("ndk-build.yml tidak ditemukan. Tap 'Generate NDK' dulu.");
                }

                long prevRunId = getLatestRunId(repo, token);
                log.append("[2/4] Trigger GitHub Actions (" + WORKFLOW_FILE + ")...");
                triggerWorkflow(repo, branch, token);
                log.append("  ✓ Workflow dispatch dikirim.");

                log.append("[3/4] Menunggu runner Linux selesai compile...");
                long runId = -1;
                String conclusion = "";
                for (int i = 0; i < 60; i++) {
                    Thread.sleep(5000);
                    JSONObject latest = getLatestRun(repo, token);
                    if (latest == null) continue;
                    long id = latest.optLong("id", -1);
                    if (id == prevRunId && i < 6) continue;
                    runId = id;
                    String status = latest.optString("status", "");
                    conclusion = latest.optString("conclusion", "");
                    log.append("  • Run #" + id + " -> " + status + (conclusion.isEmpty() ? "" : " (" + conclusion + ")"));
                    if ("completed".equalsIgnoreCase(status)) break;
                }

                if (runId <= 0) throw new Exception("Run baru tidak terdeteksi di GitHub Actions.");
                if (!"success".equalsIgnoreCase(conclusion)) {
                    throw new Exception("Build selesai dengan status: " + conclusion);
                }

                log.append("[4/4] Download artifact & ekstrak .so ke native_libs/...");
                int extracted = downloadAndExtractArtifacts(repo, token, runId, nativeLibsDir, log);
                log.append("\nSELESAI! " + extracted + " file .so berhasil masuk ke native_libs/");
                success = true;
            } catch (Exception e) {
                log.append("\nGAGAL: " + e.getMessage());
            }

            final boolean ok = success;
            MAIN.post(() -> {
                btnClose.setEnabled(true);
                btnClose.setText(ok ? "Selesai (Tutup)" : "Tutup");
                dialog.setCancelable(true);
                if (ok && onFinished != null) onFinished.run();
            });
        }).start();
    }

    private interface LogSink {
        void append(String msg);
    }

    private static void uploadContent(String repo, String branch, String token, String path, byte[] data, String message) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/contents/" + path;
        String sha = null;
        try {
            String existing = httpGet(apiUrl + "?ref=" + branch, token);
            sha = new JSONObject(existing).optString("sha", null);
        } catch (Exception ignored) {
            // File baru, belum ada sha
        }

        JSONObject payload = new JSONObject();
        payload.put("message", message);
        payload.put("branch", branch);
        payload.put("content", Base64.encodeToString(data, Base64.NO_WRAP));
        if (sha != null && !sha.isEmpty()) {
            payload.put("sha", sha);
        }

        httpRequest("PUT", apiUrl, token, payload.toString());
    }

    private static void triggerWorkflow(String repo, String branch, String token) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/workflows/" + WORKFLOW_FILE + "/dispatches";
        JSONObject payload = new JSONObject();
        payload.put("ref", branch);
        httpRequest("POST", apiUrl, token, payload.toString());
    }

    private static long getLatestRunId(String repo, String token) {
        try {
            JSONObject obj = getLatestRun(repo, token);
            return obj == null ? -1 : obj.optLong("id", -1);
        } catch (Exception e) {
            return -1;
        }
    }

    private static JSONObject getLatestRun(String repo, String token) throws Exception {
        String body = httpGet("https://api.github.com/repos/" + repo + "/actions/workflows/" + WORKFLOW_FILE + "/runs?per_page=1", token);
        JSONArray runs = new JSONObject(body).optJSONArray("workflow_runs");
        if (runs == null || runs.length() == 0) return null;
        return runs.getJSONObject(0);
    }

    private static int downloadAndExtractArtifacts(String repo, String token, long runId, File nativeLibsDir, LogSink log) throws Exception {
        String body = httpGet("https://api.github.com/repos/" + repo + "/actions/runs/" + runId + "/artifacts", token);
        JSONArray artifacts = new JSONObject(body).optJSONArray("artifacts");
        if (artifacts == null || artifacts.length() == 0) {
            throw new Exception("Tidak ada artifact .so yang ditemukan.");
        }

        int total = 0;
        for (int i = 0; i < artifacts.length(); i++) {
            JSONObject art = artifacts.getJSONObject(i);
            String name = art.optString("name", "");
            String dlUrl = art.optString("archive_download_url", "");
            if (dlUrl.isEmpty()) continue;

            String abi = name.replace("native-libs-", "").trim();
            if (abi.isEmpty()) abi = "arm64-v8a";
            File abiDir = new File(nativeLibsDir, abi);
            if (!abiDir.exists()) abiDir.mkdirs();

            byte[] zipBytes = httpGetBytes(dlUrl, token);
            try (ZipInputStream zis = new ZipInputStream(new java.io.ByteArrayInputStream(zipBytes))) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) continue;
                    String entryName = new File(entry.getName()).getName();
                    if (!entryName.endsWith(".so")) continue;
                    File outFile = new File(abiDir, entryName);
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = zis.read(buf)) > 0) {
                            fos.write(buf, 0, n);
                        }
                    }
                    total++;
                    log.append("  ✓ native_libs/" + abi + "/" + entryName);
                }
            }
        }
        return total;
    }

    private static String httpGet(String urlStr, String token) throws Exception {
        byte[] data = httpGetBytes(urlStr, token);
        return new String(data, StandardCharsets.UTF_8);
    }

    private static byte[] httpGetBytes(String urlStr, String token) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("User-Agent", "KHStudio-Code");

        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        byte[] body = readStream(is);
        conn.disconnect();
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code + ": " + new String(body, StandardCharsets.UTF_8));
        }
        return body;
    }

    private static void httpRequest(String method, String urlStr, String token, String jsonBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod(method);
        conn.setDoOutput(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(25000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        conn.setRequestProperty("User-Agent", "KHStudio-Code");

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }

        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        byte[] body = readStream(is);
        conn.disconnect();
        if (code < 200 || code >= 300) {
            throw new Exception(method + " HTTP " + code + ": " + new String(body, StandardCharsets.UTF_8));
        }
    }

    private static byte[] readBytes(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f)) {
            return readStream(fis);
        }
    }

    private static byte[] readStream(InputStream is) throws Exception {
        if (is == null) return new byte[0];
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }
}
