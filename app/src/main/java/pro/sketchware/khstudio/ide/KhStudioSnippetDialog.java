package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Map;

public class KhStudioSnippetDialog {

    public interface OnSnippetSelectedListener {
        void onSnippetSelected(String code);
    }

    private static final Map<String, String> SNIPPETS = new LinkedHashMap<>();

    static {
        SNIPPETS.put("Toast (Short)", "Toast.makeText(context, \"Pesan\", Toast.LENGTH_SHORT).show();");
        SNIPPETS.put("Intent Activity",
                "Intent intent = new Intent(context, TargetActivity.class);\n"
                + "intent.putExtra(\"key\", \"value\");\n"
                + "startActivity(intent);");
        SNIPPETS.put("Run on UI Thread",
                "runOnUiThread(() -> {\n"
                + "    // update UI\n"
                + "});");
        SNIPPETS.put("Background Thread",
                "new Thread(() -> {\n"
                + "    // background work\n"
                + "}).start();");
        SNIPPETS.put("Check Null / Empty",
                "if (text == null || text.trim().isEmpty()) {\n"
                + "    return;\n"
                + "}");
        SNIPPETS.put("Runtime Permission (Android 13+)",
                "if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {\n"
                + "    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);\n"
                + "}");
    }

    public static void show(Activity activity, OnSnippetSelectedListener listener) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        String[] titles = SNIPPETS.keySet().toArray(new String[0]);
        ListView listView = new ListView(activity);
        listView.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1, titles));

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("KHStudio Snippets")
                .setView(listView)
                .setNegativeButton("Tutup", null)
                .create();

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= titles.length) {
                return;
            }
            String snippet = SNIPPETS.get(titles[position]);
            dialog.dismiss();
            if (listener != null) {
                listener.onSnippetSelected(snippet);
            } else {
                ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("KHStudio Snippet", snippet));
                }
                Toast.makeText(activity, "Snippet disalin", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }
}
