package pro.sketchware.khstudio.ide;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONObject;

public class KhStudioBuildProfileManager {

    private static final String PREFS_NAME = "khstudio_build_profiles";

    public static void saveProfile(
            Context context,
            String projectId,
            String profileName,
            String dexer,
            String javaVersion,
            boolean hideWarnings,
            boolean skipHttpLegacy,
            boolean enableLogcatReader
    ) {
        if (context == null) return;
        String key = "profile_" + (TextUtils.isEmpty(projectId) ? "global" : projectId);
        JSONObject obj = new JSONObject();
        try {
            obj.put("name", TextUtils.isEmpty(profileName) ? "Custom" : profileName);
            obj.put("dexer", dexer);
            obj.put("javaVersion", javaVersion);
            obj.put("hideWarnings", hideWarnings);
            obj.put("skipHttpLegacy", skipHttpLegacy);
            obj.put("enableLogcatReader", enableLogcatReader);
            obj.put("updatedAt", System.currentTimeMillis());
        } catch (Exception ignored) {
        }
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(key, obj.toString()).apply();
    }

    public static JSONObject loadProfile(Context context, String projectId) {
        if (context == null) return new JSONObject();
        String key = "profile_" + (TextUtils.isEmpty(projectId) ? "global" : projectId);
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String raw = prefs.getString(key, "{}");
        try {
            return new JSONObject(raw);
        } catch (Exception ignored) {
            return new JSONObject();
        }
    }
}
