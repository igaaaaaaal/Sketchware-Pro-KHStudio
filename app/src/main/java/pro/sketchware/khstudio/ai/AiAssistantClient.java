package pro.sketchware.khstudio.ai;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AiAssistantClient {

    public interface Callback {
        void onSuccess(String content);
        void onError(String message);
    }

    private final AiTokenManager tokenManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public AiAssistantClient(AiTokenManager tokenManager) {
        this.tokenManager = tokenManager;
    }

    public void testConnection(Callback callback) {
        chatCompletion(
                "You are a concise diagnostic assistant.",
                "Reply with OK",
                callback
        );
    }

    public void chatCompletion(String systemPrompt, String userPrompt, Callback callback) {
        final String baseUrl = tokenManager.getBaseUrl();
        final String model = tokenManager.getModel();
        final String apiKey = tokenManager.getApiKey();

        if (apiKey == null || apiKey.trim().isEmpty()) {
            postError(callback, "API Key belum diisi.");
            return;
        }

        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                String endpoint = baseUrl.endsWith("/chat/completions")
                        ? baseUrl
                        : baseUrl + "/chat/completions";

                URL url = new URL(endpoint);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(45000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setRequestProperty("Authorization", "Bearer " + apiKey.trim());

                JSONArray messages = new JSONArray();
                if (systemPrompt != null && !systemPrompt.trim().isEmpty()) {
                    messages.put(new JSONObject()
                            .put("role", "system")
                            .put("content", systemPrompt.trim()));
                }
                messages.put(new JSONObject()
                        .put("role", "user")
                        .put("content", userPrompt == null ? "" : userPrompt));

                JSONObject payload = new JSONObject()
                        .put("model", model)
                        .put("messages", messages)
                        .put("temperature", 0.2);

                byte[] bodyBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bodyBytes);
                    os.flush();
                }

                int code = conn.getResponseCode();
                InputStream stream = (code >= 200 && code < 300)
                        ? conn.getInputStream()
                        : conn.getErrorStream();
                String rawResponse = readStream(stream);

                if (code < 200 || code >= 300) {
                    postError(callback, "HTTP " + code + ": " + extractErrorMessage(rawResponse));
                    return;
                }

                JSONObject json = new JSONObject(rawResponse);
                JSONArray choices = json.optJSONArray("choices");
                if (choices == null || choices.length() == 0) {
                    postError(callback, "Respons kosong dari model.");
                    return;
                }

                JSONObject first = choices.getJSONObject(0);
                JSONObject message = first.optJSONObject("message");
                String content = message != null
                        ? message.optString("content", "")
                        : first.optString("text", "");

                postSuccess(callback, content.trim());
            } catch (Exception e) {
                postError(callback, e.getMessage() != null ? e.getMessage() : "Gagal terhubung ke AI.");
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    private String readStream(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    private String extractErrorMessage(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "Unknown error";
        }
        try {
            JSONObject obj = new JSONObject(raw);
            JSONObject err = obj.optJSONObject("error");
            if (err != null) {
                return err.optString("message", raw);
            }
        } catch (Exception ignored) {
        }
        return raw.length() > 240 ? raw.substring(0, 240) + "..." : raw;
    }

    private void postSuccess(Callback callback, String content) {
        if (callback == null) return;
        mainHandler.post(() -> callback.onSuccess(content));
    }

    private void postError(Callback callback, String message) {
        if (callback == null) return;
        mainHandler.post(() -> callback.onError(message));
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
