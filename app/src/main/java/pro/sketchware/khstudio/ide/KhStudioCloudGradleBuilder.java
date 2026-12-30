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
import androidx.core.view.WindowInsetsControllerCompat;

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

public class KhStudioCloudGradleBuilder {

    private static final String PREFS_SETTINGS = "khstudio_settings";
    private static final String PREFS_GIT_PROJECTS = "khstudio_git_projects";
    private static final String KEY_TOKEN = "git_token";
    private static final String WORKFLOW_FILE = "multi-lang-build.yml";
    private static final String ARTIFACT_NAME = "app-debug-apk";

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

    public static void showDialog(Activity activity, String scId) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String id = TextUtils.isEmpty(scId) ? "000" : scId;

        SharedPreferences settings = activity.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE);
        SharedPreferences gitPrefs = activity.getSharedPreferences(PREFS_GIT_PROJECTS, Context.MODE_PRIVATE);

        String savedToken = settings.getString(KEY_TOKEN, "").trim();
        String savedRepo = gitPrefs.getString(id + "_repo", "").trim();
        String savedBranch = gitPrefs.getString(id + "_branch", "main").trim();
        if (savedBranch.isEmpty()) savedBranch = "main";

        File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + id + "/files");
        File pythonDir = new File(filesDir, "python");
        File cppDir = new File(filesDir, "cpp");
        File[] pyFiles = pythonDir.isDirectory() ? pythonDir.listFiles(File::isFile) : null;
        int pyCount = pyFiles == null ? 0 : pyFiles.length;
        boolean hasCpp = new File(cppDir, "CMakeLists.txt").isFile();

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
        iconBadge.setText("GR");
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
        title.setText("Cloud Gradle");
        title.setTextColor(KhStudioTheme.textPrimary(activity));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        titleRow.addView(title);

        TextView pill = makePill(activity, "CHAQUOPY",
                KhStudioTheme.cyanBg(activity),
                KhStudioTheme.cyanBorder(activity),
                KhStudioTheme.cyanText(activity));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.setMarginStart(dp(activity, 7));
        titleRow.addView(pill, pillLp);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Build APK Python + Kotlin + NDK via GitHub Actions");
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

        // Project status chips row
        LinearLayout statusChips = new LinearLayout(activity);
        statusChips.setOrientation(LinearLayout.HORIZONTAL);
        statusChips.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(activity, 11);

        TextView projChip = makePill(activity, "#" + id,
                KhStudioTheme.blueBg(activity),
                KhStudioTheme.blueBorder(activity),
                KhStudioTheme.blueText(activity));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.setMarginEnd(dp(activity, 6));
        statusChips.addView(projChip, chipLp);

        TextView pyChip = makePill(activity,
                pyCount > 0 ? ("py: " + pyCount + " file") : "py: default",
                pyCount > 0 ? KhStudioTheme.greenBg(activity) : KhStudioTheme.surfaceAlt(activity),
                pyCount > 0 ? KhStudioTheme.greenBorder(activity) : KhStudioTheme.border(activity),
                pyCount > 0 ? KhStudioTheme.greenText(activity) : KhStudioTheme.textSecondary(activity));
        LinearLayout.LayoutParams pyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pyLp.setMarginEnd(dp(activity, 6));
        statusChips.addView(pyChip, pyLp);

        TextView cppChip = makePill(activity,
                hasCpp ? "cpp: CMake" : "cpp: off",
                hasCpp ? KhStudioTheme.cyanBg(activity) : KhStudioTheme.surfaceAlt(activity),
                hasCpp ? KhStudioTheme.cyanBorder(activity) : KhStudioTheme.border(activity),
                hasCpp ? KhStudioTheme.cyanText(activity) : KhStudioTheme.textMuted(activity));
        statusChips.addView(cppChip);
        card.addView(statusChips, scLp);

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
        desc.setText("Upload template Gradle + Chaquopy + files/python/ (dan cpp/ jika ada CMakeLists.txt), lalu unduh app-debug.apk ke cloud_build/.");
        desc.setTextSize(11.5f);
        desc.setLineSpacing(dp(activity, 2), 1f);
        desc.setTextColor(KhStudioTheme.blueText(activity));
        noteBox.addView(desc);

        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dp(activity, 10);
        noteLp.bottomMargin = dp(activity, 12);
        card.addView(noteBox, noteLp);

        // Field 1: Token (masked by default + toggle)
        card.addView(makeFieldLabel(activity, "GitHub Token (PAT)", "scope: repo + workflow"));
        LinearLayout tokenWrap = makeInputContainer(activity);
        EditText inputToken = makeStyledEditText(activity, "ghp_xxxxxxxxxxxx", savedToken, true);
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
        EditText etRepo = makeStyledEditText(activity, "username/kh-cloud-app", savedRepo, true);
        etRepo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        etRepo.setTypeface(Typeface.MONOSPACE);
        etRepo.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        attachFocusBorder(activity, etRepo, repoWrap);
        repoWrap.addView(etRepo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(repoWrap, inputWrapLp(activity));

        // Field 3: Branch
        card.addView(makeFieldLabel(activity, "Branch", "default: main"));
        LinearLayout branchWrap = makeInputContainer(activity);
        EditText etBranch = makeStyledEditText(activity, "main", savedBranch, true);
        etBranch.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        etBranch.setTypeface(Typeface.MONOSPACE);
        etBranch.setImeOptions(EditorInfo.IME_ACTION_DONE);
        attachFocusBorder(activity, etBranch, branchWrap);
        branchWrap.addView(etBranch, new LinearLayout.LayoutParams(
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

        TextView btnCancel = makeActionButton(activity, "Batal",
                KhStudioTheme.surfaceAlt(activity),
                KhStudioTheme.borderStrong(activity),
                KhStudioTheme.textSecondary(activity),
                12.5f);
        btnCancel.setOnClickListener(v -> dismissSafely(activity, dialogRef[0]));

        TextView btnBuild = makeActionButton(activity, "Mulai Build",
                KhStudioTheme.accent(activity),
                Color.TRANSPARENT,
                Color.WHITE,
                12.5f);

        Runnable submitAction = () -> {
            String newToken = textOf(inputToken);
            String repo = textOf(etRepo);
            String branch = textOf(etBranch);
            if (branch.isEmpty()) branch = "main";

            if (newToken.isEmpty() || !repo.contains("/") || repo.startsWith("/") || repo.endsWith("/") || repo.contains(" ")) {
                errorView.setText("GitHub Token dan format repository (owner/repo) wajib diisi dengan benar.");
                errorView.setVisibility(View.VISIBLE);
                return;
            }
            errorView.setVisibility(View.GONE);

            settings.edit().putString(KEY_TOKEN, newToken).apply();
            gitPrefs.edit()
                    .putString(id + "_repo", repo)
                    .putString(id + "_branch", branch)
                    .apply();

            dismissSafely(activity, dialogRef[0]);
            startBuildLogDialog(activity, id, repo, branch, newToken);
        };

        btnBuild.setOnClickListener(v -> submitAction.run());
        etBranch.setOnEditorActionListener((tv, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitAction.run();
                return true;
            }
            return false;
        });

        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, dp(activity, 40), 1f);
        cancelLp.setMarginEnd(dp(activity, 8));
        actions.addView(btnCancel, cancelLp);
        actions.addView(btnBuild, new LinearLayout.LayoutParams(0, dp(activity, 40), 1.3f));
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

    private static void startBuildLogDialog(Activity activity, String scId, String repo, String branch, String token) {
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
        title.setText("Cloud Gradle Build");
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
        String[] stepNames = {"Upload", "Trigger", "Build", "APK"};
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
        stepDetail.setText("Menyiapkan upload template Gradle & Chaquopy...");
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
        consoleLabel.setText("BUILD LOG  •  Python + NDK → APK");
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
            String latestToken = activity.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
                    .getString(KEY_TOKEN, token).trim();
            startBuildLogDialog(activity, scId, repo, branch, latestToken.isEmpty() ? token : latestToken);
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
                WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(w, w.getDecorView());
                if (controller != null) {
                    boolean dark = KhStudioTheme.isDark(activity);
                    controller.setAppearanceLightStatusBars(!dark);
                    controller.setAppearanceLightNavigationBars(!dark);
                }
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

        Logger log = msg -> MAIN.post(() -> {
            state.rawLog.append(msg).append('\n');
            if (activity.isFinishing() || activity.isDestroyed()) return;
            logView.append(styleLogLine(activity, msg));
            scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        });

        StepUpdater updateStep = (stepIndex, detail, progress) -> MAIN.post(() -> {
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
                File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + scId + "/files");
                File pythonDir = new File(filesDir, "python");
                File cppDir = new File(filesDir, "cpp");
                boolean hasCpp = new File(cppDir, "CMakeLists.txt").isFile();

                // 1) Upload workflow & Gradle/Chaquopy template + python/ (+ cpp/ jika ada)
                updateStep.update(0, "Mengunggah template Gradle & source ke " + repo + "...", 12);
                log.log("[1/4] Upload Gradle + Chaquopy & source ke " + repo + "...");

                putFile(repo, branch, token, ".github/workflows/" + WORKFLOW_FILE,
                        getMultiLangWorkflowYaml(), "chore(ci): update multi-lang Chaquopy workflow");
                log.log("  ✓ .github/workflows/" + WORKFLOW_FILE);

                putFile(repo, branch, token, "settings.gradle",
                        getSettingsGradle(), "chore(gradle): update settings.gradle");
                log.log("  ✓ settings.gradle");

                putFile(repo, branch, token, "build.gradle",
                        getRootBuildGradle(), "chore(gradle): update root build.gradle");
                log.log("  ✓ build.gradle");

                putFile(repo, branch, token, "app/build.gradle",
                        getAppBuildGradle(hasCpp), "chore(gradle): update app/build.gradle (Chaquopy)");
                log.log("  ✓ app/build.gradle (hasCpp=" + hasCpp + ")");

                putFile(repo, branch, token, "app/src/main/AndroidManifest.xml",
                        getDefaultManifest(), "chore(app): ensure AndroidManifest.xml");
                log.log("  ✓ app/src/main/AndroidManifest.xml");
                updateStep.update(0, "Menyinkronkan source Python & NDK...", 22);

                if (pythonDir.isDirectory()) {
                    File[] pyFiles = pythonDir.listFiles(File::isFile);
                    if (pyFiles != null) {
                        for (File f : pyFiles) {
                            String remotePath = "python/" + f.getName();
                            putFile(repo, branch, token, remotePath, readBytes(f), "chore(python): sync " + f.getName());
                            log.log("  ✓ " + remotePath);
                        }
                    }
                } else {
                    log.log("  ! Folder files/python/ belum ada, memakai main.py default.");
                    putFile(repo, branch, token, "python/main.py",
                            "def hello(name=\"KHStudio\"):\n    return f\"Hello from Python, {name}!\"\n",
                            "chore(python): add default main.py");
                }

                if (hasCpp) {
                    File[] cppFiles = cppDir.listFiles(File::isFile);
                    if (cppFiles != null) {
                        for (File f : cppFiles) {
                            if (f.getName().endsWith(".yml")) continue;
                            String remotePath = "cpp/" + f.getName();
                            putFile(repo, branch, token, remotePath, readBytes(f), "chore(cpp): sync " + f.getName());
                            log.log("  ✓ " + remotePath);
                        }
                    }
                }

                // 2) Trigger workflow_dispatch
                updateStep.update(1, "Memicu workflow " + WORKFLOW_FILE + "...", 34);
                long prevRunId = getLatestRunId(repo, token, WORKFLOW_FILE);
                log.log("[2/4] Trigger GitHub Actions (" + WORKFLOW_FILE + ")...");
                triggerWorkflow(repo, branch, token, WORKFLOW_FILE);
                log.log("  ✓ Workflow dispatch dikirim.");

                // 3) Poll run status
                updateStep.update(2, "Menunggu runner Linux memulai build APK...", 44);
                log.log("[3/4] Menunggu runner Linux selesai build APK...");
                long runId = waitForNewRunId(repo, token, WORKFLOW_FILE, prevRunId, state);
                if (runId <= 0) {
                    throw new Exception("Run ID baru tidak ditemukan. Cek tab Actions di GitHub.");
                }
                if (TextUtils.isEmpty(state.runUrl)) {
                    state.runUrl = "https://github.com/" + repo + "/actions/runs/" + runId;
                }
                String conclusion = pollRunCompletion(repo, token, runId, state, updateStep, log);
                if (!"success".equalsIgnoreCase(conclusion)) {
                    throw new Exception("Build gagal di GitHub Actions (conclusion=" + conclusion + ").");
                }

                // 4) Download artifact app-debug-apk
                updateStep.update(3, "Mengunduh artifact " + ARTIFACT_NAME + "...", 90);
                log.log("[4/4] Download artifact " + ARTIFACT_NAME + "...");
                File outDir = new File(filesDir, "cloud_build");
                if (!outDir.exists()) outDir.mkdirs();
                File apkOut = downloadApkArtifact(repo, token, runId, outDir);
                if (apkOut == null || !apkOut.exists()) {
                    throw new Exception("Artifact " + ARTIFACT_NAME + " tidak ditemukan.");
                }
                String sizeText = formatFileSize(apkOut.length());
                log.log("  ✓ " + apkOut.getAbsolutePath() + " (" + sizeText + ")");
                log.log("\nSELESAI! APK berhasil diunduh ke cloud_build/" + apkOut.getName() + " (" + sizeText + ")");
                finalMessage = "Selesai • " + apkOut.getName() + " (" + sizeText + ")";
                success = true;
            } catch (Exception e) {
                finalMessage = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                log.log("\nGAGAL: " + finalMessage);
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
            });
        }).start();
    }

    // ==================== TEMPLATES ====================

    public static String getMultiLangWorkflowYaml() {
        return "name: Multi-Lang Cloud Build (Chaquopy)\n\n"
                + "on:\n"
                + "  workflow_dispatch:\n\n"
                + "jobs:\n"
                + "  build:\n"
                + "    runs-on: ubuntu-latest\n\n"
                + "    steps:\n"
                + "      - name: Checkout repository\n"
                + "        uses: actions/checkout@v4\n\n"
                + "      - name: Setup JDK 17\n"
                + "        uses: actions/setup-java@v4\n"
                + "        with:\n"
                + "          distribution: temurin\n"
                + "          java-version: 17\n\n"
                + "      - name: Setup Python 3.11\n"
                + "        uses: actions/setup-python@v5\n"
                + "        with:\n"
                + "          python-version: '3.11'\n\n"
                + "      - name: Setup Gradle\n"
                + "        uses: gradle/actions/setup-gradle@v4\n"
                + "        with:\n"
                + "          gradle-version: 8.7\n\n"
                + "      - name: Build Debug APK\n"
                + "        run: |\n"
                + "          mkdir -p app/src/main/python\n"
                + "          if [ -d python ]; then cp -r python/* app/src/main/python/ 2>/dev/null || true; fi\n"
                + "          gradle assembleDebug --no-daemon\n\n"
                + "      - name: Upload APK artifact\n"
                + "        uses: actions/upload-artifact@v4\n"
                + "        with:\n"
                + "          name: " + ARTIFACT_NAME + "\n"
                + "          path: app/build/outputs/apk/debug/app-debug.apk\n";
    }

    public static String getSettingsGradle() {
        return "pluginManagement {\n"
                + "    repositories {\n"
                + "        google()\n"
                + "        mavenCentral()\n"
                + "        gradlePluginPortal()\n"
                + "    }\n"
                + "}\n"
                + "dependencyResolutionManagement {\n"
                + "    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)\n"
                + "    repositories {\n"
                + "        google()\n"
                + "        mavenCentral()\n"
                + "    }\n"
                + "}\n"
                + "rootProject.name = \"KHStudioMultiLang\"\n"
                + "include ':app'\n";
    }

    public static String getRootBuildGradle() {
        return "plugins {\n"
                + "    id 'com.android.application' version '8.4.2' apply false\n"
                + "    id 'org.jetbrains.kotlin.android' version '2.3.21' apply false\n"
                + "    id 'com.chaquo.python' version '15.0.1' apply false\n"
                + "}\n";
    }

    public static String getAppBuildGradle(boolean hasCpp) {
        String cmakeBlock = hasCpp
                ? "    externalNativeBuild {\n"
                + "        cmake {\n"
                + "            path file('../cpp/CMakeLists.txt')\n"
                + "            version '3.22.1'\n"
                + "        }\n"
                + "    }\n"
                : "";
        return "plugins {\n"
                + "    id 'com.android.application'\n"
                + "    id 'org.jetbrains.kotlin.android'\n"
                + "    id 'com.chaquo.python'\n"
                + "}\n\n"
                + "android {\n"
                + "    namespace 'com.khstudio.app'\n"
                + "    compileSdk 34\n\n"
                + "    defaultConfig {\n"
                + "        applicationId 'com.khstudio.app'\n"
                + "        minSdk 24\n"
                + "        targetSdk 34\n"
                + "        versionCode 1\n"
                + "        versionName '1.0'\n\n"
                + "        ndk {\n"
                + "            abiFilters 'arm64-v8a', 'armeabi-v7a'\n"
                + "        }\n"
                + "    }\n\n"
                + "    buildTypes {\n"
                + "        release {\n"
                + "            minifyEnabled false\n"
                + "        }\n"
                + "    }\n\n"
                + "    compileOptions {\n"
                + "        sourceCompatibility JavaVersion.VERSION_17\n"
                + "        targetCompatibility JavaVersion.VERSION_17\n"
                + "    }\n\n"
                + cmakeBlock
                + "}\n\n"
                + "kotlin {\n"
                + "    compilerOptions {\n"
                + "        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17\n"
                + "    }\n"
                + "}\n\n"
                + "chaquopy {\n"
                + "    defaultConfig {\n"
                + "        version '3.11'\n"
                + "        pip {\n"
                + "            if (file('../python/requirements.txt').exists()) {\n"
                + "                install '-r', '../python/requirements.txt'\n"
                + "            }\n"
                + "        }\n"
                + "    }\n"
                + "}\n";
    }

    private static String getDefaultManifest() {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"
                + "    <application\n"
                + "        android:label=\"KHStudio Python App\"\n"
                + "        android:theme=\"@android:style/Theme.Material.Light.NoActionBar\" />\n"
                + "</manifest>\n";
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
        } else if (trimmed.startsWith("•") || trimmed.startsWith("!")) {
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
            cm.setPrimaryClip(ClipData.newPlainText("KHStudio Gradle Log", text));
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

    private static String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    // ==================== GITHUB REST API ====================

    private static void putFile(String repo, String branch, String token, String path, String content, String msg) throws Exception {
        putFile(repo, branch, token, path, content.getBytes(StandardCharsets.UTF_8), msg);
    }

    private static void putFile(String repo, String branch, String token, String path, byte[] content, String msg) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/contents/" + path;
        String sha = getFileSha(apiUrl + "?ref=" + branch, token);

        JSONObject body = new JSONObject();
        body.put("message", msg);
        body.put("content", Base64.encodeToString(content, Base64.NO_WRAP));
        body.put("branch", branch);
        if (sha != null && !sha.isEmpty()) body.put("sha", sha);

        HttpURLConnection conn = openConn(apiUrl, "PUT", token);
        try {
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new Exception("PUT HTTP " + code + " (" + path + "): " + readStream(conn.getErrorStream()));
            }
        } finally {
            conn.disconnect();
        }
    }

    private static String getFileSha(String url, String token) {
        HttpURLConnection conn = null;
        try {
            conn = openConn(url, "GET", token);
            if (conn.getResponseCode() == 200) {
                JSONObject obj = new JSONObject(readStream(conn.getInputStream()));
                return obj.optString("sha", null);
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private static void triggerWorkflow(String repo, String branch, String token, String workflowFile) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/workflows/" + workflowFile + "/dispatches";
        JSONObject body = new JSONObject();
        body.put("ref", branch);

        HttpURLConnection conn = openConn(apiUrl, "POST", token);
        try {
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new Exception("Dispatch HTTP " + code + ": " + readStream(conn.getErrorStream()));
            }
        } finally {
            conn.disconnect();
        }
    }

    private static long getLatestRunId(String repo, String token, String workflowFile) {
        try {
            JSONObject obj = getLatestRun(repo, token, workflowFile);
            return obj == null ? -1L : obj.optLong("id", -1L);
        } catch (Exception e) {
            return -1L;
        }
    }

    private static JSONObject getLatestRun(String repo, String token, String workflowFile) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/workflows/" + workflowFile + "/runs?per_page=1";
        HttpURLConnection conn = openConn(apiUrl, "GET", token);
        try {
            if (conn.getResponseCode() != 200) return null;
            JSONObject obj = new JSONObject(readStream(conn.getInputStream()));
            JSONArray runs = obj.optJSONArray("workflow_runs");
            if (runs == null || runs.length() == 0) return null;
            return runs.getJSONObject(0);
        } finally {
            conn.disconnect();
        }
    }

    private static long waitForNewRunId(String repo, String token, String workflowFile, long prevRunId, BuildState state) throws Exception {
        for (int i = 0; i < 15; i++) {
            Thread.sleep(3000L);
            JSONObject latest = getLatestRun(repo, token, workflowFile);
            if (latest == null) continue;
            long id = latest.optLong("id", -1L);
            if (id <= 0) continue;
            if (id == prevRunId && i < 8) continue;
            String htmlUrl = latest.optString("html_url", "");
            if (!htmlUrl.isEmpty()) {
                state.runUrl = htmlUrl;
            }
            return id;
        }
        return -1L;
    }

    private static String pollRunCompletion(
            String repo,
            String token,
            long runId,
            BuildState state,
            StepUpdater updateStep,
            Logger log
    ) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/runs/" + runId;
        for (int i = 0; i < 60; i++) {
            Thread.sleep(8000L);
            HttpURLConnection conn = openConn(apiUrl, "GET", token);
            try {
                if (conn.getResponseCode() != 200) continue;
                JSONObject obj = new JSONObject(readStream(conn.getInputStream()));
                String htmlUrl = obj.optString("html_url", "");
                if (!htmlUrl.isEmpty()) {
                    state.runUrl = htmlUrl;
                }
                String status = obj.optString("status", "unknown");
                String conclusion = obj.optString("conclusion", "");
                int pct = Math.min(82, 48 + (i / 2));
                String statusDesc = "Run #" + runId + " • " + status + (conclusion.isEmpty() || "null".equals(conclusion) ? "" : " (" + conclusion + ")");
                updateStep.update(2, statusDesc, pct);
                log.log("  • Run #" + runId + " -> " + status + (conclusion.isEmpty() || "null".equals(conclusion) ? "" : " (" + conclusion + ")"));
                if ("completed".equalsIgnoreCase(status)) {
                    return conclusion;
                }
            } finally {
                conn.disconnect();
            }
        }
        throw new Exception("Timeout menunggu GitHub Actions selesai.");
    }

    private static File downloadApkArtifact(String repo, String token, long runId, File outDir) throws Exception {
        String apiUrl = "https://api.github.com/repos/" + repo + "/actions/runs/" + runId + "/artifacts";
        String dlUrl = null;
        HttpURLConnection conn = openConn(apiUrl, "GET", token);
        try {
            if (conn.getResponseCode() != 200) {
                throw new Exception("Artifacts HTTP " + conn.getResponseCode());
            }
            JSONObject obj = new JSONObject(readStream(conn.getInputStream()));
            JSONArray artifacts = obj.optJSONArray("artifacts");
            if (artifacts == null) return null;

            for (int i = 0; i < artifacts.length(); i++) {
                JSONObject a = artifacts.getJSONObject(i);
                if (ARTIFACT_NAME.equals(a.optString("name"))) {
                    dlUrl = a.optString("archive_download_url", null);
                    break;
                }
            }
        } finally {
            conn.disconnect();
        }
        if (dlUrl == null || dlUrl.isEmpty()) return null;

        HttpURLConnection dl = openConn(dlUrl, "GET", token);
        try {
            dl.setInstanceFollowRedirects(true);
            if (dl.getResponseCode() != 200) {
                throw new Exception("Download HTTP " + dl.getResponseCode());
            }

            File outApk = null;
            try (ZipInputStream zis = new ZipInputStream(dl.getInputStream())) {
                ZipEntry entry;
                byte[] buf = new byte[8192];
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.getName().toLowerCase(Locale.ROOT).endsWith(".apk")) {
                        outApk = new File(outDir, new File(entry.getName()).getName());
                        try (FileOutputStream fos = new FileOutputStream(outApk)) {
                            int n;
                            while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                        }
                    }
                    zis.closeEntry();
                }
            }
            return outApk;
        } finally {
            dl.disconnect();
        }
    }

    private static HttpURLConnection openConn(String url, String method, String token) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        if (!"GET".equalsIgnoreCase(method)) {
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        }
        conn.setRequestProperty("User-Agent", "KHStudio-Code");
        return conn;
    }

    private static byte[] readBytes(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static int dp(Activity a, int v) {
        return KhStudioTheme.dp(a, v);
    }

    private interface Logger {
        void log(String msg);
    }

    private interface StepUpdater {
        void update(int stepIndex, String detail, int progress);
    }
}
