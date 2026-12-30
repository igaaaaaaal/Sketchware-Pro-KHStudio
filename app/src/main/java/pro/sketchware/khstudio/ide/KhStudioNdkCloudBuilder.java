package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class KhStudioNdkCloudBuilder {

    private static final String GLOBAL_PREFS = "khstudio_settings";
    private static final String GIT_PREFS = "khstudio_git_projects";
    private static final String KEY_TOKEN = "git_token";
    private static final String WORKFLOW_FILE = "ndk-build.yml";
    private static final String WORKFLOW_PATH = ".github/workflows/" + WORKFLOW_FILE;

    private static final int STEP_PENDING = 0;
    private static final int STEP_ACTIVE = 1;
    private static final int STEP_DONE = 2;
    private static final int STEP_ERROR = 3;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final class StepHolder {
        final LinearLayout box;
        final TextView num;
        final TextView label;

        StepHolder(LinearLayout box, TextView num, TextView label) {
            this.box = box;
            this.num = num;
            this.label = label;
        }
    }

    private static final class BuildState {
        volatile boolean finished = false;
        volatile int currentStep = 0;
        volatile String runUrl = "";
        final StringBuilder rawLog = new StringBuilder();
        final long startElapsed = SystemClock.elapsedRealtime();
    }

    public static void startBuild(Activity activity, String scId, Runnable onFinished) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        SharedPreferences globalPrefs = activity.getSharedPreferences(GLOBAL_PREFS, Context.MODE_PRIVATE);
        SharedPreferences gitPrefs = activity.getSharedPreferences(GIT_PREFS, Context.MODE_PRIVATE);

        String token = globalPrefs.getString(KEY_TOKEN, "").trim();
        String repo = gitPrefs.getString("ndk_repo_" + id, "").trim();
        String branch = gitPrefs.getString("ndk_branch_" + id, "main").trim();
        if (branch.isEmpty()) branch = "main";

        // Skema 2: Guided Onboarding jika akun GitHub / repo belum ditautkan
        if (token.isEmpty() || !repo.contains("/")) {
            showOnboardingDialog(activity, id, token, repo, branch, onFinished);
            return;
        }

        File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + id + "/files");
        File cppDir = new File(filesDir, "cpp");
        File nativeLibsDir = new File(filesDir, "native_libs");

        File[] cppFiles = cppDir.listFiles(File::isFile);
        if (!cppDir.exists() || cppFiles == null || cppFiles.length == 0) {
            Toast.makeText(activity, "Folder cpp/ kosong. Tap 'Generate NDK' dulu.", Toast.LENGTH_LONG).show();
            return;
        }

        showProgressAndRun(activity, id, repo, branch, token, cppDir, nativeLibsDir, onFinished);
    }

    private static void showOnboardingDialog(
            Activity activity,
            String scId,
            String currentToken,
            String currentRepo,
            String currentBranch,
            Runnable onFinished
    ) {
        int dp1 = dp(activity, 1);
        final AlertDialog[] dialogRef = new AlertDialog[1];
        final boolean[] tokenVisible = {false};

        ScrollView outerScroll = new ScrollView(activity);
        outerScroll.setFillViewport(false);
        outerScroll.setVerticalScrollBarEnabled(false);

        LinearLayout wrapper = new LinearLayout(activity);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setPadding(dp(activity, 14), dp(activity, 14), dp(activity, 14), dp(activity, 14));

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp1,
                dp(activity, 18)));
        card.setPadding(dp(activity, 18), dp(activity, 16), dp(activity, 18), dp(activity, 16));

        // Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView iconBadge = new TextView(activity);
        iconBadge.setText("GH");
        iconBadge.setTextColor(KhStudioTheme.blueText(activity));
        iconBadge.setTextSize(11.5f);
        iconBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        iconBadge.setGravity(Gravity.CENTER);
        iconBadge.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.blueBg(activity),
                KhStudioTheme.blueBorder(activity),
                dp1,
                dp(activity, 11)));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(activity, 38), dp(activity, 38));
        iconLp.setMarginEnd(dp(activity, 11));
        header.addView(iconBadge, iconLp);

        LinearLayout titleCol = new LinearLayout(activity);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(activity);
        title.setText("Tautkan GitHub");
        title.setTextColor(KhStudioTheme.textPrimary(activity));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        titleRow.addView(title);

        TextView pill = makePill(activity, "NDK CLOUD",
                KhStudioTheme.cyanBg(activity),
                KhStudioTheme.cyanBorder(activity),
                KhStudioTheme.cyanText(activity));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.setMarginStart(dp(activity, 7));
        titleRow.addView(pill, pillLp);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Compile C/C++ (.cpp → .so) via GitHub Actions");
        subtitle.setTextColor(KhStudioTheme.textSecondary(activity));
        subtitle.setTextSize(11.5f);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        subtitle.setPadding(0, dp(activity, 1), 0, 0);

        titleCol.addView(titleRow);
        titleCol.addView(subtitle);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnX = new TextView(activity);
        btnX.setText("✕");
        btnX.setTextColor(KhStudioTheme.textMuted(activity));
        btnX.setTextSize(14f);
        btnX.setGravity(Gravity.CENTER);
        btnX.setBackground(KhStudioTheme.rippleRect(activity, Color.TRANSPARENT, Color.TRANSPARENT, 0, dp(activity, 9)));
        btnX.setOnClickListener(v -> dismissSafely(activity, dialogRef[0]));
        header.addView(btnX, new LinearLayout.LayoutParams(dp(activity, 32), dp(activity, 32)));

        card.addView(header);

        // Info note box
        LinearLayout noteBox = new LinearLayout(activity);
        noteBox.setOrientation(LinearLayout.VERTICAL);
        noteBox.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.blueBg(activity),
                KhStudioTheme.blueBorder(activity),
                dp1,
                dp(activity, 11)));
        noteBox.setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 12), dp(activity, 9));

        TextView desc = new TextView(activity);
        desc.setText("Token disimpan bersama di Settings → Git & GitHub. Project Java/Kotlin murni tetap bisa di-Run offline.");
        desc.setTextSize(11.5f);
        desc.setLineSpacing(dp(activity, 2), 1f);
        desc.setTextColor(KhStudioTheme.blueText(activity));
        noteBox.addView(desc);

        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dp(activity, 12);
        noteLp.bottomMargin = dp(activity, 12);
        card.addView(noteBox, noteLp);

        // Field 1: Token (masked by default + toggle)
        card.addView(makeFieldLabel(activity, "GitHub Token (PAT)", "scope: repo + workflow"));
        LinearLayout tokenWrap = makeInputContainer(activity);
        EditText inputToken = makeStyledEditText(activity, "ghp_xxxxxxxxxxxx", currentToken, true);
        inputToken.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        inputToken.setTypeface(Typeface.MONOSPACE);
        inputToken.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        attachFocusBorder(activity, inputToken, tokenWrap);

        TextView btnToggleToken = makePill(activity, "Lihat",
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                KhStudioTheme.textSecondary(activity));
        btnToggleToken.setPadding(dp(activity, 9), dp(activity, 4), dp(activity, 9), dp(activity, 4));
        btnToggleToken.setOnClickListener(v -> {
            tokenVisible[0] = !tokenVisible[0];
            int sel = inputToken.getSelectionEnd();
            inputToken.setInputType(tokenVisible[0]
                    ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
            inputToken.setTypeface(Typeface.MONOSPACE);
            int len = inputToken.getText() == null ? 0 : inputToken.getText().length();
            inputToken.setSelection(Math.max(0, Math.min(sel < 0 ? len : sel, len)));
            btnToggleToken.setText(tokenVisible[0] ? "Tutup" : "Lihat");
        });

        tokenWrap.addView(inputToken, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams tgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tgLp.setMarginStart(dp(activity, 6));
        tokenWrap.addView(btnToggleToken, tgLp);
        card.addView(tokenWrap, inputWrapLp(activity));

        // Field 2: Repo target
        card.addView(makeFieldLabel(activity, "Repository Target", "owner/repo"));
        LinearLayout repoWrap = makeInputContainer(activity);
        EditText inputRepo = makeStyledEditText(activity, "username/kh-ndk-build", currentRepo, true);
        inputRepo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        inputRepo.setTypeface(Typeface.MONOSPACE);
        inputRepo.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        attachFocusBorder(activity, inputRepo, repoWrap);
        repoWrap.addView(inputRepo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(repoWrap, inputWrapLp(activity));

        // Field 3: Branch
        card.addView(makeFieldLabel(activity, "Branch", "default: main"));
        LinearLayout branchWrap = makeInputContainer(activity);
        EditText inputBranch = makeStyledEditText(activity, "main", currentBranch, true);
        inputBranch.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        inputBranch.setTypeface(Typeface.MONOSPACE);
        inputBranch.setImeOptions(EditorInfo.IME_ACTION_DONE);
        attachFocusBorder(activity, inputBranch, branchWrap);
        branchWrap.addView(inputBranch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(branchWrap, inputWrapLp(activity));

        // Inline error label
        TextView errorView = new TextView(activity);
        errorView.setTextColor(KhStudioTheme.redText(activity));
        errorView.setTextSize(11.5f);
        errorView.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.redBg(activity),
                KhStudioTheme.redBorder(activity),
                dp1,
                dp(activity, 9)));
        errorView.setPadding(dp(activity, 10), dp(activity, 7), dp(activity, 10), dp(activity, 7));
        errorView.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = dp(activity, 4);
        card.addView(errorView, errLp);

        // Actions
        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(activity, 14);

        TextView btnOffline = makeActionButton(activity, "Mode Offline",
                KhStudioTheme.surfaceAlt(activity),
                KhStudioTheme.borderStrong(activity),
                KhStudioTheme.textSecondary(activity),
                12.5f);
        btnOffline.setOnClickListener(v -> {
            dismissSafely(activity, dialogRef[0]);
            Toast.makeText(activity, "Mode offline aktif: .so yang ada di native_libs/ tetap dipakai.", Toast.LENGTH_SHORT).show();
        });

        TextView btnSave = makeActionButton(activity, "Simpan & Build",
                KhStudioTheme.accent(activity),
                Color.TRANSPARENT,
                Color.WHITE,
                12.5f);

        Runnable submitAction = () -> {
            String newToken = textOf(inputToken);
            String newRepo = textOf(inputRepo);
            String newBranch = textOf(inputBranch);
            if (newBranch.isEmpty()) newBranch = "main";

            if (newToken.isEmpty() || !newRepo.contains("/") || newRepo.startsWith("/") || newRepo.endsWith("/")) {
                errorView.setText("Token dan format repository (owner/repo) wajib diisi dengan benar.");
                errorView.setVisibility(View.VISIBLE);
                return;
            }
            errorView.setVisibility(View.GONE);

            activity.getSharedPreferences(GLOBAL_PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_TOKEN, newToken).apply();
            activity.getSharedPreferences(GIT_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString("ndk_repo_" + scId, newRepo)
                    .putString("ndk_branch_" + scId, newBranch)
                    .apply();

            dismissSafely(activity, dialogRef[0]);
            startBuild(activity, scId, onFinished);
        };

        btnSave.setOnClickListener(v -> submitAction.run());
        inputBranch.setOnEditorActionListener((tv, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitAction.run();
                return true;
            }
            return false;
        });

        LinearLayout.LayoutParams offLp = new LinearLayout.LayoutParams(0, dp(activity, 40), 1f);
        offLp.setMarginEnd(dp(activity, 8));
        actions.addView(btnOffline, offLp);
        actions.addView(btnSave, new LinearLayout.LayoutParams(0, dp(activity, 40), 1.3f));
        card.addView(actions, actLp);

        wrapper.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outerScroll.addView(wrapper);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(outerScroll)
                .create();
        dialogRef[0] = dialog;
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private static void showProgressAndRun(
            Activity activity,
            String scId,
            String repo,
            String branch,
            String token,
            File cppDir,
            File nativeLibsDir,
            Runnable onFinished
    ) {
        int dp1 = dp(activity, 1);
        BuildState state = new BuildState();

        Dialog dialog = new Dialog(activity, android.R.style.Theme_DeviceDefault_NoActionBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(KhStudioTheme.bg(activity));

        // 1. Header bar
        LinearLayout headerBar = new LinearLayout(activity);
        headerBar.setOrientation(LinearLayout.VERTICAL);
        headerBar.setBackgroundColor(KhStudioTheme.surface(activity));
        headerBar.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 12));

        LinearLayout headerTop = new LinearLayout(activity);
        headerTop.setOrientation(LinearLayout.HORIZONTAL);
        headerTop.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(activity);
        title.setText("Cloud NDK Build");
        title.setTextColor(KhStudioTheme.textPrimary(activity));
        title.setTextSize(16.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        headerTop.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Live status pill
        LinearLayout statusPill = new LinearLayout(activity);
        statusPill.setOrientation(LinearLayout.HORIZONTAL);
        statusPill.setGravity(Gravity.CENTER_VERTICAL);
        statusPill.setPadding(dp(activity, 9), dp(activity, 4), dp(activity, 9), dp(activity, 4));
        View statusDot = new View(activity);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(activity, 6), dp(activity, 6));
        dotLp.setMarginEnd(dp(activity, 5));
        statusPill.addView(statusDot, dotLp);
        TextView statusText = new TextView(activity);
        statusText.setTextSize(9.5f);
        statusText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        statusPill.addView(statusText);
        headerTop.addView(statusPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        headerBar.addView(headerTop);

        // Chips row (repo/branch + project + elapsed)
        LinearLayout metaRow = new LinearLayout(activity);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(activity, 7);

        TextView repoChip = makePill(activity, repo + " • " + branch,
                KhStudioTheme.surfaceAlt(activity),
                KhStudioTheme.border(activity),
                KhStudioTheme.textSecondary(activity));
        repoChip.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams rcLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rcLp.setMarginEnd(dp(activity, 6));
        metaRow.addView(repoChip, rcLp);

        TextView projChip = makePill(activity, "#" + scId,
                KhStudioTheme.blueBg(activity),
                KhStudioTheme.blueBorder(activity),
                KhStudioTheme.blueText(activity));
        LinearLayout.LayoutParams pcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pcLp.setMarginEnd(dp(activity, 6));
        metaRow.addView(projChip, pcLp);

        TextView timerView = new TextView(activity);
        timerView.setText("00:00");
        timerView.setTextColor(KhStudioTheme.textMuted(activity));
        timerView.setTextSize(10.5f);
        timerView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        metaRow.addView(timerView);

        headerBar.addView(metaRow, metaLp);
        root.addView(headerBar);
        root.addView(KhStudioTheme.divider(activity));

        // 2. Body container
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12));

        // 2a. Progress stepper card
        LinearLayout stepperCard = new LinearLayout(activity);
        stepperCard.setOrientation(LinearLayout.VERTICAL);
        stepperCard.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp1,
                dp(activity, 14)));
        stepperCard.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 10), dp(activity, 10));

        LinearLayout stepsRow = new LinearLayout(activity);
        stepsRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] stepNames = {"Upload", "Trigger", "Compile", "Extract"};
        StepHolder[] steps = new StepHolder[4];
        for (int i = 0; i < 4; i++) {
            StepHolder sh = makeStepPill(activity, String.valueOf(i + 1), stepNames[i]);
            steps[i] = sh;
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) slp.setMarginEnd(dp(activity, 5));
            stepsRow.addView(sh.box, slp);
        }
        stepperCard.addView(stepsRow);

        ProgressBar progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(8);
        progressBar.setProgressTintList(ColorStateList.valueOf(KhStudioTheme.accent(activity)));
        progressBar.setProgressBackgroundTintList(ColorStateList.valueOf(KhStudioTheme.surfaceAlt(activity)));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 6));
        pbLp.topMargin = dp(activity, 10);
        stepperCard.addView(progressBar, pbLp);

        TextView stepDetail = new TextView(activity);
        stepDetail.setText("Menyiapkan upload source C/C++...");
        stepDetail.setTextColor(KhStudioTheme.textSecondary(activity));
        stepDetail.setTextSize(11f);
        stepDetail.setSingleLine(true);
        stepDetail.setEllipsize(TextUtils.TruncateAt.END);
        stepDetail.setPadding(dp(activity, 2), dp(activity, 7), dp(activity, 2), 0);
        stepperCard.addView(stepDetail);

        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.bottomMargin = dp(activity, 12);
        body.addView(stepperCard, scLp);

        // 2b. Console log card
        LinearLayout consoleCard = new LinearLayout(activity);
        consoleCard.setOrientation(LinearLayout.VERTICAL);
        consoleCard.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.consoleBg(activity),
                KhStudioTheme.border(activity),
                dp1,
                dp(activity, 14)));

        LinearLayout consoleTop = new LinearLayout(activity);
        consoleTop.setOrientation(LinearLayout.HORIZONTAL);
        consoleTop.setGravity(Gravity.CENTER_VERTICAL);
        consoleTop.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 10), dp(activity, 8));

        TextView consoleLabel = new TextView(activity);
        consoleLabel.setText("BUILD LOG  •  .cpp → .so");
        consoleLabel.setTextColor(KhStudioTheme.textMuted(activity));
        consoleLabel.setTextSize(10f);
        consoleLabel.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        consoleTop.addView(consoleLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnCopy = makePill(activity, "Copy",
                KhStudioTheme.surfaceAlt(activity),
                KhStudioTheme.border(activity),
                KhStudioTheme.textSecondary(activity));
        btnCopy.setPadding(dp(activity, 10), dp(activity, 3), dp(activity, 10), dp(activity, 3));
        btnCopy.setOnClickListener(v -> copyLog(activity, state.rawLog.toString()));
        consoleTop.addView(btnCopy);

        consoleCard.addView(consoleTop);
        consoleCard.addView(KhStudioTheme.divider(activity));

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(true);
        TextView logView = new TextView(activity);
        logView.setTextColor(KhStudioTheme.textSecondary(activity));
        logView.setTextSize(11f);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setLineSpacing(dp(activity, 2), 1f);
        logView.setTextIsSelectable(true);
        logView.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 12));
        scroll.addView(logView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        consoleCard.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        body.addView(consoleCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 3. Footer bar
        root.addView(KhStudioTheme.divider(activity));
        LinearLayout footerBar = new LinearLayout(activity);
        footerBar.setOrientation(LinearLayout.VERTICAL);
        footerBar.setBackgroundColor(KhStudioTheme.surface(activity));
        footerBar.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 12));

        // Running indicator row
        LinearLayout runningRow = new LinearLayout(activity);
        runningRow.setOrientation(LinearLayout.HORIZONTAL);
        runningRow.setGravity(Gravity.CENTER);
        runningRow.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.blueBg(activity),
                KhStudioTheme.blueBorder(activity),
                dp1,
                dp(activity, 12)));
        ProgressBar spinner = new ProgressBar(activity, null, android.R.attr.progressBarStyleSmall);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(KhStudioTheme.blueText(activity)));
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(dp(activity, 16), dp(activity, 16));
        spLp.setMarginEnd(dp(activity, 8));
        runningRow.addView(spinner, spLp);
        TextView runningText = new TextView(activity);
        runningText.setText("Sedang berjalan...");
        runningText.setTextColor(KhStudioTheme.blueText(activity));
        runningText.setTextSize(13f);
        runningText.setTypeface(Typeface.DEFAULT_BOLD);
        runningRow.addView(runningText);
        footerBar.addView(runningRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 42)));

        // Finished actions row
        LinearLayout doneRow = new LinearLayout(activity);
        doneRow.setOrientation(LinearLayout.HORIZONTAL);
        doneRow.setGravity(Gravity.CENTER_VERTICAL);
        doneRow.setVisibility(View.GONE);

        TextView btnActions = makeActionButton(activity, "Actions",
                KhStudioTheme.surfaceAlt(activity),
                KhStudioTheme.borderStrong(activity),
                KhStudioTheme.textPrimary(activity),
                12.5f);
        btnActions.setOnClickListener(v -> {
            String url = !TextUtils.isEmpty(state.runUrl)
                    ? state.runUrl
                    : "https://github.com/" + repo + "/actions";
            openUrl(activity, url);
        });

        TextView btnRetry = makeActionButton(activity, "Coba Lagi",
                KhStudioTheme.blueBg(activity),
                KhStudioTheme.blueBorder(activity),
                KhStudioTheme.blueText(activity),
                12.5f);
        btnRetry.setOnClickListener(v -> {
            dismissSafely(activity, dialog);
            startBuild(activity, scId, onFinished);
        });

        TextView btnClose = makeActionButton(activity, "Tutup",
                KhStudioTheme.accent(activity),
                Color.TRANSPARENT,
                Color.WHITE,
                12.5f);
        btnClose.setOnClickListener(v -> dismissSafely(activity, dialog));

        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(0, dp(activity, 42), 0.9f);
        aLp.setMarginEnd(dp(activity, 8));
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, dp(activity, 42), 1f);
        rLp.setMarginEnd(dp(activity, 8));
        doneRow.addView(btnActions, aLp);
        doneRow.addView(btnRetry, rLp);
        doneRow.addView(btnClose, new LinearLayout.LayoutParams(0, dp(activity, 42), 1.2f));
        footerBar.addView(doneRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(footerBar);

        // Initial status & steps
        applyStatusBadge(activity, statusPill, statusDot, statusText, "RUNNING",
                KhStudioTheme.blueBg(activity),
                KhStudioTheme.blueBorder(activity),
                KhStudioTheme.blueText(activity));
        for (int i = 0; i < 4; i++) {
            applyStepState(activity, steps[i], i == 0 ? STEP_ACTIVE : STEP_PENDING);
        }

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowCompat.setDecorFitsSystemWindows(w, false);
                setSystemBarColors(w, Color.TRANSPARENT, Color.TRANSPARENT);
                w.setNavigationBarContrastEnforced(false);
                ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                    Insets sys = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                    headerBar.setPadding(
                            dp(activity, 16) + sys.left,
                            dp(activity, 14) + sys.top,
                            dp(activity, 16) + sys.right,
                            dp(activity, 12));
                    body.setPadding(
                            dp(activity, 14) + sys.left,
                            dp(activity, 12),
                            dp(activity, 14) + sys.right,
                            dp(activity, 12));
                    footerBar.setPadding(
                            dp(activity, 14) + sys.left,
                            dp(activity, 10),
                            dp(activity, 14) + sys.right,
                            dp(activity, 12) + sys.bottom);
                    return WindowInsetsCompat.CONSUMED;
                });
                ViewCompat.requestApplyInsets(root);
            } else {
                KhStudioTheme.applySystemBars(w, activity);
            }
        }

        final Runnable[] tickRef = new Runnable[1];
        tickRef[0] = () -> {
            if (state.finished || activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                return;
            }
            timerView.setText(formatElapsed(SystemClock.elapsedRealtime() - state.startElapsed));
            MAIN.postDelayed(tickRef[0], 1000);
        };
        dialog.setOnDismissListener(d -> MAIN.removeCallbacks(tickRef[0]));
        dialog.show();
        MAIN.postDelayed(tickRef[0], 1000);

        LogSink log = msg -> MAIN.post(() -> {
            state.rawLog.append(msg).append('\n');
            if (activity.isFinishing() || activity.isDestroyed()) return;
            logView.append(styleLogLine(activity, msg));
            scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        });

        RunnableWithStep updateStep = (stepIndex, detail, progress) -> MAIN.post(() -> {
            state.currentStep = stepIndex;
            if (activity.isFinishing() || activity.isDestroyed()) return;
            for (int i = 0; i < 4; i++) {
                int st = i < stepIndex ? STEP_DONE : (i == stepIndex ? STEP_ACTIVE : STEP_PENDING);
                applyStepState(activity, steps[i], st);
            }
            stepDetail.setText(detail);
            progressBar.setProgress(progress);
        });

        new Thread(() -> {
            boolean success = false;
            String finalMessage = "";
            try {
                updateStep.update(0, "Mengunggah file cpp/ ke " + repo + "...", 15);
                log.append("[1/4] Upload file cpp/ ke " + repo + "...");
                File[] files = cppDir.listFiles(File::isFile);
                if (files != null) {
                    for (File f : files) {
                        String name = f.getName();
                        byte[] data = readBytes(f);
                        if (name.equals(WORKFLOW_FILE)) {
                            uploadContent(repo, branch, token, WORKFLOW_PATH, data, "chore(ndk): update workflow");
                            log.append("  ✓ " + WORKFLOW_PATH);
                        } else {
                            uploadContent(repo, branch, token, "cpp/" + name, data, "chore(ndk): update " + name);
                            log.append("  ✓ cpp/" + name);
                        }
                    }
                }

                // Pastikan workflow sudah ada di repo
                File wfLocal = new File(cppDir, WORKFLOW_FILE);
                if (!wfLocal.exists()) {
                    throw new Exception("ndk-build.yml tidak ditemukan. Tap 'Generate NDK' dulu.");
                }

                updateStep.update(1, "Memicu workflow " + WORKFLOW_FILE + "...", 35);
                long prevRunId = getLatestRunId(repo, token);
                log.append("[2/4] Trigger GitHub Actions (" + WORKFLOW_FILE + ")...");
                triggerWorkflow(repo, branch, token);
                log.append("  ✓ Workflow dispatch dikirim.");

                updateStep.update(2, "Menunggu runner Linux mulai compile...", 50);
                log.append("[3/4] Menunggu runner Linux selesai compile...");
                long runId = -1;
                String conclusion = "";
                for (int i = 0; i < 60; i++) {
                    Thread.sleep(5000);
                    JSONObject latest = getLatestRun(repo, token);
                    if (latest == null) continue;
                    long id = latest.optLong("id", -1);
                    if (id == prevRunId && i < 6) continue;
                    runId = id;
                    String htmlUrl = latest.optString("html_url", "");
                    if (!htmlUrl.isEmpty()) {
                        state.runUrl = htmlUrl;
                    } else if (id > 0) {
                        state.runUrl = "https://github.com/" + repo + "/actions/runs/" + id;
                    }
                    String status = latest.optString("status", "");
                    conclusion = latest.optString("conclusion", "");
                    int pct = Math.min(82, 52 + (i / 2));
                    String statusDesc = "Run #" + id + " • " + status + (conclusion.isEmpty() ? "" : " (" + conclusion + ")");
                    updateStep.update(2, statusDesc, pct);
                    log.append("  • Run #" + id + " -> " + status + (conclusion.isEmpty() ? "" : " (" + conclusion + ")"));
                    if ("completed".equalsIgnoreCase(status)) break;
                }

                if (runId <= 0) throw new Exception("Run baru tidak terdeteksi di GitHub Actions.");
                if (!"success".equalsIgnoreCase(conclusion)) {
                    throw new Exception("Build selesai dengan status: " + conclusion);
                }

                updateStep.update(3, "Mengunduh & mengekstrak artifact .so...", 90);
                log.append("[4/4] Download artifact & ekstrak .so ke native_libs/...");
                int extracted = downloadAndExtractArtifacts(repo, token, runId, nativeLibsDir, log);
                finalMessage = "Selesai • " + extracted + " file .so masuk ke native_libs/";
                log.append("\nSELESAI! " + extracted + " file .so berhasil masuk ke native_libs/");
                success = true;
            } catch (Exception e) {
                finalMessage = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                log.append("\nGAGAL: " + finalMessage);
            }

            final boolean ok = success;
            final String summary = finalMessage;
            state.finished = true;
            MAIN.post(() -> {
                MAIN.removeCallbacks(tickRef[0]);
                if (activity.isFinishing() || activity.isDestroyed()) return;

                timerView.setText(formatElapsed(SystemClock.elapsedRealtime() - state.startElapsed));
                progressBar.setProgress(100);
                stepDetail.setText(summary);

                if (ok) {
                    applyStatusBadge(activity, statusPill, statusDot, statusText, "SUCCESS",
                            KhStudioTheme.greenBg(activity),
                            KhStudioTheme.greenBorder(activity),
                            KhStudioTheme.greenText(activity));
                    progressBar.setProgressTintList(ColorStateList.valueOf(KhStudioTheme.greenText(activity)));
                    for (int i = 0; i < 4; i++) {
                        applyStepState(activity, steps[i], STEP_DONE);
                    }
                    btnRetry.setVisibility(View.GONE);
                    btnClose.setText("Selesai & Tutup");
                } else {
                    applyStatusBadge(activity, statusPill, statusDot, statusText, "FAILED",
                            KhStudioTheme.redBg(activity),
                            KhStudioTheme.redBorder(activity),
                            KhStudioTheme.redText(activity));
                    progressBar.setProgressTintList(ColorStateList.valueOf(KhStudioTheme.redText(activity)));
                    int failIdx = Math.max(0, Math.min(3, state.currentStep));
                    for (int i = 0; i < 4; i++) {
                        int st = i < failIdx ? STEP_DONE : (i == failIdx ? STEP_ERROR : STEP_PENDING);
                        applyStepState(activity, steps[i], st);
                    }
                    btnRetry.setVisibility(View.VISIBLE);
                    btnClose.setText("Tutup");
                }

                runningRow.setVisibility(View.GONE);
                doneRow.setVisibility(View.VISIBLE);
                dialog.setCancelable(true);

                if (ok && onFinished != null) {
                    onFinished.run();
                }
            });
        }).start();
    }

    private interface LogSink {
        void append(String msg);
    }

    private interface RunnableWithStep {
        void update(int stepIndex, String detail, int progress);
    }

    // ==================== UI HELPERS ====================

    private static TextView makeFieldLabel(Activity a, String title, String hint) {
        TextView tv = new TextView(a);
        SpannableString span = new SpannableString(title + "  " + hint);
        span.setSpan(new ForegroundColorSpan(KhStudioTheme.textPrimary(a)),
                0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new StyleSpan(Typeface.BOLD),
                0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new ForegroundColorSpan(KhStudioTheme.textMuted(a)),
                title.length() + 2, span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tv.setText(span);
        tv.setTextSize(11.5f);
        tv.setPadding(dp(a, 2), 0, dp(a, 2), dp(a, 5));
        return tv;
    }

    private static LinearLayout makeInputContainer(Activity a) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surfaceAlt(a),
                KhStudioTheme.border(a),
                dp(a, 1),
                dp(a, 11)));
        box.setPadding(dp(a, 12), dp(a, 4), dp(a, 8), dp(a, 4));
        return box;
    }

    private static LinearLayout.LayoutParams inputWrapLp(Activity a) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(a, 10);
        return lp;
    }

    private static EditText makeStyledEditText(Activity a, String hint, String value, boolean singleLine) {
        EditText et = new EditText(a);
        et.setBackground(null);
        et.setHint(hint);
        et.setText(value);
        et.setTextColor(KhStudioTheme.textPrimary(a));
        et.setHintTextColor(KhStudioTheme.textMuted(a));
        et.setTextSize(12.5f);
        et.setSingleLine(singleLine);
        et.setPadding(0, dp(a, 7), 0, dp(a, 7));
        return et;
    }

    private static void attachFocusBorder(Activity a, EditText et, LinearLayout wrap) {
        et.setOnFocusChangeListener((v, hasFocus) -> wrap.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surfaceAlt(a),
                hasFocus ? KhStudioTheme.accent(a) : KhStudioTheme.border(a),
                dp(a, 1),
                dp(a, 11))));
    }

    private static TextView makePill(Activity a, String text, int bg, int stroke, int fg) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(9.5f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setSingleLine(true);
        tv.setPadding(dp(a, 8), dp(a, 3), dp(a, 8), dp(a, 3));
        tv.setBackground(KhStudioTheme.roundRect(bg, stroke, dp(a, 1), dp(a, 99)));
        return tv;
    }

    private static TextView makeActionButton(Activity a, String text, int bg, int stroke, int fg, float sizeSp) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(sizeSp);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        tv.setBackground(KhStudioTheme.rippleRect(a, bg, stroke, stroke == Color.TRANSPARENT ? 0 : dp(a, 1), dp(a, 12)));
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    private static StepHolder makeStepPill(Activity a, String number, String labelText) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(a, 4), dp(a, 6), dp(a, 4), dp(a, 6));

        TextView num = new TextView(a);
        num.setText(number);
        num.setTextSize(10f);
        num.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        num.setGravity(Gravity.CENTER);
        box.addView(num, new LinearLayout.LayoutParams(dp(a, 18), dp(a, 18)));

        TextView label = new TextView(a);
        label.setText(labelText);
        label.setTextSize(10f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(a, 3), 0, 0);
        box.addView(label);

        return new StepHolder(box, num, label);
    }

    private static void applyStepState(Activity a, StepHolder sh, int state) {
        int bg, stroke, fg, numBg;
        switch (state) {
            case STEP_ACTIVE:
                bg = KhStudioTheme.blueBg(a);
                stroke = KhStudioTheme.blueBorder(a);
                fg = KhStudioTheme.blueText(a);
                numBg = KhStudioTheme.accent(a);
                break;
            case STEP_DONE:
                bg = KhStudioTheme.greenBg(a);
                stroke = KhStudioTheme.greenBorder(a);
                fg = KhStudioTheme.greenText(a);
                numBg = KhStudioTheme.greenBorder(a);
                break;
            case STEP_ERROR:
                bg = KhStudioTheme.redBg(a);
                stroke = KhStudioTheme.redBorder(a);
                fg = KhStudioTheme.redText(a);
                numBg = KhStudioTheme.redBorder(a);
                break;
            default:
                bg = KhStudioTheme.surfaceAlt(a);
                stroke = KhStudioTheme.border(a);
                fg = KhStudioTheme.textMuted(a);
                numBg = KhStudioTheme.border(a);
                break;
        }
        sh.box.setBackground(KhStudioTheme.roundRect(bg, stroke, dp(a, 1), dp(a, 10)));
        sh.num.setBackground(oval(numBg));
        sh.num.setTextColor(state == STEP_PENDING ? KhStudioTheme.textSecondary(a) : Color.WHITE);
        sh.label.setTextColor(fg);
    }

    private static void applyStatusBadge(
            Activity a,
            LinearLayout pill,
            View dot,
            TextView label,
            String text,
            int bg,
            int stroke,
            int fg
    ) {
        pill.setBackground(KhStudioTheme.roundRect(bg, stroke, dp(a, 1), dp(a, 99)));
        dot.setBackground(oval(fg));
        label.setText(text);
        label.setTextColor(fg);
    }

    private static SpannableString styleLogLine(Activity a, String msg) {
        SpannableString span = new SpannableString(msg + "\n");
        String trimmed = msg.trim();
        int color = KhStudioTheme.textSecondary(a);
        boolean bold = false;

        if (trimmed.startsWith("[1/4]") || trimmed.startsWith("[2/4]")
                || trimmed.startsWith("[3/4]") || trimmed.startsWith("[4/4]")) {
            color = KhStudioTheme.blueText(a);
            bold = true;
        } else if (trimmed.startsWith("SELESAI")) {
            color = KhStudioTheme.greenText(a);
            bold = true;
        } else if (trimmed.startsWith("✓")) {
            color = KhStudioTheme.greenText(a);
        } else if (trimmed.startsWith("GAGAL")) {
            color = KhStudioTheme.redText(a);
            bold = true;
        } else if (trimmed.startsWith("•")) {
            color = KhStudioTheme.cyanText(a);
        }

        span.setSpan(new ForegroundColorSpan(color), 0, span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) {
            span.setSpan(new StyleSpan(Typeface.BOLD), 0, span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return span;
    }

    private static GradientDrawable oval(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    @SuppressWarnings("deprecation")
    private static void setSystemBarColors(Window window, int statusColor, int navColor) {
        window.setStatusBarColor(statusColor);
        window.setNavigationBarColor(navColor);
    }

    private static void copyLog(Activity a, String text) {
        if (TextUtils.isEmpty(text)) {
            Toast.makeText(a, "Log masih kosong", Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("KHStudio NDK Log", text));
            Toast.makeText(a, "Log disalin ke clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    private static void openUrl(Activity a, String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(a, "Gagal membuka browser: " + url, Toast.LENGTH_SHORT).show();
        }
    }

    private static void dismissSafely(Activity a, Dialog dialog) {
        if (dialog != null && dialog.isShowing() && !a.isFinishing() && !a.isDestroyed()) {
            dialog.dismiss();
        }
    }

    private static String textOf(EditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private static String formatElapsed(long elapsedMs) {
        long totalSec = Math.max(0L, elapsedMs / 1000L);
        long min = totalSec / 60L;
        long sec = totalSec % 60L;
        return String.format(Locale.US, "%02d:%02d", min, sec);
    }

    // ==================== GITHUB REST API ====================

    private static void uploadContent(String repo, String branch, String token, String path, byte[] data, String message) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/contents/" + path;
        String sha = null;
        try {
            String existing = httpGet(apiUrl + "?ref=" + branch, token);
            sha = new JSONObject(existing).optString("sha", null);
        } catch (Exception ignored) {
            // File baru, belum ada sha
        }

        JSONObject payload = new JSONObject();
        payload.put("message", message);
        payload.put("branch", branch);
        payload.put("content", Base64.encodeToString(data, Base64.NO_WRAP));
        if (sha != null && !sha.isEmpty()) {
            payload.put("sha", sha);
        }

        httpRequest("PUT", apiUrl, token, payload.toString());
    }

    private static void triggerWorkflow(String repo, String branch, String token) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/workflows/" + WORKFLOW_FILE + "/dispatches";
        JSONObject payload = new JSONObject();
        payload.put("ref", branch);
        httpRequest("POST", apiUrl, token, payload.toString());
    }

    private static long getLatestRunId(String repo, String token) {
        try {
            JSONObject obj = getLatestRun(repo, token);
            return obj == null ? -1 : obj.optLong("id", -1);
        } catch (Exception e) {
            return -1;
        }
    }

    private static JSONObject getLatestRun(String repo, String token) throws Exception {
        String body = httpGet("https://api.github.com/repos/" + repo + "/actions/workflows/" + WORKFLOW_FILE + "/runs?per_page=1", token);
        JSONArray runs = new JSONObject(body).optJSONArray("workflow_runs");
        if (runs == null || runs.length() == 0) return null;
        return runs.getJSONObject(0);
    }

    private static int downloadAndExtractArtifacts(String repo, String token, long runId, File nativeLibsDir, LogSink log) throws Exception {
        String body = httpGet("https://api.github.com/repos/" + repo + "/actions/runs/" + runId + "/artifacts", token);
        JSONArray artifacts = new JSONObject(body).optJSONArray("artifacts");
        if (artifacts == null || artifacts.length() == 0) {
            throw new Exception("Tidak ada artifact .so yang ditemukan.");
        }

        int total = 0;
        for (int i = 0; i < artifacts.length(); i++) {
            JSONObject art = artifacts.getJSONObject(i);
            String name = art.optString("name", "");
            String dlUrl = art.optString("archive_download_url", "");
            if (dlUrl.isEmpty()) continue;

            String abi = name.replace("native-libs-", "").trim();
            if (abi.isEmpty()) abi = "arm64-v8a";
            File abiDir = new File(nativeLibsDir, abi);
            if (!abiDir.exists()) abiDir.mkdirs();

            byte[] zipBytes = httpGetBytes(dlUrl, token);
            try (ZipInputStream zis = new ZipInputStream(new java.io.ByteArrayInputStream(zipBytes))) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) continue;
                    String entryName = new File(entry.getName()).getName();
                    if (!entryName.endsWith(".so")) continue;
                    File outFile = new File(abiDir, entryName);
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = zis.read(buf)) > 0) {
                            fos.write(buf, 0, n);
                        }
                    }
                    total++;
                    log.append("  ✓ native_libs/" + abi + "/" + entryName);
                }
            }
        }
        return total;
    }

    private static String httpGet(String urlStr, String token) throws Exception {
        byte[] data = httpGetBytes(urlStr, token);
        return new String(data, StandardCharsets.UTF_8);
    }

    private static byte[] httpGetBytes(String urlStr, String token) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("User-Agent", "KHStudio-Code");

        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        byte[] body = readStream(is);
        conn.disconnect();
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code + ": " + new String(body, StandardCharsets.UTF_8));
        }
        return body;
    }

    private static void httpRequest(String method, String urlStr, String token, String jsonBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod(method);
        conn.setDoOutput(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(25000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        conn.setRequestProperty("User-Agent", "KHStudio-Code");

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }

        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        byte[] body = readStream(is);
        conn.disconnect();
        if (code < 200 || code >= 300) {
            throw new Exception(method + " HTTP " + code + ": " + new String(body, StandardCharsets.UTF_8));
        }
    }

    private static byte[] readBytes(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f)) {
            return readStream(fis);
        }
    }

    private static byte[] readStream(InputStream is) throws Exception {
        if (is == null) return new byte[0];
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }
}
