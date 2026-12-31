package pro.sketchware.khstudio.ide;

import android.content.Context;
import android.os.Build;
import android.system.Os;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class KhStudioBootstrapManager {

    public interface ProgressCallback {
        void onProgress(String message, int percent);
    }

    public static File getPrefixDir(Context ctx) {
        return new File(ctx.getFilesDir(), "usr");
    }

    public static File getHomeDir(Context ctx) {
        return new File(ctx.getFilesDir(), "home");
    }

    public static File getBashFile(Context ctx) {
        return new File(getPrefixDir(ctx), "bin/bash");
    }

    public static boolean isInstalled(Context ctx) {
        File bash = getBashFile(ctx);
        return bash.exists() && bash.canExecute();
    }

    public static String detectArch() {
        for (String abi : Build.SUPPORTED_ABIS) {
            if ("arm64-v8a".equals(abi)) return "aarch64";
            if ("armeabi-v7a".equals(abi) || "armeabi".equals(abi)) return "arm";
            if ("x86_64".equals(abi)) return "x86_64";
            if ("x86".equals(abi)) return "i686";
        }
        return "aarch64";
    }

    public static String getBootstrapUrl(String arch) {
        return "https://github.com/termux/termux-packages/releases/latest/download/bootstrap-" + arch + ".zip";
    }

    public static void install(Context ctx, ProgressCallback cb) throws Exception {
        String arch = detectArch();
        String urlStr = getBootstrapUrl(arch);

        File filesDir = ctx.getFilesDir();
        File prefixDir = getPrefixDir(ctx);
        File stagingDir = new File(filesDir, "usr-staging");
        File homeDir = getHomeDir(ctx);
        File tmpDir = new File(prefixDir, "tmp");

        deleteRecursive(stagingDir);
        if (!stagingDir.mkdirs()) {
            throw new IOException("Gagal membuat folder staging: " + stagingDir.getAbsolutePath());
        }

        File zipFile = new File(ctx.getCacheDir(), "kh_bootstrap_" + arch + ".zip");
        if (zipFile.exists()) zipFile.delete();

        // 1. Download bootstrap zip
        cb.onProgress("Downloading bootstrap-" + arch + ".zip...", 5);
        downloadWithRedirects(urlStr, zipFile, cb);

        // 2. Extract zip & collect SYMLINKS.txt
        cb.onProgress("Extracting Linux environment...", 60);
        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new java.io.FileInputStream(zipFile)))) {
            byte[] buffer = new byte[16384];
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if ("SYMLINKS.txt".equals(name)) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(zis, StandardCharsets.UTF_8));
                    String line;
                    while ((line = br.readLine()) != null) {
                        int sep = line.indexOf('←');
                        if (sep <= 0) continue;
                        String target = line.substring(0, sep);
                        String linkRel = line.substring(sep + 1);
                        File linkFile = new File(stagingDir, linkRel);
                        File parent = linkFile.getParentFile();
                        if (parent != null && !parent.exists()) parent.mkdirs();
                        if (linkFile.exists()) linkFile.delete();
                        try {
                            Os.symlink(target, linkFile.getAbsolutePath());
                        } catch (Exception ignored) {
                        }
                    }
                    continue;
                }

                File outFile = new File(stagingDir, name);
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        int read;
                        while ((read = zis.read(buffer)) != -1) {
                            fos.write(buffer, 0, read);
                        }
                    }
                    if (name.startsWith("bin/")
                            || name.startsWith("libexec/")
                            || name.startsWith("lib/apt/methods/")) {
                        chmod(outFile, 0755);
                    }
                }
            }
        } finally {
            if (zipFile.exists()) zipFile.delete();
        }

        // 3. Swap staging -> files/usr
        cb.onProgress("Finalizing permissions...", 90);
        if (prefixDir.exists()) {
            deleteRecursive(prefixDir);
        }
        if (!stagingDir.renameTo(prefixDir)) {
            throw new IOException("Gagal memindahkan staging ke " + prefixDir.getAbsolutePath());
        }

        if (!homeDir.exists()) homeDir.mkdirs();
        if (!tmpDir.exists()) tmpDir.mkdirs();
        cb.onProgress("Patching paths for KHStudio Code...", 95);
        rewriteTermuxPaths(prefixDir, "/data/data/com.termux/files/usr", prefixDir.getAbsolutePath());
        writeAptConfig(prefixDir, homeDir);

        chmod(new File(prefixDir, "bin"), 0755);
        chmod(tmpDir, 0777);

        cb.onProgress("Linux bootstrap ready!", 100);
    }

    private static void downloadWithRedirects(String urlStr, File dest, ProgressCallback cb) throws IOException {
        String current = urlStr;
        HttpURLConnection conn = null;
        for (int i = 0; i < 6; i++) {
            URL url = new URL(current);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "KHStudio-Code");
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) throw new IOException("Redirect kosong dari server");
                current = loc;
                continue;
            }
            if (code < 200 || code >= 300) {
                conn.disconnect();
                throw new IOException("HTTP " + code + " saat download bootstrap");
            }
            break;
        }

        if (conn == null) throw new IOException("Gagal membuka koneksi download");

        long total = conn.getContentLengthLong();
        long downloaded = 0;
        int lastPct = 5;

        try (InputStream in = new BufferedInputStream(conn.getInputStream());
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                downloaded += n;
                if (total > 0) {
                    int pct = 5 + (int) ((downloaded * 50L) / total);
                    if (pct >= lastPct + 3) {
                        lastPct = pct;
                        long mbDown = downloaded / (1024 * 1024);
                        long mbTotal = total / (1024 * 1024);
                        cb.onProgress("Downloading... " + mbDown + " / " + mbTotal + " MB", pct);
                    }
                }
            }
        } finally {
            conn.disconnect();
        }
    }

    private static void chmod(File f, int mode) {
        if (f == null || !f.exists()) return;
        try {
            Os.chmod(f.getAbsolutePath(), mode);
        } catch (Exception ignored) {
        }
    }

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        f.delete();
    }

    private static void rewriteTermuxPaths(File prefixDir, String oldPrefix, String newPrefix) {
        if (prefixDir == null || !prefixDir.exists() || oldPrefix.equals(newPrefix)) return;
        File[] dirs = new File[]{
                new File(prefixDir, "bin"),
                new File(prefixDir, "etc"),
                new File(prefixDir, "share/termux-tools")
        };
        for (File dir : dirs) {
            rewriteDirRecursive(dir, oldPrefix, newPrefix);
        }
    }

    private static void rewriteDirRecursive(File f, String oldPrefix, String newPrefix) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) rewriteDirRecursive(c, oldPrefix, newPrefix);
            }
            return;
        }
        // Skip symlink dan file besar (> 512 KB) biar aman & tidak merusak ELF binary
        try {
            if (!f.getAbsolutePath().equals(f.getCanonicalPath())) return;
        } catch (IOException e) {
            return;
        }
        if (!f.isFile() || f.length() == 0 || f.length() > 512 * 1024) return;

        try {
            byte[] bytes = new byte[(int) f.length()];
            try (java.io.FileInputStream fis = new java.io.FileInputStream(f)) {
                int read = 0;
                while (read < bytes.length) {
                    int n = fis.read(bytes, read, bytes.length - read);
                    if (n < 0) break;
                    read += n;
                }
            }
            // Cek null byte di 256 byte pertama untuk skip ELF/binary
            int checkLen = Math.min(bytes.length, 256);
            for (int i = 0; i < checkLen; i++) {
                if (bytes[i] == 0) return;
            }
            String content = new String(bytes, StandardCharsets.UTF_8);
            if (!content.contains(oldPrefix)) return;

            String updated = content.replace(oldPrefix, newPrefix);
            boolean wasExec = f.canExecute();
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(updated.getBytes(StandardCharsets.UTF_8));
            }
            if (wasExec) chmod(f, 0755);
        } catch (Exception ignored) {
        }
    }

    public static void ensureRuntimeConfig(android.content.Context ctx) {
        try {
            if (!isInstalled(ctx)) return;
            writeAptConfig(getPrefixDir(ctx), getHomeDir(ctx));
        } catch (Exception ignored) {
        }
    }

    private static void patchScriptPrefix(File f, String prefix) {
        try {
            if (f == null || !f.isFile() || f.length() == 0 || f.length() > 128 * 1024) return;
            boolean wasExec = f.canExecute();
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            try (java.io.FileInputStream fis = new java.io.FileInputStream(f)) {
                int n;
                while ((n = fis.read(buf)) != -1) out.write(buf, 0, n);
            }
            String text = out.toString("UTF-8");
            if (!text.startsWith("#!")) return;
            String oldPrefix = "/data/data/com.termux/files/usr";
            if (!text.contains(oldPrefix)) return;
            String patched = text.replace(oldPrefix, prefix);
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(patched.getBytes(StandardCharsets.UTF_8));
            }
            if (wasExec) chmod(f, 0755);
        } catch (Exception ignored) {
        }
    }

    private static final String[] LEGACY_PREFIXES = new String[]{
            "/data/data/com.termux/files/usr",
            "/data/user/0/com.termux/files/usr"
    };

    private static void fixKnownSymlinksAndMaybeScan(File prefixDir, String prefix) {
        fixDirSymlinks(new File(prefixDir, "etc/apt/trusted.gpg.d"), prefix, false);
        fixDirSymlinks(new File(prefixDir, "share/pacman/keyrings"), prefix, false);
        fixDirSymlinks(new File(prefixDir, "bin"), prefix, false);

        File marker = new File(prefixDir, ".khstudio_symlinks_v1");
        boolean scanned = false;
        if (marker.isFile()) {
            try (java.io.FileInputStream fis = new java.io.FileInputStream(marker)) {
                byte[] buf = new byte[256];
                int n = fis.read(buf);
                if (n > 0) {
                    String saved = new String(buf, 0, n, StandardCharsets.UTF_8).trim();
                    scanned = prefix.equals(saved);
                }
            } catch (Exception ignored) {
            }
        }
        if (!scanned) {
            fixDirSymlinks(prefixDir, prefix, true);
            try (FileOutputStream fos = new FileOutputStream(marker)) {
                fos.write(prefix.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {
            }
        }
    }

    private static void fixDirSymlinks(File dir, String prefix, boolean recursive) {
        if (dir == null || !dir.isDirectory()) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File f : children) {
            String path = f.getAbsolutePath();
            try {
                android.system.StructStat st = android.system.Os.lstat(path);
                if (android.system.OsConstants.S_ISLNK(st.st_mode)) {
                    String target = android.system.Os.readlink(path);
                    String newTarget = rewriteLegacyPrefix(target, prefix);
                    if (newTarget != null) {
                        android.system.Os.unlink(path);
                        android.system.Os.symlink(newTarget, path);
                    }
                } else if (recursive && android.system.OsConstants.S_ISDIR(st.st_mode)) {
                    fixDirSymlinks(f, prefix, true);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static String rewriteLegacyPrefix(String target, String prefix) {
        if (target == null || prefix == null) return null;
        for (String oldPrefix : LEGACY_PREFIXES) {
            if (target.equals(oldPrefix)) {
                return prefix;
            }
            if (target.startsWith(oldPrefix + "/")) {
                return prefix + target.substring(oldPrefix.length());
            }
        }
        return null;
    }

    private static void writeAptConfig(File prefixDir, File homeDir) {
        try {
            File aptDir = new File(prefixDir, "etc/apt");
            if (!aptDir.exists()) aptDir.mkdirs();
            new File(prefixDir, "tmp").mkdirs();
            new File(prefixDir, "var/log/apt").mkdirs();
            new File(prefixDir, "var/lib/apt/lists/partial").mkdirs();
            new File(prefixDir, "var/cache/apt/archives/partial").mkdirs();

            String p = prefixDir.getAbsolutePath();
            StringBuilder cfg = new StringBuilder();
            cfg.append("Dir \"").append(p).append("\";\n")
               .append("Dir::State \"").append(p).append("/var/lib/apt\";\n")
               .append("Dir::State::lists \"").append(p).append("/var/lib/apt/lists\";\n")
               .append("Dir::State::status \"").append(p).append("/var/lib/dpkg/status\";\n")
               .append("Dir::Cache \"").append(p).append("/var/cache/apt\";\n")
               .append("Dir::Cache::archives \"").append(p).append("/var/cache/apt/archives\";\n")
               .append("Dir::Etc \"").append(p).append("/etc/apt\";\n")
               .append("Dir::Etc::trusted \"").append(p).append("/etc/apt/trusted.gpg\";\n")
               .append("Dir::Etc::trustedparts \"").append(p).append("/etc/apt/trusted.gpg.d\";\n")
               .append("Dir::Log \"").append(p).append("/var/log/apt\";\n")
               .append("Dir::Bin::Methods \"").append(p).append("/lib/apt/methods\";\n")
               .append("Dir::Bin::dpkg \"").append(p).append("/bin/dpkg\";\n")
               .append("Dir::Bin::apt-key \"").append(p).append("/bin/apt-key\";\n");
            if (new File(prefixDir, "bin/gpgv").exists()) {
                cfg.append("Dir::Bin::gpgv \"").append(p).append("/bin/gpgv\";\n");
            }
            cfg.append("DPkg::Options { \"--admindir=").append(p).append("/var/lib/dpkg\"; };\n");
            if (new File(prefixDir, "etc/tls/cert.pem").exists()) {
                cfg.append("Acquire::https::CAInfo \"").append(p).append("/etc/tls/cert.pem\";\n");
            }
            if (new File(prefixDir, "etc/tls/certs").exists()) {
                cfg.append("Acquire::https::CAPath \"").append(p).append("/etc/tls/certs\";\n");
            }

            try (FileOutputStream fos = new FileOutputStream(new File(aptDir, "khstudio-apt.conf"))) {
                fos.write(cfg.toString().getBytes(StandardCharsets.UTF_8));
            }

            patchScriptPrefix(new File(prefixDir, "bin/apt-key"), p);
            patchScriptPrefix(new File(prefixDir, "bin/pkg"), p);
            fixKnownSymlinksAndMaybeScan(prefixDir, p);

            File profile = new File(homeDir, ".bashrc");
            if (!profile.exists()) {
                String rc = "export PREFIX=\"" + p + "\"\n"
                        + "export APT_CONFIG=\"" + p + "/etc/apt/khstudio-apt.conf\"\n"
                        + "export TMPDIR=\"" + p + "/tmp\"\n"
                        + "export SSL_CERT_FILE=\"" + p + "/etc/tls/cert.pem\"\n"
                        + "export CURL_CA_BUNDLE=\"" + p + "/etc/tls/cert.pem\"\n"
                        + "export SSL_CERT_DIR=\"" + p + "/etc/tls/certs\"\n";
                try (FileOutputStream fos = new FileOutputStream(profile)) {
                    fos.write(rc.getBytes(StandardCharsets.UTF_8));
                }
            }
        } catch (Exception ignored) {
        }
    }
}
