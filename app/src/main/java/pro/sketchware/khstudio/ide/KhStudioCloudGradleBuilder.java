package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.ViewGroup;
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
import java.util.Base64;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class KhStudioCloudGradleBuilder {

    private static final String PREFS_SETTINGS = "khstudio_settings";
    private static final String PREFS_GIT_PROJECTS = "khstudio_git_projects";
    private static final String WORKFLOW_FILE = "multi-lang-build.yml";
    private static final String ARTIFACT_NAME = "app-debug-apk";

    public static void showDialog(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;
        String id = TextUtils.isEmpty(scId) ? "000" : scId;

        SharedPreferences settings = activity.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE);
        String token = settings.getString("git_token", "").trim();
        if (token.isEmpty()) {
            Toast.makeText(activity, "Isi GitHub Token dulu di Settings → Git & GitHub.", Toast.LENGTH_LONG).show();
            return;
        }

        SharedPreferences gitPrefs = activity.getSharedPreferences(PREFS_GIT_PROJECTS, Context.MODE_PRIVATE);
        String savedRepo = gitPrefs.getString(id + "_repo", "");
        String savedBranch = gitPrefs.getString(id + "_branch", "main");

        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(activity, 20), dp(activity, 12), dp(activity, 20), dp(activity, 4));

        EditText etRepo = new EditText(activity);
        etRepo.setHint("owner/repo (contoh: igaaaaaaal/yes)");
        etRepo.setSingleLine(true);
        etRepo.setText(savedRepo);
        form.addView(etRepo);

        EditText etBranch = new EditText(activity);
        etBranch.setHint("branch (default: main)");
        etBranch.setSingleLine(true);
        etBranch.setText(TextUtils.isEmpty(savedBranch) ? "main" : savedBranch);
        form.addView(etBranch);

        new AlertDialog.Builder(activity)
                .setTitle("Cloud Gradle Build (Chaquopy)")
                .setMessage("Upload template Gradle + Chaquopy + files/python/ (dan cpp/ jika ada) ke GitHub Actions, lalu download app-debug.apk.")
                .setView(form)
                .setPositiveButton("Mulai Build", (d, w) -> {
                    String repo = etRepo.getText().toString().trim();
                    String branch = etBranch.getText().toString().trim();
                    if (branch.isEmpty()) branch = "main";
                    if (!repo.contains("/")) {
                        Toast.makeText(activity, "Format repo harus owner/nama-repo", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    gitPrefs.edit()
                            .putString(id + "_repo", repo)
                            .putString(id + "_branch", branch)
                            .apply();
                    startBuildLogDialog(activity, id, repo, branch, token);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private static void startBuildLogDialog(Activity activity, String scId, String repo, String branch, String token) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(KhStudioTheme.roundRect(KhStudioTheme.surface(activity), KhStudioTheme.border(activity), dp(activity, 1), dp(activity, 14)));
        root.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14));

        TextView title = new TextView(activity);
        title.setText("Cloud Gradle Build (Python + NDK)");
        title.setTextColor(KhStudioTheme.textPrimary(activity));
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(activity);
        sub.setText(repo + " (" + branch + ") • Project " + scId);
        sub.setTextColor(KhStudioTheme.textSecondary(activity));
        sub.setTextSize(11f);
        sub.setPadding(0, dp(activity, 2), 0, dp(activity, 10));
        root.addView(sub);

        ScrollView scroll = new ScrollView(activity);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(KhStudioTheme.consoleBg(activity));
        boxBg.setStroke(dp(activity, 1), KhStudioTheme.border(activity));
        boxBg.setCornerRadius(dp(activity, 8));
        scroll.setBackground(boxBg);

        TextView logView = new TextView(activity);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextSize(11f);
        logView.setTextColor(KhStudioTheme.textPrimary(activity));
        logView.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
        scroll.addView(logView);

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 280));
        root.addView(scroll, scrollLp);

        Button btnClose = new Button(activity);
        btnClose.setText("Tutup");
        btnClose.setAllCaps(false);
        btnClose.setTextColor(Color.WHITE);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(KhStudioTheme.accent(activity));
        btnBg.setCornerRadius(dp(activity, 8));
        btnClose.setBackground(btnBg);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
        btnLp.topMargin = dp(activity, 12);
        root.addView(btnClose, btnLp);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(root)
                .setCancelable(false)
                .create();
        btnClose.setOnClickListener(v -> dialog.dismiss());
        if (dialog.getWindow() != null) dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        dialog.show();

        Handler ui = new Handler(Looper.getMainLooper());
        Runnable[] finishBtn = new Runnable[1];
        finishBtn[0] = () -> btnClose.setText("Selesai (Tutup)");

        final StringBuilder sb = new StringBuilder();
        Logger log = msg -> ui.post(() -> {
            sb.append(msg).append('\n');
            logView.setText(sb.toString());
            scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        });

        new Thread(() -> {
            try {
                File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + scId + "/files");
                File pythonDir = new File(filesDir, "python");
                File cppDir = new File(filesDir, "cpp");
                boolean hasCpp = new File(cppDir, "CMakeLists.txt").isFile();

                // 1) Upload workflow & Gradle/Chaquopy template + python/ (+ cpp/ jika ada)
                log.log("[1/4] Upload Gradle + Chaquopy & source ke " + repo + "...");

                putFile(repo, branch, token, ".github/workflows/" + WORKFLOW_FILE,
                        getMultiLangWorkflowYaml(), "chore(ci): update multi-lang Chaquopy workflow");
                log.log("  ✓ .github/workflows/" + WORKFLOW_FILE);

                putFile(repo, branch, token, "settings.gradle",
                        getSettingsGradle(), "chore(gradle): update settings.gradle");
                log.log("  ✓ settings.gradle");

                putFile(repo, branch, token, "build.gradle",
                        getRootBuildGradle(), "chore(gradle): update root build.gradle");
                log.log("  ✓ build.gradle");

                putFile(repo, branch, token, "app/build.gradle",
                        getAppBuildGradle(hasCpp), "chore(gradle): update app/build.gradle (Chaquopy)");
                log.log("  ✓ app/build.gradle (hasCpp=" + hasCpp + ")");

                putFile(repo, branch, token, "app/src/main/AndroidManifest.xml",
                        getDefaultManifest(), "chore(app): ensure AndroidManifest.xml");
                log.log("  ✓ app/src/main/AndroidManifest.xml");

                if (pythonDir.isDirectory()) {
                    File[] pyFiles = pythonDir.listFiles(File::isFile);
                    if (pyFiles != null) {
                        for (File f : pyFiles) {
                            String remotePath = "python/" + f.getName();
                            putFile(repo, branch, token, remotePath, readBytes(f), "chore(python): sync " + f.getName());
                            log.log("  ✓ " + remotePath);
                        }
                    }
                } else {
                    log.log("  ! Folder files/python/ belum ada, memakai main.py default.");
                    putFile(repo, branch, token, "python/main.py",
                            "def hello(name=\"KHStudio\"):\n    return f\"Hello from Python, {name}!\"\n",
                            "chore(python): add default main.py");
                }

                if (hasCpp) {
                    File[] cppFiles = cppDir.listFiles(File::isFile);
                    if (cppFiles != null) {
                        for (File f : cppFiles) {
                            if (f.getName().endsWith(".yml")) continue;
                            String remotePath = "cpp/" + f.getName();
                            putFile(repo, branch, token, remotePath, readBytes(f), "chore(cpp): sync " + f.getName());
                            log.log("  ✓ " + remotePath);
                        }
                    }
                }

                // 2) Trigger workflow_dispatch
                log.log("[2/4] Trigger GitHub Actions (" + WORKFLOW_FILE + ")...");
                long dispatchTime = System.currentTimeMillis() - 5000L;
                triggerWorkflow(repo, branch, token, WORKFLOW_FILE);
                log.log("  ✓ Workflow dispatch dikirim.");

                // 3) Poll run status
                log.log("[3/4] Menunggu runner Linux selesai build APK...");
                long runId = waitForRunId(repo, token, WORKFLOW_FILE, dispatchTime);
                if (runId <= 0) {
                    throw new Exception("Run ID tidak ditemukan. Cek tab Actions di GitHub.");
                }
                String conclusion = pollRunCompletion(repo, token, runId, log);
                if (!"success".equalsIgnoreCase(conclusion)) {
                    throw new Exception("Build gagal di GitHub Actions (conclusion=" + conclusion + ").");
                }

                // 4) Download artifact app-debug-apk
                log.log("[4/4] Download artifact " + ARTIFACT_NAME + "...");
                File outDir = new File(filesDir, "cloud_build");
                if (!outDir.exists()) outDir.mkdirs();
                File apkOut = downloadApkArtifact(repo, token, runId, outDir);
                if (apkOut == null || !apkOut.exists()) {
                    throw new Exception("Artifact " + ARTIFACT_NAME + " tidak ditemukan.");
                }
                log.log("  ✓ " + apkOut.getAbsolutePath());
                log.log("\nSELESAI! APK berhasil diunduh ke cloud_build/" + apkOut.getName());
                ui.post(finishBtn[0]);
            } catch (Exception e) {
                log.log("\nGAGAL: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
            }
        }).start();
    }

    // ==================== TEMPLATES ====================

    public static String getMultiLangWorkflowYaml() {
        return "name: Multi-Lang Cloud Build (Chaquopy)\n\n"
                + "on:\n"
                + "  workflow_dispatch:\n\n"
                + "jobs:\n"
                + "  build:\n"
                + "    runs-on: ubuntu-latest\n\n"
                + "    steps:\n"
                + "      - name: Checkout repository\n"
                + "        uses: actions/checkout@v4\n\n"
                + "      - name: Setup JDK 17\n"
                + "        uses: actions/setup-java@v4\n"
                + "        with:\n"
                + "          distribution: temurin\n"
                + "          java-version: 17\n\n"
                + "      - name: Setup Python 3.11\n"
                + "        uses: actions/setup-python@v5\n"
                + "        with:\n"
                + "          python-version: '3.11'\n\n"
                + "      - name: Setup Gradle\n"
                + "        uses: gradle/actions/setup-gradle@v4\n"
                + "        with:\n"
                + "          gradle-version: 8.7\n\n"
                + "      - name: Build Debug APK\n"
                + "        run: |\n"
                + "          mkdir -p app/src/main/python\n"
                + "          if [ -d python ]; then cp -r python/* app/src/main/python/ 2>/dev/null || true; fi\n"
                + "          gradle assembleDebug --no-daemon\n\n"
                + "      - name: Upload APK artifact\n"
                + "        uses: actions/upload-artifact@v4\n"
                + "        with:\n"
                + "          name: " + ARTIFACT_NAME + "\n"
                + "          path: app/build/outputs/apk/debug/app-debug.apk\n";
    }

    public static String getSettingsGradle() {
        return "pluginManagement {\n"
                + "    repositories {\n"
                + "        google()\n"
                + "        mavenCentral()\n"
                + "        gradlePluginPortal()\n"
                + "    }\n"
                + "}\n"
                + "dependencyResolutionManagement {\n"
                + "    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)\n"
                + "    repositories {\n"
                + "        google()\n"
                + "        mavenCentral()\n"
                + "    }\n"
                + "}\n"
                + "rootProject.name = \"KHStudioMultiLang\"\n"
                + "include ':app'\n";
    }

    public static String getRootBuildGradle() {
        return "plugins {\n"
                + "    id 'com.android.application' version '8.4.2' apply false\n"
                + "    id 'org.jetbrains.kotlin.android' version '2.3.21' apply false\n"
                + "    id 'com.chaquo.python' version '15.0.1' apply false\n"
                + "}\n";
    }

    public static String getAppBuildGradle(boolean hasCpp) {
        String cmakeBlock = hasCpp
                ? "    externalNativeBuild {\n"
                + "        cmake {\n"
                + "            path file('../cpp/CMakeLists.txt')\n"
                + "            version '3.22.1'\n"
                + "        }\n"
                + "    }\n"
                : "";
        return "plugins {\n"
                + "    id 'com.android.application'\n"
                + "    id 'org.jetbrains.kotlin.android'\n"
                + "    id 'com.chaquo.python'\n"
                + "}\n\n"
                + "android {\n"
                + "    namespace 'com.khstudio.app'\n"
                + "    compileSdk 34\n\n"
                + "    defaultConfig {\n"
                + "        applicationId 'com.khstudio.app'\n"
                + "        minSdk 24\n"
                + "        targetSdk 34\n"
                + "        versionCode 1\n"
                + "        versionName '1.0'\n\n"
                + "        ndk {\n"
                + "            abiFilters 'arm64-v8a', 'armeabi-v7a'\n"
                + "        }\n"
                + "    }\n\n"
                + "    buildTypes {\n"
                + "        release {\n"
                + "            minifyEnabled false\n"
                + "        }\n"
                + "    }\n\n"
                + "    compileOptions {\n"
                + "        sourceCompatibility JavaVersion.VERSION_17\n"
                + "        targetCompatibility JavaVersion.VERSION_17\n"
                + "    }\n\n"
                + cmakeBlock
                + "}\n\n"
                + "kotlin {\n"
                + "    compilerOptions {\n"
                + "        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17\n"
                + "    }\n"
                + "}\n\n"
                + "chaquopy {\n"
                + "    defaultConfig {\n"
                + "        version '3.11'\n"
                + "        pip {\n"
                + "            if (file('../python/requirements.txt').exists()) {\n"
                + "                install '-r', '../python/requirements.txt'\n"
                + "            }\n"
                + "        }\n"
                + "    }\n"
                + "}\n";
    }

    private static String getDefaultManifest() {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"
                + "    <application\n"
                + "        android:label=\"KHStudio Python App\"\n"
                + "        android:theme=\"@android:style/Theme.Material.Light.NoActionBar\" />\n"
                + "</manifest>\n";
    }

    // ==================== GITHUB REST API ====================

    private static void putFile(String repo, String branch, String token, String path, String content, String msg) throws Exception {
        putFile(repo, branch, token, path, content.getBytes(StandardCharsets.UTF_8), msg);
    }

    private static void putFile(String repo, String branch, String token, String path, byte[] content, String msg) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/contents/" + path;
        String sha = getFileSha(apiUrl + "?ref=" + branch, token);

        JSONObject body = new JSONObject();
        body.put("message", msg);
        body.put("content", Base64.getEncoder().encodeToString(content));
        body.put("branch", branch);
        if (sha != null) body.put("sha", sha);

        HttpURLConnection conn = openConn(apiUrl, "PUT", token);
        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new Exception("PUT HTTP " + code + " (" + path + "): " + readStream(conn.getErrorStream()));
        }
    }

    private static String getFileSha(String url, String token) {
        try {
            HttpURLConnection conn = openConn(url, "GET", token);
            if (conn.getResponseCode() == 200) {
                JSONObject obj = new JSONObject(readStream(conn.getInputStream()));
                return obj.optString("sha", null);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void triggerWorkflow(String repo, String branch, String token, String workflowFile) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/workflows/" + workflowFile + "/dispatches";
        JSONObject body = new JSONObject();
        body.put("ref", branch);

        HttpURLConnection conn = openConn(apiUrl, "POST", token);
        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new Exception("Dispatch HTTP " + code + ": " + readStream(conn.getErrorStream()));
        }
    }

    private static long waitForRunId(String repo, String token, String workflowFile, long afterMs) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/workflows/" + workflowFile + "/runs?per_page=5";
        for (int i = 0; i < 15; i++) {
            Thread.sleep(3000L);
            HttpURLConnection conn = openConn(apiUrl, "GET", token);
            if (conn.getResponseCode() != 200) continue;
            JSONObject obj = new JSONObject(readStream(conn.getInputStream()));
            JSONArray runs = obj.optJSONArray("workflow_runs");
            if (runs != null && runs.length() > 0) {
                JSONObject latest = runs.getJSONObject(0);
                return latest.optLong("id", -1L);
            }
        }
        return -1L;
    }

    private static String pollRunCompletion(String repo, String token, long runId, Logger log) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/runs/" + runId;
        for (int i = 0; i < 60; i++) {
            Thread.sleep(8000L);
            HttpURLConnection conn = openConn(apiUrl, "GET", token);
            if (conn.getResponseCode() != 200) continue;
            JSONObject obj = new JSONObject(readStream(conn.getInputStream()));
            String status = obj.optString("status", "unknown");
            String conclusion = obj.optString("conclusion", "null");
            log.log("  • Run #" + runId + " -> " + status + " (" + conclusion + ")");
            if ("completed".equalsIgnoreCase(status)) {
                return conclusion;
            }
        }
        throw new Exception("Timeout menunggu GitHub Actions selesai.");
    }

    private static File downloadApkArtifact(String repo, String token, long runId, File outDir) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/runs/" + runId + "/artifacts";
        HttpURLConnection conn = openConn(apiUrl, "GET", token);
        if (conn.getResponseCode() != 200) {
            throw new Exception("Artifacts HTTP " + conn.getResponseCode());
        }
        JSONObject obj = new JSONObject(readStream(conn.getInputStream()));
        JSONArray artifacts = obj.optJSONArray("artifacts");
        if (artifacts == null) return null;

        String dlUrl = null;
        for (int i = 0; i < artifacts.length(); i++) {
            JSONObject a = artifacts.getJSONObject(i);
            if (ARTIFACT_NAME.equals(a.optString("name"))) {
                dlUrl = a.optString("archive_download_url", null);
                break;
            }
        }
        if (dlUrl == null) return null;

        HttpURLConnection dl = openConn(dlUrl, "GET", token);
        if (dl.getResponseCode() != 200) {
            throw new Exception("Download HTTP " + dl.getResponseCode());
        }

        File outApk = null;
        try (ZipInputStream zis = new ZipInputStream(dl.getInputStream())) {
            ZipEntry entry;
            byte[] buf = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.getName().toLowerCase(Locale.ROOT).endsWith(".apk")) {
                    outApk = new File(outDir, new File(entry.getName()).getName());
                    try (FileOutputStream fos = new FileOutputStream(outApk)) {
                        int n;
                        while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                    }
                }
                zis.closeEntry();
            }
        }
        return outApk;
    }

    private static HttpURLConnection openConn(String url, String method, String token) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("User-Agent", "KHStudio-Code");
        return conn;
    }

    private static byte[] readBytes(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    private interface Logger {
        void log(String msg);
    }
}
