package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Environment;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class KhStudioGradleEditorDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        File gradleFile = resolveGradleFile(scId);
        String initialContent = readFile(gradleFile);
        if (TextUtils.isEmpty(initialContent)) {
            initialContent = "repositories {\n"
                    + "    mavenCentral()\n"
                    + "    maven { url 'https://jitpack.io' }\n"
                    + "}\n\n"
                    + "dependencies {\n"
                    + "    implementation 'com.google.code.gson:gson:2.10.1'\n"
                    + "}\n";
        }

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#12161F"));
        int pad = dp(activity, 14);
        root.setPadding(pad, pad, pad, pad);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText(gradleFile.getAbsolutePath());
        pathLabel.setTextColor(Color.parseColor("#94A3B8"));
        pathLabel.setTextSize(11f);
        pathLabel.setPadding(0, 0, 0, dp(activity, 8));
        root.addView(pathLabel);

        EditText editor = new EditText(activity);
        editor.setText(initialContent);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(12f);
        editor.setTextColor(Color.parseColor("#F3F6FA"));
        editor.setBackgroundColor(Color.parseColor("#0D1117"));
        editor.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        editor.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 10), dp(activity, 10));
        editor.setHorizontallyScrolling(true);
        LinearLayout.LayoutParams editorLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 320));
        root.addView(editor, editorLp);

        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(activity);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(activity, 10), 0, 0);

        addChip(activity, chips, "+ JitPack", editor,
                "    maven { url 'https://jitpack.io' }\n");
        addChip(activity, chips, "+ OkHttp", editor,
                "    implementation 'com.squareup.okhttp3:okhttp:4.12.0'\n");
        addChip(activity, chips, "+ Gson", editor,
                "    implementation 'com.google.code.gson:gson:2.10.1'\n");
        addChip(activity, chips, "+ Glide", editor,
                "    implementation 'com.github.bumptech.glide:glide:4.16.0'\n");
        addChip(activity, chips, "+ RootEncoder", editor,
                "    implementation 'com.github.pedroSG94.RootEncoder:library:2.8.2'\n");

        hsv.addView(chips);
        root.addView(hsv);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Dependencies (build.gradle)")
                .setView(root)
                .setNegativeButton("Tutup", null)
                .setNeutralButton("Check", null)
                .setPositiveButton("Save", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnCheck = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            btnCheck.setOnClickListener(v -> {
                int count = countDependencies(editor.getText().toString());
                Toast.makeText(activity, count + " dependency terdeteksi", Toast.LENGTH_SHORT).show();
            });

            btnSave.setOnClickListener(v -> {
                String content = editor.getText().toString();
                if (writeFile(gradleFile, content)) {
                    Toast.makeText(activity, "Tersimpan ke " + gradleFile.getName(), Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                } else {
                    Toast.makeText(activity, "Gagal menyimpan file", Toast.LENGTH_SHORT).show();
                }
            });
        });

        dialog.show();
    }

    private static int countDependencies(String text) {
        if (TextUtils.isEmpty(text)) return 0;
        int count = 0;
        String[] lines = text.split("\n");
        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("implementation ") || t.startsWith("api ") || t.startsWith("compileOnly ")) {
                count++;
            }
        }
        return count;
    }

    private static File resolveGradleFile(String scId) {
        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        File base = new File(Environment.getExternalStorageDirectory(), ".sketchware/mysc/" + id + "/app/build.gradle");
        if (base.exists()) return base;
        return new File(Environment.getExternalStorageDirectory(), ".sketchware/data/" + id + "/dependencies_khstudio.gradle");
    }

    private static void addChip(Activity activity, LinearLayout parent, String label, EditText target, String snippet) {
        Button b = new Button(activity);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(11f);
        b.setTextColor(Color.parseColor("#F3F6FA"));
        b.setBackgroundColor(Color.parseColor("#232C3D"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 34));
        lp.setMarginEnd(dp(activity, 6));
        b.setOnClickListener(v -> {
            int pos = Math.max(target.getSelectionStart(), 0);
            target.getText().insert(pos, snippet);
        });
        parent.addView(b, lp);
    }

    private static String readFile(File file) {
        if (file == null || !file.exists()) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }
        } catch (Exception ignored) {
        }
        return sb.toString();
    }

    private static boolean writeFile(File file, String content) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (FileOutputStream fos = new FileOutputStream(file, false)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
