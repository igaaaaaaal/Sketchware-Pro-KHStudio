package pro.sketchware.dialogs;

import pro.sketchware.khstudio.ide.KhStudioBuildDoctor;
import pro.sketchware.khstudio.ide.KhStudioBuildProfileManager;
import pro.sketchware.khstudio.ide.KhStudioBuildProfileDialog;
import java.util.List;

import static mod.hey.studios.build.BuildSettings.SETTING_ANDROID_JAR_PATH;
import static mod.hey.studios.build.BuildSettings.SETTING_CLASSPATH;
import static mod.hey.studios.build.BuildSettings.SETTING_DEXER;
import static mod.hey.studios.build.BuildSettings.SETTING_ENABLE_LOGCAT;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_10;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_11;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_17;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_1_7;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_1_8;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_1_9;
import static mod.hey.studios.build.BuildSettings.SETTING_NO_HTTP_LEGACY;
import static mod.hey.studios.build.BuildSettings.SETTING_NO_WARNINGS;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.besome.sketch.tools.NewKeyStoreActivity;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;

import a.a.a.wq;
import mod.hey.studios.build.BuildSettings;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.databinding.ProjectConfigLayoutBinding;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;

public class BuildSettingsBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = BuildSettingsBottomSheet.class.getSimpleName();
    private static int totalViews = 0;

    private static final int VIEW_ANDROIR_JAR_PATH = totalViews++;
    private static final int VIEW_CLASS_PATH = totalViews++;
    private static final int VIEW_DEXER = totalViews++;
    private static final int VIEW_JAVA_VERSION = totalViews++;
    private static final int VIEW_NO_WARNINGS = totalViews++;
    private static final int VIEW_NO_HTTP_LEGACY = totalViews++;
    private static final int VIEW_ENABLE_LOGCAT = totalViews++;
    private View[] views;

    private ProjectConfigLayoutBinding binding;
    private BuildSettings projectSettings;

    public static BuildSettingsBottomSheet newInstance(String sc_id) {
        BuildSettingsBottomSheet sheet = new BuildSettingsBottomSheet();
        Bundle arguments = new Bundle();
        arguments.putString("sc_id", sc_id);
        sheet.setArguments(arguments);
        return sheet;
    }

    public static String[] getAvailableJavaVersions() {
        return new String[]{SETTING_JAVA_VERSION_1_7, SETTING_JAVA_VERSION_1_8, SETTING_JAVA_VERSION_1_9, SETTING_JAVA_VERSION_10, SETTING_JAVA_VERSION_11, SETTING_JAVA_VERSION_17};
    }

    public static void handleJavaVersionChange(String choice) {
        if (!choice.equals(SETTING_JAVA_VERSION_1_7)) {
            SketchwareUtil.toast(Helper.getResString(R.string.build_enable_d8_hint));
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Bundle arguments = getArguments();
        projectSettings = new BuildSettings(arguments.getString("sc_id"));
        views = new View[totalViews];
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = ProjectConfigLayoutBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initializeViews();

        binding.noWarnings.setOnClickListener(v -> binding.cbNoWarnings.performClick());
        binding.noHttpLegacy.setOnClickListener(v -> binding.cbNoHttpLegacy.performClick());
        binding.enableLogcat.setOnClickListener(v -> binding.cbEnableLogcat.performClick());

        binding.tilAndroidJar.getEditText().setText(projectSettings.getValue(SETTING_ANDROID_JAR_PATH, ""));
        binding.tilClasspath.getEditText().setText(projectSettings.getValue(SETTING_CLASSPATH, ""));

        setRadioGroupOptions(binding.rgDexer, new String[]{"Dx", "D8"}, SETTING_DEXER, "D8");
        setRadioGroupOptions(binding.rgJavaVersion, getAvailableJavaVersions(), SETTING_JAVA_VERSION, "11");

        setCheckboxValue(binding.cbNoWarnings, SETTING_NO_WARNINGS, true);
        setCheckboxValue(binding.cbNoHttpLegacy, SETTING_NO_HTTP_LEGACY, false);
        setCheckboxValue(binding.cbEnableLogcat, SETTING_ENABLE_LOGCAT, true);

        binding.btnCancel.setOnClickListener(v -> dismiss());
        if (binding.btnSave.getParent() instanceof ViewGroup) {
            ViewGroup btnParent = (ViewGroup) binding.btnSave.getParent();
            ViewGroup container = btnParent.getParent() instanceof ViewGroup ? (ViewGroup) btnParent.getParent() : btnParent;

            float d = getResources().getDisplayMetrics().density;
            int pad = Math.round(14 * d);
            int sm = Math.round(8 * d);

            File releaseKeyFile = new File(FileUtil.getExternalStorageDir(), wq.D);
            File releaseP12File = new File(releaseKeyFile.getParentFile(), "release_key.p12");

            // Card container serasi dengan card Toolchain / Classpath / Diagnostics
            LinearLayout card = new LinearLayout(requireContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(roundRect(0xFF131A26, 16 * d, 0xFF263144, 1 * d));
            card.setPadding(pad, pad, pad, Math.round(10 * d));

            TextView sectionHeader = new TextView(requireContext());
            sectionHeader.setText("SIGNING & ADVANCED PROFILE");
            sectionHeader.setTextColor(0xFF60A5FA);
            sectionHeader.setTextSize(11f);
            sectionHeader.setTypeface(Typeface.DEFAULT_BOLD);
            sectionHeader.setLetterSpacing(0.08f);
            sectionHeader.setPadding(0, 0, 0, sm);
            card.addView(sectionHeader);

            // Row 1: Build Mode (DEBUG / RELEASE)
            LinearLayout modeRow = new LinearLayout(requireContext());
            modeRow.setOrientation(LinearLayout.HORIZONTAL);
            modeRow.setGravity(Gravity.CENTER_VERTICAL);
            modeRow.setPadding(0, sm, 0, sm);
            modeRow.setClickable(true);
            modeRow.setFocusable(true);

            LinearLayout modeTextCol = new LinearLayout(requireContext());
            modeTextCol.setOrientation(LinearLayout.VERTICAL);

            TextView modeTitle = new TextView(requireContext());
            modeTitle.setText("Build Mode");
            modeTitle.setTextColor(0xFFF1F5F9);
            modeTitle.setTextSize(14f);
            modeTitle.setTypeface(Typeface.DEFAULT_BOLD);
            modeTextCol.addView(modeTitle);

            TextView modeSub = new TextView(requireContext());
            modeSub.setTextColor(0xFF8FA0B5);
            modeSub.setTextSize(11.5f);
            modeSub.setPadding(0, Math.round(2 * d), 0, 0);
            modeTextCol.addView(modeSub);

            modeRow.addView(modeTextCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView modeBadge = new TextView(requireContext());
            modeBadge.setTextSize(11f);
            modeBadge.setTypeface(Typeface.DEFAULT_BOLD);
            modeBadge.setPadding(Math.round(10 * d), Math.round(4 * d), Math.round(10 * d), Math.round(4 * d));
            LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            badgeLp.setMarginStart(sm);
            modeRow.addView(modeBadge, badgeLp);

            Runnable refreshModeLabel = () -> {
                String mode = projectSettings.getValue(
                        BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_DEBUG);
                java.util.List<File> keystores = pro.sketchware.utility.KeystoreSelector.listKeystores();
                if (BuildSettings.SETTING_BUILD_MODE_RELEASE.equals(mode)) {
                    if (!keystores.isEmpty()) {
                        String activePath = pro.sketchware.utility.KeystoreSelector.resolveActiveKeystorePath();
                        String activeName = new File(activePath).getName();
                        modeBadge.setText("RELEASE");
                        modeBadge.setTextColor(0xFF6EE7B7);
                        modeBadge.setBackground(roundRect(0xFF0D2B22, 16 * d, 0xFF1F5C49, 1 * d));
                        modeSub.setText("Keystore: " + activeName + " siap");
                    } else {
                        modeBadge.setText("NO KEY");
                        modeBadge.setTextColor(0xFFFCD34D);
                        modeBadge.setBackground(roundRect(0xFF2E2411, 16 * d, 0xFF6B4F1D, 1 * d));
                        modeSub.setText("Belum ada keystore (.p12 / .pfx / .bks / .jks)");
                    }
                } else {
                    modeBadge.setText("DEBUG");
                    modeBadge.setTextColor(0xFF93C5FD);
                    modeBadge.setBackground(roundRect(0xFF14243D, 16 * d, 0xFF254878, 1 * d));
                    modeSub.setText("Testkey bawaan (otomatis)");
                }
            };
            refreshModeLabel.run();

            modeRow.setOnClickListener(v -> {
                String mode = projectSettings.getValue(
                        BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_DEBUG);
                java.util.List<File> keystores = pro.sketchware.utility.KeystoreSelector.listKeystores();
                if (BuildSettings.SETTING_BUILD_MODE_DEBUG.equals(mode)) {
                    if (keystores.isEmpty()) {
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle("Release Key Belum Ada")
                                .setMessage("Belum ada file keystore di sketchware/keystore/. Buat keystore rilis dulu?")
                                .setNegativeButton("Batal", null)
                                .setPositiveButton("Buat Keystore", (dlg, w) -> {
                                    dismiss();
                                    startActivity(new Intent(requireContext(), NewKeyStoreActivity.class));
                                })
                                .show();
                    } else if (keystores.size() == 1) {
                        pro.sketchware.utility.KeystoreSelector.setSelectedKeystorePath(
                                keystores.get(0).getAbsolutePath());
                        projectSettings.setValue(BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_RELEASE);
                        refreshModeLabel.run();
                    } else {
                        String[] names = new String[keystores.size()];
                        String current = pro.sketchware.utility.KeystoreSelector.resolveActiveKeystorePath();
                        int checked = 0;
                        for (int i = 0; i < keystores.size(); i++) {
                            names[i] = keystores.get(i).getName();
                            if (keystores.get(i).getAbsolutePath().equals(current)) {
                                checked = i;
                            }
                        }
                        final int[] selected = new int[]{checked};
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle("Pilih Keystore Release")
                                .setSingleChoiceItems(names, checked, (dlg, which) -> selected[0] = which)
                                .setNegativeButton("Batal", null)
                                .setPositiveButton("Pakai Keystore", (dlg, w) -> {
                                    pro.sketchware.utility.KeystoreSelector.setSelectedKeystorePath(
                                            keystores.get(selected[0]).getAbsolutePath());
                                    projectSettings.setValue(BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_RELEASE);
                                    refreshModeLabel.run();
                                })
                                .show();
                    }
                } else {
                    String activePath = pro.sketchware.utility.KeystoreSelector.resolveActiveKeystorePath();
                    String activeName = new File(activePath).getName();
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Mode Release")
                            .setMessage("Keystore aktif: " + activeName)
                            .setNegativeButton("Batal", null)
                            .setNeutralButton("Ke Debug", (dlg, w) -> {
                                projectSettings.setValue(BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_DEBUG);
                                refreshModeLabel.run();
                            })
                            .setPositiveButton("Ganti Keystore", (dlg, w) -> {
                                if (keystores.size() <= 1) {
                                    new MaterialAlertDialogBuilder(requireContext())
                                            .setTitle("Hanya 1 Keystore")
                                            .setMessage("Baru ada " + activeName + ". Mau buat keystore baru?")
                                            .setNegativeButton("Batal", null)
                                            .setPositiveButton("Buat Keystore", (d2, w2) -> {
                                                dismiss();
                                                startActivity(new Intent(requireContext(), NewKeyStoreActivity.class));
                                            })
                                            .show();
                                    return;
                                }
                                String[] names = new String[keystores.size()];
                                int checked = 0;
                                for (int i = 0; i < keystores.size(); i++) {
                                    names[i] = keystores.get(i).getName();
                                    if (keystores.get(i).getAbsolutePath().equals(activePath)) {
                                        checked = i;
                                    }
                                }
                                final int[] selected = new int[]{checked};
                                new MaterialAlertDialogBuilder(requireContext())
                                        .setTitle("Pilih Keystore Release")
                                        .setSingleChoiceItems(names, checked, (d2, which) -> selected[0] = which)
                                        .setNegativeButton("Batal", null)
                                        .setPositiveButton("Pakai Keystore", (d2, w2) -> {
                                            pro.sketchware.utility.KeystoreSelector.setSelectedKeystorePath(
                                                    keystores.get(selected[0]).getAbsolutePath());
                                            refreshModeLabel.run();
                                        })
                                        .show();
                            })
                            .show();
                }
            });
            card.addView(modeRow);

            // Divider
            View divider = new View(requireContext());
            divider.setBackgroundColor(0xFF222D40);
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(d)));
            divLp.topMargin = Math.round(4 * d);
            divLp.bottomMargin = Math.round(4 * d);
            card.addView(divider, divLp);

            // Row 2: SDK & Health Check
            LinearLayout sdkRow = new LinearLayout(requireContext());
            sdkRow.setOrientation(LinearLayout.HORIZONTAL);
            sdkRow.setGravity(Gravity.CENTER_VERTICAL);
            sdkRow.setPadding(0, sm, 0, Math.round(4 * d));
            sdkRow.setClickable(true);
            sdkRow.setFocusable(true);

            LinearLayout sdkTextCol = new LinearLayout(requireContext());
            sdkTextCol.setOrientation(LinearLayout.VERTICAL);

            TextView sdkTitle = new TextView(requireContext());
            sdkTitle.setText("SDK & Health Check");
            sdkTitle.setTextColor(0xFFF1F5F9);
            sdkTitle.setTextSize(14f);
            sdkTitle.setTypeface(Typeface.DEFAULT_BOLD);
            sdkTextCol.addView(sdkTitle);

            TextView sdkSub = new TextView(requireContext());
            sdkSub.setText("API 34-37, Desugaring & Build Doctor");
            sdkSub.setTextColor(0xFF8FA0B5);
            sdkSub.setTextSize(11.5f);
            sdkSub.setPadding(0, Math.round(2 * d), 0, 0);
            sdkTextCol.addView(sdkSub);

            sdkRow.addView(sdkTextCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView chevron = new TextView(requireContext());
            chevron.setText("›");
            chevron.setTextColor(0xFF64748B);
            chevron.setTextSize(22f);
            chevron.setPadding(sm, 0, Math.round(2 * d), 0);
            sdkRow.addView(chevron);

            sdkRow.setOnClickListener(v -> {
                String scId = getArguments() != null ? getArguments().getString("sc_id") : "";
                if (getActivity() != null) {
                    dismiss();
                    KhStudioBuildProfileDialog.show(getActivity(), scId);
                }
            });
            card.addView(sdkRow);

            ViewGroup.MarginLayoutParams cardLp = new ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            int sideMargin = Math.round(12 * d);
            cardLp.setMargins(sideMargin, 0, sideMargin, sideMargin);
            container.addView(card, Math.max(0, container.indexOfChild(btnParent)), cardLp);
        }

        binding.btnSave.setOnClickListener(v -> {
            String scId = getArguments() != null ? getArguments().getString("sc_id") : "";
            String jarPath = binding.tilAndroidJar.getEditText() != null && binding.tilAndroidJar.getEditText().getText() != null
                    ? binding.tilAndroidJar.getEditText().getText().toString().trim() : "";
            String classpath = binding.tilClasspath.getEditText() != null && binding.tilClasspath.getEditText().getText() != null
                    ? binding.tilClasspath.getEditText().getText().toString().trim() : "";
            String dexer = getSelectedRadioText(binding.rgDexer, "D8");
            String javaVer = getSelectedRadioText(binding.rgJavaVersion, "11");
            boolean noWarnings = binding.cbNoWarnings.isChecked();
            boolean noHttpLegacy = binding.cbNoHttpLegacy.isChecked();
            boolean enableLogcat = binding.cbEnableLogcat.isChecked();

            List<String> warnings = KhStudioBuildDoctor.validate(jarPath, classpath, dexer, javaVer);
            if (!warnings.isEmpty() && getContext() != null) {
                SketchwareUtil.toast(KhStudioBuildDoctor.formatWarnings(warnings));
            }

            KhStudioBuildProfileManager.saveProfile(
                    getContext(),
                    scId,
                    "D8".equalsIgnoreCase(dexer) ? "Modern" : "Legacy",
                    dexer,
                    javaVer,
                    noWarnings,
                    noHttpLegacy,
                    enableLogcat
            );

            projectSettings.setValues(views);
            dismiss();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void initializeViews() {
        binding.tilAndroidJar.getEditText().setTag(SETTING_ANDROID_JAR_PATH);
        binding.tilClasspath.getEditText().setTag(SETTING_CLASSPATH);
        binding.rgDexer.setTag(SETTING_DEXER);
        binding.rgJavaVersion.setTag(SETTING_JAVA_VERSION);
        binding.cbNoWarnings.setTag(SETTING_NO_WARNINGS);
        binding.cbNoHttpLegacy.setTag(SETTING_NO_HTTP_LEGACY);
        binding.cbEnableLogcat.setTag(SETTING_ENABLE_LOGCAT);

        views[VIEW_ANDROIR_JAR_PATH] = binding.tilAndroidJar.getEditText();
        views[VIEW_CLASS_PATH] = binding.tilClasspath.getEditText();
        views[VIEW_DEXER] = binding.rgDexer;
        views[VIEW_ENABLE_LOGCAT] = binding.cbEnableLogcat;
        views[VIEW_JAVA_VERSION] = binding.rgJavaVersion;
        views[VIEW_NO_HTTP_LEGACY] = binding.cbNoHttpLegacy;
        views[VIEW_NO_WARNINGS] = binding.cbNoWarnings;
    }

    private void setRadioGroupOptions(RadioGroup radioGroup, String[] options, String key, String defaultValue) {
        radioGroup.removeAllViews();
        String value = projectSettings.getValue(key, defaultValue);
        for (String option : options) {
            RadioButton radioButton = new RadioButton(radioGroup.getContext());
            radioButton.setText(option);
            radioButton.setId(View.generateViewId());
            radioButton.setLayoutParams(new RadioGroup.LayoutParams(0, -2, 1f));
            if (value.equals(option)) {
                radioButton.setChecked(true);
            }
            radioButton.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!isChecked) return;
                if (key.equals(SETTING_JAVA_VERSION)) {
                    handleJavaVersionChange(option);
                }
            });
            radioGroup.addView(radioButton);
        }
    }

    private void setCheckboxValue(CheckBox checkBox, String key, boolean defaultValue) {
        String value = projectSettings.getValue(key, defaultValue ? "true" : "false");
        checkBox.setChecked(value.equals("true"));

        checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                if (key.equals(SETTING_NO_HTTP_LEGACY)) {
                    SketchwareUtil.toast(Helper.getResString(R.string.build_no_http_legacy_warning));
                }
            }
        });
    }

    private String getSelectedRadioText(RadioGroup group, String fallback) {
        if (group == null) return fallback;
        int checkedId = group.getCheckedRadioButtonId();
        if (checkedId == -1) return fallback;
        View checked = group.findViewById(checkedId);
        if (checked instanceof RadioButton && ((RadioButton) checked).getText() != null) {
            return ((RadioButton) checked).getText().toString().trim();
        }
        return fallback;
    }

    private static GradientDrawable roundRect(int fillColor, float radiusPx, int strokeColor, float strokeWidthPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0) {
            gd.setStroke(Math.round(strokeWidthPx), strokeColor);
        }
        return gd;
    }
}
