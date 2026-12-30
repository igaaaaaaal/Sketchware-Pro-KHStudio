package pro.sketchware.khstudio.ide;

import android.text.TextUtils;

import com.besome.sketch.beans.ProjectLibraryBean;
import com.besome.sketch.editor.manage.library.material3.Material3LibraryManager;

import java.io.File;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.aldi.sayuti.editor.manage.LocalLibrariesUtil;
import mod.jbk.editor.manage.library.ExcludeBuiltInLibrariesActivity;
import pro.sketchware.utility.FilePathUtil;
import pro.sketchware.utility.FileUtil;

public final class KhStudioLibraryAnalyzer {

    public static final long PAGE_16K = 16384L; // 0x4000
    private static final long PAGE_16K_MASK = PAGE_16K - 1L; // 0x3FFF
    private static final int MAX_SCAN_DEPTH = 4;

    private static final String[] BUILTIN_PKG_PREFIXES = new String[]{
            "androidx.appcompat",
            "androidx.core",
            "androidx.fragment",
            "androidx.activity",
            "androidx.constraintlayout",
            "androidx.recyclerview",
            "androidx.cardview",
            "androidx.coordinatorlayout",
            "androidx.viewpager",
            "com.google.android.material",
            "com.google.firebase",
            "com.google.android.gms.ads",
            "com.google.android.gms.maps",
            "com.google.code.gson",
            "com.squareup.okhttp3",
            "com.github.bumptech.glide"
    };

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "khstudio-lib-analyzer");
        t.setDaemon(true);
        return t;
    });

    private KhStudioLibraryAnalyzer() {
    }

    public interface Callback {
        void onComplete(Report report);
    }

    public static final class SoInspectResult {
        public boolean isElf = false;
        public boolean is64Bit = false;
        public boolean aligned16Kb = true;
        public long minAlign = 0L;
        public long sizeBytes = 0L;
        public String abiFolder = "";
        public String machineArch = "";
        public boolean abiMismatch = false;
        public String detail = "";

        public boolean needs16KbFix() {
            return isElf && (is64Bit || is64BitAbi(abiFolder)) && !aligned16Kb;
        }

        public String getElfLabel() {
            if (!isElf) return "Non-ELF";
            String cls = is64Bit ? "ELF64" : "ELF32";
            return machineArch.isEmpty() ? cls : (cls + " • " + machineArch);
        }
    }

    public static final class FolderInspectResult {
        public String abiName = "";
        public boolean knownAbi = false;
        public boolean is64BitAbi = false;
        public boolean missing64BitPair = false;
        public int soCount = 0;
        public int otherFileCount = 0;
        public int unaligned16KbCount = 0;
        public int mismatchCount = 0;
        public long totalBytes = 0L;

        public boolean hasWarning() {
            return unaligned16KbCount > 0 || mismatchCount > 0 || missing64BitPair;
        }
    }

    public static final class Issue {
        public static final int SEVERITY_INFO = 0;
        public static final int SEVERITY_WARN = 1;

        public final int severity;
        public final String tag;
        public final String title;
        public final String detail;

        public Issue(int severity, String tag, String title, String detail) {
            this.severity = severity;
            this.tag = tag;
            this.title = title;
            this.detail = detail;
        }
    }

    public static final class Report {
        public String scId = "";
        public int activeBuiltInCount = 0;
        public boolean compatOn = false;
        public boolean material3On = false;
        public boolean firebaseOn = false;
        public boolean admobOn = false;
        public boolean mapsOn = false;

        public int localCount = 0;
        public int excludedCount = 0;
        public boolean excludingEnabled = false;
        public int localIssueCount = 0;

        public int nativeSoCount = 0;
        public final Set<String> nativeAbis = new LinkedHashSet<>();
        public int unaligned16KbCount = 0;
        public int nativeIssueCount = 0;
        public boolean missing64BitAbi = false;
        public boolean hasLocalBuiltInOverlap = false;

        public final List<Issue> issues = new ArrayList<>();
        public final List<String> localSummaryLines = new ArrayList<>();

        public int getWarningCount() {
            int count = 0;
            for (Issue i : issues) {
                if (i.severity == Issue.SEVERITY_WARN) count++;
            }
            return count;
        }

        public String getAbiSummary() {
            if (nativeAbis.isEmpty()) return "";
            StringBuilder sb = new StringBuilder();
            int idx = 0;
            for (String abi : nativeAbis) {
                if (idx > 0) sb.append(", ");
                sb.append(abi);
                idx++;
                if (idx >= 3 && nativeAbis.size() > 3) {
                    sb.append(" +").append(nativeAbis.size() - 3);
                    break;
                }
            }
            return sb.toString();
        }

        public String buildShareableReport() {
            StringBuilder sb = new StringBuilder();
            sb.append("KHStudio Library Health Report (Project ").append(scId).append(")\n");
            sb.append("========================================\n");
            sb.append("Core & Built-in : ").append(activeBuiltInCount).append(" / 5 ON\n");
            sb.append("Local Libraries : ").append(localCount).append("\n");
            sb.append("Native (.so)    : ").append(nativeSoCount);
            if (!nativeAbis.isEmpty()) {
                sb.append(" [").append(TextUtils.join(", ", nativeAbis)).append("]");
            }
            sb.append("\n");
            sb.append("Excluded Built-in: ").append(excludedCount)
                    .append(excludingEnabled ? " (ON)\n" : " (OFF)\n");
            sb.append("Warnings        : ").append(getWarningCount()).append("\n");

            if (!issues.isEmpty()) {
                sb.append("\n--- Findings ---\n");
                for (Issue i : issues) {
                    sb.append(i.severity == Issue.SEVERITY_WARN ? "[WARN] " : "[INFO] ")
                            .append(i.tag).append(" - ").append(i.title).append("\n")
                            .append("       ").append(i.detail).append("\n");
                }
            } else {
                sb.append("\nNo issues detected. 16 KB alignment & dependencies look clean.\n");
            }

            sb.append("\n--- Gradle Reference (sesuaikan versi sebelum sync) ---\n");
            if (compatOn) sb.append("// implementation \"androidx.appcompat:appcompat:<version>\"\n");
            if (material3On) sb.append("// implementation \"com.google.android.material:material:<version>\"\n");
            if (firebaseOn) sb.append("// implementation platform(\"com.google.firebase:firebase-bom:<version>\")\n");
            if (admobOn) sb.append("// implementation \"com.google.android.gms:play-services-ads:<version>\"\n");
            if (mapsOn) sb.append("// implementation \"com.google.android.gms:play-services-maps:<version>\"\n");
            for (String line : localSummaryLines) {
                sb.append("// Local: ").append(line).append("\n");
            }
            return sb.toString();
        }
    }

    public static void analyzeAsync(
            String scId,
            ProjectLibraryBean compatBean,
            ProjectLibraryBean firebaseBean,
            ProjectLibraryBean admobBean,
            ProjectLibraryBean mapsBean,
            Callback callback
    ) {
        EXECUTOR.execute(() -> {
            Report report = analyze(scId, compatBean, firebaseBean, admobBean, mapsBean);
            if (callback != null) {
                callback.onComplete(report);
            }
        });
    }

    public static Report analyze(
            String scId,
            ProjectLibraryBean compatBean,
            ProjectLibraryBean firebaseBean,
            ProjectLibraryBean admobBean,
            ProjectLibraryBean mapsBean
    ) {
        Report report = new Report();
        report.scId = scId != null ? scId : "";

        // 1. Core & Built-in flags
        report.compatOn = compatBean != null && ProjectLibraryBean.LIB_USE_Y.equals(compatBean.useYn);
        try {
            report.material3On = compatBean != null && new Material3LibraryManager(compatBean).isMaterial3Enabled();
        } catch (Throwable ignored) {
        }
        report.firebaseOn = firebaseBean != null && ProjectLibraryBean.LIB_USE_Y.equals(firebaseBean.useYn);
        report.admobOn = admobBean != null && ProjectLibraryBean.LIB_USE_Y.equals(admobBean.useYn);
        report.mapsOn = mapsBean != null && ProjectLibraryBean.LIB_USE_Y.equals(mapsBean.useYn);

        if (report.compatOn) report.activeBuiltInCount++;
        if (report.material3On) report.activeBuiltInCount++;
        if (report.firebaseOn) report.activeBuiltInCount++;
        if (report.admobOn) report.activeBuiltInCount++;
        if (report.mapsOn) report.activeBuiltInCount++;

        if (report.material3On && !report.compatOn) {
            report.issues.add(new Issue(
                    Issue.SEVERITY_WARN,
                    "DEPS",
                    "Material3 butuh AppCompat & Design",
                    "Material3 Manager aktif saat AppCompat masih OFF. Aktifkan AppCompat agar resource/theme Material3 tidak error saat build."
            ));
        }
        if (report.firebaseOn && !report.compatOn) {
            report.issues.add(new Issue(
                    Issue.SEVERITY_WARN,
                    "DEPS",
                    "Firebase butuh AppCompat & Design",
                    "Firebase aktif saat AppCompat masih OFF. Sebagian komponen Firebase memerlukan AppCompat."
            ));
        }

        if (TextUtils.isEmpty(scId)) {
            return report;
        }

        // 2. Exclude built-in status
        try {
            report.excludingEnabled = ExcludeBuiltInLibrariesActivity.isExcludingEnabled(scId);
            if (report.excludingEnabled) {
                List<?> excluded = ExcludeBuiltInLibrariesActivity.getExcludedLibraries(scId);
                report.excludedCount = excluded != null ? excluded.size() : 0;
            }
        } catch (Throwable ignored) {
        }

        // 3. Local libraries checks
        analyzeLocalLibraries(scId, report);

        // 4. Native libraries checks
        analyzeNativeLibraries(scId, report);

        return report;
    }

    private static void analyzeLocalLibraries(String scId, Report report) {
        ArrayList<HashMap<String, Object>> localLibs = null;
        try {
            localLibs = LocalLibrariesUtil.getLocalLibraries(scId);
        } catch (Throwable ignored) {
        }
        if (localLibs == null || localLibs.isEmpty()) return;

        report.localCount = localLibs.size();
        String localRootPath = FileUtil.getExternalStorageDir().concat("/.khstudio/libs/local_libs/");
        File localRoot = new File(localRootPath);

        Set<String> seenNames = new HashSet<>();
        Set<String> seenPkgs = new HashSet<>();

        for (HashMap<String, Object> map : localLibs) {
            if (map == null) continue;
            Object nameObj = map.get("name");
            String name = nameObj != null ? String.valueOf(nameObj).trim() : "";
            String pkg = extractPkg(map);

            if (!name.isEmpty()) {
                report.localSummaryLines.add(pkg.isEmpty() ? name : (name + " (" + pkg + ")"));
            }

            if (!name.isEmpty() && !seenNames.add(name.toLowerCase(Locale.ROOT))) {
                report.localIssueCount++;
                report.issues.add(new Issue(
                        Issue.SEVERITY_WARN,
                        "LOCAL",
                        "Duplikat local library: " + name,
                        "Nama library ini muncul lebih dari sekali di konfigurasi proyek."
                ));
            }
            if (!pkg.isEmpty() && !seenPkgs.add(pkg.toLowerCase(Locale.ROOT))) {
                report.localIssueCount++;
                report.issues.add(new Issue(
                        Issue.SEVERITY_WARN,
                        "LOCAL",
                        "Duplikat package: " + pkg,
                        "Dua local library memakai package yang sama (" + name + "). Risiko duplicate class / R.class conflict."
                ));
            }

            if (!name.isEmpty()) {
                File libDir = new File(localRoot, name);
                if (!libDir.exists()) {
                    report.localIssueCount++;
                    report.issues.add(new Issue(
                            Issue.SEVERITY_WARN,
                            "LOCAL",
                            "Folder library tidak ditemukan: " + name,
                            "Proyek masih mereferensikan library ini tapi foldernya tidak ada di /.khstudio/libs/local_libs/."
                    ));
                } else {
                    File jniDir = new File(libDir, "jni");
                    if (jniDir.isDirectory()) {
                        scanSoTree(jniDir, "", 0, "LocalLib:" + name, report, false);
                    }
                }
            }

            String matchedPrefix = matchBuiltInPrefix(pkg);
            if (matchedPrefix != null) {
                report.hasLocalBuiltInOverlap = true;
                if (!report.excludingEnabled) {
                    report.localIssueCount++;
                    report.issues.add(new Issue(
                            Issue.SEVERITY_WARN,
                            "CONFLICT",
                            "Potensi bentrok built-in: " + name,
                            "Package \"" + pkg + "\" beririsan dengan built-in (" + matchedPrefix
                                    + "). Jika build kena duplicate class, aktifkan Exclude built-in libraries."
                    ));
                } else {
                    report.issues.add(new Issue(
                            Issue.SEVERITY_INFO,
                            "LOCAL",
                            "Override built-in aktif: " + name,
                            "Package \"" + pkg + "\" beririsan dengan built-in (" + matchedPrefix
                                    + "), Exclude built-in sudah ON (" + report.excludedCount + " excluded)."
                    ));
                }
            }
        }
    }

    private static String extractPkg(HashMap<String, Object> map) {
        Object pkgObj = map.get("packageName");
        if (pkgObj != null) {
            String s = String.valueOf(pkgObj).trim();
            if (!s.isEmpty()) return s;
        }
        Object alt = map.get("package");
        if (alt != null) {
            String s = String.valueOf(alt).trim();
            if (!s.isEmpty()) return s;
        }
        return "";
    }

    private static String matchBuiltInPrefix(String pkg) {
        if (TextUtils.isEmpty(pkg)) return null;
        String lower = pkg.toLowerCase(Locale.ROOT);
        for (String prefix : BUILTIN_PKG_PREFIXES) {
            if (lower.equals(prefix) || lower.startsWith(prefix + ".")) {
                return prefix;
            }
        }
        return null;
    }

    private static void analyzeNativeLibraries(String scId, Report report) {
        String nativePath;
        try {
            nativePath = new FilePathUtil().getPathNativelibs(scId);
        } catch (Throwable ignored) {
            return;
        }
        if (TextUtils.isEmpty(nativePath)) return;

        File root = new File(nativePath);
        if (!root.exists() || !root.isDirectory()) return;

        scanSoTree(root, "", 0, "NATIVE", report, true);

        boolean hasArm32 = report.nativeAbis.contains("armeabi-v7a") || report.nativeAbis.contains("armeabi");
        boolean hasArm64 = report.nativeAbis.contains("arm64-v8a");
        boolean hasX86 = report.nativeAbis.contains("x86");
        boolean hasX86_64 = report.nativeAbis.contains("x86_64");

        if (hasArm32 && !hasArm64) {
            report.missing64BitAbi = true;
            report.nativeIssueCount++;
            report.issues.add(new Issue(
                    Issue.SEVERITY_WARN,
                    "64-BIT",
                    "Missing arm64-v8a library",
                    "Ditemukan .so 32-bit ARM tanpa pasangan arm64-v8a. Google Play mewajibkan dukungan 64-bit."
            ));
        }
        if (hasX86 && !hasX86_64) {
            report.missing64BitAbi = true;
            report.nativeIssueCount++;
            report.issues.add(new Issue(
                    Issue.SEVERITY_WARN,
                    "64-BIT",
                    "Missing x86_64 library",
                    "Ditemukan .so 32-bit x86 tanpa pasangan x86_64. Tambahkan x86_64 atau hapus x86 bila tidak dipakai."
            ));
        }
    }

    private static void scanSoTree(
            File dir,
            String topAbi,
            int depth,
            String sourceTag,
            Report report,
            boolean countAsProjectNative
    ) {
        if (depth > MAX_SCAN_DEPTH) return;
        File[] children = dir.listFiles();
        if (children == null) return;

        for (File child : children) {
            if (child == null) continue;
            if (child.isDirectory()) {
                String nextAbi = depth == 0 ? child.getName() : topAbi;
                scanSoTree(child, nextAbi, depth + 1, sourceTag, report, countAsProjectNative);
                continue;
            }
            String lowerName = child.getName().toLowerCase(Locale.ROOT);
            if (!lowerName.endsWith(".so")) continue;

            if (countAsProjectNative) {
                report.nativeSoCount++;
                if (isKnownAbi(topAbi)) {
                    report.nativeAbis.add(topAbi);
                } else {
                    report.nativeIssueCount++;
                    report.issues.add(new Issue(
                            Issue.SEVERITY_WARN,
                            "ABI",
                            "File .so di luar folder ABI: " + child.getName(),
                            "Letakkan di dalam arm64-v8a, armeabi-v7a, x86, atau x86_64."
                    ));
                }
            }

            SoInspectResult elf = inspectSoFile(child, topAbi);
            if (!elf.isElf) continue;

            if (elf.abiMismatch) {
                report.nativeIssueCount++;
                report.issues.add(new Issue(
                        Issue.SEVERITY_WARN,
                        sourceTag,
                        "Mismatch ABI: " + topAbi + "/" + child.getName(),
                        "File " + elf.getElfLabel() + " berada di dalam folder ABI " + topAbi + "."
                ));
                continue;
            }

            if (elf.needs16KbFix()) {
                report.unaligned16KbCount++;
                report.nativeIssueCount++;
                String label = topAbi.isEmpty() ? child.getName() : (topAbi + "/" + child.getName());
                report.issues.add(new Issue(
                        Issue.SEVERITY_WARN,
                        "16 KB",
                        "Belum 16 KB aligned: " + label,
                        "Terdeteksi " + elf.detail + " (" + sourceTag + "). Wajib 16 KB page size untuk update Google Play mulai 1 Feb 2027."
                ));
            }
        }
    }

    public static boolean isKnownAbi(String name) {
        return "arm64-v8a".equals(name)
                || "armeabi-v7a".equals(name)
                || "armeabi".equals(name)
                || "x86".equals(name)
                || "x86_64".equals(name);
    }

    public static boolean is64BitAbi(String name) {
        return "arm64-v8a".equals(name) || "x86_64".equals(name);
    }

    public static FolderInspectResult inspectAbiFolder(File folder, Set<String> populatedAbis) {
        FolderInspectResult res = new FolderInspectResult();
        if (folder == null || !folder.isDirectory()) return res;

        res.abiName = folder.getName();
        res.knownAbi = isKnownAbi(res.abiName);
        res.is64BitAbi = is64BitAbi(res.abiName);

        collectSoStats(folder, res.abiName, 0, res);

        if (res.soCount > 0 && populatedAbis != null) {
            if (("armeabi-v7a".equals(res.abiName) || "armeabi".equals(res.abiName))
                    && !populatedAbis.contains("arm64-v8a")) {
                res.missing64BitPair = true;
            } else if ("x86".equals(res.abiName) && !populatedAbis.contains("x86_64")) {
                res.missing64BitPair = true;
            }
        }
        return res;
    }

    private static void collectSoStats(File dir, String abiName, int depth, FolderInspectResult res) {
        if (depth > MAX_SCAN_DEPTH) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child == null) continue;
            if (child.isDirectory()) {
                collectSoStats(child, abiName, depth + 1, res);
                continue;
            }
            res.totalBytes += child.length();
            if (child.getName().toLowerCase(Locale.ROOT).endsWith(".so")) {
                res.soCount++;
                SoInspectResult elf = inspectSoFile(child, abiName);
                if (elf.isElf) {
                    if (elf.abiMismatch) {
                        res.mismatchCount++;
                    } else if (elf.needs16KbFix()) {
                        res.unaligned16KbCount++;
                    }
                }
            } else {
                res.otherFileCount++;
            }
        }
    }

    public static SoInspectResult inspectSoFile(File file, String abiFolder) {
        SoInspectResult out = new SoInspectResult();
        out.abiFolder = abiFolder != null ? abiFolder : "";
        if (file == null || !file.isFile()) return out;
        out.sizeBytes = file.length();

        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            long fileLen = raf.length();
            if (fileLen < 52L) {
                out.detail = "Ukuran file terlalu kecil untuk header ELF";
                return out;
            }

            byte[] eIdent = new byte[16];
            raf.readFully(eIdent);
            if (eIdent[0] != 0x7F || eIdent[1] != 'E' || eIdent[2] != 'L' || eIdent[3] != 'F') {
                out.detail = "Bukan file ELF valid";
                return out;
            }
            int elfClass = eIdent[4] & 0xFF; // 1 = ELF32, 2 = ELF64
            int elfData = eIdent[5] & 0xFF;  // 1 = LE, 2 = BE
            if ((elfClass != 1 && elfClass != 2) || (elfData != 1 && elfData != 2)) {
                out.detail = "Header ELF tidak dikenali";
                return out;
            }
            out.isElf = true;
            out.is64Bit = (elfClass == 2);
            boolean le = (elfData == 1);

            int eMachine = readU16(raf, 18L, le);
            out.machineArch = mapMachineArch(eMachine);
            out.abiMismatch = checkAbiMismatch(out.abiFolder, out.is64Bit, out.machineArch);

            long ePhoff;
            int ePhentsize;
            int ePhnum;
            int minEntSize;
            if (elfClass == 2) {
                if (fileLen < 64L) return out;
                ePhoff = readU64(raf, 32L, le);
                ePhentsize = readU16(raf, 54L, le);
                ePhnum = readU16(raf, 56L, le);
                minEntSize = 56;
            } else {
                ePhoff = readU32(raf, 28L, le);
                ePhentsize = readU16(raf, 42L, le);
                ePhnum = readU16(raf, 44L, le);
                minEntSize = 32;
            }

            if (ePhoff <= 0L || ePhentsize < minEntSize || ePhnum <= 0 || ePhnum == 0xFFFF) {
                out.detail = "Tidak ada program header PT_LOAD";
                return out;
            }

            long minAlign = Long.MAX_VALUE;
            boolean sawLoad = false;
            String firstIssue = "";
            int maxHeaders = Math.min(ePhnum, 512);
            for (int i = 0; i < maxHeaders; i++) {
                long off = ePhoff + (long) i * ePhentsize;
                if (off < 0L || off + minEntSize > fileLen) break;

                long pType = readU32(raf, off, le);
                if (pType != 1L) continue; // PT_LOAD
                sawLoad = true;

                long pOffset;
                long pVaddr;
                long pAlign;
                if (elfClass == 2) {
                    pOffset = readU64(raf, off + 8L, le);
                    pVaddr = readU64(raf, off + 16L, le);
                    pAlign = readU64(raf, off + 48L, le);
                } else {
                    pOffset = readU32(raf, off + 4L, le);
                    pVaddr = readU32(raf, off + 8L, le);
                    pAlign = readU32(raf, off + 28L, le);
                }

                if (pAlign < minAlign) {
                    minAlign = pAlign;
                }

                boolean badAlign = pAlign < PAGE_16K
                        || (pAlign & PAGE_16K_MASK) != 0L
                        || (pAlign & (pAlign - 1L)) != 0L;
                if (badAlign && out.aligned16Kb) {
                    out.aligned16Kb = false;
                    firstIssue = "PT_LOAD align " + formatAlign(pAlign);
                } else if ((pOffset & PAGE_16K_MASK) != (pVaddr & PAGE_16K_MASK) && out.aligned16Kb) {
                    out.aligned16Kb = false;
                    firstIssue = "p_offset/p_vaddr tidak kongruen mod 16 KB";
                }
            }

            if (sawLoad) {
                out.minAlign = minAlign;
                out.detail = out.aligned16Kb
                        ? ("PT_LOAD align " + formatAlign(minAlign))
                        : firstIssue;
            } else {
                out.minAlign = 0L;
                out.detail = "Tidak ada segment PT_LOAD";
            }
        } catch (Throwable e) {
            out.detail = "Gagal membaca ELF";
        }
        return out;
    }

    private static String mapMachineArch(int eMachine) {
        switch (eMachine) {
            case 3:
                return "x86";
            case 40:
                return "ARM32";
            case 62:
                return "x86_64";
            case 183:
                return "ARM64";
            default:
                return "";
        }
    }

    private static boolean checkAbiMismatch(String abiFolder, boolean is64Bit, String machineArch) {
        if (TextUtils.isEmpty(abiFolder) || !isKnownAbi(abiFolder)) return false;
        if ("arm64-v8a".equals(abiFolder)) {
            return !is64Bit || (!machineArch.isEmpty() && !"ARM64".equals(machineArch));
        }
        if ("x86_64".equals(abiFolder)) {
            return !is64Bit || (!machineArch.isEmpty() && !"x86_64".equals(machineArch));
        }
        if ("armeabi-v7a".equals(abiFolder) || "armeabi".equals(abiFolder)) {
            return is64Bit || (!machineArch.isEmpty() && !"ARM32".equals(machineArch));
        }
        if ("x86".equals(abiFolder)) {
            return is64Bit || (!machineArch.isEmpty() && !"x86".equals(machineArch));
        }
        return false;
    }

    public static String formatAlign(long align) {
        if (align <= 0L) return "0";
        if (align == 4096L) return "4 KB (0x1000)";
        if (align == 8192L) return "8 KB (0x2000)";
        if (align == 16384L) return "16 KB (0x4000)";
        if (align == 65536L) return "64 KB (0x10000)";
        if (align < 1024L) return align + " B";
        if ((align % 1024L) == 0L) return (align / 1024L) + " KB (0x" + Long.toHexString(align) + ")";
        return "0x" + Long.toHexString(align);
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        return String.format(Locale.US, "%.2f MB", mb);
    }

    private static int readU16(RandomAccessFile raf, long offset, boolean le) throws Exception {
        byte[] b = new byte[2];
        raf.seek(offset);
        raf.readFully(b);
        return le
                ? ((b[0] & 0xFF) | ((b[1] & 0xFF) << 8))
                : (((b[0] & 0xFF) << 8) | (b[1] & 0xFF));
    }

    private static long readU32(RandomAccessFile raf, long offset, boolean le) throws Exception {
        byte[] b = new byte[4];
        raf.seek(offset);
        raf.readFully(b);
        return le
                ? ((b[0] & 0xFFL) | ((b[1] & 0xFFL) << 8) | ((b[2] & 0xFFL) << 16) | ((b[3] & 0xFFL) << 24))
                : ((b[3] & 0xFFL) | ((b[2] & 0xFFL) << 8) | ((b[1] & 0xFFL) << 16) | ((b[0] & 0xFFL) << 24));
    }

    private static long readU64(RandomAccessFile raf, long offset, boolean le) throws Exception {
        byte[] b = new byte[8];
        raf.seek(offset);
        raf.readFully(b);
        long val = 0L;
        if (le) {
            for (int i = 0; i < 8; i++) {
                val |= (b[i] & 0xFFL) << (i * 8);
            }
        } else {
            for (int i = 0; i < 8; i++) {
                val = (val << 8) | (b[i] & 0xFFL);
            }
        }
        return val;
    }
}
