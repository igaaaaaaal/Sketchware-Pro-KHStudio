package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class KhStudioSnippetDialog {

    public interface OnSnippetSelectedListener {
        void onSnippetSelected(String code);
    }

    private static class SnippetItem {
        final String title;
        final String desc;
        final String code;

        SnippetItem(String title, String desc, String code) {
            this.title = title;
            this.desc = desc;
            this.code = code;
        }
    }

    private static final List<SnippetItem> SNIPPETS = new ArrayList<>();

    static {
        SNIPPETS.add(new SnippetItem(
                "Toast (Short)",
                "Tampilkan pesan singkat di layar",
                "Toast.makeText(context, \"Pesan\", Toast.LENGTH_SHORT).show();"));
        SNIPPETS.add(new SnippetItem(
                "Intent Activity",
                "Pindah halaman sambil kirim data extra",
                "Intent intent = new Intent(context, TargetActivity.class);\n"
                        + "intent.putExtra(\"key\", \"value\");\n"
                        + "startActivity(intent);"));
        SNIPPETS.add(new SnippetItem(
                "Run on UI Thread",
                "Update tampilan UI dari background thread",
                "runOnUiThread(() -> {\n"
                        + "    // update UI\n"
                        + "});"));
        SNIPPETS.add(new SnippetItem(
                "Background Thread",
                "Jalankan proses berat di luar main thread",
                "new Thread(() -> {\n"
                        + "    // background work\n"
                        + "}).start();"));
        SNIPPETS.add(new SnippetItem(
                "Check Null / Empty",
                "Validasi string sebelum diproses",
                "if (text == null || text.trim().isEmpty()) {\n"
                        + "    return;\n"
                        + "}"));
        SNIPPETS.add(new SnippetItem(
                "Runtime Permission (Android 13+)",
                "Minta izin notifikasi di Android 13 ke atas",
                "if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {\n"
                        + "    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);\n"
                        + "}"));
        SNIPPETS.add(new SnippetItem(
                "SharedPreferences",
                "Simpan dan baca data sederhana lokal",
                "SharedPreferences sp = getSharedPreferences(\"prefs\", MODE_PRIVATE);\n"
                        + "sp.edit().putString(\"key\", \"value\").apply();\n"
                        + "String val = sp.getString(\"key\", \"\");"));
        SNIPPETS.add(new SnippetItem(
                "Click Listener",
                "Pasang aksi klik ke View/Button",
                "view.setOnClickListener(v -> {\n"
                        + "    // action\n"
                        + "});"));
    }

    public static void show(Activity activity, OnSnippetSelectedListener listener) {
        if (activity == null || activity.isFinishing()) {
            return;
        }

        float d = activity.getResources().getDisplayMetrics().density;
        int pad = (int) (16 * d);
        int sm = (int) (8 * d);
        int xs = (int) (4 * d);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(roundRect(0xFF0F141D, 16 * d, 0xFF232C3D, 1 * d));
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(activity);
        title.setText("KHStudio Snippets");
        title.setTextColor(0xFFF3F6FA);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Tap kartu untuk menyisipkan atau menyalin kode");
        subtitle.setTextColor(0xFF8FA0B5);
        subtitle.setTextSize(12f);
        subtitle.setPadding(0, xs, 0, sm);
        root.addView(subtitle);

        EditText etSearch = new EditText(activity);
        etSearch.setHint("Cari snippet...");
        etSearch.setTextColor(0xFFE6EDF7);
        etSearch.setHintTextColor(0xFF6C7C93);
        etSearch.setTextSize(13.5f);
        etSearch.setSingleLine(true);
        etSearch.setBackground(roundRect(0xFF18202C, 12 * d, 0xFF2A3548, 1 * d));
        etSearch.setPadding(sm + xs, sm, sm + xs, sm);
        root.addView(etSearch);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(0, sm, 0, 0);
        scroll.addView(listContainer);

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (320 * d));
        scrollLp.topMargin = xs;
        root.addView(scroll, scrollLp);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(root)
                .setNegativeButton("Close", null)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        Runnable[] renderRef = new Runnable[1];
        renderRef[0] = () -> {
            String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
            listContainer.removeAllViews();
            int shown = 0;

            for (SnippetItem item : SNIPPETS) {
                if (!q.isEmpty()
                        && !item.title.toLowerCase(Locale.ROOT).contains(q)
                        && !item.desc.toLowerCase(Locale.ROOT).contains(q)
                        && !item.code.toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                shown++;

                LinearLayout card = new LinearLayout(activity);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(roundRect(0xFF171E2A, 12 * d, 0xFF253042, 1 * d));
                card.setPadding(sm + xs, sm + xs, sm + xs, sm + xs);

                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardLp.bottomMargin = sm;

                TextView tvTitle = new TextView(activity);
                tvTitle.setText(item.title);
                tvTitle.setTextColor(0xFFF1F5F9);
                tvTitle.setTextSize(14f);
                tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                card.addView(tvTitle);

                TextView tvDesc = new TextView(activity);
                tvDesc.setText(item.desc);
                tvDesc.setTextColor(0xFF8FA0B5);
                tvDesc.setTextSize(11.5f);
                tvDesc.setPadding(0, (int) (2 * d), 0, xs);
                card.addView(tvDesc);

                TextView tvPreview = new TextView(activity);
                tvPreview.setText(item.code.replace("\n", " "));
                tvPreview.setTextColor(0xFF60A5FA);
                tvPreview.setTextSize(11f);
                tvPreview.setTypeface(Typeface.MONOSPACE);
                tvPreview.setMaxLines(1);
                tvPreview.setSingleLine(true);
                tvPreview.setBackground(roundRect(0xFF0D1219, 8 * d, 0xFF1E2633, 1 * d));
                tvPreview.setPadding(sm, xs, sm, xs);
                card.addView(tvPreview);

                card.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (listener != null) {
                        listener.onSnippetSelected(item.code);
                    } else {
                        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("KHStudio Snippet", item.code));
                        }
                        Toast.makeText(activity, "Snippet disalin", Toast.LENGTH_SHORT).show();
                    }
                });

                listContainer.addView(card, cardLp);
            }

            if (shown == 0) {
                TextView empty = new TextView(activity);
                empty.setText("Snippet tidak ditemukan.");
                empty.setTextColor(0xFF6C7C93);
                empty.setTextSize(13f);
                empty.setPadding(xs, pad, xs, pad);
                listContainer.addView(empty);
            }
        };

        renderRef[0].run();

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderRef[0].run();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        dialog.show();
    }

    private static GradientDrawable roundRect(int fillColor, float radiusPx, int strokeColor, float strokeWidthPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0) {
            gd.setStroke((int) strokeWidthPx, strokeColor);
        }
        return gd;
    }
}
