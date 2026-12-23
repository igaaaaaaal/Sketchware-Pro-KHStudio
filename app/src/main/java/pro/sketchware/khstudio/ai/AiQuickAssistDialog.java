package pro.sketchware.khstudio.ai;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class AiQuickAssistDialog {

    public static void show(Context context, String initialPrompt) {
        AiTokenManager tokenManager = new AiTokenManager(context);
        AiAssistantClient client = new AiAssistantClient(tokenManager);

        int pad = (int) (16 * context.getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF12161F);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText("KHStudio AI Assist");
        title.setTextColor(0xFFF3F6FA);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView meta = new TextView(context);
        meta.setText("Model: " + tokenManager.getModel());
        meta.setTextColor(0xFF8FA0B5);
        meta.setTextSize(12f);
        meta.setPadding(0, pad / 4, 0, pad / 2);
        root.addView(meta);

        EditText etPrompt = new EditText(context);
        etPrompt.setHint("Tempel error compile, tanya Java/XML, atau minta refactor...");
        etPrompt.setTextColor(0xFFE6EDF7);
        etPrompt.setHintTextColor(0xFF6C7C93);
        etPrompt.setBackgroundColor(0xFF1B2230);
        etPrompt.setPadding(pad / 2, pad / 2, pad / 2, pad / 2);
        etPrompt.setMinLines(3);
        etPrompt.setMaxLines(6);
        if (!TextUtils.isEmpty(initialPrompt)) {
            etPrompt.setText(initialPrompt);
        }
        root.addView(etPrompt);

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, pad / 2, 0, pad / 2);

        Button btnSend = new Button(context);
        btnSend.setText("Ask AI");
        btnSend.setAllCaps(false);
        btnSend.setBackgroundColor(0xFF2563EB);
        btnSend.setTextColor(0xFFFFFFFF);
        actions.addView(btnSend, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnSettings = new Button(context);
        btnSettings.setText("BYOK");
        btnSettings.setAllCaps(false);
        btnSettings.setBackgroundColor(0xFF2A3241);
        btnSettings.setTextColor(0xFFE2E8F0);
        LinearLayout.LayoutParams cfgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cfgLp.setMarginStart(pad / 2);
        actions.addView(btnSettings, cfgLp);

        root.addView(actions);

        ScrollView outputScroll = new ScrollView(context);
        outputScroll.setBackgroundColor(0xFF0D1117);
        outputScroll.setPadding(pad / 2, pad / 2, pad / 2, pad / 2);

        TextView tvOutput = new TextView(context);
        tvOutput.setTextColor(0xFFCBD5E1);
        tvOutput.setTextSize(13f);
        tvOutput.setTypeface(Typeface.MONOSPACE);
        tvOutput.setText(tokenManager.hasApiKey()
                ? "Siap. Tekan Ask AI untuk menganalisis."
                : "Token BYOK belum ada. Tekan BYOK untuk mengatur API Key.");
        outputScroll.addView(tvOutput);

        LinearLayout.LayoutParams outLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (220 * context.getResources().getDisplayMetrics().density));
        root.addView(outputScroll, outLp);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(root)
                .setPositiveButton("Copy Reply", null)
                .setNegativeButton("Close", (d, w) -> client.shutdown())
                .create();

        btnSettings.setOnClickListener(v -> {
            AiSettingsDialog.show(context);
            meta.setText("Model: " + tokenManager.getModel());
        });

        btnSend.setOnClickListener(v -> {
            String prompt = etPrompt.getText().toString().trim();
            if (TextUtils.isEmpty(prompt)) {
                tvOutput.setText("Prompt masih kosong.");
                return;
            }
            btnSend.setEnabled(false);
            tvOutput.setText("Memproses...");
            client.chatCompletion(
                    "You are KHStudio AI Assist for Android Java, XML layouts, and Gradle/AAPT2 errors. Be concise and actionable.",
                    prompt,
                    new AiAssistantClient.Callback() {
                        @Override
                        public void onSuccess(String content) {
                            btnSend.setEnabled(true);
                            tvOutput.setText(content);
                        }

                        @Override
                        public void onError(String message) {
                            btnSend.setEnabled(true);
                            tvOutput.setText("Error: " + message);
                        }
                    }
            );
        });

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String reply = tvOutput.getText().toString();
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("KHStudio AI Reply", reply));
                Toast.makeText(context, "Jawaban disalin", Toast.LENGTH_SHORT).show();
            }
        }));

        dialog.setOnDismissListener(d -> client.shutdown());
        dialog.show();
    }
}
