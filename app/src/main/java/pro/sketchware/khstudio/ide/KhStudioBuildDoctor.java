package pro.sketchware.khstudio.ide;

import android.text.TextUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class KhStudioBuildDoctor {

    public static List<String> validate(String customAndroidJar, String classpath, String dexer, String javaVersion) {
        List<String> warnings = new ArrayList<>();

        if (!TextUtils.isEmpty(customAndroidJar)) {
            File jar = new File(customAndroidJar.trim());
            if (!jar.exists() || !jar.isFile()) {
                warnings.add("Custom android.jar tidak ditemukan: " + customAndroidJar.trim());
            }
        }

        if (!TextUtils.isEmpty(classpath)) {
            String[] entries = classpath.split(":");
            for (String entry : entries) {
                String p = entry.trim();
                if (p.isEmpty()) continue;
                File f = new File(p);
                if (!f.exists()) {
                    warnings.add("Classpath tidak ada: " + p);
                }
            }
        }

        boolean isDx = "dx".equalsIgnoreCase(dexer) || "Dx".equals(dexer);
        if (isDx && ("17".equals(javaVersion) || "11".equals(javaVersion) || "10".equals(javaVersion) || "1.9".equals(javaVersion))) {
            warnings.add("Dexer Dx tidak disarankan untuk Java " + javaVersion + " — gunakan D8.");
        }

        return warnings;
    }

    public static String formatWarnings(List<String> warnings) {
        if (warnings == null || warnings.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < warnings.size(); i++) {
            sb.append("• ").append(warnings.get(i));
            if (i < warnings.size() - 1) sb.append("\n");
        }
        return sb.toString();
    }
}
