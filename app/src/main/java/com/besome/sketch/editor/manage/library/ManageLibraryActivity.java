package com.besome.sketch.editor.manage.library;

import static android.text.TextUtils.isEmpty;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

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
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import a.a.a.MA;
import a.a.a.UiUtils;
import a.a.a.jC;
import dev.aldi.sayuti.editor.manage.ManageLocalLibraryActivity;
import mod.hey.studios.activity.managers.nativelib.ManageNativelibsActivity;
import mod.jbk.editor.manage.library.ExcludeBuiltInLibrariesActivity;
import mod.jbk.editor.manage.library.ExcludeBuiltInLibrariesLibraryItemView;
import pro.sketchware.R;
import pro.sketchware.databinding.ManageLibraryBinding;
import pro.sketchware.khstudio.ide.KhStudioLibraryAnalyzer;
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
    private TextView summaryStatus;
    private LibraryItemView localLibItemView;
    private LibraryItemView nativeLibItemView;
    private KhStudioLibraryAnalyzer.Report lastReport;
    private final AtomicInteger analysisSeq = new AtomicInteger(0);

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
        int radius = KhStudioTheme.dp(this, 16);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setFocusable(true);
        card.setPadding(hPad, vPad, hPad, KhStudioTheme.dp(this, 11));
        card.setBackground(KhStudioTheme.rippleRect(
                this,
                KhStudioTheme.surface(this),
                KhStudioTheme.border(this),
                strokeW,
                radius));
        card.setOnClickListener(v -> {
            if (!UiUtils.a() && lastReport != null) {
                showHealthReportDialog(lastReport);
            }
        });

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView cardTitle = new TextView(this);
        cardTitle.setText("Library Overview");
        cardTitle.setTextColor(KhStudioTheme.textPrimary(this));
        cardTitle.setTextSize(14.5f);
        cardTitle.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(cardTitle);

        summarySubtitle = new TextView(this);
        summarySubtitle.setText("Scanning libraries & .so...");
        summarySubtitle.setTextColor(KhStudioTheme.textSecondary(this));
        summarySubtitle.setTextSize(12f);
        summarySubtitle.setPadding(0, KhStudioTheme.dp(this, 2), 0, 0);
        textCol.addView(summarySubtitle);

        topRow.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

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
        topRow.addView(summaryBadge, badgeLp);
        card.addView(topRow);

        View div = new View(this);
        div.setBackgroundColor(KhStudioTheme.border(this));
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, strokeW);
        divLp.topMargin = KhStudioTheme.dp(this, 11);
        divLp.bottomMargin = KhStudioTheme.dp(this, 8);
        card.addView(div, divLp);

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);

        summaryStatus = new TextView(this);
        summaryStatus.setText("Checking 16 KB alignment & dependencies...");
        summaryStatus.setTextColor(KhStudioTheme.textMuted(this));
        summaryStatus.setTextSize(11.5f);
        summaryStatus.setTypeface(Typeface.DEFAULT_BOLD);
        bottomRow.addView(summaryStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView chevron = new TextView(this);
        chevron.setText("Report ›");
        chevron.setTextColor(KhStudioTheme.accent(this));
        chevron.setTextSize(11.5f);
        chevron.setTypeface(Typeface.DEFAULT_BOLD);
        chevron.setPadding(KhStudioTheme.dp(this, 8), 0, 0, 0);
        bottomRow.addView(chevron);
        card.addView(bottomRow);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(
                KhStudioTheme.dp(this, 16),
                KhStudioTheme.dp(this, 4),
                KhStudioTheme.dp(this, 16),
                KhStudioTheme.dp(this, 4));
        libraryItemLayout.addView(card, cardLp);
    }

    private int countActiveBuiltInQuick() {
        int active = 0;
        if (compatLibraryBean != null && ProjectLibraryBean.LIB_USE_Y.equals(compatLibraryBean.useYn)) active++;
        try {
            if (compatLibraryBean != null && new Material3LibraryManager(compatLibraryBean).isMaterial3Enabled()) active++;
        } catch (Throwable ignored) {
        }
        if (firebaseLibraryBean != null && ProjectLibraryBean.LIB_USE_Y.equals(firebaseLibraryBean.useYn)) active++;
        if (admobLibraryBean != null && ProjectLibraryBean.LIB_USE_Y.equals(admobLibraryBean.useYn)) active++;
        if (googleMapLibraryBean != null && ProjectLibraryBean.LIB_USE_Y.equals(googleMapLibraryBean.useYn)) active++;
        return active;
    }

    private void refreshSummaryAndExternalCounts() {
        if (summaryBadge == null || summarySubtitle == null) return;

        int quickActive = countActiveBuiltInQuick();
        updateActiveBadge(quickActive);

        final int seq = analysisSeq.incrementAndGet();
        KhStudioLibraryAnalyzer.analyzeAsync(
                sc_id,
                compatLibraryBean,
                firebaseLibraryBean,
                admobLibraryBean,
                googleMapLibraryBean,
                report -> runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null || seq != analysisSeq.get()) {
                        return;
                    }
                    lastReport = report;
                    applyAnalysisReport(report);
                })
        );
    }

    private void updateActiveBadge(int activeCount) {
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
    }

    private void applyAnalysisReport(KhStudioLibraryAnalyzer.Report report) {
        updateActiveBadge(report.activeBuiltInCount);
        summarySubtitle.setText(
                report.localCount + " local • " + report.nativeSoCount + " .so • " + report.excludedCount + " excluded"
        );

        int warnCount = report.getWarningCount();
        boolean dark = KhStudioTheme.isDark(this);
        if (warnCount > 0) {
            summaryStatus.setText("⚠ " + warnCount + (warnCount == 1 ? " warning detected" : " warnings detected"));
            summaryStatus.setTextColor(dark ? 0xFFFCD34D : 0xFFB45309);
        } else {
            summaryStatus.setText("✓ Deps & 16 KB ELF check passed");
            summaryStatus.setTextColor(KhStudioTheme.greenText(this));
        }

        if (localLibItemView != null) {
            if (report.localCount > 0) {
                String base = report.localCount == 1
                        ? "1 local library configured"
                        : report.localCount + " local libraries configured";
                if (report.localIssueCount > 0) {
                    localLibItemView.description.setText(base + " • " + report.localIssueCount + " check");
                    localLibItemView.setCounterBadge(report.localCount + " ⚠", true);
                } else {
                    localLibItemView.description.setText(base);
                    localLibItemView.setCounterBadge(String.valueOf(report.localCount), false);
                }
            } else {
                localLibItemView.description.setText(
                        ProjectLibraryBean.getLibraryResDesc(ProjectLibraryBean.PROJECT_LIB_TYPE_LOCAL_LIB));
                localLibItemView.setCounterBadge(null, false);
            }
        }

        if (nativeLibItemView != null) {
            if (report.nativeSoCount > 0) {
                String abiText = report.getAbiSummary();
                StringBuilder desc = new StringBuilder();
                desc.append(report.nativeSoCount).append(report.nativeSoCount == 1 ? " .so file" : " .so files");
                if (!abiText.isEmpty()) desc.append(" (").append(abiText).append(")");

                if (report.unaligned16KbCount > 0) {
                    desc.append(" • ").append(report.unaligned16KbCount).append(" not 16 KB");
                    nativeLibItemView.description.setText(desc.toString());
                    nativeLibItemView.setCounterBadge("16KB!", true);
                } else if (report.missing64BitAbi) {
                    desc.append(" • Missing 64-bit");
                    nativeLibItemView.description.setText(desc.toString());
                    nativeLibItemView.setCounterBadge("64B!", true);
                } else if (report.nativeIssueCount > 0) {
                    desc.append(" • ").append(report.nativeIssueCount).append(" warning");
                    nativeLibItemView.description.setText(desc.toString());
                    nativeLibItemView.setCounterBadge(report.nativeSoCount + " ⚠", true);
                } else {
                    desc.append(" • 16 KB OK");
                    nativeLibItemView.description.setText(desc.toString());
                    nativeLibItemView.setCounterBadge(String.valueOf(report.nativeSoCount), false);
                }
            } else {
                nativeLibItemView.description.setText(
                        ProjectLibraryBean.getLibraryResDesc(ProjectLibraryBean.PROJECT_LIB_TYPE_NATIVE_LIB));
                nativeLibItemView.setCounterBadge(null, false);
            }
        }
    }

    private void showHealthReportDialog(KhStudioLibraryAnalyzer.Report report) {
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

        // Header
        TextView title = new TextView(this);
        title.setText("Library Health & Report");
        title.setTextColor(textPrimary);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText(report.activeBuiltInCount + "/5 Core ON • "
                + report.localCount + " Local • "
                + report.nativeSoCount + " .so • "
                + report.excludedCount + " Excluded");
        sub.setTextColor(textSecondary);
        sub.setTextSize(12f);
        sub.setPadding(0, KhStudioTheme.dp(this, 3), 0, KhStudioTheme.dp(this, 12));
        root.addView(sub);

        root.addView(KhStudioTheme.divider(this));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, KhStudioTheme.dp(this, 12), 0, KhStudioTheme.dp(this, 12));

        if (report.issues.isEmpty()) {
            LinearLayout okCard = new LinearLayout(this);
            okCard.setOrientation(LinearLayout.VERTICAL);
            okCard.setPadding(KhStudioTheme.dp(this, 14), KhStudioTheme.dp(this, 14),
                    KhStudioTheme.dp(this, 14), KhStudioTheme.dp(this, 14));
            okCard.setBackground(KhStudioTheme.roundRect(
                    KhStudioTheme.greenBg(this),
                    KhStudioTheme.greenBorder(this),
                    strokeW,
                    KhStudioTheme.dp(this, 12)));

            TextView okTitle = new TextView(this);
            okTitle.setText("✓ Semua pemeriksaan aman");
            okTitle.setTextColor(KhStudioTheme.greenText(this));
            okTitle.setTextSize(13.5f);
            okTitle.setTypeface(Typeface.DEFAULT_BOLD);
            okCard.addView(okTitle);

            TextView okDesc = new TextView(this);
            okDesc.setText("Tidak ada konflik dependensi, duplikat local lib, kekurangan ABI 64-bit, atau pelanggaran 16 KB ELF page size yang terdeteksi.");
            okDesc.setTextColor(textSecondary);
            okDesc.setTextSize(12f);
            okDesc.setPadding(0, KhStudioTheme.dp(this, 4), 0, 0);
            okCard.addView(okDesc);
            list.addView(okCard);
        } else {
            for (KhStudioLibraryAnalyzer.Issue issue : report.issues) {
                boolean isWarn = issue.severity == KhStudioLibraryAnalyzer.Issue.SEVERITY_WARN;
                int cardBg = isWarn
                        ? (dark ? 0xFF2E2411 : 0xFFFEF3C7)
                        : KhStudioTheme.blueBg(this);
                int cardBorder = isWarn
                        ? (dark ? 0xFF6B4F1D : 0xFFFCD34D)
                        : KhStudioTheme.blueBorder(this);
                int tagFg = isWarn
                        ? (dark ? 0xFFFCD34D : 0xFFB45309)
                        : KhStudioTheme.blueText(this);

                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setPadding(KhStudioTheme.dp(this, 12), KhStudioTheme.dp(this, 10),
                        KhStudioTheme.dp(this, 12), KhStudioTheme.dp(this, 10));
                item.setBackground(KhStudioTheme.roundRect(cardBg, cardBorder, strokeW, KhStudioTheme.dp(this, 12)));

                LinearLayout head = new LinearLayout(this);
                head.setOrientation(LinearLayout.HORIZONTAL);
                head.setGravity(Gravity.CENTER_VERTICAL);

                TextView tagView = new TextView(this);
                tagView.setText(issue.tag);
                tagView.setTextColor(tagFg);
                tagView.setTextSize(10f);
                tagView.setTypeface(Typeface.DEFAULT_BOLD);
                tagView.setPadding(KhStudioTheme.dp(this, 7), KhStudioTheme.dp(this, 2),
                        KhStudioTheme.dp(this, 7), KhStudioTheme.dp(this, 2));
                tagView.setBackground(KhStudioTheme.roundRect(bg, cardBorder, strokeW, KhStudioTheme.dp(this, 8)));
                head.addView(tagView);

                TextView itemTitle = new TextView(this);
                itemTitle.setText(issue.title);
                itemTitle.setTextColor(textPrimary);
                itemTitle.setTextSize(12.5f);
                itemTitle.setTypeface(Typeface.DEFAULT_BOLD);
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                tLp.setMarginStart(KhStudioTheme.dp(this, 8));
                head.addView(itemTitle, tLp);
                item.addView(head);

                TextView itemDesc = new TextView(this);
                itemDesc.setText(issue.detail);
                itemDesc.setTextColor(textSecondary);
                itemDesc.setTextSize(11.5f);
                itemDesc.setPadding(0, KhStudioTheme.dp(this, 5), 0, 0);
                item.addView(itemDesc);

                LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                iLp.bottomMargin = KhStudioTheme.dp(this, 8);
                list.addView(item, iLp);
            }
        }

        scroll.addView(list);
        int maxScrollH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.45f);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                report.issues.size() >= 4 ? maxScrollH : ViewGroup.LayoutParams.WRAP_CONTENT);
        root.addView(scroll, scrollLp);

        // Quick action shortcuts row (optional)
        if (report.hasLocalBuiltInOverlap || report.nativeIssueCount > 0) {
            LinearLayout jumpRow = new LinearLayout(this);
            jumpRow.setOrientation(LinearLayout.HORIZONTAL);
            jumpRow.setPadding(0, 0, 0, KhStudioTheme.dp(this, 10));

            if (report.nativeIssueCount > 0) {
                TextView btnNative = makeDialogButton("Open Native Libs", surfaceAlt, border, textPrimary, strokeW);
                btnNative.setOnClickListener(v -> {
                    dialog.dismiss();
                    launchActivity(ManageNativelibsActivity.class);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (report.hasLocalBuiltInOverlap) lp.setMarginEnd(KhStudioTheme.dp(this, 8));
                jumpRow.addView(btnNative, lp);
            }
            if (report.hasLocalBuiltInOverlap) {
                TextView btnExcl = makeDialogButton("Exclude Built-in", surfaceAlt, border, textPrimary, strokeW);
                btnExcl.setOnClickListener(v -> {
                    dialog.dismiss();
                    launchCustomActivity(ExcludeBuiltInLibrariesActivity.class);
                });
                jumpRow.addView(btnExcl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            root.addView(jumpRow);
        }

        // Primary footer buttons
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnClose = makeDialogButton("Tutup", surfaceAlt, border, textPrimary, strokeW);
        btnClose.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        closeLp.setMarginEnd(KhStudioTheme.dp(this, 8));
        btnRow.addView(btnClose, closeLp);

        TextView btnCopy = makeDialogButton("Copy Report", accent, accent, Color.WHITE, strokeW);
        btnCopy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("KHStudio Library Report", report.buildShareableReport()));
                Toast.makeText(this, "Report & Gradle reference disalin", Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(btnCopy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(btnRow);

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(
                    Math.round(getResources().getDisplayMetrics().widthPixels * 0.92f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private TextView makeDialogButton(String label, int fill, int stroke, int textColor, int strokeW) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(12.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setPadding(
                KhStudioTheme.dp(this, 10),
                KhStudioTheme.dp(this, 10),
                KhStudioTheme.dp(this, 10),
                KhStudioTheme.dp(this, 10));
        tv.setBackground(KhStudioTheme.rippleRect(this, fill, stroke, strokeW, KhStudioTheme.dp(this, 12)));
        return tv;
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
            } else {
                nativeLibItemView = libraryItemView;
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
