package pro.sketchware.khstudio.ai;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

public class AiTokenManager {

    private static final String PREF_FILE = "khstudio_ai_byok_prefs";
    private static final String KEY_BASE_URL = "ai_base_url";
    private static final String KEY_MODEL = "ai_model";
    private static final String KEY_API_KEY = "ai_api_key";

    private static final String DEFAULT_BASE_URL = "https://api.openai.com/v1";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";

    private final SharedPreferences prefs;

    public AiTokenManager(Context context) {
        Context appCtx = context.getApplicationContext();
        prefs = appCtx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
    }

    public void saveConfig(String baseUrl, String model, String apiKey) {
        String cleanUrl = TextUtils.isEmpty(baseUrl) ? DEFAULT_BASE_URL : baseUrl.trim();
        while (cleanUrl.endsWith("/")) {
            cleanUrl = cleanUrl.substring(0, cleanUrl.length() - 1);
        }
        String cleanModel = TextUtils.isEmpty(model) ? DEFAULT_MODEL : model.trim();

        SharedPreferences.Editor editor = prefs.edit()
                .putString(KEY_BASE_URL, cleanUrl)
                .putString(KEY_MODEL, cleanModel);

        if (apiKey != null) {
            String trimmedKey = apiKey.trim();
            if (TextUtils.isEmpty(trimmedKey)) {
                editor.remove(KEY_API_KEY);
            } else {
                editor.putString(KEY_API_KEY, trimmedKey);
            }
        }
        editor.apply();
    }

    public String getBaseUrl() {
        return prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL);
    }

    public String getModel() {
        return prefs.getString(KEY_MODEL, DEFAULT_MODEL);
    }

    public String getApiKey() {
        return prefs.getString(KEY_API_KEY, "");
    }

    public boolean hasApiKey() {
        return !TextUtils.isEmpty(getApiKey());
    }

    public void clearToken() {
        prefs.edit().remove(KEY_API_KEY).apply();
    }
}
