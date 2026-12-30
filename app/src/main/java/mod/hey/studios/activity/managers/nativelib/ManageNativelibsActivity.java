package mod.hey.studios.activity.managers.nativelib;

import android.app.Dialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import dev.pranav.filepicker.FilePickerCallback;
import dev.pranav.filepicker.FilePickerDialogFragment;
import dev.pranav.filepicker.FilePickerOptions;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.databinding.DialogCreateNewFileLayoutBinding;
import pro.sketchware.databinding.DialogInputLayoutBinding;
import pro.sketchware.databinding.ManageFileBinding;
import pro.sketchware.khstudio.ide.KhStudioLibraryAnalyzer;
import pro.sketchware.khstudio.ide.KhStudioTheme;
import pro.sketchware.utility.FilePathUtil;
import pro.sketchware.utility.FileResConfig;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;

public class ManageNativelibsActivity extends BaseAppCompatActivity {

    private static final int MENU_INSPECT = 1;
    private static final int MENU_RENAME = 2;
    private static final int MENU_DELETE = 3;

    private FilePickerDialogFragment filePicker;
    private FilePathUtil fpu;
    private FileResConfig frc;
    private String numProj;
    private String rootNativeLibsPath;
    private String nativeLibrariesPath;

    private ManageFileBinding binding;
    private CustomAdapter adapter;
    private TextView bannerPathText;
    private TextView bannerDetailText;
    private TextView bannerBadge;
    private LinearLayout emptyStateView;
    private TextView emptyTitleText;
    private TextView emptyBodyText;

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "khstudio-native-io");
        t.setDaemon(true);
        return t;
    });
    private final AtomicInteger scanSeq = new AtomicInteger(0);

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ManageFileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {
            numProj = savedInstanceState.getString("sc_id");
            nativeLibrariesPath = savedInstanceState.getString("current_path");
        } else if (getIntent().hasExtra("sc_id")) {
            numProj = getIntent().getStringExtra("sc_id");
        }

        if (TextUtils.isEmpty(numProj)) {
            finish();
            return;
        }

        frc = new FileResConfig(numProj);
        fpu = new FilePathUtil();
        rootNativeLibsPath = new File(fpu.getPathNativelibs(numProj)).getAbsolutePath();

        setupDialog();
        setupUI();
        checkDir();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isInMainDirectory()) {
                    finish();
                    return;
                }
                File parent = new File(nativeLibrariesPath).getParentFile();
                if (parent == null) {
                    nativeLibrariesPath = rootNativeLibsPath;
                } else {
                    String parentPath = parent.getAbsolutePath();
                    if (parentPath.equals(rootNativeLibsPath) || parentPath.startsWith(rootNativeLibsPath + File.separator)) {
                        nativeLibrariesPath = parentPath;
                    } else {
                        nativeLibrariesPath = rootNativeLibsPath;
                    }
                }
                handleAdapter(nativeLibrariesPath);
                handleFab();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding == null || TextUtils.isEmpty(rootNativeLibsPath)) return;
        File cur = new File(nativeLibrariesPath != null ? nativeLibrariesPath : rootNativeLibsPath);
        if (!cur.exists() || !cur.isDirectory()) {
            nativeLibrariesPath = rootNativeLibsPath;
        }
        handleAdapter(nativeLibrariesPath);
        handleFab();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString("sc_id", numProj);
        outState.putString("current_path", nativeLibrariesPath);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        scanSeq.incrementAndGet();
        ioExecutor.shutdownNow();
        super.onDestroy();
    }

    private void checkDir() {
        File rootDir = new File(rootNativeLibsPath);
        if (!rootDir.exists()) {
            FileUtil.makeDir(rootNativeLibsPath);
            FileUtil.makeDir(rootNativeLibsPath + "/arm64-v8a");
            FileUtil.makeDir(rootNativeLibsPath + "/armeabi-v7a");
            FileUtil.makeDir(rootNativeLibsPath + "/x86");
            FileUtil.makeDir(rootNativeLibsPath + "/x86_64");
        }

        if (TextUtils.isEmpty(nativeLibrariesPath)) {
            nativeLibrariesPath = rootNativeLibsPath;
        } else {
            File saved = new File(nativeLibrariesPath);
            String savedAbs = saved.getAbsolutePath();
            boolean validChild = savedAbs.equals(rootNativeLibsPath)
                    || savedAbs.startsWith(rootNativeLibsPath + File.separator);
            nativeLibrariesPath = (validChild && saved.isDirectory()) ? savedAbs : rootNativeLibsPath;
        }

        handleAdapter(nativeLibrariesPath);
        handleFab();
    }

    private boolean isInMainDirectory() {
        if (TextUtils.isEmpty(nativeLibrariesPath) || TextUtils.isEmpty(rootNativeLibsPath)) {
            return true;
        }
        return new File(nativeLibrariesPath).getAbsolutePath().equals(rootNativeLibsPath);
    }

    private String getCurrentAbiName() {
        if (isInMainDirectory()) return "";
        String rel = nativeLibrariesPath.substring(rootNativeLibsPath.length());
        while (rel.startsWith(File.separator)) {
            rel = rel.substring(1);
        }
        int slash = rel.indexOf(File.separatorChar);
        return slash >= 0 ? rel.substring(0, slash) : rel;
    }

    private void setupUI() {
        int bg = KhStudioTheme.bg(this);
        int surface = KhStudioTheme.surface(this);
        int textPrimary = KhStudioTheme.textPrimary(this);
        int textSecondary = KhStudioTheme.textSecondary(this);
        int accent = KhStudioTheme.accent(this);

        // Ambil kendali penuh window insets agar tidak double padding di semua API
        binding.getRoot().setFitsSystemWindows(false);
        binding.appBarLayout.setFitsSystemWindows(false);
        binding.getRoot().setBackgroundColor(bg);
        binding.appBarLayout.setBackgroundColor(surface);
        binding.appBarLayout.setElevation(0f);
        binding.appBarLayout.setLiftOnScroll(false);
        binding.topAppBar.setBackgroundColor(surface);
        binding.topAppBar.setTitle(R.string.design_drawer_menu_nativelibs);
        binding.topAppBar.setTitleTextColor(textPrimary);
        binding.topAppBar.setSubtitleTextColor(textSecondary);
        binding.topAppBar.setNavigationIconTint(textPrimary);
        binding.topAppBar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));
        binding.appBarLayout.addView(KhStudioTheme.divider(this));
        KhStudioTheme.applySystemBars(getWindow(), this);

        // Header ringkasan di atas RecyclerView (tanpa menyentuh manage_file.xml yang shared)
        buildSummaryBanner();

        // List styling
        binding.contentLayout.setBackgroundColor(bg);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        binding.filesListRecyclerView.setLayoutParams(listLp);
        binding.filesListRecyclerView.setClipToPadding(false);
        int baseListBottom = binding.filesListRecyclerView.getPaddingBottom();
        binding.filesListRecyclerView.setPadding(0, KhStudioTheme.dp(this, 6), 0, baseListBottom);

        adapter = new CustomAdapter(new ArrayList<>());
        binding.filesListRecyclerView.setAdapter(adapter);

        // Inline empty state (supaya banner tetap kelihatan di folder kosong)
        binding.noContentLayout.setVisibility(View.GONE);
        buildInlineEmptyState();

        // Single action FAB (optionsLayout disembunyikan karena cuma 1 aksi per level)
        binding.optionsLayout.setVisibility(View.GONE);
        binding.showOptionsButton.setBackgroundTintList(ColorStateList.valueOf(accent));
        binding.showOptionsButton.setTextColor(Color.WHITE);
        binding.showOptionsButton.setIconTint(ColorStateList.valueOf(Color.WHITE));
        binding.showOptionsButton.setElevation(KhStudioTheme.dp(this, 2));
        binding.showOptionsButton.setOnClickListener(v -> {
            if (isInMainDirectory()) {
                createNewDialog();
            } else if (getSupportFragmentManager().findFragmentByTag("filePicker") == null) {
                filePicker.show(getSupportFragmentManager(), "filePicker");
            }
        });

        ViewGroup.MarginLayoutParams fabLp = (ViewGroup.MarginLayoutParams) binding.showOptionsButton.getLayoutParams();
        int baseFabBottom = fabLp.bottomMargin;
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBarLayout.setPadding(0, bars.top, 0, 0);
            binding.filesListRecyclerView.setPadding(0, KhStudioTheme.dp(this, 6), 0, baseListBottom + bars.bottom);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) binding.showOptionsButton.getLayoutParams();
            lp.bottomMargin = baseFabBottom + bars.bottom;
            binding.showOptionsButton.setLayoutParams(lp);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(binding.getRoot());
    }

    private void buildSummaryBanner() {
        int strokeW = Math.max(1, KhStudioTheme.dp(this, 1));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(
                KhStudioTheme.dp(this, 14),
                KhStudioTheme.dp(this, 12),
                KhStudioTheme.dp(this, 14),
                KhStudioTheme.dp(this, 12));
        card.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(this),
                KhStudioTheme.border(this),
                strokeW,
                KhStudioTheme.dp(this, 14)));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        bannerPathText = new TextView(this);
        bannerPathText.setTextColor(KhStudioTheme.textPrimary(this));
        bannerPathText.setTextSize(13f);
        bannerPathText.setTypeface(Typeface.DEFAULT_BOLD);
        bannerPathText.setSingleLine(true);
        bannerPathText.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        textCol.addView(bannerPathText);

        bannerDetailText = new TextView(this);
        bannerDetailText.setTextColor(KhStudioTheme.textSecondary(this));
        bannerDetailText.setTextSize(11.5f);
        bannerDetailText.setPadding(0, KhStudioTheme.dp(this, 2), 0, 0);
        textCol.addView(bannerDetailText);

        card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        bannerBadge = new TextView(this);
        bannerBadge.setTextSize(10.5f);
        bannerBadge.setTypeface(Typeface.DEFAULT_BOLD);
        bannerBadge.setPadding(
                KhStudioTheme.dp(this, 9),
                KhStudioTheme.dp(this, 4),
                KhStudioTheme.dp(this, 9),
                KhStudioTheme.dp(this, 4));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.setMarginStart(KhStudioTheme.dp(this, 10));
        card.addView(bannerBadge, bLp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(
                KhStudioTheme.dp(this, 16),
                KhStudioTheme.dp(this, 12),
                KhStudioTheme.dp(this, 16),
                KhStudioTheme.dp(this, 4));
        binding.contentLayout.addView(card, 0, cardLp);
    }

    private void buildInlineEmptyState() {
        emptyStateView = new LinearLayout(this);
        emptyStateView.setOrientation(LinearLayout.VERTICAL);
        emptyStateView.setGravity(Gravity.CENTER);
        emptyStateView.setPadding(
                KhStudioTheme.dp(this, 28),
                KhStudioTheme.dp(this, 24),
                KhStudioTheme.dp(this, 28),
                KhStudioTheme.dp(this, 100));
        emptyStateView.setVisibility(View.GONE);

        emptyTitleText = new TextView(this);
        emptyTitleText.setTextColor(KhStudioTheme.textPrimary(this));
        emptyTitleText.setTextSize(16f);
        emptyTitleText.setTypeface(Typeface.DEFAULT_BOLD);
        emptyTitleText.setGravity(Gravity.CENTER);
        emptyStateView.addView(emptyTitleText);

        emptyBodyText = new TextView(this);
        emptyBodyText.setTextColor(KhStudioTheme.textSecondary(this));
        emptyBodyText.setTextSize(12.5f);
        emptyBodyText.setGravity(Gravity.CENTER);
        emptyBodyText.setPadding(0, KhStudioTheme.dp(this, 6), 0, 0);
        emptyStateView.addView(emptyBodyText);

        binding.contentLayout.addView(
                emptyStateView,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void handleFab() {
        if (isInMainDirectory()) {
            binding.showOptionsButton.setText(R.string.common_word_new_folder);
        } else {
            binding.showOptionsButton.setText(R.string.common_word_import_library);
        }
    }

    private void handleAdapter(String dirPath) {
        if (TextUtils.isEmpty(dirPath)) return;
        ArrayList<String> files = frc.getNativelibsFile(dirPath);
        if (files == null) files = new ArrayList<>();
        Helper.sortPaths(files);

        boolean isRoot = isInMainDirectory();
        String abiName = getCurrentAbiName();
        String displayPath = isRoot ? "native_libs/" : ("native_libs / " + abiName);
        if (bannerPathText != null) bannerPathText.setText(displayPath);
        if (bannerDetailText != null) bannerDetailText.setText("Memeriksa file & 16 KB ELF...");
        binding.topAppBar.setSubtitle(isRoot ? "ABI folders" : abiName);
        applyBadgeStyle(bannerBadge, "SCAN", BadgeTone.NEUTRAL);

        if (files.isEmpty()) {
            binding.filesListRecyclerView.setVisibility(View.GONE);
            emptyStateView.setVisibility(View.VISIBLE);
            if (isRoot) {
                emptyTitleText.setText("Belum ada folder ABI");
                emptyBodyText.setText("Tap tombol New folder untuk membuat arm64-v8a, armeabi-v7a, atau x86_64.");
            } else {
                emptyTitleText.setText("Belum ada file .so di " + abiName);
                emptyBodyText.setText("Tap tombol Import library di bawah untuk menambahkan file native (.so).");
            }
        } else {
            emptyStateView.setVisibility(View.GONE);
            binding.filesListRecyclerView.setVisibility(View.VISIBLE);
        }

        adapter.setItems(files);

        final int seq = scanSeq.incrementAndGet();
        final ArrayList<String> snapshot = new ArrayList<>(files);
        final String scanAbi = abiName;
        final String scanRoot = rootNativeLibsPath;
        if (ioExecutor.isShutdown()) return;

        ioExecutor.execute(() -> {
            // Kumpulkan ABI yang benar-benar berisi file .so
            Set<String> populatedAbis = new HashSet<>();
            File rootDir = new File(scanRoot);
            File[] rootChildren = rootDir.listFiles();
            if (rootChildren != null) {
                for (File child : rootChildren) {
                    if (child != null && child.isDirectory() && KhStudioLibraryAnalyzer.isKnownAbi(child.getName())) {
                        KhStudioLibraryAnalyzer.FolderInspectResult probe =
                                KhStudioLibraryAnalyzer.inspectAbiFolder(child, null);
                        if (probe.soCount > 0) {
                            populatedAbis.add(child.getName());
                        }
                    }
                }
            }

            Map<String, Object> inspections = new HashMap<>();
            int totalSo = 0;
            int totalUnaligned = 0;
            int totalMismatch = 0;
            boolean missing64 = false;

            for (String p : snapshot) {
                File f = new File(p);
                if (f.isDirectory()) {
                    KhStudioLibraryAnalyzer.FolderInspectResult fi =
                            KhStudioLibraryAnalyzer.inspectAbiFolder(f, populatedAbis);
                    inspections.put(p, fi);
                    totalSo += fi.soCount;
                    totalUnaligned += fi.unaligned16KbCount;
                    totalMismatch += fi.mismatchCount;
                    if (fi.missing64BitPair) missing64 = true;
                } else if (f.getName().toLowerCase(Locale.ROOT).endsWith(".so")) {
                    KhStudioLibraryAnalyzer.SoInspectResult si =
                            KhStudioLibraryAnalyzer.inspectSoFile(f, scanAbi);
                    inspections.put(p, si);
                    totalSo++;
                    if (si.abiMismatch) {
                        totalMismatch++;
                    } else if (si.needs16KbFix()) {
                        totalUnaligned++;
                    }
                }
            }

            final int finalTotalSo = totalSo;
            final int finalUnaligned = totalUnaligned;
            final int finalMismatch = totalMismatch;
            final boolean finalMissing64 = missing64;
            final boolean finalHasMissingPairInRoot = isRoot
                    && ((populatedAbis.contains("armeabi-v7a") || populatedAbis.contains("armeabi"))
                    && !populatedAbis.contains("arm64-v8a")
                    || (populatedAbis.contains("x86") && !populatedAbis.contains("x86_64")));
            final int populatedCount = populatedAbis.size();

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || binding == null || seq != scanSeq.get()) {
                    return;
                }
                adapter.updateInspections(inspections);
                updateBannerSummary(
                        isRoot,
                        scanAbi,
                        finalTotalSo,
                        populatedCount,
                        finalUnaligned,
                        finalMismatch,
                        finalMissing64 || finalHasMissingPairInRoot
                );
            });
        });
    }

    private void updateBannerSummary(
            boolean isRoot,
            String abiName,
            int totalSo,
            int populatedAbiCount,
            int unaligned,
            int mismatch,
            boolean missing64
    ) {
        if (totalSo == 0) {
            bannerDetailText.setText(isRoot
                    ? "0 file .so • Buka folder ABI untuk import library"
                    : "Kosong • Siap import file .so untuk " + abiName);
            applyBadgeStyle(bannerBadge, "EMPTY", BadgeTone.NEUTRAL);
            return;
        }

        String base = totalSo + (totalSo == 1 ? " .so file" : " .so files")
                + (isRoot ? (" • " + populatedAbiCount + " ABI aktif") : "");

        if (unaligned > 0) {
            bannerDetailText.setText(base + " • " + unaligned + " belum 16 KB aligned");
            applyBadgeStyle(bannerBadge, "16KB!", BadgeTone.WARN);
        } else if (mismatch > 0) {
            bannerDetailText.setText(base + " • " + mismatch + " mismatch ABI");
            applyBadgeStyle(bannerBadge, "ABI!", BadgeTone.WARN);
        } else if (missing64) {
            bannerDetailText.setText(base + " • Pasangan 64-bit belum lengkap");
            applyBadgeStyle(bannerBadge, "64B!", BadgeTone.WARN);
        } else if (!isRoot && !KhStudioLibraryAnalyzer.is64BitAbi(abiName) && KhStudioLibraryAnalyzer.isKnownAbi(abiName)) {
            bannerDetailText.setText(base + " • Arsitektur 32-bit");
            applyBadgeStyle(bannerBadge, "32-BIT", BadgeTone.BLUE);
        } else {
            bannerDetailText.setText(base + " • ELF 16 KB page size aman");
            applyBadgeStyle(bannerBadge, "16KB OK", BadgeTone.GREEN);
        }
    }

    private enum BadgeTone {
        NEUTRAL, BLUE, GREEN, WARN
    }

    private void applyBadgeStyle(TextView tv, String text, BadgeTone tone) {
        if (tv == null) return;
        if (TextUtils.isEmpty(text)) {
            tv.setVisibility(View.GONE);
            return;
        }
        tv.setVisibility(View.VISIBLE);
        tv.setText(text);
        int strokeW = Math.max(1, KhStudioTheme.dp(this, 1));
        int radius = KhStudioTheme.dp(this, 12);
        boolean dark = KhStudioTheme.isDark(this);

        switch (tone) {
            case GREEN:
                tv.setTextColor(KhStudioTheme.greenText(this));
                tv.setBackground(KhStudioTheme.roundRect(
                        KhStudioTheme.greenBg(this),
                        KhStudioTheme.greenBorder(this),
                        strokeW, radius));
                break;
            case BLUE:
                tv.setTextColor(KhStudioTheme.blueText(this));
                tv.setBackground(KhStudioTheme.roundRect(
                        KhStudioTheme.blueBg(this),
                        KhStudioTheme.blueBorder(this),
                        strokeW, radius));
                break;
            case WARN:
                int bg = dark ? 0xFF2E2411 : 0xFFFEF3C7;
                int border = dark ? 0xFF6B4F1D : 0xFFFCD34D;
                int fg = dark ? 0xFFFCD34D : 0xFFB45309;
                tv.setTextColor(fg);
                tv.setBackground(KhStudioTheme.roundRect(bg, border, strokeW, radius));
                break;
            default:
                tv.setTextColor(KhStudioTheme.textMuted(this));
                tv.setBackground(KhStudioTheme.roundRect(
                        KhStudioTheme.surfaceAlt(this),
                        KhStudioTheme.border(this),
                        strokeW, radius));
                break;
        }
    }

    private boolean isInvalidName(String name) {
        return name.isEmpty()
                || ".".equals(name)
                || "..".equals(name)
                || name.contains("/")
                || name.contains("\\");
    }

    private void createNewDialog() {
        DialogCreateNewFileLayoutBinding dialogBinding = DialogCreateNewFileLayoutBinding.inflate(getLayoutInflater());
        var inputText = dialogBinding.inputText;
        var textInputLayout = dialogBinding.textInputLayout;

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogBinding.getRoot())
                .setTitle(R.string.manage_nativelibs_create_new_folder)
                .setMessage(R.string.manage_nativelibs_enter_name_of_new_folder)
                .setNegativeButton(R.string.common_word_cancel, (di, i) -> di.dismiss())
                .setPositiveButton(R.string.common_word_create, null)
                .create();

        dialogBinding.chipGroupTypes.setVisibility(View.GONE);
        textInputLayout.setHint(Helper.getResString(R.string.common_word_folder_name));

        inputText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                textInputLayout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        dialog.setOnShowListener(dialogInterface -> {
            Button positiveButton = ((AlertDialog) dialogInterface).getButton(DialogInterface.BUTTON_POSITIVE);
            positiveButton.setOnClickListener(view -> {
                String name = Helper.getText(inputText).trim();
                if (isInvalidName(name)) {
                    textInputLayout.setError(Helper.getResString(R.string.manage_nativelibs_invalid_folder_name));
                    return;
                }
                String path = rootNativeLibsPath + File.separator + name;
                if (FileUtil.isExistFile(path)) {
                    textInputLayout.setError(Helper.getResString(R.string.manage_java_folder_already_exists));
                    return;
                }
                FileUtil.makeDir(path);
                handleAdapter(nativeLibrariesPath);
                handleFab();
                SketchwareUtil.toast(Helper.getResString(R.string.manage_nativelibs_created_folder_successfully));
                dialog.dismiss();
            });

            Window w = dialog.getWindow();
            if (w != null) {
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            }
            inputText.requestFocus();
        });

        dialog.show();
    }

    private void setupDialog() {
        FilePickerOptions options = new FilePickerOptions();
        options.setTitle(Helper.getResString(R.string.manage_nativelibs_import_native_libraries));
        options.setMultipleSelection(true);
        options.setExtensions(new String[]{"so"});

        FilePickerCallback callback = new FilePickerCallback() {
            @Override
            public void onFilesSelected(@NotNull List<? extends File> files) {
                final String targetDir = nativeLibrariesPath;
                final String abiName = getCurrentAbiName();
                if (TextUtils.isEmpty(targetDir) || ioExecutor.isShutdown()) return;

                ioExecutor.execute(() -> {
                    int imported = 0;
                    int warned16k = 0;
                    int warnedMismatch = 0;

                    for (File file : files) {
                        if (file == null || !file.exists()) continue;
                        File dest = new File(targetDir, file.getName());
                        try {
                            copySingleOrDir(file, dest);
                            imported++;
                            if (dest.isFile() && dest.getName().toLowerCase(Locale.ROOT).endsWith(".so")) {
                                KhStudioLibraryAnalyzer.SoInspectResult elf =
                                        KhStudioLibraryAnalyzer.inspectSoFile(dest, abiName);
                                if (elf.isElf) {
                                    if (elf.abiMismatch) warnedMismatch++;
                                    else if (elf.needs16KbFix()) warned16k++;
                                }
                            }
                        } catch (IOException e) {
                            String errMsg = e.getMessage() != null ? e.getMessage() : "IO error";
                            runOnUiThread(() -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    SketchwareUtil.toastError(Helper.getResString(
                                            R.string.manage_nativelibs_import_library_failed, errMsg));
                                }
                            });
                        }
                    }

                    final int fImported = imported;
                    final int fWarned16k = warned16k;
                    final int fWarnedMismatch = warnedMismatch;
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        handleAdapter(nativeLibrariesPath);
                        handleFab();
                        if (fImported > 0) {
                            StringBuilder msg = new StringBuilder("Imported ")
                                    .append(fImported)
                                    .append(fImported == 1 ? " file" : " files");
                            if (fWarned16k > 0) msg.append(" • ").append(fWarned16k).append(" belum 16 KB");
                            if (fWarnedMismatch > 0) msg.append(" • ").append(fWarnedMismatch).append(" mismatch ABI");
                            SketchwareUtil.toast(msg.toString());
                        }
                    });
                });
            }
        };

        filePicker = new FilePickerDialogFragment(options, callback);
    }

    private void copySingleOrDir(File src, File dst) throws IOException {
        if (src.isDirectory()) {
            FileUtil.copyDirectory(src, dst);
            return;
        }
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (InputStream in = new FileInputStream(src);
             OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[16384];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
    }

    private void showRenameDialog(String path) {
        File source = new File(path);
        File parent = source.getParentFile();
        if (parent == null) return;

        DialogInputLayoutBinding dialogBinding = DialogInputLayoutBinding.inflate(getLayoutInflater());
        var inputText = dialogBinding.inputText;

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.assets_manager_rename)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_word_cancel, (di, i) -> di.dismiss())
                .setPositiveButton(R.string.assets_manager_rename, (di, i) -> {
                    String newName = Helper.getText(inputText).trim();
                    if (isInvalidName(newName)) {
                        SketchwareUtil.toastError(Helper.getResString(R.string.manage_nativelibs_invalid_folder_name));
                    } else if (newName.equals(source.getName())) {
                        SketchwareUtil.toast(Helper.getResString(R.string.common_word_nothing_changed));
                    } else {
                        File dest = new File(parent, newName);
                        if (dest.exists()) {
                            SketchwareUtil.toastError("Nama file/folder sudah ada");
                        } else if (FileUtil.renameFile(path, dest.getAbsolutePath())) {
                            SketchwareUtil.toast(Helper.getResString(R.string.common_word_renamed_successfully));
                        } else {
                            SketchwareUtil.toastError(Helper.getResString(R.string.manage_nativelibs_renaming_failed));
                        }
                        handleAdapter(nativeLibrariesPath);
                        handleFab();
                    }
                    di.dismiss();
                })
                .create();

        inputText.setText(source.getName());
        inputText.setSelection(source.getName().length());
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        inputText.requestFocus();
    }

    private void confirmDelete(String path) {
        File f = new File(path);
        boolean isDir = f.isDirectory();
        new MaterialAlertDialogBuilder(this)
                .setTitle(isDir ? "Hapus folder ABI?" : "Hapus file?")
                .setMessage(isDir
                        ? "Folder \"" + f.getName() + "\" beserta seluruh isinya akan dihapus permanen."
                        : "File \"" + f.getName() + "\" akan dihapus permanen.")
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_delete, (d, which) -> deletePathAsync(path))
                .show();
    }

    private void deletePathAsync(String path) {
        if (ioExecutor.isShutdown()) return;
        ioExecutor.execute(() -> {
            FileUtil.deleteFile(path);
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    handleAdapter(nativeLibrariesPath);
                    handleFab();
                    SketchwareUtil.toast(Helper.getResString(R.string.str_deleted));
                }
            });
        });
    }

    private void showSoInspectorDialog(String path, @Nullable KhStudioLibraryAnalyzer.SoInspectResult info) {
        File file = new File(path);
        KhStudioLibraryAnalyzer.SoInspectResult res = info != null
                ? info
                : KhStudioLibraryAnalyzer.inspectSoFile(file, getCurrentAbiName());

        boolean dark = KhStudioTheme.isDark(this);
        int bg = KhStudioTheme.surface(this);
        int surfaceAlt = KhStudioTheme.surfaceAlt(this);
        int border = KhStudioTheme.border(this);
        int textPrimary = KhStudioTheme.textPrimary(this);
        int textSecondary = KhStudioTheme.textSecondary(this);
        int accent = KhStudioTheme.accent(this);
        int strokeW = Math.max(1, KhStudioTheme.dp(this, 1));
        int pad = KhStudioTheme.dp(this, 18);

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, KhStudioTheme.dp(this, 14));
        root.setBackground(KhStudioTheme.roundRect(bg, border, strokeW, KhStudioTheme.dp(this, 20)));

        TextView title = new TextView(this);
        title.setText(file.getName());
        title.setTextColor(textPrimary);
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText((TextUtils.isEmpty(res.abiFolder) ? "native_libs" : res.abiFolder)
                + " • " + KhStudioLibraryAnalyzer.formatBytes(res.sizeBytes));
        sub.setTextColor(textSecondary);
        sub.setTextSize(12f);
        sub.setPadding(0, KhStudioTheme.dp(this, 2), 0, KhStudioTheme.dp(this, 12));
        root.addView(sub);

        root.addView(KhStudioTheme.divider(this));

        // Verdict card
        String verdictTitle;
        String verdictDesc;
        int vBg;
        int vBorder;
        int vFg;
        if (!res.isElf) {
            verdictTitle = "Bukan file ELF valid";
            verdictDesc = res.detail;
            vBg = surfaceAlt;
            vBorder = border;
            vFg = textSecondary;
        } else if (res.abiMismatch) {
            verdictTitle = "⚠ Mismatch arsitektur ABI";
            verdictDesc = "File " + res.getElfLabel() + " tidak cocok untuk folder \"" + res.abiFolder + "\". Pindahkan ke folder ABI yang sesuai.";
            vBg = dark ? 0xFF2E2411 : 0xFFFEF3C7;
            vBorder = dark ? 0xFF6B4F1D : 0xFFFCD34D;
            vFg = dark ? 0xFFFCD34D : 0xFFB45309;
        } else if (res.needs16KbFix()) {
            verdictTitle = "⚠ Belum 16 KB page aligned";
            verdictDesc = res.detail + ". Rebuild library ini dengan NDK terbaru / linker -Wl,-z,max-page-size=16384 agar lolos syarat update Google Play mulai 1 Feb 2027.";
            vBg = dark ? 0xFF2E2411 : 0xFFFEF3C7;
            vBorder = dark ? 0xFF6B4F1D : 0xFFFCD34D;
            vFg = dark ? 0xFFFCD34D : 0xFFB45309;
        } else if (res.is64Bit) {
            verdictTitle = "✓ 16 KB ELF alignment OK";
            verdictDesc = "Semua segment PT_LOAD sudah selaras minimal 16 KB (" + KhStudioLibraryAnalyzer.formatAlign(res.minAlign) + ").";
            vBg = KhStudioTheme.greenBg(this);
            vBorder = KhStudioTheme.greenBorder(this);
            vFg = KhStudioTheme.greenText(this);
        } else {
            verdictTitle = "32-bit ELF library";
            verdictDesc = "Pastikan versi 64-bit yang sepadan juga tersedia di folder arm64-v8a / x86_64.";
            vBg = KhStudioTheme.blueBg(this);
            vBorder = KhStudioTheme.blueBorder(this);
            vFg = KhStudioTheme.blueText(this);
        }

        LinearLayout vCard = new LinearLayout(this);
        vCard.setOrientation(LinearLayout.VERTICAL);
        vCard.setPadding(KhStudioTheme.dp(this, 12), KhStudioTheme.dp(this, 10),
                KhStudioTheme.dp(this, 12), KhStudioTheme.dp(this, 10));
        vCard.setBackground(KhStudioTheme.roundRect(vBg, vBorder, strokeW, KhStudioTheme.dp(this, 12)));

        TextView vTitleTv = new TextView(this);
        vTitleTv.setText(verdictTitle);
        vTitleTv.setTextColor(vFg);
        vTitleTv.setTextSize(13f);
        vTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        vCard.addView(vTitleTv);

        TextView vDescTv = new TextView(this);
        vDescTv.setText(verdictDesc);
        vDescTv.setTextColor(textSecondary);
        vDescTv.setTextSize(11.5f);
        vDescTv.setPadding(0, KhStudioTheme.dp(this, 4), 0, 0);
        vCard.addView(vDescTv);

        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = KhStudioTheme.dp(this, 12);
        vLp.bottomMargin = KhStudioTheme.dp(this, 10);
        root.addView(vCard, vLp);

        // Spec rows
        addSpecRow(root, "Format", res.getElfLabel());
        addSpecRow(root, "PT_LOAD Align", res.minAlign > 0L ? KhStudioLibraryAnalyzer.formatAlign(res.minAlign) : "-");
        addSpecRow(root, "Folder ABI", TextUtils.isEmpty(res.abiFolder) ? "-" : res.abiFolder);
        addSpecRow(root, "Ukuran", KhStudioLibraryAnalyzer.formatBytes(res.sizeBytes));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, KhStudioTheme.dp(this, 14), 0, 0);

        TextView btnDelete = makeButton("Hapus", surfaceAlt, border, dark ? 0xFFFCA5A5 : 0xFFB91C1C, strokeW);
        btnDelete.setOnClickListener(v -> {
            dialog.dismiss();
            confirmDelete(path);
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMarginEnd(KhStudioTheme.dp(this, 6));
        actions.addView(btnDelete, lp1);

        TextView btnRename = makeButton("Rename", surfaceAlt, border, textPrimary, strokeW);
        btnRename.setOnClickListener(v -> {
            dialog.dismiss();
            showRenameDialog(path);
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.setMarginEnd(KhStudioTheme.dp(this, 6));
        actions.addView(btnRename, lp2);

        TextView btnClose = makeButton("Tutup", accent, accent, Color.WHITE, strokeW);
        btnClose.setOnClickListener(v -> dialog.dismiss());
        actions.addView(btnClose, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(actions);
        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(
                    Math.round(getResources().getDisplayMetrics().widthPixels * 0.90f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void addSpecRow(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(KhStudioTheme.dp(this, 2), KhStudioTheme.dp(this, 4),
                KhStudioTheme.dp(this, 2), KhStudioTheme.dp(this, 4));

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(KhStudioTheme.textMuted(this));
        l.setTextSize(12f);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(KhStudioTheme.textPrimary(this));
        v.setTextSize(12f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(v);

        parent.addView(row);
    }

    private TextView makeButton(String label, int fill, int stroke, int textColor, int strokeW) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setPadding(
                KhStudioTheme.dp(this, 8),
                KhStudioTheme.dp(this, 10),
                KhStudioTheme.dp(this, 8),
                KhStudioTheme.dp(this, 10));
        tv.setBackground(KhStudioTheme.rippleRect(this, fill, stroke, strokeW, KhStudioTheme.dp(this, 11)));
        return tv;
    }

    private class CustomAdapter extends RecyclerView.Adapter<CustomAdapter.ViewHolder> {

        private final List<String> data;
        private final Map<String, Object> inspections = new HashMap<>();

        CustomAdapter(List<String> items) {
            this.data = items;
        }

        void setItems(List<String> items) {
            data.clear();
            data.addAll(items);
            inspections.clear();
            notifyDataSetChanged();
        }

        void updateInspections(Map<String, Object> map) {
            inspections.clear();
            inspections.putAll(map);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int strokeW = Math.max(1, KhStudioTheme.dp(parent.getContext(), 1));
            int padH = KhStudioTheme.dp(parent.getContext(), 14);
            int padV = KhStudioTheme.dp(parent.getContext(), 12);

            LinearLayout card = new LinearLayout(parent.getContext());
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setClickable(true);
            card.setFocusable(true);
            card.setMinimumHeight(KhStudioTheme.dp(parent.getContext(), 64));
            card.setPadding(padH, padV, KhStudioTheme.dp(parent.getContext(), 10), padV);
            card.setBackground(KhStudioTheme.rippleRect(
                    parent.getContext(),
                    KhStudioTheme.surface(parent.getContext()),
                    KhStudioTheme.border(parent.getContext()),
                    strokeW,
                    KhStudioTheme.dp(parent.getContext(), 14)));

            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(
                    KhStudioTheme.dp(parent.getContext(), 16),
                    KhStudioTheme.dp(parent.getContext(), 4),
                    KhStudioTheme.dp(parent.getContext(), 16),
                    KhStudioTheme.dp(parent.getContext(), 4));
            card.setLayoutParams(lp);

            FrameLayout iconBox = new FrameLayout(parent.getContext());
            int iconBoxSize = KhStudioTheme.dp(parent.getContext(), 40);
            card.addView(iconBox, new LinearLayout.LayoutParams(iconBoxSize, iconBoxSize));

            ImageView icon = new ImageView(parent.getContext());
            int iconSize = KhStudioTheme.dp(parent.getContext(), 20);
            FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER);
            iconBox.addView(icon, iconLp);

            LinearLayout textCol = new LinearLayout(parent.getContext());
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tLp.setMarginStart(KhStudioTheme.dp(parent.getContext(), 12));
            tLp.setMarginEnd(KhStudioTheme.dp(parent.getContext(), 8));

            TextView title = new TextView(parent.getContext());
            title.setTextColor(KhStudioTheme.textPrimary(parent.getContext()));
            title.setTextSize(14f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            textCol.addView(title);

            TextView subtitle = new TextView(parent.getContext());
            subtitle.setTextColor(KhStudioTheme.textSecondary(parent.getContext()));
            subtitle.setTextSize(11.5f);
            subtitle.setPadding(0, KhStudioTheme.dp(parent.getContext(), 2), 0, 0);
            subtitle.setSingleLine(true);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            textCol.addView(subtitle);
            card.addView(textCol, tLp);

            TextView badge = new TextView(parent.getContext());
            badge.setTextSize(10f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(
                    KhStudioTheme.dp(parent.getContext(), 8),
                    KhStudioTheme.dp(parent.getContext(), 3),
                    KhStudioTheme.dp(parent.getContext(), 8),
                    KhStudioTheme.dp(parent.getContext(), 3));
            card.addView(badge);

            TextView more = new TextView(parent.getContext());
            more.setText("⋮");
            more.setTextColor(KhStudioTheme.textSecondary(parent.getContext()));
            more.setTextSize(18f);
            more.setTypeface(Typeface.DEFAULT_BOLD);
            more.setGravity(Gravity.CENTER);
            more.setClickable(true);
            more.setFocusable(true);
            more.setBackground(KhStudioTheme.rippleRect(
                    parent.getContext(), Color.TRANSPARENT, 0, 0, KhStudioTheme.dp(parent.getContext(), 16)));
            int moreSize = KhStudioTheme.dp(parent.getContext(), 32);
            LinearLayout.LayoutParams moreLp = new LinearLayout.LayoutParams(moreSize, moreSize);
            moreLp.setMarginStart(KhStudioTheme.dp(parent.getContext(), 4));
            card.addView(more, moreLp);

            return new ViewHolder(card, iconBox, icon, title, subtitle, badge, more);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder h, int position) {
            String path = data.get(position);
            File file = new File(path);
            boolean isDir = file.isDirectory();
            boolean isSo = !isDir && file.getName().toLowerCase(Locale.ROOT).endsWith(".so");
            int strokeW = Math.max(1, KhStudioTheme.dp(ManageNativelibsActivity.this, 1));
            int iconRadius = KhStudioTheme.dp(ManageNativelibsActivity.this, 12);
            boolean dark = KhStudioTheme.isDark(ManageNativelibsActivity.this);

            h.title.setText(file.getName());
            h.icon.setImageResource(isDir ? R.drawable.ic_mtrl_folder : R.drawable.ic_mtrl_file);

            Object cached = inspections.get(path);
            if (isDir) {
                if (cached instanceof KhStudioLibraryAnalyzer.FolderInspectResult) {
                    KhStudioLibraryAnalyzer.FolderInspectResult fi =
                            (KhStudioLibraryAnalyzer.FolderInspectResult) cached;
                    if (fi.soCount == 0) {
                        h.subtitle.setText(fi.knownAbi
                                ? (fi.is64BitAbi ? "64-bit ABI • Kosong" : "32-bit ABI • Kosong")
                                : "Folder kosong");
                        applyBadgeStyle(h.badge, "", BadgeTone.NEUTRAL);
                        setIconTone(h, KhStudioTheme.surfaceAlt(ManageNativelibsActivity.this),
                                KhStudioTheme.border(ManageNativelibsActivity.this),
                                KhStudioTheme.textSecondary(ManageNativelibsActivity.this),
                                strokeW, iconRadius);
                    } else if (fi.unaligned16KbCount > 0) {
                        h.subtitle.setText(fi.soCount + " .so • " + KhStudioLibraryAnalyzer.formatBytes(fi.totalBytes)
                                + " • " + fi.unaligned16KbCount + " belum 16 KB");
                        applyBadgeStyle(h.badge, "16KB!", BadgeTone.WARN);
                        setIconTone(h, dark ? 0xFF2E2411 : 0xFFFEF3C7,
                                dark ? 0xFF6B4F1D : 0xFFFCD34D,
                                dark ? 0xFFFCD34D : 0xFFB45309,
                                strokeW, iconRadius);
                    } else if (fi.mismatchCount > 0) {
                        h.subtitle.setText(fi.soCount + " .so • " + fi.mismatchCount + " mismatch ABI");
                        applyBadgeStyle(h.badge, "ABI!", BadgeTone.WARN);
                        setIconTone(h, dark ? 0xFF2E2411 : 0xFFFEF3C7,
                                dark ? 0xFF6B4F1D : 0xFFFCD34D,
                                dark ? 0xFFFCD34D : 0xFFB45309,
                                strokeW, iconRadius);
                    } else if (fi.missing64BitPair) {
                        h.subtitle.setText(fi.soCount + " .so • Belum ada pasangan 64-bit");
                        applyBadgeStyle(h.badge, "64B!", BadgeTone.WARN);
                        setIconTone(h, dark ? 0xFF2E2411 : 0xFFFEF3C7,
                                dark ? 0xFF6B4F1D : 0xFFFCD34D,
                                dark ? 0xFFFCD34D : 0xFFB45309,
                                strokeW, iconRadius);
                    } else if (fi.is64BitAbi) {
                        h.subtitle.setText(fi.soCount + " .so • " + KhStudioLibraryAnalyzer.formatBytes(fi.totalBytes));
                        applyBadgeStyle(h.badge, "16KB OK", BadgeTone.GREEN);
                        setIconTone(h, KhStudioTheme.blueBg(ManageNativelibsActivity.this),
                                KhStudioTheme.blueBorder(ManageNativelibsActivity.this),
                                KhStudioTheme.accent(ManageNativelibsActivity.this),
                                strokeW, iconRadius);
                    } else {
                        h.subtitle.setText(fi.soCount + " .so • " + KhStudioLibraryAnalyzer.formatBytes(fi.totalBytes));
                        applyBadgeStyle(h.badge, fi.knownAbi ? "32-BIT" : String.valueOf(fi.soCount), BadgeTone.BLUE);
                        setIconTone(h, KhStudioTheme.blueBg(ManageNativelibsActivity.this),
                                KhStudioTheme.blueBorder(ManageNativelibsActivity.this),
                                KhStudioTheme.accent(ManageNativelibsActivity.this),
                                strokeW, iconRadius);
                    }
                } else {
                    h.subtitle.setText("Memeriksa folder...");
                    applyBadgeStyle(h.badge, "", BadgeTone.NEUTRAL);
                    setIconTone(h, KhStudioTheme.surfaceAlt(ManageNativelibsActivity.this),
                            KhStudioTheme.border(ManageNativelibsActivity.this),
                            KhStudioTheme.textSecondary(ManageNativelibsActivity.this),
                            strokeW, iconRadius);
                }
            } else if (isSo) {
                if (cached instanceof KhStudioLibraryAnalyzer.SoInspectResult) {
                    KhStudioLibraryAnalyzer.SoInspectResult si =
                            (KhStudioLibraryAnalyzer.SoInspectResult) cached;
                    h.subtitle.setText(si.getElfLabel() + " • " + KhStudioLibraryAnalyzer.formatBytes(si.sizeBytes));
                    if (!si.isElf) {
                        applyBadgeStyle(h.badge, "NON-ELF", BadgeTone.WARN);
                        setIconTone(h, dark ? 0xFF2E2411 : 0xFFFEF3C7,
                                dark ? 0xFF6B4F1D : 0xFFFCD34D,
                                dark ? 0xFFFCD34D : 0xFFB45309,
                                strokeW, iconRadius);
                    } else if (si.abiMismatch) {
                        applyBadgeStyle(h.badge, "ABI!", BadgeTone.WARN);
                        setIconTone(h, dark ? 0xFF2E2411 : 0xFFFEF3C7,
                                dark ? 0xFF6B4F1D : 0xFFFCD34D,
                                dark ? 0xFFFCD34D : 0xFFB45309,
                                strokeW, iconRadius);
                    } else if (si.needs16KbFix()) {
                        applyBadgeStyle(h.badge, "4KB!", BadgeTone.WARN);
                        setIconTone(h, dark ? 0xFF2E2411 : 0xFFFEF3C7,
                                dark ? 0xFF6B4F1D : 0xFFFCD34D,
                                dark ? 0xFFFCD34D : 0xFFB45309,
                                strokeW, iconRadius);
                    } else if (si.is64Bit) {
                        applyBadgeStyle(h.badge, "16KB OK", BadgeTone.GREEN);
                        setIconTone(h, KhStudioTheme.greenBg(ManageNativelibsActivity.this),
                                KhStudioTheme.greenBorder(ManageNativelibsActivity.this),
                                KhStudioTheme.greenText(ManageNativelibsActivity.this),
                                strokeW, iconRadius);
                    } else {
                        applyBadgeStyle(h.badge, "32-BIT", BadgeTone.BLUE);
                        setIconTone(h, KhStudioTheme.blueBg(ManageNativelibsActivity.this),
                                KhStudioTheme.blueBorder(ManageNativelibsActivity.this),
                                KhStudioTheme.accent(ManageNativelibsActivity.this),
                                strokeW, iconRadius);
                    }
                } else {
                    h.subtitle.setText(KhStudioLibraryAnalyzer.formatBytes(file.length()) + " • Membaca ELF...");
                    applyBadgeStyle(h.badge, "", BadgeTone.NEUTRAL);
                    setIconTone(h, KhStudioTheme.surfaceAlt(ManageNativelibsActivity.this),
                            KhStudioTheme.border(ManageNativelibsActivity.this),
                            KhStudioTheme.textSecondary(ManageNativelibsActivity.this),
                            strokeW, iconRadius);
                }
            } else {
                h.subtitle.setText(KhStudioLibraryAnalyzer.formatBytes(file.length()) + " • File lain");
                applyBadgeStyle(h.badge, "", BadgeTone.NEUTRAL);
                setIconTone(h, KhStudioTheme.surfaceAlt(ManageNativelibsActivity.this),
                        KhStudioTheme.border(ManageNativelibsActivity.this),
                        KhStudioTheme.textSecondary(ManageNativelibsActivity.this),
                        strokeW, iconRadius);
            }

            h.itemView.setOnClickListener(v -> {
                if (isDir) {
                    nativeLibrariesPath = file.getAbsolutePath();
                    handleAdapter(nativeLibrariesPath);
                    handleFab();
                } else if (isSo) {
                    KhStudioLibraryAnalyzer.SoInspectResult info =
                            cached instanceof KhStudioLibraryAnalyzer.SoInspectResult
                                    ? (KhStudioLibraryAnalyzer.SoInspectResult) cached
                                    : null;
                    showSoInspectorDialog(path, info);
                }
            });

            h.more.setOnClickListener(v -> showItemPopup(v, path, isDir, isSo, cached));
            h.itemView.setOnLongClickListener(v -> {
                showItemPopup(h.more, path, isDir, isSo, cached);
                return true;
            });
        }

        private void setIconTone(ViewHolder h, int bg, int border, int tint, int strokeW, int radius) {
            h.iconBox.setBackground(KhStudioTheme.roundRect(bg, border, strokeW, radius));
            ImageViewCompat.setImageTintList(h.icon, ColorStateList.valueOf(tint));
        }

        private void showItemPopup(View anchor, String path, boolean isDir, boolean isSo, Object cached) {
            PopupMenu menu = new PopupMenu(ManageNativelibsActivity.this, anchor);
            if (isSo) {
                menu.getMenu().add(Menu.NONE, MENU_INSPECT, 0, "Inspect ELF");
            }
            menu.getMenu().add(Menu.NONE, MENU_RENAME, 1, R.string.assets_manager_rename);
            menu.getMenu().add(Menu.NONE, MENU_DELETE, 2, R.string.common_word_delete);

            menu.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == MENU_INSPECT && isSo) {
                    KhStudioLibraryAnalyzer.SoInspectResult info =
                            cached instanceof KhStudioLibraryAnalyzer.SoInspectResult
                                    ? (KhStudioLibraryAnalyzer.SoInspectResult) cached
                                    : null;
                    showSoInspectorDialog(path, info);
                    return true;
                } else if (id == MENU_RENAME) {
                    showRenameDialog(path);
                    return true;
                } else if (id == MENU_DELETE) {
                    confirmDelete(path);
                    return true;
                }
                return false;
            });
            menu.show();
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            final FrameLayout iconBox;
            final ImageView icon;
            final TextView title;
            final TextView subtitle;
            final TextView badge;
            final TextView more;

            ViewHolder(View itemView, FrameLayout iconBox, ImageView icon,
                       TextView title, TextView subtitle, TextView badge, TextView more) {
                super(itemView);
                this.iconBox = iconBox;
                this.icon = icon;
                this.title = title;
                this.subtitle = subtitle;
                this.badge = badge;
                this.more = more;
            }
        }
    }
}
