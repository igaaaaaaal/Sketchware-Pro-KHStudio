package pro.sketchware.khstudio.ide;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
                    + "    <!-- Tag di sini otomatis di-merge ke AndroidManifest.xml saat build -->\n"
                    + "    <uses-permission android:name=\"android.permission.INTERNET\" />\n\n"
                    + "    <application>\n\n"
                    + "    </application>\n\n"
                    + "</manifest>\n";
        }

        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));

        // Top IDE Toolbar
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
        title.setText("AndroidManifest.xml");
        title.setTextColor(Color.parseColor("#F3F6FA"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText(manifestFile.getAbsolutePath());
        pathLabel.setTextColor(Color.parseColor("#94A3B8"));
        pathLabel.setTextSize(10.5f);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);

        titleBox.addView(title);
        titleBox.addView(pathLabel);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnValidate = makeToolbarBtn(activity, "Validate", "#232C3D", "#60A5FA", "#334155");
        LinearLayout.LayoutParams valLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32));
        valLp.setMarginEnd(dp(activity, 6));
        toolbar.addView(btnValidate, valLp);

        Button btnSave = makeToolbarBtn(activity, "Save", "#2563EB", "#FFFFFF", "#2563EB");
        toolbar.addView(btnSave, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32)));

        root.addView(toolbar);
        root.addView(divider(activity, "#2E394D"));

        // Full-height Editor with Line Number Gutter
        ScrollView vScroll = new ScrollView(activity);
        vScroll.setFillViewport(true);
        vScroll.setBackgroundColor(Color.parseColor("#0D1117"));

        LinearLayout codeRow = new LinearLayout(activity);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView lineNumbers = new TextView(activity);
        lineNumbers.setTypeface(Typeface.MONOSPACE);
        lineNumbers.setTextSize(12f);
        lineNumbers.setTextColor(Color.parseColor("#4B5563"));
        lineNumbers.setBackgroundColor(Color.parseColor("#10151D"));
        lineNumbers.setGravity(Gravity.END | Gravity.TOP);
        lineNumbers.setPadding(dp(activity, 10), dp(activity, 12), dp(activity, 8), dp(activity, 24));
        lineNumbers.setMinWidth(dp(activity, 40));

        View gutterLine = new View(activity);
        gutterLine.setBackgroundColor(Color.parseColor("#1F2937"));

        HorizontalScrollView hScroll = new HorizontalScrollView(activity);
        hScroll.setFillViewport(true);

        EditText editor = new EditText(activity);
        editor.setText(initialContent);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(12f);
        editor.setTextColor(Color.parseColor("#E6EDF3"));
        editor.setBackgroundColor(Color.TRANSPARENT);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setPadding(dp(activity, 10), dp(activity, 12), dp(activity, 16), dp(activity, 24));
        editor.setHorizontallyScrolling(true);
        editor.setLineSpacing(dp(activity, 3), 1f);
        lineNumbers.setLineSpacing(dp(activity, 3), 1f);

        hScroll.addView(editor, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        codeRow.addView(lineNumbers, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        codeRow.addView(gutterLine, new LinearLayout.LayoutParams(dp(activity, 1), ViewGroup.LayoutParams.MATCH_PARENT));
        codeRow.addView(hScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        vScroll.addView(codeRow);
        root.addView(vScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Quick-Insert Bar
        root.addView(divider(activity, "#2E394D"));
        HorizontalScrollView chipScroll = new HorizontalScrollView(activity);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setBackgroundColor(Color.parseColor("#181D27"));

        LinearLayout chips = new LinearLayout(activity);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8));

        addChip(activity, chips, "+ Overlay", editor, "    <uses-permission android:name=\"android.permission.SYSTEM_ALERT_WINDOW\" />\n");
        addChip(activity, chips, "+ Foreground", editor, "    <uses-permission android:name=\"android.permission.FOREGROUND_SERVICE\" />\n");
        addChip(activity, chips, "+ Service", editor, "        <service\n            android:name=\".MyService\"\n            android:exported=\"false\" />\n");
        addChip(activity, chips, "+ Receiver", editor, "        <receiver\n            android:name=\".MyReceiver\"\n            android:exported=\"false\" />\n");
        addChip(activity, chips, "+ Queries", editor, "    <queries>\n        <intent>\n            <action android:name=\"android.intent.action.MAIN\" />\n        </intent>\n    </queries>\n");

        chipScroll.addView(chips);
        root.addView(chipScroll);

        // Status Bar
        TextView statusBar = new TextView(activity);
        statusBar.setBackgroundColor(Color.parseColor("#12161F"));
        statusBar.setTextColor(Color.parseColor("#64748B"));
        statusBar.setTextSize(10.5f);
        statusBar.setPadding(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 5));
        root.addView(statusBar);

        Runnable syncLines = () -> {
            String txt = editor.getText() != null ? editor.getText().toString() : "";
            int count = countLines(txt);
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i <= count; i++) {
                sb.append(i);
                if (i < count) sb.append('\n');
            }
            lineNumbers.setText(sb.toString());
            statusBar.setText("XML  •  UTF-8  •  " + count + " lines");
        };
        Handler hlHandler = new Handler(Looper.getMainLooper());
        Runnable hlRunnable = () -> KhStudioSyntaxHighlighter.highlightXml(editor.getText());
        syncLines.run();
        hlRunnable.run();

        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                syncLines.run();
                hlHandler.removeCallbacks(hlRunnable);
                hlHandler.postDelayed(hlRunnable, 180);
            }
        });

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
                Toast.makeText(activity, "Tersimpan (otomatis di-merge saat build)", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            } else {
                Toast.makeText(activity, "Gagal menyimpan file", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.setContentView(root);
        applyFullScreen(dialog);
        dialog.show();
    }

    private static int countLines(String s) {
        if (TextUtils.isEmpty(s)) return 1;
        int n = 1;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '\n') n++;
        }
        return n;
    }

    private static File resolveManifestFile(String scId) {
        String id = TextUtils.isEmpty(scId) ? "000" : scId;
        return new File(Environment.getExternalStorageDirectory(),
                ".khstudio/data/" + id + "/AndroidManifest_khstudio.xml");
    }

    public static String mergeOverlay(String scId, String baseXml) {
        if (TextUtils.isEmpty(baseXml) || TextUtils.isEmpty(scId)) return baseXml;
        File overlayFile = resolveManifestFile(scId);
        if (!overlayFile.isFile()) return baseXml;
        String overlayXml = readFile(overlayFile);
        if (TextUtils.isEmpty(overlayXml.trim())) return baseXml;

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            org.w3c.dom.Document doc = factory.newDocumentBuilder()
                    .parse(new InputSource(new StringReader(overlayXml)));
            org.w3c.dom.Element root = doc.getDocumentElement();
            if (root == null || !"manifest".equals(root.getTagName())) return baseXml;

            boolean baseHasAndroidNs = baseXml.contains("xmlns:android=");
            java.util.List<String> manifestEntries = new java.util.ArrayList<>();
            java.util.List<String> appEntries = new java.util.ArrayList<>();

            org.w3c.dom.NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                org.w3c.dom.Node node = children.item(i);
                if (node.getNodeType() != org.w3c.dom.Node.ELEMENT_NODE) continue;
                org.w3c.dom.Element el = (org.w3c.dom.Element) node;
                String tag = el.getTagName();

                if ("application".equals(tag)) {
                    org.w3c.dom.NodeList appKids = el.getChildNodes();
                    for (int j = 0; j < appKids.getLength(); j++) {
                        org.w3c.dom.Node appNode = appKids.item(j);
                        if (appNode.getNodeType() != org.w3c.dom.Node.ELEMENT_NODE) continue;
                        org.w3c.dom.Element appEl = (org.w3c.dom.Element) appNode;
                        String snippet = serializeNode(appEl, baseHasAndroidNs);
                        if (!snippet.isEmpty() && !isDuplicateEntry(baseXml, appEl, snippet)) {
                            appEntries.add(snippet);
                        }
                    }
                } else if (isApplicationChildTag(tag)) {
                    String snippet = serializeNode(el, baseHasAndroidNs);
                    if (!snippet.isEmpty() && !isDuplicateEntry(baseXml, el, snippet)) {
                        appEntries.add(snippet);
                    }
                } else {
                    String snippet = serializeNode(el, baseHasAndroidNs);
                    if (!snippet.isEmpty() && !isDuplicateEntry(baseXml, el, snippet)) {
                        manifestEntries.add(snippet);
                    }
                }
            }

            if (manifestEntries.isEmpty() && appEntries.isEmpty()) return baseXml;

            String result = baseXml;
            String toolsNs = root.getAttributeNS("http://www.w3.org/2000/xmlns/", "tools");
            if (TextUtils.isEmpty(toolsNs)) toolsNs = root.getAttribute("xmlns:tools");
            if (!TextUtils.isEmpty(toolsNs) && !result.contains("xmlns:tools=")) {
                int mIdx = result.indexOf("<manifest");
                if (mIdx >= 0) {
                    int pos = mIdx + "<manifest".length();
                    result = result.substring(0, pos) + " xmlns:tools=\"" + toolsNs + "\"" + result.substring(pos);
                }
            }

            if (!manifestEntries.isEmpty()) {
                String block = "\n" + formatOverlayBlock("KHStudio Direct Manifest", manifestEntries, "    ");
                java.util.regex.Matcher am = java.util.regex.Pattern.compile("<application[\\s>]").matcher(result);
                int insertAt = am.find() ? am.start() : result.lastIndexOf("</manifest>");
                if (insertAt >= 0) {
                    result = result.substring(0, insertAt) + block + result.substring(insertAt);
                }
            }

            if (!appEntries.isEmpty()) {
                String block = "\n" + formatOverlayBlock("KHStudio Direct Manifest (application)", appEntries, "        ");
                int appClose = result.lastIndexOf("</application>");
                if (appClose >= 0) {
                    result = result.substring(0, appClose) + block + result.substring(appClose);
                }
            }

            return result;
        } catch (Throwable t) {
            android.util.Log.w("KHManifestOverlay", "Skip invalid overlay: " + t.getMessage());
            return baseXml;
        }
    }

    private static boolean isApplicationChildTag(String tag) {
        return "activity".equals(tag)
                || "activity-alias".equals(tag)
                || "service".equals(tag)
                || "receiver".equals(tag)
                || "provider".equals(tag)
                || "meta-data".equals(tag)
                || "uses-library".equals(tag)
                || "uses-native-library".equals(tag);
    }

    private static boolean isDuplicateEntry(String baseXml, org.w3c.dom.Element el, String snippet) {
        String tag = el.getTagName();
        String nameAttr = el.getAttributeNS("http://schemas.android.com/apk/res/android", "name");
        if (TextUtils.isEmpty(nameAttr)) {
            nameAttr = el.getAttribute("android:name");
        }
        if (!TextUtils.isEmpty(nameAttr)) {
            String regex = "<" + java.util.regex.Pattern.quote(tag)
                    + "\\b[^>]*\\bandroid:name\\s*=\\s*\""
                    + java.util.regex.Pattern.quote(nameAttr) + "\"";
            return java.util.regex.Pattern.compile(regex).matcher(baseXml).find();
        }
        String compactBase = baseXml.replaceAll("\\s+", "");
        String compactSnippet = snippet.replaceAll("\\s+", "");
        return !compactSnippet.isEmpty() && compactBase.contains(compactSnippet);
    }

    private static String serializeNode(org.w3c.dom.Node node, boolean stripAndroidNs) throws Exception {
        javax.xml.transform.Transformer transformer =
                javax.xml.transform.TransformerFactory.newInstance().newTransformer();
        transformer.setOutputProperty(javax.xml.transform.OutputKeys.OMIT_XML_DECLARATION, "yes");
        transformer.setOutputProperty(javax.xml.transform.OutputKeys.INDENT, "yes");
        java.io.StringWriter sw = new java.io.StringWriter();
        transformer.transform(new javax.xml.transform.dom.DOMSource(node),
                new javax.xml.transform.stream.StreamResult(sw));
        String out = sw.toString().trim();
        if (stripAndroidNs) {
            out = out.replaceAll("\\s+xmlns:android=\"http://schemas\\.android\\.com/apk/res/android\"", "");
        }
        return out;
    }

    private static String formatOverlayBlock(String label, java.util.List<String> entries, String indent) {
        StringBuilder sb = new StringBuilder();
        sb.append(indent).append("<!-- ").append(label).append(" -->\n");
        for (String entry : entries) {
            sb.append(indent).append(entry.replace("\n", "\n" + indent)).append("\n");
        }
        sb.append(indent).append("<!-- /").append(label).append(" -->\n");
        return sb.toString();
    }

    private static void addChip(Activity activity, LinearLayout parent, String label, EditText target, String snippet) {
        Button b = makeToolbarBtn(activity, label, "#232C3D", "#E2E8F0", "#334155");
        b.setTextSize(11f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 30));
        lp.setMarginEnd(dp(activity, 6));
        b.setOnClickListener(v -> {
            int pos = Math.max(target.getSelectionStart(), 0);
            target.getText().insert(pos, snippet);
        });
        parent.addView(b, lp);
    }

    private static Button makeToolbarBtn(Activity a, String text, String bg, String fg, String stroke) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        b.setTextColor(Color.parseColor(fg));
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(bg));
        d.setStroke(dp(a, 1), Color.parseColor(stroke));
        d.setCornerRadius(dp(a, 8));
        b.setBackground(d);
        b.setStateListAnimator(null);
        return b;
    }

    private static View divider(Activity a, String color) {
        View v = new View(a);
        v.setBackgroundColor(Color.parseColor(color));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1)));
        return v;
    }

    private static void applyFullScreen(Dialog dialog) {
        Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.parseColor("#0D1117")));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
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
            while ((line = br.readLine()) != null) sb.append(line).append("\n");
        } catch (Exception ignored) {}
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
        } catch (Exception ignored) { return false; }
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
