package pro.sketchware.khstudio.ide;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

public class KhStudioRecentFilesManager {

    private static final String PREFS_NAME = "khstudio_recent_files";
    private static final int MAX_ITEMS = 15;

    public static void record(Context context, String projectId, String filePath) {
        if (context == null || TextUtils.isEmpty(filePath)) {
            return;
        }
        String key = "recent_" + (TextUtils.isEmpty(projectId) ? "global" : projectId);
        List<String> items = getRecent(context, projectId);
        items.remove(filePath);
        items.add(0, filePath);
        while (items.size() > MAX_ITEMS) {
            items.remove(items.size() - 1);
        }
        JSONArray arr = new JSONArray(items);
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(key, arr.toString()).apply();
    }

    public static List<String> getRecent(Context context, String projectId) {
        List<String> out = new ArrayList<>();
        if (context == null) {
            return out;
        }
        String key = "recent_" + (TextUtils.isEmpty(projectId) ? "global" : projectId);
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String raw = prefs.getString(key, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String val = arr.optString(i, "");
                if (!TextUtils.isEmpty(val) && !out.contains(val)) {
                    out.add(val);
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }
}
