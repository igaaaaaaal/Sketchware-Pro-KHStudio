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
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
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
    protected void onDestroy() {
        ioExecutor.shutdown();
        super.onDestroy();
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
        binding.searchBar.setStrokeColor(border);
        binding.searchBar.setStrokeWidth(KhStudioTheme.dp(this, 1));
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
        if (notAssociatedWithProject) {
            binding.searchBar.setHint("Search " + total + " local " + (total == 1 ? "library" : "libraries"));
            return;
        }
        int enabled = 0;
        for (LocalLibrary lib : adapter.getLocalLibraries()) {
            if (isUsedLibrary(safeName(lib))) {
                enabled++;
            }
        }
        binding.searchBar.setHint("Search libraries (" + enabled + "/" + total + " enabled)");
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

    private void applyBadgeStyle(TextView badge, boolean visible) {
        if (!visible) {
            badge.setVisibility(View.GONE);
            return;
        }
        badge.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.greenBg(this),
                KhStudioTheme.greenBorder(this),
                KhStudioTheme.dp(this, 1),
                KhStudioTheme.dp(this, 99)));
        badge.setTextColor(KhStudioTheme.greenText(this));
        badge.setVisibility(View.VISIBLE);
    }

    private void applyCardStyle(MaterialCardView card, boolean enabled, boolean selected) {
        card.setRippleColor(ColorStateList.valueOf(KhStudioTheme.ripple(this)));
        card.setChecked(selected);
        if (selected) {
            card.setCardBackgroundColor(KhStudioTheme.blueBg(this));
            card.setStrokeColor(KhStudioTheme.blueBorder(this));
            card.setStrokeWidth(KhStudioTheme.dp(this, 2));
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

            itemBinding.libraryName.setTextColor(KhStudioTheme.textPrimary(ManageLocalLibraryActivity.this));
            itemBinding.librarySize.setTextColor(KhStudioTheme.textSecondary(ManageLocalLibraryActivity.this));
            itemBinding.libraryName.setText(libName);
            itemBinding.librarySize.setText(library.getSize());
            itemBinding.libraryName.setSelected(true);

            applyCardStyle(itemBinding.card, isEnabled, library.isSelected());
            applyBadgeStyle(itemBinding.statusBadge, isEnabled);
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
                    applyCardStyle(itemBinding.card, nowChecked, library.isSelected());
                    applyBadgeStyle(itemBinding.statusBadge, nowChecked);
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
            library.setSelected(!library.isSelected());
            applyCardStyle(card, isUsedLibrary(libName), library.isSelected());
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
                            applyCardStyle(card, isUsedLibrary(libName), false);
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

            itemBinding.getRoot().setBackground(KhStudioTheme.rippleRect(
                    ManageLocalLibraryActivity.this, Color.TRANSPARENT, Color.TRANSPARENT, 0, 0));
            itemBinding.libraryName.setTextColor(KhStudioTheme.textPrimary(ManageLocalLibraryActivity.this));
            itemBinding.librarySize.setTextColor(KhStudioTheme.textSecondary(ManageLocalLibraryActivity.this));
            itemBinding.libraryName.setText(libName);
            itemBinding.librarySize.setText(library.getSize());
            itemBinding.libraryName.setSelected(true);
            applyBadgeStyle(itemBinding.statusBadge, isEnabled);
            styleSwitch(itemBinding.materialSwitch, ManageLocalLibraryActivity.this);

            itemBinding.materialSwitch.setChecked(isEnabled);
            if (!notAssociatedWithProject) {
                itemBinding.materialSwitch.setEnabled(true);
                itemBinding.materialSwitch.setAlpha(1f);
                itemBinding.getRoot().setOnClickListener(v -> itemBinding.materialSwitch.performClick());
                itemBinding.materialSwitch.setOnClickListener(v -> {
                    boolean nowChecked = itemBinding.materialSwitch.isChecked();
                    toggleLibraryUsage(libName, nowChecked);
                    applyBadgeStyle(itemBinding.statusBadge, nowChecked);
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
                    if (safeName(library).toLowerCase(Locale.ROOT).contains(q)) {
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
