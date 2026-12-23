package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class KhStudioQuickSwitcherDialog {

    public interface OnFileSelectedListener {
        void onFileSelected(File file);
    }

    public static void show(Activity activity, String projectId, OnFileSelectedListener listener) {
        if (activity == null || activity.isFinishing()) {
            return;
        }

        List<File> allFiles = new ArrayList<>();
        for (String recentPath : KhStudioRecentFilesManager.getRecent(activity, projectId)) {
            File f = new File(recentPath);
            if (f.exists() && f.isFile() && !allFiles.contains(f)) {
                allFiles.add(f);
            }
        }

        if (!TextUtils.isEmpty(projectId)) {
            String[] roots = new String[] {
                "/sdcard/sketchware/data/" + projectId,
                "/storage/emulated/0/sketchware/data/" + projectId,
                "/sdcard/sketchware/mysc/" + projectId,
                "/storage/emulated/0/sketchware/mysc/" + projectId
            };
            for (String root : roots) {
                File dir = new File(root);
                if (dir.exists() && dir.isDirectory()) {
                    collectFiles(dir, allFiles, 0, 4);
                }
            }
        }

        Collections.sort(allFiles, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });

        List<String> displayItems = new ArrayList<>();
        for (File f : allFiles) {
            displayItems.add(f.getName() + "  •  " + f.getParent());
        }

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * activity.getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad, pad, pad / 2);

        EditText input = new EditText(activity);
        input.setHint("Cari file (.java, .xml, log)...");
        input.setSingleLine(true);
        container.addView(input);

        ListView listView = new ListView(activity);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                activity,
                android.R.layout.simple_list_item_1,
                new ArrayList<>(displayItems)
        );
        listView.setAdapter(adapter);
        container.addView(listView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (int) (320 * activity.getResources().getDisplayMetrics().density)
        ));

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("KHStudio Quick Switch")
                .setView(container)
                .setNegativeButton("Tutup", null)
                .create();

        List<File> filteredFiles = new ArrayList<>(allFiles);

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s == null ? "" : s.toString().trim().toLowerCase();
                filteredFiles.clear();
                adapter.clear();
                for (File f : allFiles) {
                    String label = f.getName() + "  •  " + f.getParent();
                    if (TextUtils.isEmpty(q) || label.toLowerCase().contains(q)) {
                        filteredFiles.add(f);
                        adapter.add(label);
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= filteredFiles.size()) {
                return;
            }
            File chosen = filteredFiles.get(position);
            KhStudioRecentFilesManager.record(activity, projectId, chosen.getAbsolutePath());
            dialog.dismiss();
            if (listener != null) {
                listener.onFileSelected(chosen);
            } else {
                ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("KHStudio File Path", chosen.getAbsolutePath()));
                }
                Toast.makeText(activity, "Path disalin: " + chosen.getName(), Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }

    private static void collectFiles(File dir, List<File> out, int depth, int maxDepth) {
        if (dir == null || depth > maxDepth || out.size() >= 250) {
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (out.size() >= 250) {
                break;
            }
            if (child.isDirectory()) {
                collectFiles(child, out, depth + 1, maxDepth);
            } else if (child.isFile() && !out.contains(child)) {
                out.add(child);
            }
        }
    }
}
