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

import org.xml.sax.InputSource;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import javax.xml.parsers.DocumentBuilderFactory;

public class KhStudioManifestEditorDialog {

    public static void show(Activity activity, String scId) {
        if (activity == null || activity.isFinishing()) return;

        File manifestFile = resolveManifestFile(scId);
        String initialContent = readFile(manifestFile);
        if (TextUtils.isEmpty(initialContent)) {
            initialContent = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n\n"
                    + "    <uses-permission android:name=\"android.permission.INTERNET\" />\n\n"
                    + "</manifest>\n";
        }

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#12161F"));
        int pad = dp(activity, 14);
        root.setPadding(pad, pad, pad, pad);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText(manifestFile.getAbsolutePath());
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

        addChip(activity, chips, "+ Overlay", editor,
                "    <uses-permission android:name=\"android.permission.SYSTEM_ALERT_WINDOW\" />\n");
        addChip(activity, chips, "+ Foreground", editor,
                "    <uses-permission android:name=\"android.permission.FOREGROUND_SERVICE\" />\n");
        addChip(activity, chips, "+ Service", editor,
                "        <service\n            android:name=\".MyService\"\n            android:exported=\"false\" />\n");
        addChip(activity, chips, "+ Queries", editor,
                "    <queries>\n        <intent>\n            <action android:name=\"android.intent.action.MAIN\" />\n        </intent>\n    </queries>\n");

        hsv.addView(chips);
        root.addView(hsv);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("AndroidManifest.xml (Direct)")
                .setView(root)
                .setNegativeButton("Tutup", null)
                .setNeutralButton("Validate", null)
                .setPositiveButton("Save", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnValidate = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            btnValidate.setOnClickListener(v -> {
                String err = validateXml(editor.getText().toString());
                if (err == null) {
                    Toast.makeText(activity, "XML valid!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(activity, "XML error: " + err, Toast.LENGTH_LONG).show();
                }
            });

            btnSave.setOnClickListener(v -> {
                String xml = editor.getText().toString();
                String err = validateXml(xml);
                if (err != null) {
                    Toast.makeText(activity, "Batal simpan — XML error: " + err, Toast.LENGTH_LONG).show();
                    return;
                }
                if (writeFile(manifestFile, xml)) {
                    Toast.makeText(activity, "Tersimpan ke " + manifestFile.getName(), Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                } else {
                    Toast.makeText(activity, "Gagal menyimpan file", Toast.LENGTH_SHORT).show();
                }
            });
        });

        dialog.show();
    }

    private static File resolveManifestFile(String scId) {
        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        File base = new File(Environment.getExternalStorageDirectory(), ".sketchware/mysc/" + id + "/app/src/main/AndroidManifest.xml");
        if (base.exists()) return base;
        return new File(Environment.getExternalStorageDirectory(), ".sketchware/data/" + id + "/AndroidManifest_khstudio.xml");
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

    private static String validateXml(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            return null;
        } catch (Exception e) {
            return e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        }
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
