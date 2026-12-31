package com.besome.sketch.tools;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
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
import pro.sketchware.khstudio.ide.KhStudioTheme;
import pro.sketchware.utility.StrongKeyStoreCreator;

public class NewKeyStoreActivity extends BaseAppCompatActivity implements OnClickListener {

    public KeystoreNewBinding binding;

    private static final java.util.concurrent.atomic.AtomicReference<String> activeSaveToken =
            new java.util.concurrent.atomic.AtomicReference<>(null);
    private String saveToken;

    private static final int MIN_VALIDITY_YEARS = StrongKeyStoreCreator.DEFAULT_VALIDITY_YEARS;
    private static final int MAX_VALIDITY_YEARS = 100;

    private EditText alias;
    private EditText password;
    private EditText passwordConfirm;
    private EditText validity;
    private EditText commonName;
    private EditText organizationalUnit;
    private EditText organization;
    private EditText locality;
    private EditText state;
    private EditText country;

    private TextInputLayout tilAlias;
    private TextInputLayout tilValidity;
    private TextInputLayout tilCommonName;
    private TextInputLayout tilOrganizationalUnit;
    private TextInputLayout tilOrganization;
    private TextInputLayout tilLocality;
    private TextInputLayout tilState;
    private TextInputLayout tilCountry;

    private VB aliasValidator;
    private SB passwordValidator, passwordConfirmValidator;

    private void showDoneDialog(boolean success, String passwordText, String errorDetail) {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setTitle(R.string.myprojects_sign_apk_new_certificate_title_certificate);
        if (success) {
            dialog.setIcon(R.drawable.certificate_96_blue);
            dialog.setMessage(R.string.myprojects_sign_apk_dialog_complete_create_certificate);
        } else {
            dialog.setIcon(R.drawable.error_96_yellow);
            String baseMsg = Helper.getResString(R.string.myprojects_sign_apk_error_failed_create_new_certificate);
            if (errorDetail != null && !errorDetail.trim().isEmpty()) {
                dialog.setMessage(baseMsg + "\n\n" + errorDetail.trim());
            } else {
                dialog.setMessage(baseMsg);
            }
        }

        dialog.setPositiveButton(R.string.common_word_close, (v, which) -> {
            if (!UiUtils.a()) {
                v.dismiss();
                if (success) {
                    Intent intent = new Intent();
                    intent.putExtra("pwd", passwordText);
                    setResult(-1, intent);
                    finish();
                } else {
                    finish();
                }
            }
        });
        dialog.show();
    }

    private boolean validateAliasPattern(String aliasText) {
        String clean = aliasText == null ? "" : aliasText.trim();
        if (!clean.matches("^[A-Za-z0-9._-]{2,64}$")) {
            tilAlias.setError("Gunakan 2–64 karakter (huruf, angka, ., _, -)");
            return false;
        }
        tilAlias.setError(null);
        return true;
    }

    private int parseValidityYears() {
        String raw = Helper.getText(validity).trim();
        if (raw.isEmpty()) {
            tilValidity.setError("Tidak boleh kosong");
            return -1;
        }
        try {
            int years = Integer.parseInt(raw);
            if (years < MIN_VALIDITY_YEARS || years > MAX_VALIDITY_YEARS) {
                tilValidity.setError("Gunakan nilai " + MIN_VALIDITY_YEARS + "–" + MAX_VALIDITY_YEARS + " tahun");
                return -1;
            }
            tilValidity.setError(null);
            return years;
        } catch (NumberFormatException e) {
            tilValidity.setError("Masukkan angka valid");
            return -1;
        }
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
            String aliasText = Helper.getText(alias).trim();
            if (!validateAliasPattern(aliasText)) return;

            int years = parseValidityYears();
            if (years < 0) return;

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

            showSaveOptionsDialog(dn, text, aliasText, years);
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
            return;
        }

        binding = KeystoreNewBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        Toolbar toolbar = binding.toolbar.toolbar;
        setSupportActionBar(toolbar);
        binding.toolbar.layoutMainLogo.setVisibility(View.GONE);
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setTitle(R.string.myprojects_sign_apk_new_certificate_title_new_certificate);
            actionBar.setSubtitle("RSA " + StrongKeyStoreCreator.KEY_SIZE_BITS
                    + " • " + StrongKeyStoreCreator.CERT_SIGNATURE_ALGORITHM);
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setDisplayShowTitleEnabled(true);
        }
        toolbar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));

        binding.btnKeystoreSave.setOnClickListener(this);
        binding.btnKeystoreCancel.setOnClickListener(this);

        alias = binding.etKeystoreAlias;
        tilAlias = binding.tiKeystoreAlias;
        password = binding.etKeystorePasswd;
        TextInputLayout tilPassword = binding.tiKeystorePasswd;
        passwordConfirm = binding.etKeystorePasswd1;
        TextInputLayout tilPasswordConfirm = binding.tiKeystorePasswd1;
        validity = binding.etValidYear;
        tilValidity = binding.tiValidYear;
        validity.setText(String.valueOf(MIN_VALIDITY_YEARS));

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

        binding.tvNewCertTitle.setText(
                Helper.getResString(R.string.myprojects_sign_apk_new_certificate_title_certificate_creds)
                        .toUpperCase(Locale.US));
        binding.tvCertTitle.setText(
                Helper.getResString(R.string.myprojects_sign_apk_new_certificate_title_certificate)
                        .toUpperCase(Locale.US));

        applyKhStudioTheme(toolbar, tilPassword, tilPasswordConfirm);
        applyBottomInsets();

        // Match StrongKeyStoreCreator password minimum (8 chars)
        aliasValidator = new VB(getApplicationContext(), tilAlias);
        passwordValidator = new SB(getApplicationContext(), tilPassword, 8, 32);
        passwordConfirmValidator = new SB(getApplicationContext(), tilPasswordConfirm, 8, 32);

        clearErrorOnTyping(validity, tilValidity);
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

    private void applyKhStudioTheme(Toolbar toolbar, TextInputLayout tilPassword, TextInputLayout tilPasswordConfirm) {
        int dp1 = KhStudioTheme.dp(this, 1);
        int dp16 = KhStudioTheme.dp(this, 16);
        int dp99 = KhStudioTheme.dp(this, 99);

        binding.getRoot().setBackgroundColor(KhStudioTheme.bg(this));
        binding.scrollContent.setBackgroundColor(KhStudioTheme.bg(this));

        toolbar.setBackgroundColor(KhStudioTheme.consoleBg(this));
        toolbar.setTitleTextColor(KhStudioTheme.textPrimary(this));
        toolbar.setSubtitleTextColor(KhStudioTheme.textSecondary(this));
        Drawable navIcon = toolbar.getNavigationIcon();
        if (navIcon != null) {
            navIcon = DrawableCompat.wrap(navIcon.mutate());
            DrawableCompat.setTint(navIcon, KhStudioTheme.textPrimary(this));
            toolbar.setNavigationIcon(navIcon);
        }

        binding.toolbarDivider.setBackgroundColor(KhStudioTheme.border(this));
        binding.bottomDivider.setBackgroundColor(KhStudioTheme.border(this));
        binding.bottomActionBar.setBackgroundColor(KhStudioTheme.consoleBg(this));

        // Export directory card
        binding.cardExportInfo.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(this), KhStudioTheme.blueBorder(this), dp1, dp16));
        binding.tvExportLabel.setTextColor(KhStudioTheme.textMuted(this));
        binding.tvExportBadge.setTextColor(KhStudioTheme.blueText(this));
        binding.tvExportBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        binding.tvExportBadge.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.blueBg(this), KhStudioTheme.blueBorder(this), dp1, dp99));
        binding.tvExportPath.setText(formatExportDirectory());
        binding.tvExportPath.setTextColor(KhStudioTheme.textPrimary(this));
        binding.tvExportNote.setTextColor(KhStudioTheme.textSecondary(this));

        // Section cards
        binding.cardCredentials.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(this), KhStudioTheme.border(this), dp1, dp16));
        binding.tvNewCertTitle.setTextColor(KhStudioTheme.textMuted(this));
        GradientDrawable credAccent = new GradientDrawable();
        credAccent.setShape(GradientDrawable.RECTANGLE);
        credAccent.setCornerRadius(dp99);
        credAccent.setColor(KhStudioTheme.accent(this));
        binding.accentCredentials.setBackground(credAccent);

        binding.cardCertificate.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(this), KhStudioTheme.border(this), dp1, dp16));
        binding.tvCertTitle.setTextColor(KhStudioTheme.textMuted(this));
        GradientDrawable certAccent = new GradientDrawable();
        certAccent.setShape(GradientDrawable.RECTANGLE);
        certAccent.setCornerRadius(dp99);
        certAccent.setColor(KhStudioTheme.greenText(this));
        binding.accentCertificate.setBackground(certAccent);

        styleInputLayout(tilAlias, alias);
        styleInputLayout(tilPassword, password);
        styleInputLayout(tilPasswordConfirm, passwordConfirm);
        styleInputLayout(tilValidity, validity);
        styleInputLayout(tilCommonName, commonName);
        styleInputLayout(tilOrganizationalUnit, organizationalUnit);
        styleInputLayout(tilOrganization, organization);
        styleInputLayout(tilLocality, locality);
        styleInputLayout(tilState, state);
        styleInputLayout(tilCountry, country);
    }

    private void styleInputLayout(TextInputLayout til, EditText et) {
        float radius = KhStudioTheme.dp(this, 12);
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        til.setBoxCornerRadii(radius, radius, radius, radius);
        til.setBoxBackgroundColor(KhStudioTheme.consoleBg(this));

        int[][] states = new int[][]{
                new int[]{android.R.attr.state_focused},
                new int[]{-android.R.attr.state_enabled},
                new int[]{}
        };
        int[] colors = new int[]{
                KhStudioTheme.accent(this),
                KhStudioTheme.border(this),
                KhStudioTheme.border(this)
        };
        til.setBoxStrokeColorStateList(new ColorStateList(states, colors));
        til.setHintTextColor(ColorStateList.valueOf(KhStudioTheme.blueText(this)));
        til.setDefaultHintTextColor(ColorStateList.valueOf(KhStudioTheme.textMuted(this)));
        til.setHelperTextColor(ColorStateList.valueOf(KhStudioTheme.textMuted(this)));
        til.setEndIconTintList(ColorStateList.valueOf(KhStudioTheme.textSecondary(this)));

        if (et != null) {
            et.setTextColor(KhStudioTheme.textPrimary(this));
            et.setHintTextColor(KhStudioTheme.textMuted(this));
        }
    }

    private void applyBottomInsets() {
        final int padH = KhStudioTheme.dp(this, 16);
        final int padTop = KhStudioTheme.dp(this, 10);
        final int baseBottom = KhStudioTheme.dp(this, 12);
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomActionBar, (v, insets) -> {
            Insets nav = insets.getInsets(
                    WindowInsetsCompat.Type.navigationBars()
                            | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(padH, padTop, padH, baseBottom + nav.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(binding.bottomActionBar);
    }

    private String formatExportDirectory() {
        try {
            File defaultFile = new File(wq.j());
            File dir = defaultFile.getParentFile();
            if (dir == null) {
                return wq.C + "/";
            }
            String dirPath = dir.getAbsolutePath();
            String extRoot = Environment.getExternalStorageDirectory().getAbsolutePath();
            if (dirPath.startsWith(extRoot + File.separator)) {
                return dirPath.substring(extRoot.length() + 1) + "/";
            }
            return dirPath + "/";
        } catch (Exception ignored) {
            return wq.C + "/";
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!super.isStoragePermissionGranted()) {
            finish();
        }
    }

    private void showSaveOptionsDialog(String dn, String passwordText, String aliasText, int years) {
        String defaultPath = wq.j();
        File keystoreDir = new File(defaultPath).getParentFile();
        if (keystoreDir == null) {
            showDoneDialog(false, null, "Unable to resolve keystore directory.");
            return;
        }

        int dp1 = KhStudioTheme.dp(this, 1);
        int dp12 = KhStudioTheme.dp(this, 12);
        int dp20 = KhStudioTheme.dp(this, 20);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp20, dp20, dp20, KhStudioTheme.dp(this, 8));

        TextView titleView = new TextView(this);
        titleView.setText("Save Keystore");
        titleView.setTextColor(KhStudioTheme.textPrimary(this));
        titleView.setTextSize(18f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        container.addView(titleView);

        TextView pathView = new TextView(this);
        pathView.setText(formatExportDirectory());
        pathView.setTextColor(KhStudioTheme.textMuted(this));
        pathView.setTextSize(11f);
        pathView.setTypeface(Typeface.MONOSPACE);
        pathView.setPadding(0, KhStudioTheme.dp(this, 4), 0, KhStudioTheme.dp(this, 14));
        container.addView(pathView);

        TextInputLayout tilName = new TextInputLayout(this);
        tilName.setHint("Keystore file name");
        TextInputEditText nameInput = new TextInputEditText(this);
        nameInput.setSingleLine(true);
        nameInput.setText(aliasText != null && !aliasText.isEmpty() ? aliasText : "release_key");
        tilName.addView(nameInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        styleInputLayout(tilName, nameInput);
        container.addView(tilName, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView formatLabel = new TextView(this);
        formatLabel.setText("KEYSTORE FORMAT");
        formatLabel.setTextColor(KhStudioTheme.textMuted(this));
        formatLabel.setTextSize(10.5f);
        formatLabel.setTypeface(Typeface.DEFAULT_BOLD);
        formatLabel.setLetterSpacing(0.08f);
        formatLabel.setPadding(0, KhStudioTheme.dp(this, 16), 0, KhStudioTheme.dp(this, 8));
        container.addView(formatLabel);

        final String[] extensions = new String[]{".p12", ".pfx", ".bks", ".jks"};
        final String[] labels = new String[]{
                "PKCS12 (.p12)",
                "PKCS12 (.pfx)",
                "BKS (.bks)",
                "JKS (.jks)"
        };
        final int[] selectedIndex = new int[]{0};
        final LinearLayout[] rows = new LinearLayout[labels.length];
        final View[] dots = new View[labels.length];
        final TextView[] texts = new TextView[labels.length];

        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp12, KhStudioTheme.dp(this, 10), dp12, KhStudioTheme.dp(this, 10));
            row.setClickable(true);
            row.setFocusable(true);

            View dot = new View(this);
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                    KhStudioTheme.dp(this, 10), KhStudioTheme.dp(this, 10));
            dotLp.setMarginEnd(KhStudioTheme.dp(this, 10));
            row.addView(dot, dotLp);

            TextView tv = new TextView(this);
            tv.setText(labels[i]);
            tv.setTextSize(13f);
            row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (i == 0) {
                TextView badge = new TextView(this);
                badge.setText("Recommended");
                badge.setTextSize(9.5f);
                badge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                badge.setTextColor(KhStudioTheme.greenText(this));
                badge.setPadding(
                        KhStudioTheme.dp(this, 7),
                        KhStudioTheme.dp(this, 2),
                        KhStudioTheme.dp(this, 7),
                        KhStudioTheme.dp(this, 2));
                badge.setBackground(KhStudioTheme.roundRect(
                        KhStudioTheme.greenBg(this),
                        KhStudioTheme.greenBorder(this),
                        dp1,
                        KhStudioTheme.dp(this, 99)));
                row.addView(badge, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < labels.length - 1) {
                rowLp.bottomMargin = KhStudioTheme.dp(this, 6);
            }
            row.setOnClickListener(v -> {
                selectedIndex[0] = idx;
                refreshFormatRows(rows, dots, texts, idx);
            });
            rows[i] = row;
            dots[i] = dot;
            texts[i] = tv;
            container.addView(row, rowLp);
        }
        refreshFormatRows(rows, dots, texts, 0);

        new MaterialAlertDialogBuilder(this)
                .setBackground(KhStudioTheme.roundRect(
                        KhStudioTheme.consoleBg(this), KhStudioTheme.border(this), dp1, dp20))
                .setView(container)
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton("Save", (dialog, which) -> {
                    Editable rawEditable = nameInput.getText();
                    String rawName = rawEditable != null ? rawEditable.toString().trim() : "";
                    if (rawName.isEmpty()) rawName = "release_key";
                    rawName = rawName.replaceAll("(?i)\\.(p12|pfx|bks|jks)$", "");
                    rawName = rawName.replaceAll("[^A-Za-z0-9._-]", "_");
                    if (rawName.isEmpty()) rawName = "release_key";

                    String ext = extensions[selectedIndex[0]];
                    String targetFileName = rawName + ext;
                    File targetFile = new File(keystoreDir, targetFileName);

                    if (targetFile.exists()) {
                        new MaterialAlertDialogBuilder(this)
                                .setBackground(KhStudioTheme.roundRect(
                                        KhStudioTheme.consoleBg(this), KhStudioTheme.border(this), dp1, dp20))
                                .setTitle("File already exists")
                                .setMessage(targetFileName + " already exists. Overwrite it?")
                                .setNegativeButton(R.string.common_word_cancel, null)
                                .setPositiveButton("Overwrite", (d2, w2) ->
                                        executeKeystoreSave(dn, passwordText, aliasText, years, keystoreDir, targetFileName))
                                .show();
                    } else {
                        executeKeystoreSave(dn, passwordText, aliasText, years, keystoreDir, targetFileName);
                    }
                })
                .show();
    }

    private void refreshFormatRows(LinearLayout[] rows, View[] dots, TextView[] texts, int selected) {
        int dp1 = KhStudioTheme.dp(this, 1);
        int dp12 = KhStudioTheme.dp(this, 12);
        for (int i = 0; i < rows.length; i++) {
            boolean active = i == selected;
            rows[i].setBackground(KhStudioTheme.roundRect(
                    active ? KhStudioTheme.blueBg(this) : KhStudioTheme.surface(this),
                    active ? KhStudioTheme.blueBorder(this) : KhStudioTheme.border(this),
                    dp1,
                    dp12));
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            if (active) {
                dot.setColor(KhStudioTheme.accent(this));
            } else {
                dot.setColor(0x00000000);
                dot.setStroke(dp1, KhStudioTheme.textMuted(this));
            }
            dots[i].setBackground(dot);
            texts[i].setTextColor(active ? KhStudioTheme.blueText(this) : KhStudioTheme.textPrimary(this));
            texts[i].setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void executeKeystoreSave(String dn, String passwordText, String aliasText, int years,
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
                            dn, years, aliasText, pass, targetFileName);
                    if (!saveToken.equals(activeSaveToken.get())) return;
                    new oB().a(targetPath, keystoreBytes);
                    if (!saveToken.equals(activeSaveToken.get())) return;
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        binding.btnKeystoreSave.setEnabled(true);
                        binding.btnKeystoreCancel.setEnabled(true);
                        showDoneDialog(true, passwordText, null);
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                    String errMsg = e.getMessage();
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        binding.btnKeystoreSave.setEnabled(true);
                        binding.btnKeystoreCancel.setEnabled(true);
                        showDoneDialog(false, null, errMsg);
                    });
                }
            }).start());
        } catch (Exception e) {
            e.printStackTrace();
            showDoneDialog(false, null, e.getMessage());
        }
    }
}
