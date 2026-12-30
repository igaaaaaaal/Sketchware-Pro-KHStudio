package com.besome.sketch.editor.manage.library;

import static android.text.TextUtils.isEmpty;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.beans.ProjectLibraryBean;
import com.besome.sketch.editor.manage.library.admob.AdmobActivity;
import com.besome.sketch.editor.manage.library.admob.ManageAdmobActivity;
import com.besome.sketch.editor.manage.library.compat.ManageCompatActivity;
import com.besome.sketch.editor.manage.library.firebase.ManageFirebaseActivity;
import com.besome.sketch.editor.manage.library.googlemap.ManageGoogleMapActivity;
import com.besome.sketch.editor.manage.library.material3.Material3LibraryActivity;
import com.besome.sketch.editor.manage.library.material3.Material3LibraryItemView;
import com.besome.sketch.editor.manage.library.material3.Material3LibraryManager;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import a.a.a.MA;
import a.a.a.jC;
import a.a.a.UiUtils;
import dev.aldi.sayuti.editor.manage.LocalLibrariesUtil;
import dev.aldi.sayuti.editor.manage.ManageLocalLibraryActivity;
import mod.hey.studios.activity.managers.nativelib.ManageNativelibsActivity;
import mod.jbk.editor.manage.library.ExcludeBuiltInLibrariesActivity;
import mod.jbk.editor.manage.library.ExcludeBuiltInLibrariesLibraryItemView;
import pro.sketchware.R;
import pro.sketchware.databinding.ManageLibraryBinding;
import pro.sketchware.khstudio.ide.KhStudioTheme;
import pro.sketchware.utility.AnalyticsHelper;

public class ManageLibraryActivity extends BaseAppCompatActivity implements View.OnClickListener {

    private final int REQUEST_CODE_ADMOB_ACTIVITY = 234;
    private final int REQUEST_CODE_APPCOMPAT_ACTIVITY = 231;
    private final int REQUEST_CODE_FIREBASE_ACTIVITY = 230;
    private final int REQUEST_CODE_GOOGLE_MAPS_ACTIVITY = 241;
    private final int REQUEST_CODE_MATERIAL3_ACTIVITY = 242;
    private final int REQUEST_CODE_CUSTOM_ITEM_LIBRARY_ACTIVITY = 243;

    private String sc_id;
    private ManageLibraryBinding binding;
    private LinearLayout libraryItemLayout;
    private TextView summarySubtitle;
    private TextView summaryBadge;
    private LibraryItemView localLibItemView;

    private ProjectLibraryBean firebaseLibraryBean;
    private ProjectLibraryBean compatLibraryBean;
    private ProjectLibraryBean admobLibraryBean;
    private ProjectLibraryBean googleMapLibraryBean;

    private String originalFirebaseUseYn = "N";
    private String originalCompatUseYn = "N";
    private String originalAdmobUseYn = "N";
    private String originalGoogleMapUseYn = "N";

    private final List<LibraryItemView> libraryItems = new ArrayList<>();

    private final ActivityResultLauncher<Intent> compatLibraryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ProjectLibraryBean compatBean = result.getData().getParcelableExtra("compat");
                    initializeLibrary(compatBean);
                    if (compatBean != null && "Y".equals(compatBean.useYn)) {
                        AnalyticsHelper.logAddLibrary(this, "AppCompat", "built_in");
                    }
                }
            });

    private final ActivityResultLauncher<Intent> material3LibraryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ProjectLibraryBean compatBean = result.getData().getParcelableExtra("compat");
                    initializeLibrary(compatBean);
                    if (compatBean != null && "Y".equals(compatBean.useYn)) {
                        AnalyticsHelper.logAddLibrary(this, "Material3", "built_in");
                    }
                }
            });

    private final ActivityResultLauncher<Intent> firebaseLibraryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ProjectLibraryBean libraryBean = result.getData().getParcelableExtra("firebase");
                    initializeLibrary(libraryBean);
                    if (libraryBean != null && "Y".equals(libraryBean.useYn)) {
                        AnalyticsHelper.logAddLibrary(this, "Firebase", "built_in");
                    }
                    if (libraryBean != null && libraryBean.useYn.equals("Y") && !compatLibraryBean.useYn.equals("Y")) {
                        libraryBean = compatLibraryBean;
                        libraryBean.useYn = "Y";
                        initializeLibrary(libraryBean);
                        showFirebaseNeedCompatDialog();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> admobLibraryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ProjectLibraryBean admobBean = result.getData().getParcelableExtra("admob");
                    initializeLibrary(admobBean);
                    if (admobBean != null && "Y".equals(admobBean.useYn)) {
                        AnalyticsHelper.logAddLibrary(this, "AdMob", "built_in");
                    }
                }
            });

    private final ActivityResultLauncher<Intent> googleMapsLibraryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ProjectLibraryBean mapsBean = result.getData().getParcelableExtra("google_map");
                    initializeLibrary(mapsBean);
                    if (mapsBean != null && "Y".equals(mapsBean.useYn)) {
                        AnalyticsHelper.logAddLibrary(this, "GoogleMaps", "built_in");
                    }
                }
            });

    private final ActivityResultLauncher<Intent> customItemLibraryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    initializeLibrary(null);
                }
            });

    private void buildSummaryCard() {
        int strokeW = Math.max(1, KhStudioTheme.dp(this, 1));
        int hPad = KhStudioTheme.dp(this, 16);
        int vPad = KhStudioTheme.dp(this, 14);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(hPad, vPad, hPad, vPad);
        card.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(this),
                KhStudioTheme.border(this),
                strokeW,
                KhStudioTheme.dp(this, 16)));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView cardTitle = new TextView(this);
        cardTitle.setText("Library Overview");
        cardTitle.setTextColor(KhStudioTheme.textPrimary(this));
        cardTitle.setTextSize(14.5f);
        cardTitle.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(cardTitle);

        summarySubtitle = new TextView(this);
        summarySubtitle.setTextColor(KhStudioTheme.textSecondary(this));
        summarySubtitle.setTextSize(12f);
        summarySubtitle.setPadding(0, KhStudioTheme.dp(this, 2), 0, 0);
        textCol.addView(summarySubtitle);

        card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        summaryBadge = new TextView(this);
        summaryBadge.setTextSize(11f);
        summaryBadge.setTypeface(Typeface.DEFAULT_BOLD);
        summaryBadge.setPadding(
                KhStudioTheme.dp(this, 10),
                KhStudioTheme.dp(this, 5),
                KhStudioTheme.dp(this, 10),
                KhStudioTheme.dp(this, 5));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.setMarginStart(KhStudioTheme.dp(this, 10));
        card.addView(summaryBadge, badgeLp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(
                KhStudioTheme.dp(this, 16),
                KhStudioTheme.dp(this, 4),
                KhStudioTheme.dp(this, 16),
                KhStudioTheme.dp(this, 4));
        libraryItemLayout.addView(card, cardLp);
    }

    private void refreshSummaryAndExternalCounts() {
        if (summaryBadge == null || summarySubtitle == null) return;

        int activeCount = 0;
        if (compatLibraryBean != null && ProjectLibraryBean.LIB_USE_Y.equals(compatLibraryBean.useYn)) {
            activeCount++;
        }
        if (compatLibraryBean != null && new Material3LibraryManager(compatLibraryBean).isMaterial3Enabled()) {
            activeCount++;
        }
        if (firebaseLibraryBean != null && ProjectLibraryBean.LIB_USE_Y.equals(firebaseLibraryBean.useYn)) {
            activeCount++;
        }
        if (admobLibraryBean != null && ProjectLibraryBean.LIB_USE_Y.equals(admobLibraryBean.useYn)) {
            activeCount++;
        }
        if (googleMapLibraryBean != null && ProjectLibraryBean.LIB_USE_Y.equals(googleMapLibraryBean.useYn)) {
            activeCount++;
        }

        int localCount = countLocalLibraries();
        int excludedCount = countExcludedLibraries();

        summarySubtitle.setText(localCount + " local • " + excludedCount + " excluded");
        summaryBadge.setText(activeCount + " / 5 ON");
        int strokeW = Math.max(1, KhStudioTheme.dp(this, 1));
        if (activeCount > 0) {
            summaryBadge.setTextColor(KhStudioTheme.blueText(this));
            summaryBadge.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.blueBg(this),
                    KhStudioTheme.blueBorder(this),
                    strokeW,
                    KhStudioTheme.dp(this, 16)));
        } else {
            summaryBadge.setTextColor(KhStudioTheme.textMuted(this));
            summaryBadge.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.surfaceAlt(this),
                    KhStudioTheme.border(this),
                    strokeW,
                    KhStudioTheme.dp(this, 16)));
        }

        if (localLibItemView != null) {
            if (localCount > 0) {
                localLibItemView.description.setText(
                        localCount == 1
                                ? "1 local library configured"
                                : localCount + " local libraries configured");
                localLibItemView.setCounterBadge(String.valueOf(localCount));
            } else {
                localLibItemView.description.setText(
                        ProjectLibraryBean.getLibraryResDesc(ProjectLibraryBean.PROJECT_LIB_TYPE_LOCAL_LIB));
                localLibItemView.setCounterBadge(null);
            }
        }
    }

    private int countLocalLibraries() {
        try {
            Object res = LocalLibrariesUtil.getLocalLibraries(sc_id);
            if (res instanceof Collection) {
                return ((Collection<?>) res).size();
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private int countExcludedLibraries() {
        try {
            if (!ExcludeBuiltInLibrariesActivity.isExcludingEnabled(sc_id)) {
                return 0;
            }
            List<?> list = ExcludeBuiltInLibrariesActivity.getExcludedLibraries(sc_id);
            return list != null ? list.size() : 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private LibraryCategoryView addCategoryItem(String text) {
        LibraryCategoryView libraryCategoryView = new LibraryCategoryView(this);
        libraryCategoryView.setTitle(text);
        libraryItemLayout.addView(libraryCategoryView);
        return libraryCategoryView;
    }

    private void addLibraryItem(@Nullable ProjectLibraryBean libraryBean, LibraryCategoryView parent) {
        addLibraryItem(libraryBean, parent, true);
    }

    private void addLibraryItem(@Nullable ProjectLibraryBean libraryBean, LibraryCategoryView parent, boolean addDivider) {
        LibraryItemView libraryItemView = new LibraryItemView(this);
        libraryItemView.setTag(libraryBean != null ? libraryBean.libType : null);
        libraryItemView.setData(libraryBean);
        libraryItemView.setOnClickListener(this);

        if (libraryBean != null
                && (libraryBean.libType == ProjectLibraryBean.PROJECT_LIB_TYPE_LOCAL_LIB
                || libraryBean.libType == ProjectLibraryBean.PROJECT_LIB_TYPE_NATIVE_LIB)) {
            libraryItemView.setHideEnabled();
            if (libraryBean.libType == ProjectLibraryBean.PROJECT_LIB_TYPE_LOCAL_LIB) {
                localLibItemView = libraryItemView;
            }
        }
        parent.addLibraryItem(libraryItemView, addDivider);
        libraryItems.add(libraryItemView);
    }

    private void addCustomLibraryItem(int type, LibraryCategoryView parent) {
        addCustomLibraryItem(type, parent, true);
    }

    private void addCustomLibraryItem(int type, LibraryCategoryView parent, boolean addDivider) {
        LibraryItemView libraryItemView;
        if (type == ProjectLibraryBean.PROJECT_LIB_TYPE_EXCLUDE_BUILTIN_LIBRARIES) {
            libraryItemView = new ExcludeBuiltInLibrariesLibraryItemView(this, sc_id);
            libraryItemView.setData(null);
        } else {
            libraryItemView = new Material3LibraryItemView(this);
            libraryItemView.setData(compatLibraryBean);
        }
        libraryItemView.setTag(type);
        libraryItemView.setOnClickListener(this);
        parent.addLibraryItem(libraryItemView, addDivider);
        libraryItems.add(libraryItemView);
    }

    private void toCompatActivity(ProjectLibraryBean compatLibraryBean, ProjectLibraryBean firebaseLibraryBean) {
        Intent intent = new Intent(getApplicationContext(), ManageCompatActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        intent.putExtra("compat", compatLibraryBean);
        intent.putExtra("firebase", firebaseLibraryBean);
        compatLibraryLauncher.launch(intent);
    }

    private void initializeLibrary(@Nullable ProjectLibraryBean libraryBean) {
        if (libraryBean != null) {
            switch (libraryBean.libType) {
                case ProjectLibraryBean.PROJECT_LIB_TYPE_FIREBASE ->
                        firebaseLibraryBean = libraryBean;
                case ProjectLibraryBean.PROJECT_LIB_TYPE_COMPAT -> compatLibraryBean = libraryBean;
                case ProjectLibraryBean.PROJECT_LIB_TYPE_ADMOB -> admobLibraryBean = libraryBean;
                case ProjectLibraryBean.PROJECT_LIB_TYPE_GOOGLE_MAP ->
                        googleMapLibraryBean = libraryBean;
            }
        }

        for (LibraryItemView itemView : libraryItems) {
            Object tag = itemView.getTag();
            if (itemView instanceof ExcludeBuiltInLibrariesLibraryItemView) {
                itemView.setData(null);
            } else if (itemView instanceof Material3LibraryItemView) {
                itemView.setData(compatLibraryBean);
            } else if (tag instanceof Integer && libraryBean != null && ((Integer) tag) == libraryBean.libType) {
                itemView.setData(libraryBean);
            }
        }
        refreshSummaryAndExternalCounts();
    }

    private void toAdmobActivity(ProjectLibraryBean libraryBean) {
        Intent intent;
        if (!isEmpty(libraryBean.reserved1) && !isEmpty(libraryBean.appId)) {
            intent = new Intent(getApplicationContext(), ManageAdmobActivity.class);
        } else {
            intent = new Intent(getApplicationContext(), AdmobActivity.class);
        }

        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        intent.putExtra("admob", libraryBean);
        admobLibraryLauncher.launch(intent);
    }

    private void toFirebaseActivity(ProjectLibraryBean libraryBean) {
        Intent intent = new Intent(getApplicationContext(), ManageFirebaseActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        intent.putExtra("firebase", libraryBean);
        firebaseLibraryLauncher.launch(intent);
    }

    private void toGoogleMapActivity(ProjectLibraryBean libraryBean) {
        Intent intent = new Intent(getApplicationContext(), ManageGoogleMapActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        intent.putExtra("google_map", libraryBean);
        googleMapsLibraryLauncher.launch(intent);
    }

    private void launchCustomActivity(Class<? extends Activity> toLaunch) {
        Intent intent = new Intent(getApplicationContext(), toLaunch);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        intent.putExtra("app_compat", compatLibraryBean);
        customItemLibraryLauncher.launch(intent);
    }

    private void toMaterial3Activity() {
        Intent intent = new Intent(getApplicationContext(), Material3LibraryActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("compat", compatLibraryBean);
        material3LibraryLauncher.launch(intent);
    }

    private void launchActivity(Class<? extends Activity> toLaunch) {
        Intent intent = new Intent(getApplicationContext(), toLaunch);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        startActivity(intent);
    }

    private void saveLibraryConfiguration() {
        jC.c(sc_id).b(compatLibraryBean);
        jC.c(sc_id).c(firebaseLibraryBean);
        jC.c(sc_id).a(admobLibraryBean);
        jC.c(sc_id).d(googleMapLibraryBean);
        jC.c(sc_id).k();
        jC.b(sc_id).a(jC.c(sc_id));
        jC.a(sc_id).a(jC.b(sc_id));
        jC.a(sc_id).a(firebaseLibraryBean);
        jC.a(sc_id).a(admobLibraryBean, jC.b(sc_id));
        jC.a(sc_id).b(googleMapLibraryBean, jC.b(sc_id));
    }

    @Override
    public void onClick(View v) {
        if (!UiUtils.a()) {
            Object tag = v.getTag();

            if (tag != null) {
                int vTag = (Integer) tag;
                switch (vTag) {
                    case ProjectLibraryBean.PROJECT_LIB_TYPE_FIREBASE:
                        toFirebaseActivity(firebaseLibraryBean);
                        break;

                    case ProjectLibraryBean.PROJECT_LIB_TYPE_COMPAT:
                        toCompatActivity(compatLibraryBean, firebaseLibraryBean);
                        break;

                    case ProjectLibraryBean.PROJECT_LIB_TYPE_ADMOB:
                        toAdmobActivity(admobLibraryBean);
                        break;

                    case ProjectLibraryBean.PROJECT_LIB_TYPE_GOOGLE_MAP:
                        toGoogleMapActivity(googleMapLibraryBean);
                        break;

                    case ProjectLibraryBean.PROJECT_LIB_TYPE_LOCAL_LIB:
                        launchActivity(ManageLocalLibraryActivity.class);
                        break;

                    case ProjectLibraryBean.PROJECT_LIB_TYPE_NATIVE_LIB:
                        launchActivity(ManageNativelibsActivity.class);
                        break;

                    case ProjectLibraryBean.PROJECT_LIB_TYPE_EXCLUDE_BUILTIN_LIBRARIES:
                        launchCustomActivity(ExcludeBuiltInLibrariesActivity.class);
                        break;

                    case ProjectLibraryBean.PROJECT_LIB_TYPE_MATERIAL3:
                        toMaterial3Activity();
                }
            }
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        if (!super.isStoragePermissionGranted()) {
            finish();
            return;
        }

        if (savedInstanceState == null) {
            sc_id = getIntent().getStringExtra("sc_id");
        } else {
            sc_id = savedInstanceState.getString("sc_id");
        }

        binding = ManageLibraryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        int textPrimary = KhStudioTheme.textPrimary(this);
        binding.rootLayout.setBackgroundColor(KhStudioTheme.bg(this));
        binding.appBarLayout.setBackgroundColor(KhStudioTheme.surface(this));
        binding.toolbarDivider.setBackgroundColor(KhStudioTheme.border(this));
        binding.toolbar.setTitleTextColor(textPrimary);
        binding.toolbar.setNavigationIconTint(textPrimary);
        KhStudioTheme.applySystemBars(getWindow(), this);

        Toolbar toolbar = binding.toolbar;
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.design_actionbar_title_library);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                k();
                try {
                    new Handler().postDelayed(() -> new SaveLibraryTask(ManageLibraryActivity.this).execute(), 500L);
                } catch (Exception e) {
                    e.printStackTrace();
                    h();
                }
            }
        });
        libraryItemLayout = binding.contents;

        int baseTop = KhStudioTheme.dp(this, 12);
        int baseBottom = KhStudioTheme.dp(this, 16);
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBarLayout.setPadding(0, bars.top, 0, 0);
            libraryItemLayout.setPadding(0, baseTop, 0, baseBottom + bars.bottom);
            return windowInsets;
        });
    }

    @Override
    public void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);

        if (savedInstanceState == null) {
            compatLibraryBean = jC.c(sc_id).c();
            if (compatLibraryBean == null) {
                compatLibraryBean = new ProjectLibraryBean(ProjectLibraryBean.PROJECT_LIB_TYPE_COMPAT);
            }
            originalCompatUseYn = compatLibraryBean.useYn;

            firebaseLibraryBean = jC.c(sc_id).d();
            if (firebaseLibraryBean == null) {
                firebaseLibraryBean = new ProjectLibraryBean(ProjectLibraryBean.PROJECT_LIB_TYPE_FIREBASE);
            }
            originalFirebaseUseYn = firebaseLibraryBean.useYn;

            admobLibraryBean = jC.c(sc_id).b();
            if (admobLibraryBean == null) {
                admobLibraryBean = new ProjectLibraryBean(ProjectLibraryBean.PROJECT_LIB_TYPE_ADMOB);
            }
            originalAdmobUseYn = admobLibraryBean.useYn;

            googleMapLibraryBean = jC.c(sc_id).e();
            if (googleMapLibraryBean == null) {
                googleMapLibraryBean = new ProjectLibraryBean(ProjectLibraryBean.PROJECT_LIB_TYPE_GOOGLE_MAP);
            }
            originalGoogleMapUseYn = googleMapLibraryBean.useYn;
        } else {
            firebaseLibraryBean = savedInstanceState.getParcelable("firebase");
            originalFirebaseUseYn = savedInstanceState.getString("originalFirebaseUseYn");
            compatLibraryBean = savedInstanceState.getParcelable("compat");
            originalCompatUseYn = savedInstanceState.getString("originalCompatUseYn");
            admobLibraryBean = savedInstanceState.getParcelable("admob");
            originalAdmobUseYn = savedInstanceState.getString("originalAdmobUseYn");
            googleMapLibraryBean = savedInstanceState.getParcelable("google_map");
            originalGoogleMapUseYn = savedInstanceState.getString("originalGoogleMapUseYn");
        }

        buildSummaryCard();

        LibraryCategoryView basicCategory = addCategoryItem("Core & built-in");
        addLibraryItem(compatLibraryBean, basicCategory);
        addCustomLibraryItem(ProjectLibraryBean.PROJECT_LIB_TYPE_MATERIAL3, basicCategory);
        addLibraryItem(firebaseLibraryBean, basicCategory);
        addLibraryItem(admobLibraryBean, basicCategory);
        addLibraryItem(googleMapLibraryBean, basicCategory, false);

        LibraryCategoryView externalCategory = addCategoryItem("External libraries");
        addLibraryItem(new ProjectLibraryBean(ProjectLibraryBean.PROJECT_LIB_TYPE_LOCAL_LIB), externalCategory);
        addLibraryItem(new ProjectLibraryBean(ProjectLibraryBean.PROJECT_LIB_TYPE_NATIVE_LIB), externalCategory, false);

        LibraryCategoryView advancedCategory = addCategoryItem("Advanced");
        addCustomLibraryItem(ProjectLibraryBean.PROJECT_LIB_TYPE_EXCLUDE_BUILTIN_LIBRARIES, advancedCategory, false);

        refreshSummaryAndExternalCounts();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!super.isStoragePermissionGranted()) {
            finish();
            return;
        }
        refreshSummaryAndExternalCounts();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        outState.putString("sc_id", sc_id);
        outState.putParcelable("firebase", firebaseLibraryBean);
        outState.putParcelable("compat", compatLibraryBean);
        outState.putParcelable("admob", admobLibraryBean);
        outState.putParcelable("google_map", googleMapLibraryBean);
        outState.putString("originalFirebaseUseYn", originalFirebaseUseYn);
        outState.putString("originalCompatUseYn", originalCompatUseYn);
        outState.putString("originalAdmobUseYn", originalAdmobUseYn);
        outState.putString("originalGoogleMapUseYn", originalGoogleMapUseYn);
        super.onSaveInstanceState(outState);
    }

    private void showFirebaseNeedCompatDialog() {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setIcon(R.drawable.ic_mtrl_firebase);
        dialog.setTitle(R.string.common_word_warning);
        dialog.setMessage(R.string.design_library_firebase_message_need_compat);
        dialog.setPositiveButton(R.string.common_word_ok, null);
        dialog.show();
    }

    private static class SaveLibraryTask extends MA {

        private final WeakReference<ManageLibraryActivity> activity;

        public SaveLibraryTask(ManageLibraryActivity activity) {
            super(activity);
            this.activity = new WeakReference<>(activity);
            activity.addTask(this);
        }

        @Override
        public void a() {
            activity.get().h();
            Intent intent = new Intent();
            intent.putExtra("sc_id", activity.get().sc_id);
            intent.putExtra("firebase", activity.get().firebaseLibraryBean);
            intent.putExtra("compat", activity.get().compatLibraryBean);
            intent.putExtra("admob", activity.get().admobLibraryBean);
            intent.putExtra("google_map", activity.get().googleMapLibraryBean);
            activity.get().setResult(RESULT_OK, intent);
            activity.get().finish();
        }

        @Override
        public void a(String idk) {
            activity.get().h();
        }

        @Override
        public void b() {
            try {
                activity.get().saveLibraryConfiguration();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}
