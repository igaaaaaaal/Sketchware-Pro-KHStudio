package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class KhStudioNdkDialog {

    private static final String[] ABIS = {"arm64-v8a", "armeabi-v7a"};

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + id + "/files");
        File cppDir = new File(filesDir, "cpp");
        File nativeLibsDir = new File(filesDir, "native_libs");
        File workflowFile = new File(cppDir, "ndk-build.yml");

        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));

        // Toolbar
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.parseColor("#181D27"));
        toolbar.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 12), dp(activity, 10));

        TextView btnBack = new TextView(activity);
        btnBack.setText("←");
        btnBack.setTextColor(Color.parseColor("#E2E8F0"));
        btnBack.setTextSize(20f);
        btnBack.setPadding(dp(activity, 8), dp(activity, 4), dp(activity, 12), dp(activity, 4));
        btnBack.setOnClickListener(v -> dialog.dismiss());
        toolbar.addView(btnBack);

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        title.setText("KHStudio C/C++ NDK");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Project ID: " + id + "  •  CMake • GitHub Actions CI");
        subtitle.setTextColor(Color.parseColor("#94A3B8"));
        subtitle.setTextSize(10.5f);
        titleBox.addView(title);
        titleBox.addView(subtitle);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(toolbar);
        root.addView(divider(activity, "#2E394D"));

        // Actions
        LinearLayout actionCard = new LinearLayout(activity);
        actionCard.setOrientation(LinearLayout.HORIZONTAL);
        actionCard.setBackgroundColor(Color.parseColor("#12161F"));
        actionCard.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));

        Button btnGenerate = makeBtn(activity, "Generate NDK", "#2563EB", "#FFFFFF", "#2563EB");
        Button btnCopyYaml = makeBtn(activity, "Copy Workflow", "#232C3D", "#93C5FD", "#334155");

        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(0, dp(activity, 36), 1f);
        lpA.setMarginEnd(dp(activity, 8));
        LinearLayout.LayoutParams lpB = new LinearLayout.LayoutParams(0, dp(activity, 36), 1f);
        actionCard.addView(btnGenerate, lpA);
        actionCard.addView(btnCopyYaml, lpB);
        root.addView(actionCard);
        root.addView(divider(activity, "#2E394D"));

        // Body
        ScrollView scroll = new ScrollView(activity);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(activity, 14), dp(activity, 14), dp(activity, 14), dp(activity, 18));

        TextView statusView = new TextView(activity);
        statusView.setTextColor(Color.parseColor("#E2E8F0"));
        statusView.setTextSize(12f);
        statusView.setTypeface(Typeface.MONOSPACE);
        statusView.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12));
        statusView.setBackground(roundRect(Color.parseColor("#12161F"), Color.parseColor("#2E394D"), dp(activity, 1), dp(activity, 10)));
        body.addView(statusView);

        TextView guideView = new TextView(activity);
        guideView.setTextColor(Color.parseColor("#94A3B8"));
        guideView.setTextSize(11.5f);
        guideView.setPadding(dp(activity, 4), dp(activity, 14), dp(activity, 4), dp(activity, 6));
        guideView.setText(
                "Cara pakai:\n"
                        + "1. Tap 'Generate NDK' untuk membuat CMakeLists.txt, native-lib.cpp, dan ndk-build.yml.\n"
                        + "2. Push folder cpp/ dan .github/workflows/ndk-build.yml ke repo GitHub kamu.\n"
                        + "3. Download artifact libkhnative.so dari GitHub Actions.\n"
                        + "4. Masukkan ke Library Manager -> Native Library Manager sesuai ABI (arm64-v8a / armeabi-v7a)."
        );
        body.addView(guideView);

        Button btnOpenEditor = makeBtn(activity, "Open C/C++ Studio Editor", "#1E3A5F", "#93C5FD", "#2563EB");
        LinearLayout.LayoutParams lpEd = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
        lpEd.topMargin = dp(activity, 10);
        body.addView(btnOpenEditor, lpEd);
        btnOpenEditor.setOnClickListener(v -> KhStudioCppEditorActivity.start(activity, id, "native-lib.cpp"));

        Button btnCloudBuild = makeBtn(activity, "Build .so (Cloud)", "#065F46", "#A7F3D0", "#10B981");
        LinearLayout.LayoutParams lpCloud = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
        lpCloud.topMargin = dp(activity, 8);
        body.addView(btnCloudBuild, lpCloud);

        Button btnRefresh = makeBtn(activity, "Refresh Status (.cpp / .so)", "#181D27", "#CBD5E1", "#2E394D");
        LinearLayout.LayoutParams lpRef = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 38));
        lpRef.topMargin = dp(activity, 10);
        body.addView(btnRefresh, lpRef);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Runnable refreshStatus = () -> {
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
        };

        btnGenerate.setOnClickListener(v -> {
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

        btnCopyYaml.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("ndk-build.yml", WORKFLOW_TEMPLATE));
                Toast.makeText(activity, "ndk-build.yml disalin ke clipboard", Toast.LENGTH_SHORT).show();
            }
        });

        btnRefresh.setOnClickListener(v -> refreshStatus.run());
        btnCloudBuild.setOnClickListener(v -> KhStudioNdkCloudBuilder.startBuild(activity, id, refreshStatus));

        refreshStatus.run();
        dialog.setContentView(root);
        dialog.show();
    }

    private static void writeText(File file, String content) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    private static View divider(Activity a, String colorHex) {
        View v = new View(a);
        v.setBackgroundColor(Color.parseColor(colorHex));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 1))));
        return v;
    }

    private static GradientDrawable roundRect(int fill, int stroke, int strokeW, int radius) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setStroke(strokeW, stroke);
        gd.setCornerRadius(radius);
        return gd;
    }

    private static Button makeBtn(Activity a, String text, String bg, String fg, String stroke) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(11.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.parseColor(fg));
        b.setBackground(roundRect(Color.parseColor(bg), Color.parseColor(stroke), dp(a, 1), dp(a, 8)));
        b.setPadding(dp(a, 8), 0, dp(a, 8), 0);
        return b;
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
