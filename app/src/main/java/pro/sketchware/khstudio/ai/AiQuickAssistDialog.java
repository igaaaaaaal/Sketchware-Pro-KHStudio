package pro.sketchware.khstudio.ai;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class AiQuickAssistDialog {

    public interface OnInsertListener {
        void onInsert(String code);
    }

    public static void show(Context context, String initialPrompt) {
        show(context, initialPrompt, null);
    }

    public static void show(Context context, String initialPrompt, OnInsertListener insertListener) {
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

        // Header row: title + status badge
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(context);
        title.setText("KHStudio AI Assist");
        title.setTextColor(0xFFF3F6FA);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new TextView(context);
        badge.setTextSize(11f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (4 * d));
        header.addView(badge);
        root.addView(header);

        TextView meta = new TextView(context);
        meta.setText("Model: " + tokenManager.getModel());
        meta.setTextColor(0xFF8FA0B5);
        meta.setTextSize(12f);
        meta.setPadding(0, xs, 0, sm);
        root.addView(meta);

        Runnable refreshStatus = () -> {
            meta.setText("Model: " + tokenManager.getModel());
            if (tokenManager.hasApiKey()) {
                badge.setText("BYOK Ready");
                badge.setTextColor(0xFF6EE7B7);
                badge.setBackground(roundRect(0xFF0D2B22, 20 * d, 0xFF1F5C49, 1 * d));
            } else {
                badge.setText("No Key");
                badge.setTextColor(0xFFFCD34D);
                badge.setBackground(roundRect(0xFF2E2411, 20 * d, 0xFF6B4F1D, 1 * d));
            }
        };
        refreshStatus.run();

        // Instruction input
        EditText etInstruction = new EditText(context);
        etInstruction.setHint("Mau dibantu apa? (cth: perbaiki error ini)");
        etInstruction.setTextColor(0xFFE6EDF7);
        etInstruction.setHintTextColor(0xFF6C7C93);
        etInstruction.setTextSize(13.5f);
        etInstruction.setBackground(roundRect(0xFF18202C, 12 * d, 0xFF2A3548, 1 * d));
        etInstruction.setPadding(sm + xs, sm + xs, sm + xs, sm + xs);
        etInstruction.setMinLines(2);
        etInstruction.setMaxLines(4);
        root.addView(etInstruction);

        // Quick action chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(context);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams chipScrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipScrollLp.topMargin = sm;
        chipScrollLp.bottomMargin = sm;

        LinearLayout chipRow = new LinearLayout(context);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] presets = {
                {"Fix Error", "Temukan bug atau potensi error compile/runtime pada kode ini dan berikan perbaikannya secara singkat."},
                {"Explain", "Jelaskan alur dan fungsi kode ini dengan bahasa yang ringkas."},
                {"Optimize", "Optimalkan kode ini agar lebih rapi, aman dari null/leak, dan mudah dirawat."},
                {"Try-Catch", "Tambahkan penanganan error (try-catch / null check) yang tepat pada kode ini."},
                {"Comment", "Tambahkan komentar singkat yang jelas pada bagian penting kode ini."}
        };
        for (String[] preset : presets) {
            TextView chip = new TextView(context);
            chip.setText(preset[0]);
            chip.setTextColor(0xFFD5E3F7);
            chip.setTextSize(12f);
            chip.setBackground(roundRect(0xFF1E293B, 18 * d, 0xFF334155, 1 * d));
            chip.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMarginEnd(sm);
            chip.setOnClickListener(v -> etInstruction.setText(preset[1]));
            chipRow.addView(chip, clp);
        }
        chipScroll.addView(chipRow);
        root.addView(chipScroll, chipScrollLp);

        // Collapsible code context preview
        final boolean hasContext = !TextUtils.isEmpty(initialPrompt);
        final String contextCode = hasContext ? initialPrompt.trim() : "";

        EditText etContext = new EditText(context);
        etContext.setText(contextCode);
        etContext.setHint("Konteks kode / log error (opsional)...");
        etContext.setTextColor(0xFF9FB0C7);
        etContext.setHintTextColor(0xFF5A687D);
        etContext.setTextSize(11.5f);
        etContext.setTypeface(Typeface.MONOSPACE);
        etContext.setBackground(roundRect(0xFF121822, 10 * d, 0xFF222C3C, 1 * d));
        etContext.setPadding(sm, sm, sm, sm);
        etContext.setMinLines(2);
        etContext.setMaxLines(5);
        etContext.setVisibility(View.GONE);

        if (hasContext) {
            int lineCount = contextCode.split("\n").length;
            TextView tvToggleContext = new TextView(context);
            tvToggleContext.setText("▸ Konteks terlampir (" + lineCount + " baris) — tap untuk lihat/edit");
            tvToggleContext.setTextColor(0xFF60A5FA);
            tvToggleContext.setTextSize(12f);
            tvToggleContext.setPadding(xs, 0, xs, sm);
            tvToggleContext.setOnClickListener(v -> {
                boolean show = etContext.getVisibility() != View.VISIBLE;
                etContext.setVisibility(show ? View.VISIBLE : View.GONE);
                tvToggleContext.setText((show ? "▾" : "▸")
                        + " Konteks terlampir (" + lineCount + " baris) — tap untuk "
                        + (show ? "sembunyikan" : "lihat/edit"));
            });
            root.addView(tvToggleContext);
            root.addView(etContext);
        }

        // Action row: Ask AI + BYOK
        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, sm, 0, sm);

        Button btnSend = new Button(context);
        btnSend.setText("Ask AI");
        btnSend.setAllCaps(false);
        btnSend.setTypeface(Typeface.DEFAULT_BOLD);
        btnSend.setBackground(roundRect(0xFF2563EB, 12 * d, 0xFF3B82F6, 1 * d));
        btnSend.setTextColor(0xFFFFFFFF);
        actions.addView(btnSend, new LinearLayout.LayoutParams(0, (int) (42 * d), 1f));

        Button btnSettings = new Button(context);
        btnSettings.setText("BYOK");
        btnSettings.setAllCaps(false);
        btnSettings.setBackground(roundRect(0xFF1F2937, 12 * d, 0xFF374151, 1 * d));
        btnSettings.setTextColor(0xFFE2E8F0);
        LinearLayout.LayoutParams cfgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, (int) (42 * d));
        cfgLp.setMarginStart(sm);
        actions.addView(btnSettings, cfgLp);

        root.addView(actions);

        // Output container
        ScrollView outputScroll = new ScrollView(context);
        outputScroll.setBackground(roundRect(0xFF0A0E14, 12 * d, 0xFF1E2633, 1 * d));
        outputScroll.setPadding(sm + xs, sm + xs, sm + xs, sm + xs);

        TextView tvOutput = new TextView(context);
        tvOutput.setTextColor(0xFFCBD5E1);
        tvOutput.setTextSize(12.5f);
        tvOutput.setTypeface(Typeface.MONOSPACE);
        tvOutput.setTextIsSelectable(true);
        tvOutput.setText(tokenManager.hasApiKey()
                ? "Siap. Pilih quick action di atas atau ketik instruksi lalu tekan Ask AI."
                : "Token BYOK belum diatur. Tekan tombol BYOK untuk memasukkan API Key.");
        outputScroll.addView(tvOutput);

        LinearLayout.LayoutParams outLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (200 * d));
        root.addView(outputScroll, outLp);

        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setView(root)
                .setPositiveButton("Copy Reply", null)
                .setNegativeButton("Close", (dInterface, w) -> client.shutdown());

        if (insertListener != null) {
            builder.setNeutralButton("Insert", null);
        }

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnSettings.setOnClickListener(v -> {
            AiSettingsDialog.show(context);
            refreshStatus.run();
        });

        btnSend.setOnClickListener(v -> {
            String instruction = etInstruction.getText().toString().trim();
            String codePart = etContext.getText().toString().trim();

            if (TextUtils.isEmpty(instruction) && TextUtils.isEmpty(codePart)) {
                tvOutput.setText("Prompt masih kosong. Pilih quick action atau ketik instruksi dulu.");
                return;
            }
            if (!tokenManager.hasApiKey()) {
                refreshStatus.run();
                tvOutput.setText("Token BYOK belum ada. Tekan BYOK untuk mengatur API Key terlebih dulu.");
                return;
            }

            String finalPrompt;
            if (!TextUtils.isEmpty(instruction) && !TextUtils.isEmpty(codePart)) {
                finalPrompt = instruction + "\n\n```java\n" + codePart + "\n```";
            } else {
                finalPrompt = !TextUtils.isEmpty(instruction) ? instruction : codePart;
            }

            btnSend.setEnabled(false);
            btnSend.setText("Thinking...");
            tvOutput.setText("Memproses permintaan ke " + tokenManager.getModel() + "...");

            client.chatCompletion(
                    "You are KHStudio AI Assist for Android Java, XML layouts, and Gradle/AAPT2 errors. Be concise, accurate, and actionable.",
                    finalPrompt,
                    new AiAssistantClient.Callback() {
                        @Override
                        public void onSuccess(String content) {
                            btnSend.setEnabled(true);
                            btnSend.setText("Ask AI");
                            tvOutput.setText(content);
                        }

                        @Override
                        public void onError(String message) {
                            btnSend.setEnabled(true);
                            btnSend.setText("Ask AI");
                            tvOutput.setText("Error: " + message);
                        }
                    }
            );
        });

        dialog.setOnShowListener(dInterface -> {
            Button copyBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (copyBtn != null) {
                copyBtn.setOnClickListener(v -> {
                    String reply = tvOutput.getText().toString();
                    ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("KHStudio AI Reply", reply));
                        Toast.makeText(context, "Jawaban disalin", Toast.LENGTH_SHORT).show();
                    }
                });
            }
            if (insertListener != null) {
                Button insertBtn = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
                if (insertBtn != null) {
                    insertBtn.setOnClickListener(v -> {
                        String reply = tvOutput.getText().toString().trim();
                        if (!TextUtils.isEmpty(reply)) {
                            insertListener.onInsert(reply);
                            dialog.dismiss();
                        }
                    });
                }
            }
        });

        dialog.setOnDismissListener(dInterface -> client.shutdown());
        dialog.show();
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
