package pro.sketchware.khstudio.ai;

import android.app.AlertDialog;
import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public class AiSettingsDialog {

    public static void show(Context context) {
        AiTokenManager tokenManager = new AiTokenManager(context);
        AiAssistantClient client = new AiAssistantClient(tokenManager);

        int layoutId = context.getResources().getIdentifier(
                "dialog_ai_settings", "layout", context.getPackageName());
        if (layoutId == 0) {
            Toast.makeText(context, "Layout dialog_ai_settings tidak ditemukan.", Toast.LENGTH_SHORT).show();
            client.shutdown();
            return;
        }
        View view = LayoutInflater.from(context).inflate(layoutId, null, false);
        EditText etBaseUrl = view.findViewById(id(context, "et_ai_base_url"));
        EditText etModel = view.findViewById(id(context, "et_ai_model"));
        EditText etApiKey = view.findViewById(id(context, "et_ai_api_key"));
        Button btnTest = view.findViewById(id(context, "btn_ai_test"));
        Button btnClear = view.findViewById(id(context, "btn_ai_clear"));
        TextView tvStatus = view.findViewById(id(context, "tv_ai_status"));

        etBaseUrl.setText(tokenManager.getBaseUrl());
        etModel.setText(tokenManager.getModel());
        etApiKey.setText(tokenManager.getApiKey());
        tvStatus.setText(tokenManager.hasApiKey() ? "Status: Token tersimpan" : "Status: Belum ada token");

        int saveStringId = context.getResources().getIdentifier(
                "common_message_complete_save", "string", context.getPackageName());
        String saveLabel = saveStringId != 0 ? context.getString(saveStringId) : "Save";

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(view)
                .setPositiveButton(saveLabel, null)
                .setNegativeButton(android.R.string.cancel, (d, w) -> client.shutdown())
                .create();
        dialog.setOnShowListener(d -> {
            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            saveBtn.setOnClickListener(v -> {
                tokenManager.saveConfig(
                        etBaseUrl.getText().toString(),
                        etModel.getText().toString(),
                        etApiKey.getText().toString()
                );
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

        dialog.setOnDismissListener(d -> client.shutdown());
        dialog.show();
    }

    private static int id(Context context, String name) {
        return context.getResources().getIdentifier(name, "id", context.getPackageName());
    }
}
