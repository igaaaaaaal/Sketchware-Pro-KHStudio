package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Environment;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class KhStudioNdkDialog {

    private static final String[] ABIS = {"arm64-v8a", "armeabi-v7a"};

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        final String id = TextUtils.isEmpty(scId) ? "000" : scId;
        final File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + id + "/files");
        final File cppDir = new File(filesDir, "cpp");
        final File nativeLibsDir = new File(filesDir, "native_libs");
        final File workflowFile = new File(cppDir, "ndk-build.yml");
        final boolean dark = KhStudioTheme.isDark(activity);

        int themeRes = dark
                ? android.R.style.Theme_DeviceDefault_NoActionBar
                : android.R.style.Theme_DeviceDefault_Light_NoActionBar;
        Dialog dialog = new Dialog(activity, themeRes);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(KhStudioTheme.bg(activity));

        // ===== Top App Bar =====
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(KhStudioTheme.surface(activity));
        toolbar.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 14), dp(activity, 10));

        TextView btnBack = new TextView(activity);
        btnBack.setText("←");
        btnBack.setTextColor(KhStudioTheme.textPrimary(activity));
        btnBack.setTextSize(19f);
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setBackground(KhStudioTheme.rippleRect(activity, Color.TRANSPARENT, 0, 0, dp(activity, 18)));
        btnBack.setOnClickListener(v -> dialog.dismiss());
        toolbar.addView(btnBack, new LinearLayout.LayoutParams(dp(activity, 36), dp(activity, 36)));

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(activity, 6), 0, dp(activity, 8), 0);

        TextView title = new TextView(activity);
        title.setText("C/C++ NDK Studio");
        title.setTextColor(KhStudioTheme.textPrimary(activity));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Project #" + id + "  •  CMake • GitHub Actions CI");
        subtitle.setTextColor(KhStudioTheme.textSecondary(activity));
        subtitle.setTextSize(11.5f);
        titleBox.addView(title);
        titleBox.addView(subtitle);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView modeBadge = new TextView(activity);
        modeBadge.setText(dark ? "DARK" : "LIGHT");
        modeBadge.setTextColor(KhStudioTheme.textSecondary(activity));
        modeBadge.setTextSize(10f);
        modeBadge.setTypeface(Typeface.DEFAULT_BOLD);
        modeBadge.setPadding(dp(activity, 9), dp(activity, 4), dp(activity, 9), dp(activity, 4));
        modeBadge.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surfaceAlt(activity),
                KhStudioTheme.border(activity),
                dp(activity, 1),
                dp(activity, 12)));
        toolbar.addView(modeBadge);

        root.addView(toolbar);
        root.addView(KhStudioTheme.divider(activity));

        // ===== Scrollable Body =====
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);

        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 18));

        // Stats Strip
        LinearLayout statsRow = new LinearLayout(activity);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView statCppVal = new TextView(activity);
        TextView statSoVal = new TextView(activity);
        statsRow.addView(makeStatCard(activity, "SOURCE (files/cpp)", statCppVal, "0 file"), weightedLp(activity, 8));
        statsRow.addView(makeStatCard(activity, "COMPILED (.so)", statSoVal, "0 .so"), weightedLp(activity, 0));
        body.addView(statsRow);

        // Quick Actions (2x1)
        body.addView(makeSectionLabel(activity, "QUICK ACTIONS"), sectionLp(activity, 14, 8));
        LinearLayout actionRow = new LinearLayout(activity);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout cardGenerate = makeActionCard(
                activity, "Generate NDK", "CMake • cpp • yml",
                KhStudioTheme.blueBg(activity), KhStudioTheme.blueBorder(activity), KhStudioTheme.blueText(activity));
        LinearLayout cardCopyYaml = makeActionCard(
                activity, "Copy Workflow", "Salin ndk-build.yml",
                KhStudioTheme.surfaceAlt(activity), KhStudioTheme.border(activity), KhStudioTheme.textPrimary(activity));

        actionRow.addView(cardGenerate, weightedLp(activity, 8));
        actionRow.addView(cardCopyYaml, weightedLp(activity, 0));
        body.addView(actionRow);

        // Workspace & Build Actions
        body.addView(makeSectionLabel(activity, "WORKSPACE & BUILD"), sectionLp(activity, 14, 8));

        LinearLayout rowEditor = makeActionRow(
                activity, "Open C/C++ Studio Editor", "Edit .cpp, .h, CMakeLists.txt & YAML",
                KhStudioTheme.cyanBg(activity), KhStudioTheme.cyanBorder(activity), KhStudioTheme.cyanText(activity));
        LinearLayout rowCloud = makeActionRow(
                activity, "Build .so (Cloud)", "Compile via GitHub Actions → native_libs/",
                KhStudioTheme.greenBg(activity), KhStudioTheme.greenBorder(activity), KhStudioTheme.greenText(activity));
        LinearLayout rowRefresh = makeActionRow(
                activity, "Refresh Status (.cpp / .so)", "Periksa ulang isi cpp/ dan native_libs/",
                KhStudioTheme.surface(activity), KhStudioTheme.border(activity), KhStudioTheme.textPrimary(activity));

        body.addView(rowEditor);
        LinearLayout.LayoutParams lpCloud = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpCloud.topMargin = dp(activity, 8);
        body.addView(rowCloud, lpCloud);

        LinearLayout.LayoutParams lpRef = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpRef.topMargin = dp(activity, 8);
        body.addView(rowRefresh, lpRef);

        // Status Card
        body.addView(makeSectionLabel(activity, "PROJECT STATUS"), sectionLp(activity, 14, 8));

        LinearLayout statusCard = new LinearLayout(activity);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(activity, 1),
                dp(activity, 12)));

        TextView statusHeader = makeSectionLabel(activity, "FILES & ABIS");
        statusHeader.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8));
        statusCard.addView(statusHeader);
        statusCard.addView(KhStudioTheme.divider(activity));

        TextView statusView = new TextView(activity);
        statusView.setTextColor(KhStudioTheme.textPrimary(activity));
        statusView.setBackgroundColor(KhStudioTheme.consoleBg(activity));
        statusView.setTextSize(11.5f);
        statusView.setLineSpacing(dp(activity, 2), 1f);
        statusView.setTypeface(Typeface.MONOSPACE);
        statusView.setTextIsSelectable(true);
        statusView.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12));
        statusCard.addView(statusView);
        body.addView(statusCard);

        // Guide Card
        body.addView(makeSectionLabel(activity, "PANDUAN"), sectionLp(activity, 14, 8));

        LinearLayout guideCard = new LinearLayout(activity);
        guideCard.setOrientation(LinearLayout.VERTICAL);
        guideCard.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(activity, 1),
                dp(activity, 12)));
        guideCard.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12));

        TextView guideView = new TextView(activity);
        guideView.setTextColor(KhStudioTheme.textSecondary(activity));
        guideView.setTextSize(12f);
        guideView.setLineSpacing(dp(activity, 3), 1f);
        guideView.setText(
                "1. Tap 'Generate NDK' untuk membuat CMakeLists.txt, native-lib.cpp, dan ndk-build.yml.\n"
                        + "2. Tap 'Build .so (Cloud)' untuk upload otomatis ke GitHub Actions dan ekstrak .so ke native_libs/.\n"
                        + "3. Manual: push cpp/ & .github/workflows/ndk-build.yml, download artifact libkhnative.so.\n"
                        + "4. Masukkan ke Library Manager → Native Library Manager sesuai ABI (arm64-v8a / armeabi-v7a)."
        );
        guideCard.addView(guideView);
        body.addView(guideCard);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Status Updater
        Runnable refreshStatus = () -> {
            int cppCount = countFiles(cppDir);
            StringBuilder sb = new StringBuilder();
            sb.append("cpp dir: ").append(cppDir.exists() ? "OK" : "MISSING").append("\n");
            sb.append("  CMakeLists.txt : ").append(new File(cppDir, "CMakeLists.txt").exists() ? "OK" : "-").append("\n");
            sb.append("  native-lib.cpp : ").append(new File(cppDir, "native-lib.cpp").exists() ? "OK" : "-").append("\n");
            sb.append("  ndk-build.yml  : ").append(workflowFile.exists() ? "OK" : "-").append("\n\n");
            sb.append("native_libs/:\n");
            int totalSo = 0;
            for (String abi : ABIS) {
                File abiDir = new File(nativeLibsDir, abi);
                File[] files = abiDir.exists() ? abiDir.listFiles((d, name) -> name.endsWith(".so")) : null;
                int count = files == null ? 0 : files.length;
                totalSo += count;
                sb.append("  ").append(abi).append(": ").append(count).append(" .so file(s)\n");
                if (files != null) {
                    for (File f : files) {
                        sb.append("    • ").append(f.getName()).append("\n");
                    }
                }
            }
            if (totalSo == 0) {
                sb.append("  (belum ada file .so)\n");
            }
            statusView.setText(sb.toString());
            statCppVal.setText(cppCount + " file");
            statSoVal.setText(totalSo + " .so");
        };

        // Listeners
        cardGenerate.setOnClickListener(v -> {
            try {
                if (!cppDir.exists()) cppDir.mkdirs();
                for (String abi : ABIS) {
                    File abiDir = new File(nativeLibsDir, abi);
                    if (!abiDir.exists()) abiDir.mkdirs();
                }
                writeText(new File(cppDir, "CMakeLists.txt"), CMAKE_TEMPLATE);
                writeText(new File(cppDir, "native-lib.cpp"), CPP_TEMPLATE);
                writeText(workflowFile, WORKFLOW_TEMPLATE);
                refreshStatus.run();
                Toast.makeText(activity, "Template NDK dibuat di files/cpp/", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(activity, "Gagal: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });

        cardCopyYaml.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("ndk-build.yml", WORKFLOW_TEMPLATE));
                Toast.makeText(activity, "ndk-build.yml disalin ke clipboard", Toast.LENGTH_SHORT).show();
            }
        });

        rowEditor.setOnClickListener(v -> KhStudioCppEditorActivity.start(activity, id, "native-lib.cpp"));
        rowRefresh.setOnClickListener(v -> refreshStatus.run());
        rowCloud.setOnClickListener(v -> KhStudioNdkCloudBuilder.startBuild(activity, id, refreshStatus));

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        refreshStatus.run();
        dialog.setContentView(root);
        applyFullScreen(dialog, activity);
        dialog.show();
    }

    private static LinearLayout makeStatCard(Activity a, String label, TextView valueOut, String initialVal) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(a),
                KhStudioTheme.border(a),
                dp(a, 1),
                dp(a, 11)));
        card.setPadding(dp(a, 12), dp(a, 9), dp(a, 12), dp(a, 9));

        TextView lbl = new TextView(a);
        lbl.setText(label);
        lbl.setTextColor(KhStudioTheme.textMuted(a));
        lbl.setTextSize(9.5f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(lbl);

        valueOut.setText(initialVal);
        valueOut.setTextColor(KhStudioTheme.textPrimary(a));
        valueOut.setTextSize(13.5f);
        valueOut.setTypeface(Typeface.DEFAULT_BOLD);
        valueOut.setSingleLine(true);
        valueOut.setPadding(0, dp(a, 2), 0, 0);
        card.addView(valueOut);
        return card;
    }

    private static LinearLayout makeActionCard(
            Activity a, String titleText, String subText,
            int bg, int stroke, int accentText) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setFocusable(true);
        card.setBackground(KhStudioTheme.rippleRect(a, bg, stroke, dp(a, 1), dp(a, 12)));
        card.setPadding(dp(a, 12), dp(a, 11), dp(a, 12), dp(a, 11));

        TextView title = new TextView(a);
        title.setText(titleText);
        title.setTextColor(accentText);
        title.setTextSize(13f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        TextView sub = new TextView(a);
        sub.setText(subText);
        sub.setTextColor(KhStudioTheme.textSecondary(a));
        sub.setTextSize(11f);
        sub.setSingleLine(true);
        sub.setPadding(0, dp(a, 3), 0, 0);
        card.addView(sub);
        return card;
    }

    private static LinearLayout makeActionRow(
            Activity a, String titleText, String subText,
            int bg, int stroke, int titleColor) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(KhStudioTheme.rippleRect(a, bg, stroke, dp(a, 1), dp(a, 12)));
        row.setPadding(dp(a, 14), dp(a, 11), dp(a, 14), dp(a, 11));

        TextView t = new TextView(a);
        t.setText(titleText);
        t.setTextColor(titleColor);
        t.setTextSize(13.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(t);

        TextView s = new TextView(a);
        s.setText(subText);
        s.setTextColor(KhStudioTheme.textSecondary(a));
        s.setTextSize(11.5f);
        s.setPadding(0, dp(a, 2), 0, 0);
        row.addView(s);
        return row;
    }

    private static TextView makeSectionLabel(Activity a, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(KhStudioTheme.textMuted(a));
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.06f);
        return tv;
    }

    private static LinearLayout.LayoutParams sectionLp(Activity a, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(a, topDp);
        lp.bottomMargin = dp(a, bottomDp);
        return lp;
    }

    private static LinearLayout.LayoutParams weightedLp(Activity a, int endMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (endMarginDp > 0) lp.setMarginEnd(dp(a, endMarginDp));
        return lp;
    }

    private static void applyFullScreen(Dialog dialog, Activity activity) {
        Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(KhStudioTheme.bg(activity)));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        KhStudioTheme.applySystemBars(w, activity);
    }

    private static int countFiles(File dir) {
        if (dir == null || !dir.isDirectory()) return 0;
        File[] files = dir.listFiles(File::isFile);
        return files == null ? 0 : files.length;
    }

    private static void writeText(File file, String content) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static int dp(Activity a, int v) {
        return KhStudioTheme.dp(a, v);
    }

    private static final String CMAKE_TEMPLATE =
            "cmake_minimum_required(VERSION 3.22.1)\n"
                    + "project(\"khnative\")\n\n"
                    + "add_library(khnative SHARED\n"
                    + "    native-lib.cpp\n"
                    + ")\n\n"
                    + "find_library(log-lib log)\n"
                    + "target_link_libraries(khnative ${log-lib})\n";

    private static final String CPP_TEMPLATE =
            "#include <jni.h>\n"
                    + "#include <string>\n\n"
                    + "extern \"C\" JNIEXPORT jstring JNICALL\n"
                    + "Java_com_khstudio_app_MainActivity_stringFromJNI(JNIEnv* env, jobject /* this */) {\n"
                    + "    std::string msg = \"Hello from KHStudio Native C++\";\n"
                    + "    return env->NewStringUTF(msg.c_str());\n"
                    + "}\n";

    private static final String WORKFLOW_TEMPLATE =
            "name: NDK Build (.so)\n\n"
                    + "on:\n"
                    + "  workflow_dispatch:\n"
                    + "  push:\n"
                    + "    paths:\n"
                    + "      - 'cpp/**'\n\n"
                    + "jobs:\n"
                    + "  build-so:\n"
                    + "    runs-on: ubuntu-latest\n"
                    + "    strategy:\n"
                    + "      matrix:\n"
                    + "        abi: [arm64-v8a, armeabi-v7a]\n"
                    + "    steps:\n"
                    + "      - uses: actions/checkout@v4\n"
                    + "      - name: Configure & Build\n"
                    + "        run: |\n"
                    + "          NDK=\"${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME}}\"\n"
                    + "          cmake -S cpp -B build-${{ matrix.abi }} \\\n"
                    + "            -G Ninja \\\n"
                    + "            -DCMAKE_TOOLCHAIN_FILE=\"$NDK/build/cmake/android.toolchain.cmake\" \\\n"
                    + "            -DANDROID_ABI=${{ matrix.abi }} \\\n"
                    + "            -DANDROID_PLATFORM=android-24 \\\n"
                    + "            -DCMAKE_BUILD_TYPE=Release\n"
                    + "          cmake --build build-${{ matrix.abi }}\n"
                    + "      - name: Upload .so artifact\n"
                    + "        uses: actions/upload-artifact@v4\n"
                    + "        with:\n"
                    + "          name: native-libs-${{ matrix.abi }}\n"
                    + "          path: build-${{ matrix.abi }}/*.so\n";
}
