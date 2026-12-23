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

import com.beside.sketchware.R;

public class AiSettingsDialog {

    public static void show(Context context) {
        AiTokenManager tokenManager = new AiTokenManager(context);
        AiAssistantClient client = new AiAssistantClient(tokenManager);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_ai_settings, null, false);
        EditText etBaseUrl = view.findViewById(R.id.et_ai_base_url);
        EditText etModel = view.findViewById(R.id.et_ai_model);
        EditText etApiKey = view.findViewById(R.id.et_ai_api_key);
        Button btnTest = view.findViewById(R.id.btn_ai_test);
        Button btnClear = view.findViewById(R.id.btn_ai_clear);
        TextView tvStatus = view.findViewById(R.id.tv_ai_status);

        etBaseUrl.setText(tokenManager.getBaseUrl());
        etModel.setText(tokenManager.getModel());
        etApiKey.setText(tokenManager.getApiKey());
        tvStatus.setText(tokenManager.hasApiKey() ? "Status: Token tersimpan" : "Status: Belum ada token");

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(view)
                .setPositiveButton(R.string.common_message_complete_save, null)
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
                Toast.makeText(context, R.string.common_message_complete_save, Toast.LENGTH_SHORT).show();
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
}
