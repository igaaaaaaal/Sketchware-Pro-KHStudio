package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class KhStudioPythonDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;
        String id = TextUtils.isEmpty(scId) ? "000" : scId;

        File filesDir = new File(Environment.getExternalStorageDirectory(), ".khstudio/data/" + id + "/files");
        File pythonDir = new File(filesDir, "python");

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));
        root.setPadding(dp(activity, 18), dp(activity, 16), dp(activity, 18), dp(activity, 16));

        TextView title = new TextView(activity);
        title.setText("Python (Chaquopy)");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView statusView = new TextView(activity);
        statusView.setTextColor(Color.parseColor("#94A3B8"));
        statusView.setTextSize(12f);
        statusView.setPadding(0, dp(activity, 6), 0, dp(activity, 12));
        root.addView(statusView);

        Runnable refreshStatus = () -> {
            File[] files = pythonDir.exists() ? pythonDir.listFiles(File::isFile) : null;
            int count = files == null ? 0 : files.length;
            statusView.setText("Project " + id + "  •  " + count + " file di files/python/");
        };
        refreshStatus.run();

        Button btnGenerate = makeBtn(activity, "Generate Python Template", "#1E293B", "#E2E8F0", "#334155");
        Button btnEditor = makeBtn(activity, "Open Python Editor", "#1D4ED8", "#FFFFFF", "#3B82F6");
        Button btnCloud = makeBtn(activity, "Build APK (Cloud Gradle)", "#065F46", "#A7F3D0", "#10B981");

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
        lp.topMargin = dp(activity, 8);

        root.addView(btnGenerate, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40)));
        root.addView(btnEditor, lp);
        LinearLayout.LayoutParams lpCloud = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
        lpCloud.topMargin = dp(activity, 8);
        root.addView(btnCloud, lpCloud);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(root)
                .create();

        btnGenerate.setOnClickListener(v -> {
            if (!pythonDir.exists()) pythonDir.mkdirs();
            writeIfMissing(new File(pythonDir, "main.py"),
                    "def hello(name=\"KHStudio\"):\n"
                            + "    return f\"Hello from Python, {name}!\"\n"
                            + "\n"
                            + "def add(a, b):\n"
                            + "    return a + b\n");
            writeIfMissing(new File(pythonDir, "requirements.txt"),
                    "# Daftar package pip (1 per baris)\n# contoh:\n# requests\n");
            refreshStatus.run();
            Toast.makeText(activity, "Template Python siap di files/python/", Toast.LENGTH_SHORT).show();
        });

        btnEditor.setOnClickListener(v -> {
            dialog.dismiss();
            KhStudioPythonEditorActivity.start(activity, id, "main.py");
        });

        btnCloud.setOnClickListener(v ->
                Toast.makeText(activity, "Cloud Gradle + Chaquopy menyusul di Tahap 2!", Toast.LENGTH_SHORT).show());

        dialog.show();
    }

    private static void writeIfMissing(File f, String content) {
        if (f.exists()) return;
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static Button makeBtn(Activity a, String label, String bgHex, String textHex, String borderHex) {
        Button b = new Button(a);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13f);
        b.setTextColor(Color.parseColor(textHex));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setStroke(dp(a, 1), Color.parseColor(borderHex));
        bg.setCornerRadius(dp(a, 8));
        b.setBackground(bg);
        return b;
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }
}
