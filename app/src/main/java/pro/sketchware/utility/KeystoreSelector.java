package pro.sketchware.utility;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import a.a.a.wq;

public final class KeystoreSelector {

    private static final String SELECTED_MARKER = ".selected_keystore";

    private KeystoreSelector() {
    }

    public static File getKeystoreDir() {
        return new File(wq.j()).getParentFile();
    }

    public static List<File> listKeystores() {
        List<File> result = new ArrayList<>();
        File dir = getKeystoreDir();
        if (dir == null || !dir.exists()) return result;

        File[] files = dir.listFiles();
        if (files == null) return result;

        for (File f : files) {
            if (!f.isFile() || f.length() == 0) continue;
            String name = f.getName().toLowerCase(Locale.ROOT);
            if (name.endsWith(".p12") || name.endsWith(".pfx")
                    || name.endsWith(".bks") || name.endsWith(".jks")) {
                result.add(f);
            }
        }
        result.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    public static void setSelectedKeystorePath(String path) {
        if (path == null || path.trim().isEmpty()) return;
        File dir = getKeystoreDir();
        if (dir == null) return;
        if (!dir.exists() && !dir.mkdirs()) return;
        try {
            File marker = new File(dir, SELECTED_MARKER);
            Files.write(marker.toPath(), path.trim().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    public static String resolveActiveKeystorePath() {
        File dir = getKeystoreDir();
        if (dir != null && dir.exists()) {
            File marker = new File(dir, SELECTED_MARKER);
            if (marker.exists()) {
                try {
                    String saved = new String(Files.readAllBytes(marker.toPath()), StandardCharsets.UTF_8).trim();
                    File savedFile = new File(saved);
                    if (savedFile.exists() && savedFile.length() > 0) {
                        return savedFile.getAbsolutePath();
                    }
                } catch (Exception ignored) {
                }
            }
        }

        File defaultFile = new File(wq.j());
        if (defaultFile.exists() && defaultFile.length() > 0) {
            return defaultFile.getAbsolutePath();
        }

        List<File> available = listKeystores();
        if (!available.isEmpty()) {
            return available.get(0).getAbsolutePath();
        }
        return wq.j();
    }
}
