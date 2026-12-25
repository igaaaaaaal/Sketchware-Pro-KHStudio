package pro.sketchware.khstudio.ai;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class AiSettingsDialog {

    private static final String[][] PROVIDERS = {
            {"OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"},
            {"OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini"},
            {"Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash"},
            {"Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"},
            {"Custom", "", ""}
    };

    public static void show(Context context) {
        show(context, null);
    }

    public static void show(Context context, Runnable onConfigChanged) {
        AiTokenManager tokenManager = new AiTokenManager(context);
        AiAssistantClient client = new AiAssistantClient(tokenManager);

        float d = context.getResources().getDisplayMetrics().density;
        int pad = (int) (16 * d);
        int sm = (int) (8 * d);
        int xs = (int) (4 * d);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(roundRect(0xFF0F141D, 16 * d, 0xFF232C3D, 1 * d));
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText("AI Provider & BYOK");
        title.setTextColor(0xFFF3F6FA);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Pilih preset OpenAI-compatible atau isi URL custom");
        subtitle.setTextColor(0xFF8FA0B5);
        subtitle.setTextSize(12f);
        subtitle.setPadding(0, xs, 0, sm);
        root.addView(subtitle);

        // Provider preset chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(context);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(context);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chipRow);

        LinearLayout.LayoutParams chipScrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipScrollLp.bottomMargin = sm;
        root.addView(chipScroll, chipScrollLp);

        // Inputs
        EditText etBaseUrl = createField(context, "Base URL (cth: https://api.openai.com/v1)", d, sm, xs);
        etBaseUrl.setText(tokenManager.getBaseUrl());
        root.addView(createLabel(context, "Base URL", xs));
        root.addView(etBaseUrl);

        EditText etModel = createField(context, "Model (cth: gpt-4o-mini)", d, sm, xs);
        etModel.setText(tokenManager.getModel());
        root.addView(createLabel(context, "Model", sm));
        root.addView(etModel);

        EditText etApiKey = createField(context, "API Key (sk-... / AIza... / gsk_...)", d, sm, xs);
        etApiKey.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etApiKey.setText(tokenManager.getApiKey());
        root.addView(createLabel(context, "API Key", sm));
        root.addView(etApiKey);

        // Bind preset chips
        for (String[] p : PROVIDERS) {
            TextView chip = new TextView(context);
            chip.setText(p[0]);
            chip.setTextColor(0xFFD5E3F7);
            chip.setTextSize(12f);
            chip.setBackground(roundRect(0xFF1E293B, 18 * d, 0xFF334155, 1 * d));
            chip.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMarginEnd(sm);
            chip.setOnClickListener(v -> {
                if (!TextUtils.isEmpty(p[1])) {
                    etBaseUrl.setText(p[1]);
                } else {
                    etBaseUrl.requestFocus();
                }
                if (!TextUtils.isEmpty(p[2])) {
                    etModel.setText(p[2]);
                }
            });
            chipRow.addView(chip, clp);
        }

        // Action row: Test + Clear
        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, sm + xs, 0, sm);

        Button btnTest = new Button(context);
        btnTest.setText("Test Connection");
        btnTest.setAllCaps(false);
        btnTest.setTypeface(Typeface.DEFAULT_BOLD);
        btnTest.setBackground(roundRect(0xFF2563EB, 12 * d, 0xFF3B82F6, 1 * d));
        btnTest.setTextColor(0xFFFFFFFF);
        actions.addView(btnTest, new LinearLayout.LayoutParams(0, (int) (40 * d), 1f));

        Button btnClear = new Button(context);
        btnClear.setText("Clear Key");
        btnClear.setAllCaps(false);
        btnClear.setBackground(roundRect(0xFF2B1C1E, 12 * d, 0xFF5C2B30, 1 * d));
        btnClear.setTextColor(0xFFFCA5A5);
        LinearLayout.LayoutParams clrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, (int) (40 * d));
        clrLp.setMarginStart(sm);
        actions.addView(btnClear, clrLp);

        root.addView(actions);

        TextView tvStatus = new TextView(context);
        tvStatus.setTextSize(12f);
        tvStatus.setPadding(xs, xs, xs, 0);
        if (tokenManager.hasApiKey()) {
            tvStatus.setText("Status: Token tersimpan");
            tvStatus.setTextColor(0xFF86EFAC);
        } else {
            tvStatus.setText("Status: Belum ada token");
            tvStatus.setTextColor(0xFFFCD34D);
        }
        root.addView(tvStatus);

        int saveStringId = context.getResources().getIdentifier(
                "common_message_complete_save", "string", context.getPackageName());
        String saveLabel = saveStringId != 0 ? context.getString(saveStringId) : "Save";

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(root)
                .setPositiveButton(saveLabel, null)
                .setNegativeButton(android.R.string.cancel, (dInterface, w) -> client.shutdown())
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.setOnShowListener(dInterface -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                tokenManager.saveConfig(
                        etBaseUrl.getText().toString(),
                        etModel.getText().toString(),
                        etApiKey.getText().toString()
                );
                if (onConfigChanged != null) {
                    onConfigChanged.run();
                }
                Toast.makeText(context, saveLabel, Toast.LENGTH_SHORT).show();
                client.shutdown();
                dialog.dismiss();
            });
        });

        btnClear.setOnClickListener(v -> {
            tokenManager.clearToken();
            etApiKey.setText("");
            tvStatus.setText("Status: Token dihapus");
            tvStatus.setTextColor(0xFFFCA5A5);
            if (onConfigChanged != null) {
                onConfigChanged.run();
            }
        });

        btnTest.setOnClickListener(v -> {
            String key = etApiKey.getText().toString().trim();
            if (TextUtils.isEmpty(key)) {
                tvStatus.setText("Masukkan API Key dulu sebelum test.");
                tvStatus.setTextColor(0xFFFCA5A5);
                return;
            }
            tokenManager.saveConfig(
                    etBaseUrl.getText().toString(),
                    etModel.getText().toString(),
                    key
            );
            if (onConfigChanged != null) {
                onConfigChanged.run();
            }
            btnTest.setEnabled(false);
            tvStatus.setText("Testing connection...");
            tvStatus.setTextColor(0xFF93C5FD);

            client.testConnection(new AiAssistantClient.Callback() {
                @Override
                public void onSuccess(String content) {
                    btnTest.setEnabled(true);
                    tvStatus.setText("Connected: " + content);
                    tvStatus.setTextColor(0xFF86EFAC);
                }

                @Override
                public void onError(String message) {
                    btnTest.setEnabled(true);
                    tvStatus.setText("Gagal: " + message);
                    tvStatus.setTextColor(0xFFFCA5A5);
                }
            });
        });

        dialog.setOnDismissListener(dInterface -> client.shutdown());
        dialog.show();
    }

    private static TextView createLabel(Context context, String text, int topPad) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextColor(0xFF9FB0C7);
        tv.setTextSize(11.5f);
        tv.setPadding(0, topPad, 0, topPad / 2);
        return tv;
    }

    private static EditText createField(Context context, String hint, float d, int sm, int xs) {
        EditText et = new EditText(context);
        et.setHint(hint);
        et.setSingleLine(true);
        et.setTextColor(0xFFE6EDF7);
        et.setHintTextColor(0xFF5A687D);
        et.setTextSize(13f);
        et.setBackground(roundRect(0xFF18202C, 10 * d, 0xFF2A3548, 1 * d));
        et.setPadding(sm + xs, sm, sm + xs, sm);
        return et;
    }

    private static GradientDrawable roundRect(int fillColor, float radiusPx, int strokeColor, float strokeWidthPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0) {
            gd.setStroke((int) strokeWidthPx, strokeColor);
        }
        return gd;
    }
}
