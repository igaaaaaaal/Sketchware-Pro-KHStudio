package dev.aldi.sayuti.editor.manage;

import static dev.aldi.sayuti.editor.manage.LocalLibrariesUtil.createLibraryMap;
import static dev.aldi.sayuti.editor.manage.LocalLibrariesUtil.deleteSelectedLocalLibraries;
import static dev.aldi.sayuti.editor.manage.LocalLibrariesUtil.getAllLocalLibraries;
import static dev.aldi.sayuti.editor.manage.LocalLibrariesUtil.getLocalLibFile;
import static dev.aldi.sayuti.editor.manage.LocalLibrariesUtil.getLocalLibraries;
import static dev.aldi.sayuti.editor.manage.LocalLibrariesUtil.rewriteLocalLibFile;

import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.gson.Gson;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import a.a.a.UiUtils;
import mod.hey.studios.build.BuildSettings;
import mod.hey.studios.project.ProjectSettings;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.databinding.ManageLocallibrariesBinding;
import pro.sketchware.databinding.ViewItemLocalLibBinding;
import pro.sketchware.databinding.ViewItemLocalLibSearchBinding;
import pro.sketchware.khstudio.ide.KhStudioLibraryAnalyzer;
import pro.sketchware.khstudio.ide.KhStudioLibraryAnalyzer.FolderInspectResult;
import pro.sketchware.khstudio.ide.KhStudioLibraryAnalyzer.SoInspectResult;
import pro.sketchware.khstudio.ide.KhStudioTheme;
import pro.sketchware.utility.AnalyticsHelper;
import pro.sketchware.utility.SketchwareUtil;

public class ManageLocalLibraryActivity extends BaseAppCompatActivity {
    private static final String KEY_SC_ID = "sc_id";

    private final LibraryAdapter adapter = new LibraryAdapter();
    private final SearchAdapter searchAdapter = new SearchAdapter();
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Gson gson = new Gson();

    private ArrayList<HashMap<String, Object>> projectUsedLibs = new ArrayList<>();
    private Map<String, NativeSummary> nativeSummaries = new HashMap<>();
    private boolean notAssociatedWithProject;
    private boolean searchBarExpanded;
    private String currentSearchQuery = "";
    private BuildSettings buildSettings;
    private ManageLocallibrariesBinding binding;
    private String scId;

    private static String safeName(@Nullable LocalLibrary lib) {
        return lib == null ? "" : Objects.toString(lib.getName(), "");
    }

    private static String mapName(@Nullable Map<String, Object> map) {
        return map == null ? "" : Objects.toString(map.get("name"), "");
    }

    private static boolean isUsedIn(@Nullable List<HashMap<String, Object>> usedLibs, String libraryName) {
        if (usedLibs == null || TextUtils.isEmpty(libraryName)) return false;
        for (Map<String, Object> map : usedLibs) {
            if (libraryName.equals(mapName(map))) {
                return true;
            }
        }
        return false;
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

    private static boolean isSoFile(@Nullable File file) {
        return file != null && file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".so");
    }

    private static boolean hasSoFiles(File dir) {
        File[] children = dir.listFiles();
        if (children == null) return false;
        for (File child : children) {
            if (isSoFile(child)) return true;
        }
        return false;
    }

    private static boolean hasAbiSubdir(File dir, boolean requireSo) {
        File[] children = dir.listFiles();
        if (children == null) return false;
        for (File child : children) {
            if (child.isDirectory() && KhStudioLibraryAnalyzer.isKnownAbi(child.getName())) {
                if (!requireSo || hasSoFiles(child)) return true;
            }
        }
        return false;
    }

    @Nullable
    private static File findNativeRoot(@Nullable File libDir) {
        if (libDir == null || !libDir.isDirectory()) return null;

        File jniDir = new File(libDir, "jni");
        if (jniDir.isDirectory()) return jniDir;

        File libSubDir = new File(libDir, "lib");
        if (libSubDir.isDirectory() && hasAbiSubdir(libSubDir, false)) return libSubDir;

        if (hasAbiSubdir(libDir, true)) return libDir;
        return null;
    }

    @Nullable
    private static NativeSummary scanLocalLibraryNative(@Nullable File libDir) {
        File nativeRoot = findNativeRoot(libDir);
        if (nativeRoot == null) return null;

        File[] children = nativeRoot.listFiles();
        if (children == null || children.length == 0) return null;

        Set<String> populatedAbis = new HashSet<>();
        List<File> abiDirs = new ArrayList<>();
        for (File child : children) {
            if (!child.isDirectory()) continue;
            boolean hasSo = hasSoFiles(child);
            if (hasSo) {
                populatedAbis.add(child.getName());
                abiDirs.add(child);
            } else if (KhStudioLibraryAnalyzer.isKnownAbi(child.getName()) && nativeRoot != libDir) {
                abiDirs.add(child);
            }
        }
        if (populatedAbis.isEmpty()) return null;

        abiDirs.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));

        int soCount = 0;
        int unaligned16KbCount = 0;
        int mismatchCount = 0;
        boolean missing64BitPair = false;
        boolean has64Bit = false;
        long totalBytes = 0L;
        List<FolderInspectResult> folders = new ArrayList<>();
        List<SoEntry> soEntries = new ArrayList<>();

        for (File abiDir : abiDirs) {
            String abiName = abiDir.getName();
            FolderInspectResult fr = null;
            try {
                fr = KhStudioLibraryAnalyzer.inspectAbiFolder(abiDir, populatedAbis);
            } catch (Exception ignored) {
            }

            int localSo = 0;
            int localUnaligned = 0;
            int localMismatch = 0;
            long localBytes = 0L;

            File[] inner = abiDir.listFiles();
            List<File> soFiles = new ArrayList<>();
            if (inner != null) {
                for (File f : inner) {
                    if (isSoFile(f)) soFiles.add(f);
                }
            }
            soFiles.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));

            for (File soFile : soFiles) {
                SoInspectResult sr = null;
                try {
                    sr = KhStudioLibraryAnalyzer.inspectSoFile(soFile, abiName);
                } catch (Exception ignored) {
                }
                if (sr == null) {
                    sr = new SoInspectResult();
                    sr.abiFolder = abiName;
                    sr.sizeBytes = soFile.length();
                }
                soEntries.add(new SoEntry(soFile.getName(), abiName, sr));
                localSo++;
                localBytes += soFile.length();
                if (sr.needs16KbFix()) localUnaligned++;
                if (sr.abiMismatch) localMismatch++;
                if (sr.is64Bit || KhStudioLibraryAnalyzer.is64BitAbi(abiName)) {
                    has64Bit = true;
                }
            }

            if (fr != null) {
                if (fr.soCount > 0 || fr.hasWarning()) {
                    folders.add(fr);
                }
                soCount += fr.soCount > 0 ? fr.soCount : localSo;
                unaligned16KbCount += fr.unaligned16KbCount;
                mismatchCount += fr.mismatchCount;
                if (fr.missing64BitPair) missing64BitPair = true;
                totalBytes += fr.totalBytes > 0L ? fr.totalBytes : localBytes;
            } else if (localSo > 0) {
                FolderInspectResult fallback = new FolderInspectResult();
                fallback.abiName = abiName;
                fallback.knownAbi = KhStudioLibraryAnalyzer.isKnownAbi(abiName);
                fallback.is64BitAbi = KhStudioLibraryAnalyzer.is64BitAbi(abiName);
                fallback.soCount = localSo;
                fallback.unaligned16KbCount = localUnaligned;
                fallback.mismatchCount = localMismatch;
                fallback.totalBytes = localBytes;
                folders.add(fallback);

                soCount += localSo;
                unaligned16KbCount += localUnaligned;
                mismatchCount += localMismatch;
                totalBytes += localBytes;
            }
        }

        if (soCount == 0) return null;
        return new NativeSummary(nativeRoot.getName(), soCount, unaligned16KbCount, mismatchCount,
                missing64BitPair, has64Bit, totalBytes, folders, soEntries);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ManageLocallibrariesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState == null) {
            scId = getIntent() != null ? getIntent().getStringExtra(KEY_SC_ID) : null;
        } else {
            scId = savedInstanceState.getString(KEY_SC_ID);
        }

        if (TextUtils.isEmpty(scId)) {
            finish();
            return;
        }

        buildSettings = new BuildSettings(scId);
        notAssociatedWithProject = "system".equals(scId);

        applyKhStudioTheme();
        applyWindowInsets();

        adapter.setOnLocalLibrarySelectedStateChangedListener(item -> {
            long selectedItemCount = getSelectedLocalLibrariesCount();
            if (selectedItemCount > 0 && adapter.isSelectionModeEnabled) {
                binding.contextualToolbar.setTitle(String.valueOf(selectedItemCount));
                expandContextualToolbar();
            } else {
                adapter.isSelectionModeEnabled = false;
                collapseContextualToolbar();
            }
        });

        binding.librariesList.setAdapter(adapter);
        binding.searchList.setAdapter(searchAdapter);

        binding.librariesList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy > 10 && binding.downloadLibraryButton.isExtended()) {
                    binding.downloadLibraryButton.shrink();
                } else if (dy < -10 && !binding.downloadLibraryButton.isExtended()) {
                    binding.downloadLibraryButton.extend();
                }
            }
        });

        binding.searchBar.setNavigationOnClickListener(v -> {
            if (!UiUtils.a()) {
                getOnBackPressedDispatcher().onBackPressed();
            }
        });

        binding.contextualToolbar.setNavigationOnClickListener(v -> hideContextualToolbarAndClearSelection());
        binding.contextualToolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_select_all) {
                setLocalLibrariesSelected(true);
                binding.contextualToolbar.setTitle(String.valueOf(getSelectedLocalLibrariesCount()));
                return true;
            } else if (id == R.id.action_delete_selected_local_libraries) {
                confirmAndDeleteSelected();
                return true;
            }
            return false;
        });

        binding.downloadLibraryButton.setOnClickListener(v -> {
            if (getSupportFragmentManager().findFragmentByTag("library_downloader_dialog") != null) {
                return;
            }

            Bundle bundle = new Bundle();
            bundle.putBoolean("notAssociatedWithProject", notAssociatedWithProject);
            bundle.putSerializable("buildSettings", buildSettings);
            bundle.putString("localLibFile", getLocalLibFile(scId).getAbsolutePath());
            bundle.putInt("minSdk", new ProjectSettings(scId).getMinSdkVersion());

            LibraryDownloaderDialogFragment fragment = new LibraryDownloaderDialogFragment();
            fragment.setArguments(bundle);
            fragment.setOnLibraryDownloadedTask(() -> {
                setResult(RESULT_OK);
                loadLibrariesAsync();
            });
            fragment.show(getSupportFragmentManager(), "library_downloader_dialog");
        });

        EditText searchEdit = binding.searchView.getEditText();
        searchEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String value = s != null ? s.toString().trim() : "";
                currentSearchQuery = value;
                searchAdapter.filter(adapter.getLocalLibraries(), value);
                updateSearchEmptyState();
                if (value.length() > 2) {
                    AnalyticsHelper.logFeatureSearch(ManageLocalLibraryActivity.this, value, "local_libraries");
                }
            }

            @Override
            public void onTextChanged(CharSequence newText, int start, int before, int count) {
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (searchBarExpanded) {
                    hideContextualToolbarAndClearSelection();
                } else if (binding.searchView.isShowing()) {
                    binding.searchView.hide();
                } else {
                    finish();
                }
            }
        });

        loadLibrariesAsync();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(KEY_SC_ID, scId);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onDestroy() {
        ioExecutor.shutdown();
        super.onDestroy();
    }

    private static void applySearchBarStroke(
            com.google.android.material.search.SearchBar bar, int strokeColor, float strokeWidth) {
        if (applyStrokeToDrawable(bar.getBackground(), strokeColor, strokeWidth)) {
            return;
        }
        try {
            bar.setStrokeWidth(strokeWidth);
            bar.setStrokeColor(strokeColor);
        } catch (NullPointerException ignored) {
        }
    }

    private static boolean applyStrokeToDrawable(Drawable drawable, int strokeColor, float strokeWidth) {
        if (drawable instanceof com.google.android.material.shape.MaterialShapeDrawable) {
            ((com.google.android.material.shape.MaterialShapeDrawable) drawable)
                    .setStroke(strokeWidth, android.content.res.ColorStateList.valueOf(strokeColor));
            return true;
        }
        if (drawable instanceof android.graphics.drawable.LayerDrawable) {
            android.graphics.drawable.LayerDrawable layer =
                    (android.graphics.drawable.LayerDrawable) drawable;
            boolean applied = false;
            for (int i = 0; i < layer.getNumberOfLayers(); i++) {
                if (applyStrokeToDrawable(layer.getDrawable(i), strokeColor, strokeWidth)) {
                    applied = true;
                }
            }
            return applied;
        }
        return false;
    }

    private void applyKhStudioTheme() {
        KhStudioTheme.applySystemBars(getWindow(), this);

        int bg = KhStudioTheme.bg(this);
        int surface = KhStudioTheme.surface(this);
        int surfaceAlt = KhStudioTheme.surfaceAlt(this);
        int border = KhStudioTheme.border(this);
        int textPrimary = KhStudioTheme.textPrimary(this);
        int textSecondary = KhStudioTheme.textSecondary(this);
        int textMuted = KhStudioTheme.textMuted(this);
        int accent = KhStudioTheme.accent(this);
        int onAccent = contrastText(accent);
        int ripple = KhStudioTheme.ripple(this);

        binding.getRoot().setBackgroundColor(bg);
        binding.librariesList.setBackgroundColor(bg);
        binding.appBarLayout.setBackgroundColor(bg);
        binding.appBarLayout.setStatusBarForeground(new ColorDrawable(bg));

        binding.searchBar.setBackgroundColor(surface);
        applySearchBarStroke(binding.searchBar, border, KhStudioTheme.dp(this, 1));
        Drawable navIcon = binding.searchBar.getNavigationIcon();
        if (navIcon != null) {
            navIcon = DrawableCompat.wrap(navIcon.mutate());
            DrawableCompat.setTint(navIcon, textPrimary);
            binding.searchBar.setNavigationIcon(navIcon);
        }
        binding.searchBar.getTextView().setTextColor(textPrimary);
        binding.searchBar.getTextView().setHintTextColor(textMuted);

        binding.contextualToolbarContainer.setBackgroundColor(surfaceAlt);
        binding.contextualToolbar.setTitleTextColor(textPrimary);
        binding.contextualToolbar.setNavigationIconTint(textPrimary);
        Menu menu = binding.contextualToolbar.getMenu();
        for (int i = 0; i < menu.size(); i++) {
            MenuItem mi = menu.getItem(i);
            Drawable icon = mi.getIcon();
            if (icon != null) {
                icon = DrawableCompat.wrap(icon.mutate());
                DrawableCompat.setTint(icon, textPrimary);
                mi.setIcon(icon);
            }
        }

        binding.searchView.setBackgroundColor(surface);
        binding.searchList.setBackgroundColor(bg);
        binding.tvEmptySearch.setTextColor(textMuted);
        EditText searchEdit = binding.searchView.getEditText();
        searchEdit.setTextColor(textPrimary);
        searchEdit.setHintTextColor(textMuted);

        binding.noContentLayout.setBackgroundColor(bg);
        if (binding.noContentLayout.getChildCount() > 0 && binding.noContentLayout.getChildAt(0) instanceof TextView) {
            ((TextView) binding.noContentLayout.getChildAt(0)).setTextColor(textPrimary);
        }
        if (binding.noContentLayout.getChildCount() > 1 && binding.noContentLayout.getChildAt(1) instanceof TextView) {
            ((TextView) binding.noContentLayout.getChildAt(1)).setTextColor(textSecondary);
        }

        binding.downloadLibraryButton.setBackgroundTintList(ColorStateList.valueOf(accent));
        binding.downloadLibraryButton.setTextColor(onAccent);
        binding.downloadLibraryButton.setIconTint(ColorStateList.valueOf(onAccent));
        binding.downloadLibraryButton.setRippleColor(ColorStateList.valueOf(ripple));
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

        final int ctxLeft = binding.contextualToolbarContainer.getPaddingLeft();
        final int ctxTop = binding.contextualToolbarContainer.getPaddingTop();
        final int ctxRight = binding.contextualToolbarContainer.getPaddingRight();
        final int ctxBottom = binding.contextualToolbarContainer.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.contextualToolbarContainer, (v, i) -> {
            Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(ctxLeft + insets.left, ctxTop + insets.top, ctxRight + insets.right, ctxBottom);
            return i;
        });

        final int listLeft = binding.librariesList.getPaddingLeft();
        final int listTop = binding.librariesList.getPaddingTop();
        final int listRight = binding.librariesList.getPaddingRight();
        final int listBottom = binding.librariesList.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.librariesList, (v, i) -> {
            Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(listLeft + insets.left, listTop, listRight + insets.right, listBottom + insets.bottom);
            return i;
        });

        final int searchLeft = binding.searchList.getPaddingLeft();
        final int searchTop = binding.searchList.getPaddingTop();
        final int searchRight = binding.searchList.getPaddingRight();
        final int searchBottom = binding.searchList.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.searchList, (v, i) -> {
            Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(searchLeft + insets.left, searchTop, searchRight + insets.right, searchBottom + insets.bottom);
            return i;
        });

        ViewGroup.MarginLayoutParams fabLp = (ViewGroup.MarginLayoutParams) binding.downloadLibraryButton.getLayoutParams();
        final int fabBottom = fabLp.bottomMargin;
        ViewCompat.setOnApplyWindowInsetsListener(binding.downloadLibraryButton, (v, i) -> {
            Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars());
            fabLp.bottomMargin = fabBottom + insets.bottom;
            v.setLayoutParams(fabLp);
            return i;
        });
    }

    private void tintDialogButtons(AlertDialog alert, int positiveColor) {
        Button pos = alert.getButton(DialogInterface.BUTTON_POSITIVE);
        Button neg = alert.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (pos != null) pos.setTextColor(positiveColor);
        if (neg != null) neg.setTextColor(KhStudioTheme.textSecondary(this));
    }

    private void confirmAndDeleteSelected() {
        List<LocalLibrary> libs = adapter.getLocalLibraries();
        int selectedCount = 0;
        int enabledSelectedCount = 0;
        for (LocalLibrary lib : libs) {
            if (lib.isSelected()) {
                selectedCount++;
                if (!notAssociatedWithProject && isUsedLibrary(safeName(lib))) {
                    enabledSelectedCount++;
                }
            }
        }
        if (selectedCount == 0) {
            hideContextualToolbarAndClearSelection();
            return;
        }

        StringBuilder msg = new StringBuilder();
        msg.append("Delete ").append(selectedCount)
                .append(selectedCount == 1 ? " local library?" : " local libraries?");
        if (enabledSelectedCount > 0) {
            msg.append("\n\n").append(enabledSelectedCount)
                    .append(enabledSelectedCount == 1
                            ? " of them is currently enabled in this project and will be removed from it."
                            : " of them are currently enabled in this project and will be removed from it.");
        }

        AlertDialog alert = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.common_word_warning)
                .setMessage(msg.toString())
                .setPositiveButton("Delete", (d, which) -> executeDeleteSelected())
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
        tintDialogButtons(alert, KhStudioTheme.redText(this));
    }

    private void executeDeleteSelected() {
        List<LocalLibrary> snapshot = new ArrayList<>(adapter.getLocalLibraries());
        ArrayList<HashMap<String, Object>> usedSnapshot = notAssociatedWithProject ? null : new ArrayList<>(projectUsedLibs);
        k();
        ioExecutor.execute(() -> {
            try {
                deleteSelectedLocalLibraries(scId, snapshot, usedSnapshot);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    h();
                    setResult(RESULT_OK);
                    SketchwareUtil.toast(Helper.getResString(R.string.common_word_deleted_successfully));
                    adapter.isSelectionModeEnabled = false;
                    collapseContextualToolbar();
                    loadLibrariesAsync();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    h();
                    SketchwareUtil.toastError("Failed to delete libraries: " + e.getMessage());
                });
            }
        });
    }

    private void loadLibrariesAsync() {
        k();
        ioExecutor.execute(() -> {
            try {
                final List<LocalLibrary> loaded = getAllLocalLibraries();
                final ArrayList<HashMap<String, Object>> usedLoaded =
                        notAssociatedWithProject ? new ArrayList<>() : getLocalLibraries(scId);
                final ArrayList<HashMap<String, Object>> safeUsed =
                        usedLoaded != null ? usedLoaded : new ArrayList<>();

                final Map<String, NativeSummary> summaries = new HashMap<>();
                for (LocalLibrary lib : loaded) {
                    NativeSummary summary = scanLocalLibraryNative(lib.getDirectory());
                    if (summary != null) {
                        summaries.put(safeName(lib), summary);
                    }
                }

                loaded.sort((lib1, lib2) -> {
                    String n1 = safeName(lib1);
                    String n2 = safeName(lib2);
                    boolean e1 = isUsedIn(safeUsed, n1);
                    boolean e2 = isUsedIn(safeUsed, n2);
                    int cmp = Boolean.compare(e2, e1);
                    if (cmp != 0) return cmp;
                    return n1.compareToIgnoreCase(n2);
                });

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    h();
                    projectUsedLibs = safeUsed;
                    nativeSummaries = summaries;
                    adapter.setLocalLibraries(loaded);
                    binding.noContentLayout.setVisibility(loaded.isEmpty() ? View.VISIBLE : View.GONE);
                    searchAdapter.filter(loaded, currentSearchQuery);
                    updateSearchEmptyState();
                    updateSummaryHint();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    h();
                    SketchwareUtil.toastError("Failed to load libraries: " + e.getMessage());
                });
            }
        });
    }

    private void updateSummaryHint() {
        int total = adapter.getItemCount();
        if (total == 0) {
            binding.searchBar.setHint(getString(R.string.msg_search_for_libraries));
            return;
        }
        int dangerCount = 0;
        int enabled = 0;
        for (LocalLibrary lib : adapter.getLocalLibraries()) {
            String name = safeName(lib);
            if (!notAssociatedWithProject && isUsedLibrary(name)) {
                enabled++;
            }
            NativeSummary ns = nativeSummaries.get(name);
            if (ns != null && ns.hasDanger()) {
                dangerCount++;
            }
        }
        if (notAssociatedWithProject) {
            String base = "Search " + total + " local " + (total == 1 ? "library" : "libraries");
            binding.searchBar.setHint(dangerCount > 0 ? base + " • " + dangerCount + " !" : base);
            return;
        }
        if (dangerCount > 0) {
            binding.searchBar.setHint("Search libs (" + enabled + "/" + total + " on • " + dangerCount + " !)");
        } else {
            binding.searchBar.setHint("Search libraries (" + enabled + "/" + total + " enabled)");
        }
    }

    private void updateSearchEmptyState() {
        boolean showEmpty = !currentSearchQuery.isEmpty() && searchAdapter.getItemCount() == 0;
        binding.tvEmptySearch.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        binding.searchList.setVisibility(showEmpty ? View.GONE : View.VISIBLE);
    }

    private void toggleLibraryUsage(String name, boolean enable) {
        if (notAssociatedWithProject || projectUsedLibs == null || TextUtils.isEmpty(name)) {
            return;
        }
        if (!enable) {
            projectUsedLibs.removeIf(map -> name.equals(mapName(map)));
        } else {
            String dependency = null;
            for (Map<String, Object> map : projectUsedLibs) {
                if (name.equals(mapName(map))) {
                    dependency = (String) map.get("dependency");
                    break;
                }
            }
            projectUsedLibs.removeIf(map -> name.equals(mapName(map)));
            projectUsedLibs.add(createLibraryMap(name, dependency));
            AnalyticsHelper.logAddLibrary(ManageLocalLibraryActivity.this, name, "local_library");
        }
        rewriteLocalLibFile(scId, gson.toJson(projectUsedLibs));
        setResult(RESULT_OK);
        updateSummaryHint();
    }

    private void hideContextualToolbarAndClearSelection() {
        adapter.isSelectionModeEnabled = false;
        if (collapseContextualToolbar()) {
            setLocalLibrariesSelected(false);
        }
    }

    public void setLocalLibrariesSelected(boolean selected) {
        for (LocalLibrary library : adapter.getLocalLibraries()) {
            library.setSelected(selected);
        }
        adapter.notifyDataSetChanged();
    }

    private void expandContextualToolbar() {
        searchBarExpanded = true;
        binding.searchBar.expand(binding.contextualToolbarContainer, binding.appBarLayout);
    }

    private boolean collapseContextualToolbar() {
        searchBarExpanded = false;
        return binding.searchBar.collapse(binding.contextualToolbarContainer, binding.appBarLayout);
    }

    private long getSelectedLocalLibrariesCount() {
        long count = 0;
        for (LocalLibrary library : adapter.getLocalLibraries()) {
            if (library.isSelected()) {
                count++;
            }
        }
        return count;
    }

    private boolean isUsedLibrary(String libraryName) {
        return !notAssociatedWithProject && isUsedIn(projectUsedLibs, libraryName);
    }

    private String formatSizeLine(LocalLibrary library, @Nullable NativeSummary summary) {
        if (summary != null && summary.soCount > 0) {
            return library.getSize() + " • " + summary.soCount + " .so";
        }
        return library.getSize();
    }

    private void bindBadges(LinearLayout badgeRow, TextView statusBadge, TextView nativeBadge,
                            String libName, boolean isEnabled, @Nullable NativeSummary summary) {
        if (isEnabled) {
            statusBadge.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.greenBg(this),
                    KhStudioTheme.greenBorder(this),
                    KhStudioTheme.dp(this, 1),
                    KhStudioTheme.dp(this, 99)));
            statusBadge.setTextColor(KhStudioTheme.greenText(this));
            statusBadge.setVisibility(View.VISIBLE);
        } else {
            statusBadge.setVisibility(View.GONE);
        }

        boolean showNative = summary != null && summary.soCount > 0;
        if (showNative) {
            int fill;
            int stroke;
            int textColor;
            if (summary.hasDanger()) {
                fill = KhStudioTheme.redBg(this);
                stroke = KhStudioTheme.redBorder(this);
                textColor = KhStudioTheme.redText(this);
            } else if (summary.missing64BitPair || !summary.has64Bit) {
                fill = KhStudioTheme.cyanBg(this);
                stroke = KhStudioTheme.cyanBorder(this);
                textColor = KhStudioTheme.cyanText(this);
            } else {
                fill = KhStudioTheme.greenBg(this);
                stroke = KhStudioTheme.greenBorder(this);
                textColor = KhStudioTheme.greenText(this);
            }
            nativeBadge.setText(summary.badgeText());
            nativeBadge.setTextColor(textColor);
            nativeBadge.setBackground(KhStudioTheme.rippleRect(
                    this, fill, stroke, KhStudioTheme.dp(this, 1), KhStudioTheme.dp(this, 99)));
            nativeBadge.setVisibility(View.VISIBLE);
            nativeBadge.setOnClickListener(v -> showNativeInspectorDialog(libName, summary));
        } else {
            nativeBadge.setVisibility(View.GONE);
            nativeBadge.setOnClickListener(null);
        }

        badgeRow.setVisibility((isEnabled || showNative) ? View.VISIBLE : View.GONE);
    }

    private void showNativeInspectorDialog(String libName, NativeSummary summary) {
        int dp1 = KhStudioTheme.dp(this, 1);
        int dp4 = KhStudioTheme.dp(this, 4);
        int dp6 = KhStudioTheme.dp(this, 6);
        int dp8 = KhStudioTheme.dp(this, 8);
        int dp10 = KhStudioTheme.dp(this, 10);
        int dp12 = KhStudioTheme.dp(this, 12);
        int dp16 = KhStudioTheme.dp(this, 16);
        int dp99 = KhStudioTheme.dp(this, 99);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(KhStudioTheme.bg(this));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp16, dp12, dp16, dp12);
        scroll.addView(root);

        // Summary header card
        LinearLayout summaryCard = new LinearLayout(this);
        summaryCard.setOrientation(LinearLayout.VERTICAL);
        summaryCard.setPadding(dp12, dp10, dp12, dp10);
        int sumFill = summary.hasDanger() ? KhStudioTheme.redBg(this)
                : (summary.missing64BitPair || !summary.has64Bit) ? KhStudioTheme.cyanBg(this)
                : KhStudioTheme.greenBg(this);
        int sumStroke = summary.hasDanger() ? KhStudioTheme.redBorder(this)
                : (summary.missing64BitPair || !summary.has64Bit) ? KhStudioTheme.cyanBorder(this)
                : KhStudioTheme.greenBorder(this);
        int sumText = summary.hasDanger() ? KhStudioTheme.redText(this)
                : (summary.missing64BitPair || !summary.has64Bit) ? KhStudioTheme.cyanText(this)
                : KhStudioTheme.greenText(this);
        summaryCard.setBackground(KhStudioTheme.roundRect(sumFill, sumStroke, dp1, dp12));

        TextView sumTitle = new TextView(this);
        sumTitle.setText(summary.badgeText() + " • " + summary.soCount + " .so ("
                + KhStudioLibraryAnalyzer.formatBytes(summary.totalBytes) + ")");
        sumTitle.setTextColor(sumText);
        sumTitle.setTextSize(13f);
        sumTitle.setTypeface(sumTitle.getTypeface(), Typeface.BOLD);
        summaryCard.addView(sumTitle);

        TextView sumSub = new TextView(this);
        StringBuilder details = new StringBuilder();
        details.append("Folder: ").append(summary.rootFolderName).append("/");
        if (summary.unaligned16KbCount > 0) {
            details.append("\n").append(summary.unaligned16KbCount)
                    .append(" 64-bit .so not aligned to 16 KB (PAGE_SIZE)");
        }
        if (summary.mismatchCount > 0) {
            details.append("\n").append(summary.mismatchCount)
                    .append(" .so architecture mismatch with ABI folder");
        }
        if (summary.missing64BitPair) {
            details.append("\nMissing 64-bit ABI companion folder");
        } else if (!summary.has64Bit) {
            details.append("\nContains 32-bit native libraries only");
        } else if (!summary.hasDanger()) {
            details.append("\nAll 64-bit .so files are 16 KB aligned");
        }
        sumSub.setText(details.toString());
        sumSub.setTextColor(KhStudioTheme.textPrimary(this));
        sumSub.setTextSize(12f);
        sumSub.setPadding(0, dp4, 0, 0);
        summaryCard.addView(sumSub);
        root.addView(summaryCard);

        // Group entries per ABI folder
        Map<String, List<SoEntry>> byAbi = new HashMap<>();
        for (SoEntry e : summary.soEntries) {
            byAbi.computeIfAbsent(e.abiName, k -> new ArrayList<>()).add(e);
        }

        for (FolderInspectResult fr : summary.folders) {
            LinearLayout abiHeader = new LinearLayout(this);
            abiHeader.setOrientation(LinearLayout.HORIZONTAL);
            abiHeader.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams ahLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ahLp.topMargin = dp12;
            ahLp.bottomMargin = dp6;
            abiHeader.setLayoutParams(ahLp);

            TextView abiTitle = new TextView(this);
            abiTitle.setText(fr.abiName);
            abiTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            abiTitle.setTextColor(KhStudioTheme.textPrimary(this));
            abiTitle.setTextSize(13f);
            abiHeader.addView(abiTitle, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView abiMeta = new TextView(this);
            abiMeta.setText(fr.soCount + " .so • " + KhStudioLibraryAnalyzer.formatBytes(fr.totalBytes));
            abiMeta.setTextColor(KhStudioTheme.textSecondary(this));
            abiMeta.setTextSize(11f);
            abiHeader.addView(abiMeta);

            root.addView(abiHeader);
            if (fr.missing64BitPair) {
                TextView pairWarn = new TextView(this);
                pairWarn.setText("No matching 64-bit ABI folder found");
                pairWarn.setTextColor(KhStudioTheme.cyanText(this));
                pairWarn.setTextSize(11f);
                pairWarn.setPadding(0, 0, 0, dp4);
                root.addView(pairWarn);
            }

            List<SoEntry> entries = byAbi.get(fr.abiName);
            if (entries == null) continue;

            for (SoEntry entry : entries) {
                SoInspectResult sr = entry.result;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp10, dp8, dp10, dp8);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.bottomMargin = dp6;
                row.setLayoutParams(rowLp);

                int rowStroke = (sr.needs16KbFix() || sr.abiMismatch)
                        ? KhStudioTheme.redBorder(this) : KhStudioTheme.border(this);
                row.setBackground(KhStudioTheme.roundRect(KhStudioTheme.surface(this), rowStroke, dp1, dp10));

                LinearLayout topRow = new LinearLayout(this);
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView fileTv = new TextView(this);
                fileTv.setText(entry.fileName);
                fileTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                fileTv.setTextColor(KhStudioTheme.textPrimary(this));
                fileTv.setTextSize(12f);
                topRow.addView(fileTv, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView pill = new TextView(this);
                String pillText;
                int pillFill;
                int pillStroke;
                int pillColor;
                if (!sr.isElf) {
                    pillText = "NON-ELF";
                    pillFill = KhStudioTheme.blueBg(this);
                    pillStroke = KhStudioTheme.blueBorder(this);
                    pillColor = KhStudioTheme.blueText(this);
                } else if (sr.abiMismatch) {
                    pillText = "ABI !";
                    pillFill = KhStudioTheme.redBg(this);
                    pillStroke = KhStudioTheme.redBorder(this);
                    pillColor = KhStudioTheme.redText(this);
                } else if (sr.needs16KbFix()) {
                    pillText = "16KB !";
                    pillFill = KhStudioTheme.redBg(this);
                    pillStroke = KhStudioTheme.redBorder(this);
                    pillColor = KhStudioTheme.redText(this);
                } else if (!sr.is64Bit && !KhStudioLibraryAnalyzer.is64BitAbi(entry.abiName)) {
                    pillText = "ELF32";
                    pillFill = KhStudioTheme.cyanBg(this);
                    pillStroke = KhStudioTheme.cyanBorder(this);
                    pillColor = KhStudioTheme.cyanText(this);
                } else {
                    pillText = "16KB OK";
                    pillFill = KhStudioTheme.greenBg(this);
                    pillStroke = KhStudioTheme.greenBorder(this);
                    pillColor = KhStudioTheme.greenText(this);
                }
                pill.setText(pillText);
                pill.setTextSize(10f);
                pill.setTypeface(pill.getTypeface(), Typeface.BOLD);
                pill.setTextColor(pillColor);
                pill.setPadding(dp8, KhStudioTheme.dp(this, 2), dp8, KhStudioTheme.dp(this, 2));
                pill.setBackground(KhStudioTheme.roundRect(pillFill, pillStroke, dp1, dp99));
                LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pillLp.leftMargin = dp8;
                topRow.addView(pill, pillLp);

                row.addView(topRow);

                TextView metaTv = new TextView(this);
                StringBuilder meta = new StringBuilder();
                meta.append(sr.getElfLabel())
                        .append(" • ")
                        .append(KhStudioLibraryAnalyzer.formatBytes(sr.sizeBytes));
                if (sr.isElf) {
                    meta.append(" • Align ").append(KhStudioLibraryAnalyzer.formatAlign(sr.minAlign));
                }
                metaTv.setText(meta.toString());
                metaTv.setTextColor(KhStudioTheme.textSecondary(this));
                metaTv.setTextSize(11f);
                metaTv.setPadding(0, dp4, 0, 0);
                row.addView(metaTv);

                if (!TextUtils.isEmpty(sr.detail)) {
                    TextView detailTv = new TextView(this);
                    detailTv.setText(sr.detail);
                    detailTv.setTextColor(KhStudioTheme.textMuted(this));
                    detailTv.setTextSize(11f);
                    detailTv.setPadding(0, KhStudioTheme.dp(this, 2), 0, 0);
                    row.addView(detailTv);
                }

                root.addView(row);
            }
        }

        AlertDialog alert = new MaterialAlertDialogBuilder(this)
                .setTitle(libName)
                .setView(scroll)
                .setPositiveButton("Close", null)
                .show();
        tintDialogButtons(alert, KhStudioTheme.accent(this));
    }

    private void applyCardStyle(MaterialCardView card, boolean enabled, boolean selected, boolean hasDanger) {
        card.setRippleColor(ColorStateList.valueOf(KhStudioTheme.ripple(this)));
        card.setChecked(selected);
        if (selected) {
            card.setCardBackgroundColor(KhStudioTheme.blueBg(this));
            card.setStrokeColor(KhStudioTheme.blueBorder(this));
            card.setStrokeWidth(KhStudioTheme.dp(this, 2));
        } else if (enabled && hasDanger) {
            card.setCardBackgroundColor(KhStudioTheme.surface(this));
            card.setStrokeColor(KhStudioTheme.redBorder(this));
            card.setStrokeWidth(KhStudioTheme.dp(this, 1));
        } else if (enabled) {
            card.setCardBackgroundColor(KhStudioTheme.surface(this));
            card.setStrokeColor(KhStudioTheme.greenBorder(this));
            card.setStrokeWidth(KhStudioTheme.dp(this, 1));
        } else {
            card.setCardBackgroundColor(KhStudioTheme.surface(this));
            card.setStrokeColor(KhStudioTheme.border(this));
            card.setStrokeWidth(KhStudioTheme.dp(this, 1));
        }
    }

    public interface OnLocalLibrarySelectedStateChangedListener {
        void invoke(LocalLibrary library);
    }

    private static final class SoEntry {
        final String fileName;
        final String abiName;
        final SoInspectResult result;

        SoEntry(String fileName, String abiName, SoInspectResult result) {
            this.fileName = fileName;
            this.abiName = abiName;
            this.result = result;
        }
    }

    private static final class NativeSummary {
        final String rootFolderName;
        final int soCount;
        final int unaligned16KbCount;
        final int mismatchCount;
        final boolean missing64BitPair;
        final boolean has64Bit;
        final long totalBytes;
        final List<FolderInspectResult> folders;
        final List<SoEntry> soEntries;

        NativeSummary(String rootFolderName, int soCount, int unaligned16KbCount, int mismatchCount,
                      boolean missing64BitPair, boolean has64Bit, long totalBytes,
                      List<FolderInspectResult> folders, List<SoEntry> soEntries) {
            this.rootFolderName = rootFolderName;
            this.soCount = soCount;
            this.unaligned16KbCount = unaligned16KbCount;
            this.mismatchCount = mismatchCount;
            this.missing64BitPair = missing64BitPair;
            this.has64Bit = has64Bit;
            this.totalBytes = totalBytes;
            this.folders = folders;
            this.soEntries = soEntries;
        }

        boolean hasDanger() {
            return unaligned16KbCount > 0 || mismatchCount > 0;
        }

        String badgeText() {
            if (unaligned16KbCount > 0 && mismatchCount > 0) return "16KB & ABI !";
            if (unaligned16KbCount > 0) return "16KB ! (" + unaligned16KbCount + ")";
            if (mismatchCount > 0) return "ABI ! (" + mismatchCount + ")";
            if (missing64BitPair) return "NO 64-BIT";
            if (!has64Bit) return "32-BIT";
            return "16KB OK";
        }
    }

    public class LibraryAdapter extends RecyclerView.Adapter<LibraryAdapter.ViewHolder> {
        private final List<LocalLibrary> localLibraries = new ArrayList<>();
        public boolean isSelectionModeEnabled;
        private @Nullable OnLocalLibrarySelectedStateChangedListener onLocalLibrarySelectedStateChangedListener;

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(ViewItemLocalLibBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            var itemBinding = holder.binding;
            var library = localLibraries.get(position);
            String libName = safeName(library);
            boolean isEnabled = isUsedLibrary(libName);
            NativeSummary summary = nativeSummaries.get(libName);
            boolean hasDanger = summary != null && summary.hasDanger();

            itemBinding.libraryName.setTextColor(KhStudioTheme.textPrimary(ManageLocalLibraryActivity.this));
            itemBinding.librarySize.setTextColor(KhStudioTheme.textSecondary(ManageLocalLibraryActivity.this));
            itemBinding.libraryName.setText(libName);
            itemBinding.librarySize.setText(formatSizeLine(library, summary));
            itemBinding.libraryName.setSelected(true);

            applyCardStyle(itemBinding.card, isEnabled, library.isSelected(), hasDanger);
            bindBadges(itemBinding.badgeRow, itemBinding.statusBadge, itemBinding.nativeBadge,
                    libName, isEnabled, summary);
            styleSwitch(itemBinding.materialSwitch, ManageLocalLibraryActivity.this);

            itemBinding.card.setOnClickListener(v -> {
                if (isSelectionModeEnabled) {
                    toggleLocalLibrary(itemBinding.card, library, onLocalLibrarySelectedStateChangedListener);
                } else if (!notAssociatedWithProject) {
                    itemBinding.materialSwitch.performClick();
                }
            });

            itemBinding.card.setOnLongClickListener(v -> {
                if (isSelectionModeEnabled) {
                    return false;
                }
                isSelectionModeEnabled = true;
                toggleLocalLibrary(itemBinding.card, library, onLocalLibrarySelectedStateChangedListener);
                return true;
            });

            itemBinding.materialSwitch.setChecked(isEnabled);
            if (!notAssociatedWithProject) {
                itemBinding.materialSwitch.setEnabled(true);
                itemBinding.materialSwitch.setAlpha(1f);
                itemBinding.materialSwitch.setOnClickListener(v -> {
                    boolean nowChecked = itemBinding.materialSwitch.isChecked();
                    toggleLibraryUsage(libName, nowChecked);
                    applyCardStyle(itemBinding.card, nowChecked, library.isSelected(), hasDanger);
                    bindBadges(itemBinding.badgeRow, itemBinding.statusBadge, itemBinding.nativeBadge,
                            libName, nowChecked, summary);
                });
            } else {
                itemBinding.materialSwitch.setEnabled(false);
                itemBinding.materialSwitch.setAlpha(0.4f);
                itemBinding.materialSwitch.setOnClickListener(null);
            }
        }

        @Override
        public int getItemCount() {
            return localLibraries.size();
        }

        public void notifyLibraryChangedByName(String libraryName) {
            if (TextUtils.isEmpty(libraryName)) return;
            for (int i = 0; i < localLibraries.size(); i++) {
                if (libraryName.equals(safeName(localLibraries.get(i)))) {
                    notifyItemChanged(i);
                    return;
                }
            }
        }

        public void setOnLocalLibrarySelectedStateChangedListener(
                @Nullable OnLocalLibrarySelectedStateChangedListener listener) {
            this.onLocalLibrarySelectedStateChangedListener = listener;
        }

        private void toggleLocalLibrary(MaterialCardView card, LocalLibrary library,
                                        @Nullable OnLocalLibrarySelectedStateChangedListener listener) {
            String libName = safeName(library);
            NativeSummary summary = nativeSummaries.get(libName);
            boolean hasDanger = summary != null && summary.hasDanger();

            library.setSelected(!library.isSelected());
            applyCardStyle(card, isUsedLibrary(libName), library.isSelected(), hasDanger);
            if (listener != null) {
                listener.invoke(library);
            }
            if (library.isSelected() && isUsedLibrary(libName)) {
                AlertDialog alert = new MaterialAlertDialogBuilder(ManageLocalLibraryActivity.this)
                        .setTitle(R.string.common_word_warning)
                        .setMessage(Helper.getResString(R.string.local_library_library_in_use_warning, libName))
                        .setPositiveButton(R.string.common_word_yes, (dialog, which) -> dialog.dismiss())
                        .setNegativeButton(R.string.common_word_cancel, (dialog, which) -> {
                            library.setSelected(false);
                            applyCardStyle(card, isUsedLibrary(libName), false, hasDanger);
                            if (listener != null) {
                                listener.invoke(library);
                            }
                            dialog.dismiss();
                        })
                        .show();
                tintDialogButtons(alert, KhStudioTheme.redText(ManageLocalLibraryActivity.this));
            }
        }

        public List<LocalLibrary> getLocalLibraries() {
            return localLibraries;
        }

        public void setLocalLibraries(List<LocalLibrary> libs) {
            this.localLibraries.clear();
            this.localLibraries.addAll(libs);
            notifyDataSetChanged();
        }

        public static class ViewHolder extends RecyclerView.ViewHolder {
            private final ViewItemLocalLibBinding binding;

            public ViewHolder(@NonNull ViewItemLocalLibBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }

    public class SearchAdapter extends RecyclerView.Adapter<SearchAdapter.ViewHolder> {
        private final List<LocalLibrary> filteredLocalLibraries = new ArrayList<>();

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(ViewItemLocalLibSearchBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            var itemBinding = holder.binding;
            var library = filteredLocalLibraries.get(position);
            String libName = safeName(library);
            boolean isEnabled = isUsedLibrary(libName);
            NativeSummary summary = nativeSummaries.get(libName);

            itemBinding.getRoot().setBackground(KhStudioTheme.rippleRect(
                    ManageLocalLibraryActivity.this, Color.TRANSPARENT, Color.TRANSPARENT, 0, 0));
            itemBinding.libraryName.setTextColor(KhStudioTheme.textPrimary(ManageLocalLibraryActivity.this));
            itemBinding.librarySize.setTextColor(KhStudioTheme.textSecondary(ManageLocalLibraryActivity.this));
            itemBinding.libraryName.setText(libName);
            itemBinding.librarySize.setText(formatSizeLine(library, summary));
            itemBinding.libraryName.setSelected(true);
            bindBadges(itemBinding.badgeRow, itemBinding.statusBadge, itemBinding.nativeBadge,
                    libName, isEnabled, summary);
            styleSwitch(itemBinding.materialSwitch, ManageLocalLibraryActivity.this);

            itemBinding.materialSwitch.setChecked(isEnabled);
            if (!notAssociatedWithProject) {
                itemBinding.materialSwitch.setEnabled(true);
                itemBinding.materialSwitch.setAlpha(1f);
                itemBinding.getRoot().setOnClickListener(v -> itemBinding.materialSwitch.performClick());
                itemBinding.materialSwitch.setOnClickListener(v -> {
                    boolean nowChecked = itemBinding.materialSwitch.isChecked();
                    toggleLibraryUsage(libName, nowChecked);
                    bindBadges(itemBinding.badgeRow, itemBinding.statusBadge, itemBinding.nativeBadge,
                            libName, nowChecked, summary);
                    adapter.notifyLibraryChangedByName(libName);
                });
            } else {
                itemBinding.materialSwitch.setEnabled(false);
                itemBinding.materialSwitch.setAlpha(0.4f);
                itemBinding.getRoot().setOnClickListener(null);
                itemBinding.materialSwitch.setOnClickListener(null);
            }
        }

        @Override
        public int getItemCount() {
            return filteredLocalLibraries.size();
        }

        public void filter(List<LocalLibrary> localLibraries, String query) {
            filteredLocalLibraries.clear();
            String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            if (q.isEmpty()) {
                filteredLocalLibraries.addAll(localLibraries);
            } else {
                for (LocalLibrary library : localLibraries) {
                    String name = safeName(library);
                    NativeSummary summary = nativeSummaries.get(name);
                    boolean matchesName = name.toLowerCase(Locale.ROOT).contains(q);
                    boolean matches16Kb = ("16kb".equals(q) || "unaligned".equals(q))
                            && summary != null && summary.unaligned16KbCount > 0;
                    if (matchesName || matches16Kb) {
                        filteredLocalLibraries.add(library);
                    }
                }
            }
            filteredLocalLibraries.sort((lib1, lib2) -> {
                String n1 = safeName(lib1);
                String n2 = safeName(lib2);
                boolean e1 = isUsedLibrary(n1);
                boolean e2 = isUsedLibrary(n2);
                int cmp = Boolean.compare(e2, e1);
                if (cmp != 0) return cmp;
                return n1.compareToIgnoreCase(n2);
            });
            notifyDataSetChanged();
        }

        public static class ViewHolder extends RecyclerView.ViewHolder {
            private final ViewItemLocalLibSearchBinding binding;

            public ViewHolder(@NonNull ViewItemLocalLibSearchBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
