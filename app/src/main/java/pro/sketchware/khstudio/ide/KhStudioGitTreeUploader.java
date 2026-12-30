package pro.sketchware.khstudio.ide;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Helper upload multi-file rekursif ke GitHub dalam 1 commit atomik
 * menggunakan Git Database REST API (blobs -> tree -> commit -> ref).
 */
public class KhStudioGitTreeUploader {

    private static final long MAX_FILE_BYTES = 20L * 1024L * 1024L;
    private static final int MAX_DEPTH = 20;

    private static final Set<String> SKIP_DIRS = new HashSet<>(Arrays.asList(
            ".git", ".gradle", "build", "native_libs", "cloud_build",
            "__pycache__", ".cxx", "obj", "out", "node_modules"
    ));

    private static final Set<String> SKIP_FILES = new HashSet<>(Arrays.asList(
            ".DS_Store", "Thumbs.db"
    ));

    public interface Logger {
        void log(String msg);
    }

    /**
     * Mapper path relatif (dengan pemisah '/') ke path remote final di repo.
     * Kembalikan null untuk melewati file tersebut.
     */
    public interface PathMapper {
        String map(String relativePath);
    }

    public static final class Result {
        public final String commitSha;
        public final int uploadedCount;
        public final int skippedCount;
        public final boolean changed;

        Result(String commitSha, int uploadedCount, int skippedCount, boolean changed) {
            this.commitSha = commitSha == null ? "" : commitSha;
            this.uploadedCount = uploadedCount;
            this.skippedCount = skippedCount;
            this.changed = changed;
        }

        public String shortSha() {
            return commitSha.length() >= 7 ? commitSha.substring(0, 7) : commitSha;
        }
    }

    public static final class Batch {
        private final Map<String, byte[]> files = new LinkedHashMap<>();

        public void addFile(String remotePath, String utf8Content) {
            addFile(remotePath, utf8Content.getBytes(StandardCharsets.UTF_8));
        }

        public void addFile(String remotePath, byte[] data) {
            String clean = normalizePath(remotePath);
            if (clean.isEmpty() || clean.equals("..") || clean.startsWith("../") || clean.contains("/../")) {
                throw new IllegalArgumentException("Path remote tidak valid: " + remotePath);
            }
            files.put(clean, data);
        }

        public int addDirectory(File rootDir, String remotePrefix, PathMapper mapper) throws Exception {
            if (rootDir == null || !rootDir.isDirectory()) return 0;
            String cleanPrefix = normalizePath(remotePrefix == null ? "" : remotePrefix);
            return collectFiles(rootDir, "", cleanPrefix, mapper, this, 0);
        }

        public boolean hasWorkflowFile() {
            for (String p : files.keySet()) {
                if (p.startsWith(".github/workflows/")) return true;
            }
            return false;
        }

        public int size() {
            return files.size();
        }

        public boolean isEmpty() {
            return files.isEmpty();
        }
    }

    public static int countFiles(File rootDir) {
        if (rootDir == null || !rootDir.isDirectory()) return 0;
        return countRecursive(rootDir, 0);
    }

    public static boolean hasAnyFile(File rootDir) {
        return countFiles(rootDir) > 0;
    }

    public static Result commit(
            String repo,
            String branch,
            String token,
            Batch batch,
            String commitMessage,
            Logger log
    ) throws Exception {
        if (batch == null || batch.isEmpty()) {
            throw new Exception("Tidak ada file untuk di-commit ke " + repo + ".");
        }

        String encodedBranch = encodePathSegments(branch);
        boolean createNewRef = false;

        HttpResponse refRes = request("GET",
                "https://api.github.com/repos/" + repo + "/git/refs/heads/" + encodedBranch,
                token, null);

        if (refRes.code == 409) {
            // Repo masih kosong (belum punya branch/commit sama sekali).
            if (log != null) log.log("  ! Repo masih kosong, membuat commit awal otomatis...");
            bootstrapEmptyRepo(repo, branch, token);
            refRes = request("GET",
                    "https://api.github.com/repos/" + repo + "/git/refs/heads/" + encodedBranch,
                    token, null);
            if (refRes.code != 200) {
                Thread.sleep(700L);
                refRes = request("GET",
                        "https://api.github.com/repos/" + repo + "/git/refs/heads/" + encodedBranch,
                        token, null);
            }
        } else if (refRes.code == 404) {
            // Branch belum ada di repo yang sudah berisi commit -> bercabang dari default_branch.
            String defaultBranch = getDefaultBranch(repo, token);
            if (log != null) {
                log.log("  ! Branch '" + branch + "' belum ada, membuat dari '" + defaultBranch + "'...");
            }
            refRes = request("GET",
                    "https://api.github.com/repos/" + repo + "/git/refs/heads/" + encodePathSegments(defaultBranch),
                    token, null);
            createNewRef = true;
        }

        if (refRes.code < 200 || refRes.code >= 300) {
            throw new Exception("GET ref HTTP " + refRes.code + ": " + refRes.body);
        }

        String parentCommitSha = new JSONObject(refRes.body)
                .getJSONObject("object")
                .getString("sha");

        HttpResponse commitInfoRes = request("GET",
                "https://api.github.com/repos/" + repo + "/git/commits/" + parentCommitSha,
                token, null);
        if (commitInfoRes.code < 200 || commitInfoRes.code >= 300) {
            throw new Exception("GET commit HTTP " + commitInfoRes.code + ": " + commitInfoRes.body);
        }
        String baseTreeSha = new JSONObject(commitInfoRes.body)
                .getJSONObject("tree")
                .getString("sha");

        // Ambil peta path -> blob SHA remote supaya file identik tidak perlu di-upload ulang
        Map<String, String> remoteBlobs = fetchRemoteBlobShas(repo, baseTreeSha, token);

        Map<String, String> uploadedByLocalSha = new HashMap<>();
        JSONArray treeItems = new JSONArray();
        int uploaded = 0;
        int skipped = 0;

        for (Map.Entry<String, byte[]> entry : batch.files.entrySet()) {
            String path = entry.getKey();
            byte[] data = entry.getValue();
            String localSha = computeGitBlobSha(data);

            if (localSha.equals(remoteBlobs.get(path))) {
                skipped++;
                continue;
            }

            if (data.length > MAX_FILE_BYTES) {
                throw new Exception("File terlalu besar untuk upload API (>20 MB): " + path);
            }

            String blobSha = uploadedByLocalSha.get(localSha);
            if (blobSha == null) {
                JSONObject blobBody = new JSONObject();
                blobBody.put("content", Base64.encodeToString(data, Base64.NO_WRAP));
                blobBody.put("encoding", "base64");

                HttpResponse blobRes = request("POST",
                        "https://api.github.com/repos/" + repo + "/git/blobs",
                        token, blobBody.toString());
                if (blobRes.code < 200 || blobRes.code >= 300) {
                    throw new Exception("POST blob HTTP " + blobRes.code + " (" + path + "): " + blobRes.body);
                }
                blobSha = new JSONObject(blobRes.body).getString("sha");
                uploadedByLocalSha.put(localSha, blobSha);
                uploaded++;
                if (log != null) log.log("  ✓ " + path);
            }

            JSONObject item = new JSONObject();
            item.put("path", path);
            item.put("mode", "100644");
            item.put("type", "blob");
            item.put("sha", blobSha);
            treeItems.put(item);
        }

        if (treeItems.length() == 0) {
            if (createNewRef) {
                createBranchRef(repo, branch, parentCommitSha, token, batch.hasWorkflowFile());
                return new Result(parentCommitSha, 0, skipped, true);
            }
            return new Result(parentCommitSha, 0, skipped, false);
        }

        // POST /git/trees (tanpa trailing slash) dengan base_tree agar file lain di repo tetap utuh
        JSONObject treeBody = new JSONObject();
        treeBody.put("base_tree", baseTreeSha);
        treeBody.put("tree", treeItems);

        HttpResponse treeRes = request("POST",
                "https://api.github.com/repos/" + repo + "/git/trees",
                token, treeBody.toString());
        if (treeRes.code < 200 || treeRes.code >= 300) {
            throw new Exception("POST tree HTTP " + treeRes.code + ": " + treeRes.body
                    + permissionHint(treeRes.code, batch.hasWorkflowFile()));
        }
        String newTreeSha = new JSONObject(treeRes.body).getString("sha");

        JSONObject commitBody = new JSONObject();
        commitBody.put("message", commitMessage);
        commitBody.put("tree", newTreeSha);
        commitBody.put("parents", new JSONArray().put(parentCommitSha));

        HttpResponse newCommitRes = request("POST",
                "https://api.github.com/repos/" + repo + "/git/commits",
                token, commitBody.toString());
        if (newCommitRes.code < 200 || newCommitRes.code >= 300) {
            throw new Exception("POST commit HTTP " + newCommitRes.code + ": " + newCommitRes.body
                    + permissionHint(newCommitRes.code, batch.hasWorkflowFile()));
        }
        String newCommitSha = new JSONObject(newCommitRes.body).getString("sha");

        if (createNewRef) {
            createBranchRef(repo, branch, newCommitSha, token, batch.hasWorkflowFile());
        } else {
            JSONObject refBody = new JSONObject();
            refBody.put("sha", newCommitSha);
            refBody.put("force", false);

            HttpResponse updateRefRes = request("PATCH",
                    "https://api.github.com/repos/" + repo + "/git/refs/heads/" + encodedBranch,
                    token, refBody.toString());
            if (updateRefRes.code < 200 || updateRefRes.code >= 300) {
                throw new Exception("PATCH ref HTTP " + updateRefRes.code + ": " + updateRefRes.body
                        + permissionHint(updateRefRes.code, batch.hasWorkflowFile()));
            }
        }

        return new Result(newCommitSha, uploaded, skipped, true);
    }

    private static void createBranchRef(
            String repo,
            String branch,
            String commitSha,
            String token,
            boolean hasWorkflow
    ) throws Exception {
        JSONObject refBody = new JSONObject();
        refBody.put("ref", "refs/heads/" + branch);
        refBody.put("sha", commitSha);

        HttpResponse res = request("POST",
                "https://api.github.com/repos/" + repo + "/git/refs",
                token, refBody.toString());
        if (res.code < 200 || res.code >= 300) {
            throw new Exception("POST ref HTTP " + res.code + ": " + res.body
                    + permissionHint(res.code, hasWorkflow));
        }
    }

    private static void bootstrapEmptyRepo(String repo, String branch, String token) throws Exception {
        String repoName = repo.contains("/") ? repo.substring(repo.lastIndexOf('/') + 1) : repo;
        JSONObject body = new JSONObject();
        body.put("message", "chore: initialize repository");
        body.put("content", Base64.encodeToString(
                ("# " + repoName + "\n").getBytes(StandardCharsets.UTF_8),
                Base64.NO_WRAP));
        body.put("branch", branch);

        HttpResponse res = request("PUT",
                "https://api.github.com/repos/" + repo + "/contents/README.md",
                token, body.toString());
        if (res.code < 200 || res.code >= 300) {
            throw new Exception("Init repo HTTP " + res.code + ": " + res.body);
        }
    }

    private static String getDefaultBranch(String repo, String token) throws Exception {
        HttpResponse res = request("GET", "https://api.github.com/repos/" + repo, token, null);
        if (res.code < 200 || res.code >= 300) {
            throw new Exception("GET repo HTTP " + res.code + ": " + res.body);
        }
        String def = new JSONObject(res.body).optString("default_branch", "main").trim();
        return def.isEmpty() ? "main" : def;
    }

    private static Map<String, String> fetchRemoteBlobShas(String repo, String baseTreeSha, String token) {
        Map<String, String> map = new HashMap<>();
        try {
            HttpResponse res = request("GET",
                    "https://api.github.com/repos/" + repo + "/git/trees/" + baseTreeSha + "?recursive=1",
                    token, null);
            if (res.code != 200) return map;
            JSONObject obj = new JSONObject(res.body);
            if (obj.optBoolean("truncated", false)) return map;
            JSONArray tree = obj.optJSONArray("tree");
            if (tree == null) return map;
            for (int i = 0; i < tree.length(); i++) {
                JSONObject item = tree.getJSONObject(i);
                if ("blob".equals(item.optString("type"))) {
                    map.put(item.optString("path"), item.optString("sha"));
                }
            }
        } catch (Exception ignored) {
        }
        return map;
    }

    private static int collectFiles(
            File dir,
            String relBase,
            String cleanPrefix,
            PathMapper mapper,
            Batch batch,
            int depth
    ) throws Exception {
        if (depth > MAX_DEPTH) return 0;
        File[] children = dir.listFiles();
        if (children == null || children.length == 0) return 0;
        Arrays.sort(children, Comparator.comparing(File::getName));

        int added = 0;
        for (File child : children) {
            String name = child.getName();
            if (child.isDirectory()) {
                if (SKIP_DIRS.contains(name)) continue;
                String nextRel = relBase.isEmpty() ? name : (relBase + "/" + name);
                added += collectFiles(child, nextRel, cleanPrefix, mapper, batch, depth + 1);
            } else if (child.isFile()) {
                if (shouldSkipFile(name)) continue;
                String relPath = relBase.isEmpty() ? name : (relBase + "/" + name);
                String targetPath = (mapper != null)
                        ? mapper.map(relPath)
                        : (cleanPrefix.isEmpty() ? relPath : (cleanPrefix + "/" + relPath));
                if (targetPath == null || targetPath.trim().isEmpty()) continue;
                if (child.length() > MAX_FILE_BYTES) {
                    throw new Exception("File terlalu besar untuk upload API (>20 MB): " + relPath);
                }
                batch.addFile(targetPath, readBytes(child));
                added++;
            }
        }
        return added;
    }

    private static int countRecursive(File dir, int depth) {
        if (depth > MAX_DEPTH) return 0;
        File[] children = dir.listFiles();
        if (children == null) return 0;
        int count = 0;
        for (File child : children) {
            String name = child.getName();
            if (child.isDirectory()) {
                if (!SKIP_DIRS.contains(name)) {
                    count += countRecursive(child, depth + 1);
                }
            } else if (child.isFile() && !shouldSkipFile(name)) {
                count++;
            }
        }
        return count;
    }

    private static boolean shouldSkipFile(String name) {
        return SKIP_FILES.contains(name) || name.toLowerCase(Locale.ROOT).endsWith(".pyc");
    }

    private static String normalizePath(String path) {
        String p = path.replace('\\', '/').trim();
        while (p.startsWith("/")) p = p.substring(1);
        while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p;
    }

    private static String encodePathSegments(String path) throws Exception {
        String[] parts = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(URLEncoder.encode(parts[i], "UTF-8").replace("+", "%20"));
        }
        return sb.toString();
    }

    private static String computeGitBlobSha(byte[] content) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        byte[] header = ("blob " + content.length + "\0").getBytes(StandardCharsets.US_ASCII);
        md.update(header);
        md.update(content);
        byte[] digest = md.digest();
        char[] hex = "0123456789abcdef".toCharArray();
        char[] out = new char[digest.length * 2];
        for (int i = 0; i < digest.length; i++) {
            int v = digest[i] & 0xFF;
            out[i * 2] = hex[v >>> 4];
            out[i * 2 + 1] = hex[v & 0x0F];
        }
        return new String(out);
    }

    private static String permissionHint(int code, boolean hasWorkflow) {
        if (hasWorkflow && (code == 403 || code == 404 || code == 422)) {
            return " (Pastikan PAT memiliki izin Contents: write dan Workflows: write.)";
        }
        return "";
    }

    private static byte[] readBytes(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }

    private static final class HttpResponse {
        final int code;
        final String body;

        HttpResponse(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    private static HttpURLConnection openConn(String url, String method, String token) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        if (!"GET".equalsIgnoreCase(method)) {
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        }
        conn.setRequestProperty("User-Agent", "KHStudio-Code");
        return conn;
    }

    private static HttpResponse request(String method, String url, String token, String jsonBody) throws Exception {
        HttpURLConnection conn = openConn(url, method, token);
        try {
            if (jsonBody != null) {
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            return new HttpResponse(code, readStream(is));
        } finally {
            conn.disconnect();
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
}
