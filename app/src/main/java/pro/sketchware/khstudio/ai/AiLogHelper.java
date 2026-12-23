package pro.sketchware.khstudio.ai;

import android.content.Context;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;

public class AiLogHelper {

    private static final int MAX_CHARS = 3500;

    public static String extractErrorSummary(String rawLog) {
        if (TextUtils.isEmpty(rawLog)) {
            return "";
        }
        String[] lines = rawLog.split("\\r?\\n");
        List<String> matched = new ArrayList<>();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String lower = line.toLowerCase();
            if (lower.contains("error:") || lower.contains("exception") || lower.contains("failed") || lower.contains("cannot find symbol")) {
                int start = Math.max(0, i - 1);
                int end = Math.min(lines.length - 1, i + 2);
                for (int j = start; j <= end; j++) {
                    String candidate = lines[j].trim();
                    if (!candidate.isEmpty() && !matched.contains(candidate)) {
                        matched.add(candidate);
                    }
                }
            }
        }

        String result = matched.isEmpty()
                ? rawLog.trim()
                : TextUtils.join("\n", matched);

        if (result.length() > MAX_CHARS) {
            result = result.substring(result.length() - MAX_CHARS);
        }
        return "Analisis error compile Android/Sketchware berikut dan beri langkah perbaikan singkat:\n\n" + result;
    }

    public static void openExplainError(Context context, String rawLog) {
        AiQuickAssistDialog.show(context, extractErrorSummary(rawLog));
    }
}
