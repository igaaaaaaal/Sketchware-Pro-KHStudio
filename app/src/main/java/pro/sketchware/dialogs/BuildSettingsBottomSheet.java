package pro.sketchware.dialogs;

import pro.sketchware.khstudio.ide.KhStudioBuildDoctor;
import pro.sketchware.khstudio.ide.KhStudioBuildProfileManager;
import pro.sketchware.khstudio.ide.KhStudioBuildProfileDialog;
import pro.sketchware.khstudio.ide.KhStudioTheme;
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

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.CompoundButtonCompat;
import androidx.core.widget.ImageViewCompat;

import com.besome.sketch.tools.NewKeyStoreActivity;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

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

    private GradientDrawable sheetBackground;
    private float maxTopRadiusPx = 0f;
    private final float[] currentTopRadius = new float[]{0f};
    private final int[] statusInsetTop = new int[]{0};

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

        Context ctx = requireContext();
        float d = getResources().getDisplayMetrics().density;
        maxTopRadiusPx = 24f * d;
        currentTopRadius[0] = maxTopRadiusPx;

        initializeViews();
        applySheetTheme(ctx, d);
        setupInsets(d);

        binding.noWarnings.setOnClickListener(v -> binding.cbNoWarnings.performClick());
        binding.noHttpLegacy.setOnClickListener(v -> binding.cbNoHttpLegacy.performClick());
        binding.enableLogcat.setOnClickListener(v -> binding.cbEnableLogcat.performClick());

        binding.tilAndroidJar.getEditText().setText(projectSettings.getValue(SETTING_ANDROID_JAR_PATH, ""));
        binding.tilClasspath.getEditText().setText(projectSettings.getValue(SETTING_CLASSPATH, ""));

        setRadioGroupOptions(binding.rgDexer, new String[]{"Dx", "D8"}, SETTING_DEXER, "D8", false);
        setRadioGroupOptions(binding.rgJavaVersion, getAvailableJavaVersions(), SETTING_JAVA_VERSION, "11", true);

        setCheckboxValue(binding.cbNoWarnings, SETTING_NO_WARNINGS, true);
        setCheckboxValue(binding.cbNoHttpLegacy, SETTING_NO_HTTP_LEGACY, false);
        setCheckboxValue(binding.cbEnableLogcat, SETTING_ENABLE_LOGCAT, true);

        binding.btnCancel.setOnClickListener(v -> dismiss());

        buildSigningAdvancedCard(ctx, d);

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
    @SuppressWarnings("deprecation")
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (!(dialog instanceof BottomSheetDialog) || binding == null) return;

        Context ctx = requireContext();
        BottomSheetDialog bsDialog = (BottomSheetDialog) dialog;
        Window window = bsDialog.getWindow();
        if (window != null) {
            boolean dark = KhStudioTheme.isDark(ctx);
            WindowCompat.setDecorFitsSystemWindows(window, false);
            WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, window.getDecorView());
            controller.setAppearanceLightStatusBars(!dark);
            controller.setAppearanceLightNavigationBars(!dark);
            if (Build.VERSION.SDK_INT < 35) {
                window.setStatusBarColor(Color.TRANSPARENT);
                window.setNavigationBarColor(KhStudioTheme.surface(ctx));
            }
        }

        FrameLayout sheet = bsDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet == null) return;

        sheet.setBackgroundColor(Color.TRANSPARENT);
        ViewCompat.setBackgroundTintList(sheet, ColorStateList.valueOf(Color.TRANSPARENT));
        sheet.setPadding(0, 0, 0, 0);

        ViewGroup.LayoutParams sheetLp = sheet.getLayoutParams();
        if (sheetLp != null) {
            sheetLp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            sheet.setLayoutParams(sheetLp);
        }

        BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(sheet);
        int screenH = getResources().getDisplayMetrics().heightPixels;
        behavior.setFitToContents(true);
        behavior.setSkipCollapsed(false);
        behavior.setPeekHeight(Math.round(screenH * 0.68f));
        behavior.setState(BottomSheetBehavior.STATE_COLLAPSED);

        float d = getResources().getDisplayMetrics().density;
        behavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View bottomSheet, int newState) {
                updateCornerMorph(bottomSheet, newState == BottomSheetBehavior.STATE_EXPANDED ? 1f : -2f, d);
            }

            @Override
            public void onSlide(@NonNull View bottomSheet, float slideOffset) {
                updateCornerMorph(bottomSheet, slideOffset, d);
            }
        });

        sheet.post(() -> {
            if (binding != null) {
                updateCornerMorph(sheet, behavior.getState() == BottomSheetBehavior.STATE_EXPANDED ? 1f : 0f, d);
            }
        });
    }

    private void updateCornerMorph(View bottomSheet, float slideOffset, float d) {
        if (binding == null || sheetBackground == null) return;

        float morphZone = 80f * d;
        float topGap;
        if (slideOffset == 1f && bottomSheet.getTop() <= statusInsetTop[0] + Math.round(4f * d)) {
            topGap = 0f;
        } else if (slideOffset < 0f && slideOffset != -2f) {
            topGap = morphZone;
        } else {
            topGap = Math.max(0f, bottomSheet.getTop() - statusInsetTop[0]);
        }

        float frac = Math.min(1f, topGap / morphZone);
        float radius = maxTopRadiusPx * frac;
        currentTopRadius[0] = radius;

        sheetBackground.setCornerRadii(new float[]{radius, radius, radius, radius, 0f, 0f, 0f, 0f});
        binding.sheetRoot.invalidateOutline();

        int dynTopPad = Math.round(statusInsetTop[0] * (1f - frac));
        if (binding.sheetRoot.getPaddingTop() != dynTopPad) {
            binding.sheetRoot.setPadding(0, dynTopPad, 0, 0);
        }
    }

    private void applySheetTheme(Context ctx, float d) {
        int bg = KhStudioTheme.bg(ctx);
        int surface = KhStudioTheme.surface(ctx);
        int surfaceAlt = KhStudioTheme.surfaceAlt(ctx);
        int border = KhStudioTheme.border(ctx);
        int textPrimary = KhStudioTheme.textPrimary(ctx);
        int textSecondary = KhStudioTheme.textSecondary(ctx);
        int textMuted = KhStudioTheme.textMuted(ctx);
        int accent = KhStudioTheme.accent(ctx);
        int greenText = KhStudioTheme.greenText(ctx);

        // Background rounded atas dinamis + clipping outline
        sheetBackground = new GradientDrawable();
        sheetBackground.setColor(bg);
        sheetBackground.setCornerRadii(new float[]{
                maxTopRadiusPx, maxTopRadiusPx, maxTopRadiusPx, maxTopRadiusPx, 0f, 0f, 0f, 0f
        });
        binding.sheetRoot.setBackground(sheetBackground);
        binding.sheetRoot.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                int r = Math.round(currentTopRadius[0]);
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight() + r, r);
            }
        });
        binding.sheetRoot.setClipToOutline(true);

        ImageViewCompat.setImageTintList(binding.dragHandle, ColorStateList.valueOf(KhStudioTheme.borderStrong(ctx)));
        binding.title.setTextColor(textPrimary);
        binding.subtitle.setTextColor(textSecondary);

        // Section cards
        GradientDrawable card1 = KhStudioTheme.roundRect(surface, border, Math.max(1, Math.round(d)), Math.round(16 * d));
        GradientDrawable card2 = KhStudioTheme.roundRect(surface, border, Math.max(1, Math.round(d)), Math.round(16 * d));
        GradientDrawable card3 = KhStudioTheme.roundRect(surface, border, Math.max(1, Math.round(d)), Math.round(16 * d));
        binding.cardToolchain.setBackground(card1);
        binding.cardClasspath.setBackground(card2);
        binding.cardDiagnostics.setBackground(card3);

        // Headers & labels
        binding.hdrToolchain.setTextColor(accent);
        binding.hdrClasspath.setTextColor(accent);
        binding.hdrDiagnostics.setTextColor(accent);

        binding.titleDexer.setTextColor(textPrimary);
        binding.titleJavaVersion.setTextColor(textPrimary);
        binding.badgeDexer.setTextColor(greenText);
        binding.badgeJava.setTextColor(greenText);

        binding.labelNoWarnings.setTextColor(textPrimary);
        binding.labelNoHttpLegacy.setTextColor(textPrimary);
        binding.labelEnableLogcat.setTextColor(textPrimary);

        // Dividers
        binding.divToolchain.setBackgroundColor(border);
        binding.divDiag1.setBackgroundColor(border);
        binding.divDiag2.setBackgroundColor(border);
        binding.divFooter.setBackgroundColor(border);

        // CheckBoxes
        ColorStateList toggleTint = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{accent, textSecondary}
        );
        CompoundButtonCompat.setButtonTintList(binding.cbNoWarnings, toggleTint);
        CompoundButtonCompat.setButtonTintList(binding.cbNoHttpLegacy, toggleTint);
        CompoundButtonCompat.setButtonTintList(binding.cbEnableLogcat, toggleTint);

        // Input fields
        styleTextInput(binding.tilAndroidJar, surfaceAlt, border, accent, textPrimary, textSecondary, textMuted, d);
        styleTextInput(binding.tilClasspath, surfaceAlt, border, accent, textPrimary, textSecondary, textMuted, d);

        // Sticky footer bar & buttons
        binding.bottomActionBar.setBackgroundColor(surface);
        if (binding.btnCancel instanceof MaterialButton) {
            MaterialButton cancelBtn = (MaterialButton) binding.btnCancel;
            cancelBtn.setBackgroundTintList(ColorStateList.valueOf(surfaceAlt));
            cancelBtn.setStrokeColor(ColorStateList.valueOf(border));
            cancelBtn.setStrokeWidth(Math.max(1, Math.round(d)));
            cancelBtn.setTextColor(textPrimary);
        } else {
            ViewCompat.setBackgroundTintList(binding.btnCancel, ColorStateList.valueOf(surfaceAlt));
            binding.btnCancel.setTextColor(textPrimary);
        }

        if (binding.btnSave instanceof MaterialButton) {
            MaterialButton saveBtn = (MaterialButton) binding.btnSave;
            saveBtn.setBackgroundTintList(ColorStateList.valueOf(accent));
            saveBtn.setTextColor(Color.WHITE);
        } else {
            ViewCompat.setBackgroundTintList(binding.btnSave, ColorStateList.valueOf(accent));
            binding.btnSave.setTextColor(Color.WHITE);
        }
    }

    private void styleTextInput(
            TextInputLayout til,
            int boxBg,
            int border,
            int accent,
            int textPrimary,
            int textSecondary,
            int textMuted,
            float d
    ) {
        if (til == null) return;
        float r = 12f * d;
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        til.setBoxBackgroundColor(boxBg);
        til.setBoxCornerRadii(r, r, r, r);
        ColorStateList strokeStates = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_focused},
                        new int[]{}
                },
                new int[]{accent, border}
        );
        til.setBoxStrokeColorStateList(strokeStates);
        til.setDefaultHintTextColor(ColorStateList.valueOf(textSecondary));
        til.setHintTextColor(ColorStateList.valueOf(accent));
        if (til.getEditText() != null) {
            til.getEditText().setTextColor(textPrimary);
            til.getEditText().setHintTextColor(textMuted);
        }
    }

    private void setupInsets(float d) {
        int basePadH = Math.round(16 * d);
        int basePadV = Math.round(12 * d);
        ViewCompat.setOnApplyWindowInsetsListener(binding.sheetRoot, (v, insets) -> {
            Insets status = insets.getInsets(WindowInsetsCompat.Type.statusBars());
            Insets nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());

            statusInsetTop[0] = status.top;
            int bottomInset = Math.max(nav.bottom, ime.bottom);
            if (binding != null) {
                binding.bottomActionBar.setPadding(basePadH, basePadV, basePadH, basePadV + bottomInset);
                View parentSheet = v.getParent() instanceof View ? (View) v.getParent() : null;
                if (parentSheet != null) {
                    updateCornerMorph(parentSheet, -2f, d);
                }
            }
            return insets;
        });
    }

    private void buildSigningAdvancedCard(Context ctx, float d) {
        binding.signingCardSlot.removeAllViews();

        int pad = Math.round(16 * d);
        int sm = Math.round(8 * d);
        boolean dark = KhStudioTheme.isDark(ctx);

        int surface = KhStudioTheme.surface(ctx);
        int border = KhStudioTheme.border(ctx);
        int textPrimary = KhStudioTheme.textPrimary(ctx);
        int textSecondary = KhStudioTheme.textSecondary(ctx);
        int textMuted = KhStudioTheme.textMuted(ctx);
        int accent = KhStudioTheme.accent(ctx);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(surface, 16 * d, border, Math.max(1, d)));
        card.setPadding(pad, pad, pad, Math.round(10 * d));

        TextView sectionHeader = new TextView(ctx);
        sectionHeader.setText("SIGNING & ADVANCED PROFILE");
        sectionHeader.setTextColor(accent);
        sectionHeader.setTextSize(11f);
        sectionHeader.setTypeface(Typeface.DEFAULT_BOLD);
        sectionHeader.setLetterSpacing(0.06f);
        sectionHeader.setPadding(0, 0, 0, sm);
        card.addView(sectionHeader);

        // Row 1: Build Mode (DEBUG / RELEASE)
        LinearLayout modeRow = new LinearLayout(ctx);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);
        modeRow.setPadding(0, sm, 0, sm);
        modeRow.setBackground(KhStudioTheme.rippleRect(ctx, Color.TRANSPARENT, 0, 0, Math.round(10 * d)));
        modeRow.setClickable(true);
        modeRow.setFocusable(true);

        LinearLayout modeTextCol = new LinearLayout(ctx);
        modeTextCol.setOrientation(LinearLayout.VERTICAL);

        TextView modeTitle = new TextView(ctx);
        modeTitle.setText("Build Mode");
        modeTitle.setTextColor(textPrimary);
        modeTitle.setTextSize(14f);
        modeTitle.setTypeface(Typeface.DEFAULT_BOLD);
        modeTextCol.addView(modeTitle);

        TextView modeSub = new TextView(ctx);
        modeSub.setTextColor(textSecondary);
        modeSub.setTextSize(11.5f);
        modeSub.setPadding(0, Math.round(2 * d), 0, 0);
        modeTextCol.addView(modeSub);

        modeRow.addView(modeTextCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView modeBadge = new TextView(ctx);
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
                    modeBadge.setTextColor(KhStudioTheme.greenText(ctx));
                    modeBadge.setBackground(roundRect(
                            KhStudioTheme.greenBg(ctx), 16 * d, KhStudioTheme.greenBorder(ctx), Math.max(1, d)));
                    modeSub.setText("Keystore: " + activeName + " siap");
                } else {
                    modeBadge.setText("NO KEY");
                    modeBadge.setTextColor(dark ? 0xFFFCD34D : 0xFFB45309);
                    modeBadge.setBackground(roundRect(
                            dark ? 0xFF2E2411 : 0xFFFEF3C7, 16 * d,
                            dark ? 0xFF6B4F1D : 0xFFFCD34D, Math.max(1, d)));
                    modeSub.setText("Belum ada keystore (.p12 / .pfx / .bks / .jks)");
                }
            } else {
                modeBadge.setText("DEBUG");
                modeBadge.setTextColor(KhStudioTheme.blueText(ctx));
                modeBadge.setBackground(roundRect(
                        KhStudioTheme.blueBg(ctx), 16 * d, KhStudioTheme.blueBorder(ctx), Math.max(1, d)));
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

        View divider = new View(ctx);
        divider.setBackgroundColor(border);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(d)));
        divLp.topMargin = Math.round(4 * d);
        divLp.bottomMargin = Math.round(4 * d);
        card.addView(divider, divLp);

        // Row 2: SDK & Health Check
        LinearLayout sdkRow = new LinearLayout(ctx);
        sdkRow.setOrientation(LinearLayout.HORIZONTAL);
        sdkRow.setGravity(Gravity.CENTER_VERTICAL);
        sdkRow.setPadding(0, sm, 0, Math.round(4 * d));
        sdkRow.setBackground(KhStudioTheme.rippleRect(ctx, Color.TRANSPARENT, 0, 0, Math.round(10 * d)));
        sdkRow.setClickable(true);
        sdkRow.setFocusable(true);

        LinearLayout sdkTextCol = new LinearLayout(ctx);
        sdkTextCol.setOrientation(LinearLayout.VERTICAL);

        TextView sdkTitle = new TextView(ctx);
        sdkTitle.setText("SDK & Health Check");
        sdkTitle.setTextColor(textPrimary);
        sdkTitle.setTextSize(14f);
        sdkTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sdkTextCol.addView(sdkTitle);

        TextView sdkSub = new TextView(ctx);
        sdkSub.setText("API 34-37, Desugaring & Build Doctor");
        sdkSub.setTextColor(textSecondary);
        sdkSub.setTextSize(11.5f);
        sdkSub.setPadding(0, Math.round(2 * d), 0, 0);
        sdkTextCol.addView(sdkSub);

        sdkRow.addView(sdkTextCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView chevron = new TextView(ctx);
        chevron.setText("›");
        chevron.setTextColor(textMuted);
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

        binding.signingCardSlot.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        sheetBackground = null;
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

    private void setRadioGroupOptions(RadioGroup radioGroup, String[] options, String key, String defaultValue, boolean compact) {
        radioGroup.removeAllViews();
        Context ctx = radioGroup.getContext();
        float d = getResources().getDisplayMetrics().density;
        int textPrimary = KhStudioTheme.textPrimary(ctx);
        int textSecondary = KhStudioTheme.textSecondary(ctx);
        int accent = KhStudioTheme.accent(ctx);

        ColorStateList radioTint = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{accent, textSecondary}
        );

        String value = projectSettings.getValue(key, defaultValue);
        for (String option : options) {
            RadioButton radioButton = new RadioButton(ctx);
            radioButton.setText(option);
            radioButton.setTextColor(textPrimary);
            radioButton.setTextSize(compact ? 11.5f : 13.5f);
            radioButton.setSingleLine(true);
            radioButton.setGravity(Gravity.CENTER_VERTICAL);
            radioButton.setMinWidth(0);
            radioButton.setMinimumWidth(0);
            radioButton.setPadding(Math.round(1 * d), Math.round(6 * d), Math.round(2 * d), Math.round(6 * d));
            CompoundButtonCompat.setButtonTintList(radioButton, radioTint);
            radioButton.setId(View.generateViewId());
            radioButton.setLayoutParams(new RadioGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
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
