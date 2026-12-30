package mod.jbk.editor.manage.library;

import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.util.Pair;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.CompoundButtonCompat;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.transition.TransitionManager;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.transition.MaterialFadeThrough;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import a.a.a.MA;
import mod.hey.studios.util.Helper;
import mod.jbk.build.BuiltInLibraries;
import mod.jbk.util.LogUtil;
import pro.sketchware.R;
import pro.sketchware.databinding.DialogSelectLibrariesBinding;
import pro.sketchware.databinding.ManageLibraryExcludeBuiltinLibrariesBinding;
import pro.sketchware.khstudio.ide.KhStudioTheme;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;

public class ExcludeBuiltInLibrariesActivity extends BaseAppCompatActivity {
    private static final String TAG = "ExcludeBuiltInLibraries";
    private static final int MENU_RESET_ID = 1001;

    private static final String KEY_SC_ID = "sc_id";
    private static final String KEY_ENABLED = "isExcludingEnabled";
    private static final String KEY_EXCLUDED_NAMES = "excludedLibraryNames";
    private static final String KEY_ORIG_ENABLED = "origExcludingEnabled";
    private static final String KEY_ORIG_NAMES = "origExcludedLibraryNames";

    private ManageLibraryExcludeBuiltinLibrariesBinding binding;
    private String sc_id;
    private boolean isExcludingEnabled;
    private List<BuiltInLibraries.BuiltInLibrary> excludedLibraries = new ArrayList<>();
    private Pair<Boolean, List<BuiltInLibraries.BuiltInLibrary>> config;
    private boolean updatingSwitch;
    private boolean isSaving;

    private static File getConfigPath(String sc_id) {
        return new File(Environment.getExternalStorageDirectory(),
                ".khstudio" + File.separator + "data" + File.separator + sc_id + File.separator + "excluded_library");
    }

    private static void saveConfig(String sc_id, boolean isExcludingEnabled, List<BuiltInLibraries.BuiltInLibrary> excludedLibraries) {
        if (TextUtils.isEmpty(sc_id)) {
            throw new IllegalArgumentException("sc_id is empty");
        }
        List<String> excludedLibraryNames = excludedLibraries.stream()
                .filter(Objects::nonNull)
                .map(BuiltInLibraries.BuiltInLibrary::getName)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
        Pair<Boolean, List<String>> config = new Pair<>(isExcludingEnabled, excludedLibraryNames);
        FileUtil.writeFile(getConfigPath(sc_id).getAbsolutePath(), new Gson().toJson(config));
    }

    @Nullable
    private static Pair<Boolean, List<BuiltInLibraries.BuiltInLibrary>> readConfig(String sc_id) {
        if (TextUtils.isEmpty(sc_id)) {
            return null;
        }
        File configPath = getConfigPath(sc_id);
        if (configPath.isFile()) {
            String content = FileUtil.readFile(configPath.getAbsolutePath());

            String errorMessage;
            try {
                Pair<Boolean, List<String>> config = new Gson().fromJson(content, new TypeToken<>() {
                });
                if (config != null && config.first != null && config.second != null) {
                    List<BuiltInLibraries.BuiltInLibrary> libraries = config.second.stream()
                            .filter(Objects::nonNull)
                            .map(s -> {
                                Optional<BuiltInLibraries.BuiltInLibrary> library = BuiltInLibraries.BuiltInLibrary.ofName(s);
                                return library.orElse(null);
                            })
                            .filter(Objects::nonNull)
                            .distinct()
                            .collect(Collectors.toList());
                    return new Pair<>(config.first, libraries);
                }
                errorMessage = "read config was null or incomplete";
            } catch (Exception e) {
                errorMessage = Log.getStackTraceString(e);
            }

            LogUtil.e(TAG, "Couldn't parse config: " + errorMessage);
        }
        return null;
    }

    public static boolean isExcludingEnabled(String sc_id) {
        Pair<Boolean, List<BuiltInLibraries.BuiltInLibrary>> config = readConfig(sc_id);
        return config != null && Boolean.TRUE.equals(config.first);
    }

    @NonNull
    public static List<BuiltInLibraries.BuiltInLibrary> getExcludedLibraries(String sc_id) {
        Pair<Boolean, List<BuiltInLibraries.BuiltInLibrary>> config = readConfig(sc_id);
        return config != null ? new ArrayList<>(config.second) : Collections.emptyList();
    }

    @DrawableRes
    public static int getItemIcon() {
        return R.drawable.ic_mtrl_tune;
    }

    public static String getItemTitle() {
        return Helper.getResString(R.string.msg_exclude_built_in_libraries);
    }

    public static String getDefaultItemDescription() {
        return Helper.getResString(R.string.exclude_built_in_libraries_use_custom_library_versions);
    }

    public static String getSelectedLibrariesItemDescription() {
        return Helper.getResString(R.string.exclude_built_in_libraries_builtin_libraries_excluded);
    }

    private static List<BuiltInLibraries.BuiltInLibrary> namesToLibraries(@Nullable ArrayList<String> names) {
        List<BuiltInLibraries.BuiltInLibrary> result = new ArrayList<>();
        if (names == null) return result;
        for (String name : names) {
            if (name == null) continue;
            BuiltInLibraries.BuiltInLibrary.ofName(name).ifPresent(lib -> {
                if (!result.contains(lib)) {
                    result.add(lib);
                }
            });
        }
        return result;
    }

    private static ArrayList<String> librariesToNames(List<BuiltInLibraries.BuiltInLibrary> libraries) {
        ArrayList<String> names = new ArrayList<>(libraries.size());
        for (BuiltInLibraries.BuiltInLibrary lib : libraries) {
            if (lib != null) {
                names.add(lib.getName());
            }
        }
        return names;
    }

    private static int contrastText(int bgColor) {
        return ColorUtils.calculateLuminance(bgColor) > 0.55 ? Color.parseColor("#111318") : Color.WHITE;
    }

    private static void styleSwitch(MaterialSwitch sw, Context ctx) {
        int accent = KhStudioTheme.accent(ctx);
        int onAccent = contrastText(accent);
        int surfaceAlt = KhStudioTheme.surfaceAlt(ctx);
        int borderStrong = KhStudioTheme.borderStrong(ctx);
        int textMuted = KhStudioTheme.textMuted(ctx);

        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        sw.setThumbTintList(new ColorStateList(states, new int[]{onAccent, textMuted}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{accent, surfaceAlt}));
        sw.setTrackDecorationTintList(new ColorStateList(states, new int[]{accent, borderStrong}));
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        if (!isStoragePermissionGranted()) {
            finish();
            return;
        }

        binding = ManageLibraryExcludeBuiltinLibrariesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState == null) {
            sc_id = getIntent() != null ? getIntent().getStringExtra(KEY_SC_ID) : null;
        } else {
            sc_id = savedInstanceState.getString(KEY_SC_ID);
        }

        if (TextUtils.isEmpty(sc_id)) {
            finish();
            return;
        }

        applyWindowInsets();

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(true);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.msg_exclude_built_in_libraries);
        }
        binding.toolbar.setNavigationOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());

        applyKhStudioTheme();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isSaving) return;
                if (!hasUnsavedChanges()) {
                    finish();
                } else {
                    isSaving = true;
                    k();
                    try {
                        new SaveConfigTask(ExcludeBuiltInLibrariesActivity.this).execute();
                    } catch (Exception e) {
                        isSaving = false;
                        onSaveError(e);
                    }
                }
            }
        });

        binding.tvEnable.setText(Helper.getResString(R.string.design_library_settings_title_enabled));
        binding.excludeLibrary.setOnClickListener(v -> showSelectBuiltInLibrariesDialog());
        binding.layoutSwitchCard.setOnClickListener(v -> binding.libSwitch.setChecked(!binding.libSwitch.isChecked()));

        if (savedInstanceState == null) {
            Pair<Boolean, List<BuiltInLibraries.BuiltInLibrary>> loaded = readConfig(sc_id);
            if (loaded != null) {
                isExcludingEnabled = Boolean.TRUE.equals(loaded.first);
                excludedLibraries = new ArrayList<>(loaded.second);
            } else {
                isExcludingEnabled = false;
                excludedLibraries = new ArrayList<>();
            }
            config = new Pair<>(isExcludingEnabled, new ArrayList<>(excludedLibraries));
        } else {
            isExcludingEnabled = savedInstanceState.getBoolean(KEY_ENABLED, false);
            excludedLibraries = namesToLibraries(savedInstanceState.getStringArrayList(KEY_EXCLUDED_NAMES));
            boolean origEnabled = savedInstanceState.getBoolean(KEY_ORIG_ENABLED, false);
            List<BuiltInLibraries.BuiltInLibrary> origLibs = namesToLibraries(savedInstanceState.getStringArrayList(KEY_ORIG_NAMES));
            config = new Pair<>(origEnabled, origLibs);
        }

        binding.libSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingSwitch) return;
            isExcludingEnabled = isChecked;
            refresh();
        });

        refresh();
    }

    private void applyKhStudioTheme() {
        KhStudioTheme.applySystemBars(getWindow(), this);

        int bg = KhStudioTheme.bg(this);
        int surface = KhStudioTheme.surface(this);
        int border = KhStudioTheme.border(this);
        int textPrimary = KhStudioTheme.textPrimary(this);
        int textSecondary = KhStudioTheme.textSecondary(this);
        int accent = KhStudioTheme.accent(this);
        int onAccent = contrastText(accent);
        int ripple = KhStudioTheme.ripple(this);
        int blueBg = KhStudioTheme.blueBg(this);
        int blueBorder = KhStudioTheme.blueBorder(this);
        int blueText = KhStudioTheme.blueText(this);
        int redBg = KhStudioTheme.redBg(this);
        int redBorder = KhStudioTheme.redBorder(this);
        int redText = KhStudioTheme.redText(this);

        binding.getRoot().setBackgroundColor(bg);
        binding.appBarLayout.setBackgroundColor(bg);
        binding.toolbar.setBackgroundColor(bg);
        binding.toolbar.setTitleTextColor(textPrimary);
        binding.toolbar.setNavigationIconTint(textPrimary);

        binding.layoutSwitchCard.setCardBackgroundColor(surface);
        binding.layoutSwitchCard.setStrokeColor(border);
        binding.layoutSwitchCard.setStrokeWidth(KhStudioTheme.dp(this, 1));
        binding.layoutSwitchCard.setRippleColor(ColorStateList.valueOf(ripple));
        binding.tvEnable.setTextColor(textPrimary);
        binding.tvSwitchSubtitle.setTextColor(textSecondary);
        styleSwitch(binding.libSwitch, this);

        if (binding.noContent.getChildCount() > 0 && binding.noContent.getChildAt(0) instanceof TextView) {
            ((TextView) binding.noContent.getChildAt(0)).setTextColor(textPrimary);
        }
        if (binding.noContent.getChildCount() > 1 && binding.noContent.getChildAt(1) instanceof TextView) {
            ((TextView) binding.noContent.getChildAt(1)).setTextColor(textSecondary);
        }

        binding.tvTitle.setTextColor(textPrimary);
        binding.tvExcludedCount.setBackground(
                KhStudioTheme.roundRect(blueBg, blueBorder, KhStudioTheme.dp(this, 1), KhStudioTheme.dp(this, 99)));
        binding.tvExcludedCount.setTextColor(blueText);

        binding.excludedLibrariesCard.setCardBackgroundColor(surface);
        binding.excludedLibrariesCard.setStrokeColor(border);
        binding.excludedLibrariesCard.setStrokeWidth(KhStudioTheme.dp(this, 1));
        binding.itemDesc.setTextColor(textPrimary);

        binding.warningCard.setCardBackgroundColor(redBg);
        binding.warningCard.setStrokeColor(redBorder);
        binding.warningCard.setStrokeWidth(KhStudioTheme.dp(this, 1));
        if (binding.warningCard.getChildCount() > 0 && binding.warningCard.getChildAt(0) instanceof TextView) {
            TextView warnTv = (TextView) binding.warningCard.getChildAt(0);
            warnTv.setTextColor(redText);
            TextViewCompat.setCompoundDrawableTintList(warnTv, ColorStateList.valueOf(redText));
        }

        binding.excludeLibrary.setBackgroundTintList(ColorStateList.valueOf(accent));
        binding.excludeLibrary.setTextColor(onAccent);
        binding.excludeLibrary.setIconTint(ColorStateList.valueOf(onAccent));
        binding.excludeLibrary.setRippleColor(ColorStateList.valueOf(ripple));
    }

    private void applyWindowInsets() {
        final int appBarTop = binding.appBarLayout.getPaddingTop();
        final int appBarLeft = binding.appBarLayout.getPaddingLeft();
        final int appBarRight = binding.appBarLayout.getPaddingRight();
        ViewCompat.setOnApplyWindowInsetsListener(binding.appBarLayout, (v, i) -> {
            Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(appBarLeft + insets.left, appBarTop + insets.top, appBarRight + insets.right, v.getPaddingBottom());
            return i;
        });

        final int scrollBottom = binding.scrollView.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.scrollView, (v, i) -> {
            Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), scrollBottom + insets.bottom);
            return i;
        });

        ViewGroup.MarginLayoutParams fabLp = (ViewGroup.MarginLayoutParams) binding.excludeLibrary.getLayoutParams();
        final int fabBottom = fabLp.bottomMargin;
        final int fabEnd = fabLp.getMarginEnd();
        ViewCompat.setOnApplyWindowInsetsListener(binding.excludeLibrary, (v, i) -> {
            Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            fabLp.bottomMargin = fabBottom + insets.bottom;
            fabLp.setMarginEnd(fabEnd + insets.right);
            v.setLayoutParams(fabLp);
            return i;
        });
    }

    private boolean hasUnsavedChanges() {
        if (config == null) return true;
        if (!Boolean.valueOf(isExcludingEnabled).equals(config.first)) return true;
        Set<BuiltInLibraries.BuiltInLibrary> origSet = new HashSet<>(config.second);
        Set<BuiltInLibraries.BuiltInLibrary> currSet = new HashSet<>(excludedLibraries);
        return !origSet.equals(currSet);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        Drawable icon = AppCompatResources.getDrawable(this, R.drawable.history_24px);
        if (icon != null) {
            icon = DrawableCompat.wrap(icon.mutate());
            DrawableCompat.setTint(icon, KhStudioTheme.textPrimary(this));
        }
        menu.add(Menu.NONE, MENU_RESET_ID, Menu.NONE, R.string.common_word_reset)
                .setIcon(icon)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem menuItem) {
        if (menuItem.getItemId() == MENU_RESET_ID) {
            showResetDialog();
            return true;
        }
        return super.onOptionsItemSelected(menuItem);
    }

    private void onSaveError(Throwable throwable) {
        String errorMessage = Helper.getResString(R.string.exclude_built_in_libraries_couldnt_save_configuration, throwable.getMessage());
        LogUtil.e(TAG, errorMessage, throwable);
        onSaveError(errorMessage);
    }

    private void onSaveError(String errorMessage) {
        isSaving = false;
        SketchwareUtil.toastError(errorMessage);
        h();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(KEY_SC_ID, sc_id);
        outState.putBoolean(KEY_ENABLED, isExcludingEnabled);
        outState.putStringArrayList(KEY_EXCLUDED_NAMES, librariesToNames(excludedLibraries));
        outState.putBoolean(KEY_ORIG_ENABLED, config != null && Boolean.TRUE.equals(config.first));
        outState.putStringArrayList(KEY_ORIG_NAMES, config != null ? librariesToNames(config.second) : new ArrayList<>());
        super.onSaveInstanceState(outState);
    }

    private void refresh() {
        updatingSwitch = true;
        binding.libSwitch.setChecked(isExcludingEnabled);
        updatingSwitch = false;

        binding.layoutSwitchCard.setStrokeColor(
                isExcludingEnabled ? KhStudioTheme.accent(this) : KhStudioTheme.border(this));

        if (isExcludingEnabled) {
            binding.excludeLibrary.show();
        } else {
            binding.excludeLibrary.hide();
        }

        List<String> sortedNames = excludedLibraries.stream()
                .filter(Objects::nonNull)
                .map(BuiltInLibraries.BuiltInLibrary::getName)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());

        boolean hasVisibleExcluded = isExcludingEnabled && !sortedNames.isEmpty();

        if (!isExcludingEnabled) {
            binding.tvSwitchSubtitle.setText("Using default built-in libraries");
        } else if (sortedNames.isEmpty()) {
            binding.tvSwitchSubtitle.setText("Enabled — tap below to exclude libraries");
        } else {
            int n = sortedNames.size();
            binding.tvSwitchSubtitle.setText(n + (n == 1 ? " library excluded" : " libraries excluded"));
        }

        int totalKnown = BuiltInLibraries.KNOWN_BUILT_IN_LIBRARIES.length;
        binding.tvExcludedCount.setText(sortedNames.size() + " / " + totalKnown);

        String formatted = sortedNames.stream()
                .map(name -> "• " + name)
                .collect(Collectors.joining("\n"));

        TransitionManager.endTransitions(binding.content);
        MaterialFadeThrough transition = new MaterialFadeThrough();
        TransitionManager.beginDelayedTransition(binding.content, transition);

        binding.actualContent.setVisibility(hasVisibleExcluded ? View.VISIBLE : View.GONE);
        binding.noContent.setVisibility(hasVisibleExcluded ? View.GONE : View.VISIBLE);
        binding.itemDesc.setText(formatted);
    }

    private void tintDialogButtons(AlertDialog alert, int positiveColor) {
        Button pos = alert.getButton(DialogInterface.BUTTON_POSITIVE);
        Button neg = alert.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (pos != null) pos.setTextColor(positiveColor);
        if (neg != null) neg.setTextColor(KhStudioTheme.textSecondary(this));
    }

    private void showResetDialog() {
        AlertDialog alert = new MaterialAlertDialogBuilder(this)
                .setIcon(R.drawable.rollback_96)
                .setTitle(R.string.common_word_reset)
                .setMessage(R.string.msg_reset_excluded_built_in_libraries)
                .setPositiveButton(R.string.common_word_reset, (d, which) -> {
                    try {
                        saveConfig(sc_id, false, Collections.emptyList());
                        isExcludingEnabled = false;
                        excludedLibraries = new ArrayList<>();
                        config = new Pair<>(false, new ArrayList<>());
                        setResult(RESULT_OK);
                        refresh();
                    } catch (Exception e) {
                        onSaveError(e);
                    }
                    d.dismiss();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
        tintDialogButtons(alert, KhStudioTheme.redText(this));
    }

    private void showSelectBuiltInLibrariesDialog() {
        DialogSelectLibrariesBinding dialogBinding = DialogSelectLibrariesBinding.inflate(getLayoutInflater());

        int accent = KhStudioTheme.accent(this);
        int border = KhStudioTheme.border(this);
        int surfaceAlt = KhStudioTheme.surfaceAlt(this);
        int textPrimary = KhStudioTheme.textPrimary(this);
        int textSecondary = KhStudioTheme.textSecondary(this);
        int textMuted = KhStudioTheme.textMuted(this);

        dialogBinding.searchInputLayout.setBoxBackgroundColor(surfaceAlt);
        dialogBinding.searchInputLayout.setBoxStrokeColorStateList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_focused}, new int[]{}},
                new int[]{accent, border}
        ));
        dialogBinding.searchInputLayout.setDefaultHintTextColor(ColorStateList.valueOf(textMuted));
        dialogBinding.searchInputLayout.setHintTextColor(ColorStateList.valueOf(accent));
        dialogBinding.searchInputLayout.setStartIconTintList(ColorStateList.valueOf(textMuted));
        dialogBinding.searchInputLayout.setEndIconTintList(ColorStateList.valueOf(textMuted));
        dialogBinding.searchInput.setTextColor(textPrimary);
        dialogBinding.searchInput.setHintTextColor(textMuted);
        dialogBinding.tvSelectedCount.setTextColor(textSecondary);
        dialogBinding.btnClearSelection.setTextColor(accent);
        dialogBinding.tvEmptyDialog.setTextColor(textMuted);

        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setTitle(R.string.title_select_built_in_libraries);

        dialogBinding.recyclerView.setVerticalScrollBarEnabled(true);
        dialogBinding.recyclerView.setScrollbarFadingEnabled(false);
        dialogBinding.recyclerView.setLayoutManager(new LinearLayoutManager(this));

        BuiltInLibraryAdapter adapter = new BuiltInLibraryAdapter(excludedLibraries);
        adapter.setHasStableIds(true);
        dialogBinding.recyclerView.setAdapter(adapter);

        Runnable updateDialogState = () -> {
            int selCount = adapter.getSelectedCount();
            dialogBinding.tvSelectedCount.setText(selCount + " selected");
            dialogBinding.btnClearSelection.setVisibility(selCount > 0 ? View.VISIBLE : View.GONE);
            boolean isEmpty = adapter.getItemCount() == 0;
            dialogBinding.tvEmptyDialog.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            dialogBinding.recyclerView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        };
        adapter.setOnSelectionChangedListener(updateDialogState);
        updateDialogState.run();

        dialogBinding.btnClearSelection.setOnClickListener(v -> adapter.clearSelection());

        dialogBinding.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s != null ? s.toString() : "");
                updateDialogState.run();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        dialog.setView(dialogBinding.getRoot());
        dialog.setPositiveButton(R.string.common_word_save, (d, which) -> {
            excludedLibraries = adapter.getSelectedBuiltInLibraries();
            d.dismiss();
            refresh();
        });
        dialog.setNegativeButton(R.string.common_word_cancel, null);
        AlertDialog alert = dialog.show();
        tintDialogButtons(alert, accent);
    }

    private static class SaveConfigTask extends MA {
        private final WeakReference<ExcludeBuiltInLibrariesActivity> activityRef;

        public SaveConfigTask(ExcludeBuiltInLibrariesActivity activity) {
            super(activity);
            this.activityRef = new WeakReference<>(activity);
            activity.a(this);
        }

        @Override
        public void a() {
            ExcludeBuiltInLibrariesActivity act = activityRef.get();
            if (act == null || act.isFinishing() || act.isDestroyed()) return;
            act.isSaving = false;
            act.h();
            act.setResult(RESULT_OK);
            act.finish();
        }

        @Override
        public void a(String s) {
            ExcludeBuiltInLibrariesActivity act = activityRef.get();
            if (act == null || act.isFinishing() || act.isDestroyed()) return;
            act.onSaveError(Helper.getResString(R.string.exclude_built_in_libraries_couldnt_save_configuration, s));
        }

        @Override
        public void b() {
            ExcludeBuiltInLibrariesActivity act = activityRef.get();
            if (act == null) return;
            saveConfig(act.sc_id, act.isExcludingEnabled, act.excludedLibraries);
        }
    }

    private static class BuiltInLibraryAdapter extends RecyclerView.Adapter<BuiltInLibraryAdapter.ViewHolder> {
        private final List<BuiltInLibraries.BuiltInLibrary> libraries;
        private final Map<String, Integer> stableIds = new HashMap<>();
        private final Set<String> selectedNames = new LinkedHashSet<>();
        private List<BuiltInLibraries.BuiltInLibrary> filteredLibraries;
        private @Nullable Runnable onSelectionChangedListener;

        public BuiltInLibraryAdapter(List<BuiltInLibraries.BuiltInLibrary> excludedLibraries) {
            libraries = new ArrayList<>(Arrays.asList(BuiltInLibraries.KNOWN_BUILT_IN_LIBRARIES));
            libraries.sort(Comparator.comparing(BuiltInLibraries.BuiltInLibrary::getName, String.CASE_INSENSITIVE_ORDER));
            for (int i = 0; i < libraries.size(); i++) {
                stableIds.put(libraries.get(i).getName(), i);
            }
            filteredLibraries = new ArrayList<>(libraries);

            for (BuiltInLibraries.BuiltInLibrary excludedLibrary : excludedLibraries) {
                if (excludedLibrary != null) {
                    selectedNames.add(excludedLibrary.getName());
                }
            }
        }

        public void setOnSelectionChangedListener(@Nullable Runnable listener) {
            this.onSelectionChangedListener = listener;
        }

        public int getSelectedCount() {
            return selectedNames.size();
        }

        public void clearSelection() {
            if (selectedNames.isEmpty()) return;
            selectedNames.clear();
            notifyDataSetChanged();
            if (onSelectionChangedListener != null) {
                onSelectionChangedListener.run();
            }
        }

        @Override
        public int getItemCount() {
            return filteredLibraries.size();
        }

        @Override
        public long getItemId(int position) {
            Integer id = stableIds.get(filteredLibraries.get(position).getName());
            return id != null ? id : position;
        }

        @Override
        @NonNull
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.manage_library_exclude_builtin_libraries_list_item, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Context ctx = holder.itemView.getContext();
            BuiltInLibraries.BuiltInLibrary library = filteredLibraries.get(position);
            String libName = library.getName();
            boolean isChecked = selectedNames.contains(libName);

            int accent = KhStudioTheme.accent(ctx);
            int textPrimary = KhStudioTheme.textPrimary(ctx);
            int textSecondary = KhStudioTheme.textSecondary(ctx);
            int textMuted = KhStudioTheme.textMuted(ctx);

            holder.selectableItem.setBackground(
                    KhStudioTheme.rippleRect(ctx, Color.TRANSPARENT, Color.TRANSPARENT, 0, KhStudioTheme.dp(ctx, 10)));
            holder.selected.setChecked(isChecked);
            CompoundButtonCompat.setButtonTintList(holder.selected, new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{accent, textMuted}
            ));

            holder.name.setTextColor(textPrimary);
            holder.name.setText(libName);
            holder.packageName.setTextColor(textSecondary);

            Optional<String> packageName = library.getPackageName();
            if (packageName.isPresent() && !packageName.get().isEmpty()) {
                holder.packageName.setVisibility(View.VISIBLE);
                holder.packageName.setText(packageName.get());
            } else {
                holder.packageName.setVisibility(View.GONE);
            }

            View.OnClickListener selectingListener = v -> {
                CheckBox selected = holder.selected;
                if (v.getId() != R.id.chk_select) {
                    selected.setChecked(!selected.isChecked());
                }
                if (selected.isChecked()) {
                    selectedNames.add(libName);
                } else {
                    selectedNames.remove(libName);
                }
                if (onSelectionChangedListener != null) {
                    onSelectionChangedListener.run();
                }
            };
            holder.selected.setOnClickListener(selectingListener);
            holder.selectableItem.setOnClickListener(selectingListener);
        }

        public List<BuiltInLibraries.BuiltInLibrary> getSelectedBuiltInLibraries() {
            List<BuiltInLibraries.BuiltInLibrary> selectedLibraries = new ArrayList<>(selectedNames.size());
            for (BuiltInLibraries.BuiltInLibrary library : libraries) {
                if (selectedNames.contains(library.getName())) {
                    selectedLibraries.add(library);
                }
            }
            return selectedLibraries;
        }

        public void filter(String query) {
            String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            filteredLibraries = new ArrayList<>();
            for (BuiltInLibraries.BuiltInLibrary library : libraries) {
                if (q.isEmpty()) {
                    filteredLibraries.add(library);
                    continue;
                }
                boolean matchesName = library.getName().toLowerCase(Locale.ROOT).contains(q);
                boolean matchesPkg = library.getPackageName()
                        .map(pkg -> pkg.toLowerCase(Locale.ROOT).contains(q))
                        .orElse(false);
                if (matchesName || matchesPkg) {
                    filteredLibraries.add(library);
                }
            }
            notifyDataSetChanged();
        }

        private static class ViewHolder extends RecyclerView.ViewHolder {
            public final LinearLayout selectableItem;
            public final CheckBox selected;
            public final TextView name;
            public final TextView packageName;

            public ViewHolder(View itemView) {
                super(itemView);
                selectableItem = itemView.findViewById(R.id.view_item);
                selected = itemView.findViewById(R.id.chk_select);
                name = itemView.findViewById(R.id.tv_screen_name);
                packageName = itemView.findViewById(R.id.tv_activity_name);
            }
        }
    }
}
