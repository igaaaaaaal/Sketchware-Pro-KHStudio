package com.besome.sketch.tools;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.EditText;

import androidx.appcompat.widget.Toolbar;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.util.Locale;

import a.a.a.SB;
import a.a.a.UiUtils;
import a.a.a.VB;
import a.a.a.bB;
import a.a.a.oB;
import a.a.a.wq;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.databinding.KeystoreNewBinding;
import pro.sketchware.utility.StrongKeyStoreCreator;

public class NewKeyStoreActivity extends BaseAppCompatActivity implements OnClickListener {

    public KeystoreNewBinding binding;

    private static final java.util.concurrent.atomic.AtomicReference<String> activeSaveToken =
            new java.util.concurrent.atomic.AtomicReference<>(null);
    private String saveToken;

    private final int validityInYears = StrongKeyStoreCreator.DEFAULT_VALIDITY_YEARS;
    private EditText alias;
    private EditText password;
    private EditText passwordConfirm;
    private EditText commonName;
    private EditText organizationalUnit;
    private EditText organization;
    private EditText locality;
    private EditText state;
    private EditText country;

    private TextInputLayout tilCommonName;
    private TextInputLayout tilOrganizationalUnit;
    private TextInputLayout tilOrganization;
    private TextInputLayout tilLocality;
    private TextInputLayout tilState;
    private TextInputLayout tilCountry;

    private VB aliasValidator;
    private SB passwordValidator, passwordConfirmValidator;

    private void showDoneDialog(boolean success, String password) {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setTitle(R.string.myprojects_sign_apk_new_certificate_title_certificate);
        if (success) {
            dialog.setIcon(R.drawable.certificate_96_blue);
            dialog.setMessage(R.string.myprojects_sign_apk_dialog_complete_create_certificate);
        } else {
            dialog.setIcon(R.drawable.error_96_yellow);
            dialog.setMessage(R.string.myprojects_sign_apk_error_failed_create_new_certificate);
        }

        dialog.setPositiveButton(R.string.common_word_close, (v, which) -> {
            if (!UiUtils.a()) {
                v.dismiss();
                if (success) {
                    Intent intent = new Intent();
                    intent.putExtra("pwd", password);
                    setResult(-1, intent);
                    finish();
                } else {
                    finish();
                }
            }
        });
        dialog.show();
    }

    private boolean validateDnField(TextInputLayout til, EditText et) {
        String val = Helper.getText(et).trim();
        if (val.isEmpty()) {
            til.setError("Tidak boleh kosong");
            return false;
        }
        if (!val.matches("^[A-Za-z0-9 _.\\-]+$")) {
            til.setError("Gunakan huruf, angka, spasi, _, -, atau .");
            return false;
        }
        til.setError(null);
        return true;
    }

    private boolean validateCountryField() {
        String code = Helper.getText(country).trim().toUpperCase(Locale.ROOT);
        if (!code.matches("^[A-Z]{2}$")) {
            tilCountry.setError("Gunakan 2 huruf kode negara (contoh: ID, US)");
            return false;
        }
        tilCountry.setError(null);
        return true;
    }

    private void clearErrorOnTyping(EditText et, TextInputLayout til) {
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (til.getError() != null) {
                    til.setError(null);
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void save() {
        if (passwordValidator.b() && passwordConfirmValidator.b()) {
            String text = Helper.getText(password);
            if (!text.equals(Helper.getText(passwordConfirm))) {
                bB.b(getApplicationContext(), Helper.getResString(R.string.myprojects_sign_apk_incorrect_password), 0).show();
                password.setText("");
                passwordConfirm.setText("");
                return;
            }

            if (!aliasValidator.b()) return;
            if (!validateDnField(tilCommonName, commonName)) return;
            if (!validateDnField(tilOrganizationalUnit, organizationalUnit)) return;
            if (!validateDnField(tilOrganization, organization)) return;
            if (!validateDnField(tilLocality, locality)) return;
            if (!validateDnField(tilState, state)) return;
            if (!validateCountryField()) return;

            String countryCode = Helper.getText(country).trim().toUpperCase(Locale.ROOT);

            String dn = "CN=" + Helper.getText(commonName).trim()
                    + ", OU=" + Helper.getText(organizationalUnit).trim()
                    + ", O=" + Helper.getText(organization).trim()
                    + ", L=" + Helper.getText(locality).trim()
                    + ", ST=" + Helper.getText(state).trim()
                    + ", C=" + countryCode;

            showSaveOptionsDialog(dn, text, Helper.getText(alias));
        }
    }

    @Override
    public void onClick(View v) {
        if (!UiUtils.a()) {
            int id = v.getId();
            if (id == R.id.btn_keystore_cancel) {
                finish();
            } else if (id == R.id.btn_keystore_save) {
                save();
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        activeSaveToken.compareAndSet(saveToken, null);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!super.isStoragePermissionGranted()) {
            finish();
        }

        binding = KeystoreNewBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        Toolbar toolbar = binding.toolbar.toolbar;
        setSupportActionBar(toolbar);
        binding.toolbar.layoutMainLogo.setVisibility(View.GONE);
        getSupportActionBar().setTitle(R.string.myprojects_sign_apk_new_certificate_title_new_certificate);
        getSupportActionBar().setSubtitle(Helper.getResString(R.string.new_key_store_export_path, wq.D));
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        getSupportActionBar().setDisplayShowTitleEnabled(true);
        toolbar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));

        binding.btnKeystoreSave.setOnClickListener(this);
        binding.btnKeystoreCancel.setOnClickListener(this);

        alias = binding.etKeystoreAlias;
        TextInputLayout tilAlias = binding.tiKeystoreAlias;
        password = binding.etKeystorePasswd;
        TextInputLayout tilPassword = binding.tiKeystorePasswd;
        passwordConfirm = binding.etKeystorePasswd1;
        TextInputLayout tilPasswordConfirm = binding.tiKeystorePasswd1;
        EditText validity = binding.etValidYear;
        validity.setText(String.valueOf(validityInYears));
        binding.tvCertTitle.setText(Helper.getResString(R.string.myprojects_sign_apk_new_certificate_title_certificate));

        commonName = binding.etDnCn;
        tilCommonName = binding.tiDnCn;
        organizationalUnit = binding.etDnOu;
        tilOrganizationalUnit = binding.tiDnOu;
        organization = binding.etDnO;
        tilOrganization = binding.tiDnO;
        locality = binding.etDnL;
        tilLocality = binding.tiDnL;
        state = binding.etDnSt;
        tilState = binding.tiDnSt;
        country = binding.etDnC;
        tilCountry = binding.tiDnC;

        aliasValidator = new VB(getApplicationContext(), tilAlias);
        passwordValidator = new SB(getApplicationContext(), tilPassword, 4, 32);
        passwordConfirmValidator = new SB(getApplicationContext(), tilPasswordConfirm, 4, 32);

        clearErrorOnTyping(commonName, tilCommonName);
        clearErrorOnTyping(organizationalUnit, tilOrganizationalUnit);
        clearErrorOnTyping(organization, tilOrganization);
        clearErrorOnTyping(locality, tilLocality);
        clearErrorOnTyping(state, tilState);
        clearErrorOnTyping(country, tilCountry);

        alias.setPrivateImeOptions("defaultInputmode=english;");
        commonName.setPrivateImeOptions("defaultInputmode=english;");
        organizationalUnit.setPrivateImeOptions("defaultInputmode=english;");
        organization.setPrivateImeOptions("defaultInputmode=english;");
        locality.setPrivateImeOptions("defaultInputmode=english;");
        state.setPrivateImeOptions("defaultInputmode=english;");
        country.setPrivateImeOptions("defaultInputmode=english;");
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!super.isStoragePermissionGranted()) {
            finish();
        }
    }

    private void showSaveOptionsDialog(String dn, String passwordText, String aliasText) {
        String defaultPath = wq.j();
        File keystoreDir = new File(defaultPath).getParentFile();
        if (keystoreDir == null) {
            showDoneDialog(false, null);
            return;
        }

        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        android.widget.TextView nameLabel = new android.widget.TextView(this);
        nameLabel.setText("Keystore file name");
        container.addView(nameLabel);

        android.widget.EditText nameInput = new android.widget.EditText(this);
        nameInput.setHint("release_key");
        nameInput.setSingleLine(true);
        nameInput.setText(aliasText != null && !aliasText.trim().isEmpty() ? aliasText.trim() : "release_key");
        container.addView(nameInput);

        android.widget.TextView formatLabel = new android.widget.TextView(this);
        formatLabel.setText("Keystore format");
        formatLabel.setPadding(0, pad / 2, 0, 0);
        container.addView(formatLabel);

        final String[] extensions = new String[]{".p12", ".pfx", ".bks", ".jks"};
        final String[] labels = new String[]{
                "PKCS12 (.p12) - Recommended",
                "PKCS12 (.pfx)",
                "BKS (.bks)",
                "JKS (.jks)"
        };
        android.widget.Spinner formatSpinner = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, labels);
        formatSpinner.setAdapter(adapter);
        container.addView(formatSpinner);

        new android.app.AlertDialog.Builder(this)
                .setTitle("Save Keystore")
                .setView(container)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String rawName = nameInput.getText().toString().trim();
                    if (rawName.isEmpty()) rawName = "release_key";
                    rawName = rawName.replaceAll("(?i)\\.(p12|pfx|bks|jks)$", "");
                    rawName = rawName.replaceAll("[^A-Za-z0-9._-]", "_");
                    if (rawName.isEmpty()) rawName = "release_key";

                    String ext = extensions[formatSpinner.getSelectedItemPosition()];
                    String targetFileName = rawName + ext;
                    File targetFile = new File(keystoreDir, targetFileName);

                    if (targetFile.exists()) {
                        new android.app.AlertDialog.Builder(this)
                                .setTitle("File already exists")
                                .setMessage(targetFileName + " already exists. Overwrite it?")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Overwrite", (d2, w2) ->
                                        executeKeystoreSave(dn, passwordText, aliasText, keystoreDir, targetFileName))
                                .show();
                    } else {
                        executeKeystoreSave(dn, passwordText, aliasText, keystoreDir, targetFileName);
                    }
                })
                .show();
    }

    private void executeKeystoreSave(String dn, String passwordText, String aliasText,
                                     File keystoreDir, String targetFileName) {
        try {
            if (!keystoreDir.exists() && !keystoreDir.mkdirs()) {
                throw new Exception("Failed to create keystore directory: " + keystoreDir);
            }
            String targetPath = new File(keystoreDir, targetFileName).getAbsolutePath();
            char[] pass = passwordText.toCharArray();
            saveToken = java.util.UUID.randomUUID().toString();
            activeSaveToken.set(saveToken);
            binding.btnKeystoreSave.setEnabled(false);
            binding.btnKeystoreCancel.setEnabled(false);
            binding.btnKeystoreSave.post(() -> new Thread(() -> {
                try {
                    byte[] keystoreBytes = StrongKeyStoreCreator.createKeystore(
                            dn, validityInYears, aliasText, pass, targetFileName);
                    if (!saveToken.equals(activeSaveToken.get())) return;
                    new oB().a(targetPath, keystoreBytes);
                    if (!saveToken.equals(activeSaveToken.get())) return;
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        binding.btnKeystoreSave.setEnabled(true);
                        binding.btnKeystoreCancel.setEnabled(true);
                        showDoneDialog(true, passwordText);
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        binding.btnKeystoreSave.setEnabled(true);
                        binding.btnKeystoreCancel.setEnabled(true);
                        showDoneDialog(false, null);
                    });
                }
            }).start());
        } catch (Exception e) {
            e.printStackTrace();
            showDoneDialog(false, null);
        }
    }
}
