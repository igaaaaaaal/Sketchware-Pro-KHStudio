package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Environment;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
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

        LinearLayout outer = new LinearLayout(activity);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(activity, 18), dp(activity, 18), dp(activity, 18), dp(activity, 18));

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.surface(activity),
                KhStudioTheme.border(activity),
                dp(activity, 1),
                dp(activity, 16)));
        card.setPadding(dp(activity, 18), dp(activity, 18), dp(activity, 18), dp(activity, 16));

        // Header row
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(activity);
        title.setText("Python Runtime");
        title.setTextColor(KhStudioTheme.textPrimary(activity));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new TextView(activity);
        badge.setText("CHAQUOPY");
        badge.setTextColor(KhStudioTheme.greenText(activity));
        badge.setTextSize(10f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setPadding(dp(activity, 8), dp(activity, 4), dp(activity, 8), dp(activity, 4));
        badge.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.greenBg(activity),
                KhStudioTheme.greenBorder(activity),
                dp(activity, 1),
                dp(activity, 10)));
        header.addView(badge);
        card.addView(header);

        TextView statusView = new TextView(activity);
        statusView.setTextColor(KhStudioTheme.textSecondary(activity));
        statusView.setTextSize(12f);
        statusView.setPadding(0, dp(activity, 6), 0, dp(activity, 14));
        card.addView(statusView);

        Runnable refreshStatus = () -> {
            File[] files = pythonDir.exists() ? pythonDir.listFiles(File::isFile) : null;
            int count = files == null ? 0 : files.length;
            statusView.setText("Project #" + id + "  •  " + count + " file di files/python/");
        };
        refreshStatus.run();

        LinearLayout btnGenerate = makeActionRow(
                activity, "Generate Python Template", "Buat main.py & requirements.txt awal",
                KhStudioTheme.surfaceAlt(activity), KhStudioTheme.border(activity), KhStudioTheme.textPrimary(activity));
        LinearLayout btnEditor = makeActionRow(
                activity, "Open Python Editor", "Edit script .py & pip dependencies",
                KhStudioTheme.blueBg(activity), KhStudioTheme.blueBorder(activity), KhStudioTheme.blueText(activity));
        LinearLayout btnCloud = makeActionRow(
                activity, "Build APK (Cloud Gradle)", "Compile Python + NDK via GitHub Actions",
                KhStudioTheme.greenBg(activity), KhStudioTheme.greenBorder(activity), KhStudioTheme.greenText(activity));

        card.addView(btnGenerate);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = dp(activity, 8);
        card.addView(btnEditor, lp2);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp3.topMargin = dp(activity, 8);
        card.addView(btnCloud, lp3);

        TextView btnClose = new TextView(activity);
        btnClose.setText("Tutup");
        btnClose.setTextColor(KhStudioTheme.textSecondary(activity));
        btnClose.setTextSize(13f);
        btnClose.setTypeface(Typeface.DEFAULT_BOLD);
        btnClose.setGravity(Gravity.CENTER);
        btnClose.setPadding(0, dp(activity, 10), 0, dp(activity, 10));
        btnClose.setBackground(KhStudioTheme.rippleRect(activity, Color.TRANSPARENT, 0, 0, dp(activity, 10)));
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        closeLp.topMargin = dp(activity, 10);
        card.addView(btnClose, closeLp);

        outer.addView(card);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(outer)
                .create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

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

        btnCloud.setOnClickListener(v -> {
            dialog.dismiss();
            KhStudioCloudGradleBuilder.showDialog(activity, id);
        });

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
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

    private static void writeIfMissing(File f, String content) {
        if (f.exists()) return;
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static int dp(Activity a, int v) {
        return KhStudioTheme.dp(a, v);
    }
}
