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

import android.os.Bundle;
import pro.sketchware.utility.FileUtil;
import a.a.a.wq;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.besome.sketch.tools.NewKeyStoreActivity;
import java.io.File;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import mod.hey.studios.build.BuildSettings;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.databinding.ProjectConfigLayoutBinding;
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
            com.google.android.material.button.MaterialButton btnAdvanced =
                    new com.google.android.material.button.MaterialButton(
                            requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            String currentMode = projectSettings.getValue(
                    BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_DEBUG);
            File releaseKeyFile = new File(FileUtil.getExternalStorageDir(), wq.D);
            File releaseP12File = new File(releaseKeyFile.getParentFile(), "release_key.p12");

            com.google.android.material.button.MaterialButton btnBuildMode =
                    new com.google.android.material.button.MaterialButton(
                            requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnBuildMode.setAllCaps(false);
            Runnable refreshModeLabel = () -> {
                String mode = projectSettings.getValue(
                        BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_DEBUG);
                boolean hasJks = releaseKeyFile.exists() && releaseKeyFile.length() > 0;
                boolean hasP12 = releaseP12File.exists() && releaseP12File.length() > 0;
                if (BuildSettings.SETTING_BUILD_MODE_RELEASE.equals(mode)) {
                    String keyLabel = hasJks ? "release_key.jks siap" : (hasP12 ? "release_key.p12 siap" : "belum ada key");
                    btnBuildMode.setText("Build Mode: RELEASE (" + keyLabel + ")");
                } else {
                    btnBuildMode.setText("Build Mode: DEBUG (testkey bawaan)");
                }
            };
            refreshModeLabel.run();
            btnBuildMode.setOnClickListener(v -> {
                String mode = projectSettings.getValue(
                        BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_DEBUG);
                boolean hasKey = (releaseKeyFile.exists() && releaseKeyFile.length() > 0)
                        || (releaseP12File.exists() && releaseP12File.length() > 0);
                if (BuildSettings.SETTING_BUILD_MODE_DEBUG.equals(mode)) {
                    if (!hasKey) {
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle("Release Key Belum Ada")
                                .setMessage("File sketchware/keystore/release_key.jks belum ditemukan. Buat keystore rilis dulu?")
                                .setNegativeButton("Batal", null)
                                .setPositiveButton("Buat Keystore", (d, w) -> {
                                    dismiss();
                                    startActivity(new Intent(requireContext(), NewKeyStoreActivity.class));
                                })
                                .show();
                    } else {
                        projectSettings.setValue(BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_RELEASE);
                        refreshModeLabel.run();
                    }
                } else {
                    projectSettings.setValue(BuildSettings.SETTING_BUILD_MODE, BuildSettings.SETTING_BUILD_MODE_DEBUG);
                    refreshModeLabel.run();
                }
            });
            ViewGroup.MarginLayoutParams modeLp = new ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            int modeMargin = Math.round(12 * getResources().getDisplayMetrics().density);
            modeLp.setMargins(modeMargin, 0, modeMargin, modeMargin / 2);
            container.addView(btnBuildMode, Math.max(0, container.indexOfChild(btnParent)), modeLp);

            btnAdvanced.setText("SDK (API 34-37), Desugaring & Health Check");
            btnAdvanced.setAllCaps(false);
            btnAdvanced.setOnClickListener(v -> {
                String scId = getArguments() != null ? getArguments().getString("sc_id") : "";
                if (getActivity() != null) {
                    dismiss();
                    KhStudioBuildProfileDialog.show(getActivity(), scId);
                }
            });
            ViewGroup.MarginLayoutParams mlp = new ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            int m = Math.round(12 * getResources().getDisplayMetrics().density);
            mlp.setMargins(m, 0, m, m);
            container.addView(btnAdvanced, Math.max(0, container.indexOfChild(btnParent)), mlp);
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
}
