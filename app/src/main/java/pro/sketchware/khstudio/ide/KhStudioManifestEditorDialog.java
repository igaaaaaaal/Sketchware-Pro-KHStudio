package pro.sketchware.khstudio.ide;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.widget.FrameLayout;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

        int bg = KhStudioTheme.bg(activity);
        int surface = KhStudioTheme.surface(activity);
        int surfaceAlt = KhStudioTheme.surfaceAlt(activity);
        int border = KhStudioTheme.border(activity);
        int textPrimary = KhStudioTheme.textPrimary(activity);
        int textSecondary = KhStudioTheme.textSecondary(activity);
        int textMuted = KhStudioTheme.textMuted(activity);
        int accent = KhStudioTheme.accent(activity);
        int greenColor = darkOr(bg, 0xFF34D399, 0xFF15803D);
        int greenBorder = KhStudioTheme.greenBorder(activity);
        int redColor = darkOr(bg, 0xFFF87171, 0xFFDC2626);
        int onAccent = isDarkColor(accent) ? Color.WHITE : 0xFF0F172A;
        boolean dark = isDarkColor(bg);
        int d1 = Math.max(dp(activity, 1), 1);

        Dialog dialog = new Dialog(activity,
                dark ? android.R.style.Theme_Black_NoTitleBar : android.R.style.Theme_Light_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);

        // Header Toolbar
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(surface);
        toolbar.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));

        TextView btnBack = new TextView(activity);
        btnBack.setText("←");
        btnBack.setTextColor(textPrimary);
        btnBack.setTextSize(18f);
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setBackground(roundBox(surfaceAlt, border, d1, dp(activity, 10)));
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(activity, 36), dp(activity, 36));
        backLp.setMarginEnd(dp(activity, 10));
        btnBack.setOnClickListener(v -> dialog.dismiss());
        toolbar.addView(btnBack, backLp);

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(activity);
        title.setText("AndroidManifest");
        title.setTextColor(textPrimary);
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        titleRow.addView(title);

        TextView badge = makePillBadge(activity, "Auto-merge", withAlpha(greenColor, 0x1A), greenColor, greenBorder, d1);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.setMarginStart(dp(activity, 6));
        titleRow.addView(badge, badgeLp);

        TextView pathLabel = new TextView(activity);
        pathLabel.setText(shortenPath(manifestFile));
        pathLabel.setTextColor(textMuted);
        pathLabel.setTextSize(10.5f);
        pathLabel.setSingleLine(true);
        pathLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        pathLabel.setPadding(0, dp(activity, 1), 0, 0);

        titleBox.addView(titleRow);
        titleBox.addView(pathLabel);
        toolbar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnValidate = makePillButton(activity, "Validate", surfaceAlt, accent, border, d1, dp(activity, 10));
        LinearLayout.LayoutParams valLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32));
        valLp.setMarginStart(dp(activity, 6));
        valLp.setMarginEnd(dp(activity, 6));
        toolbar.addView(btnValidate, valLp);

        Button btnSave = makePillButton(activity, "Save", accent, onAccent, accent, 0, dp(activity, 10));
        toolbar.addView(btnSave, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 32)));

        root.addView(toolbar);
        root.addView(divider(activity, border));

        // Utility Strip (live XML status + Wrap + Copy)
        LinearLayout utilBar = new LinearLayout(activity);
        utilBar.setOrientation(LinearLayout.HORIZONTAL);
        utilBar.setGravity(Gravity.CENTER_VERTICAL);
        utilBar.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 6));

        TextView liveStatus = new TextView(activity);
        liveStatus.setText("● Checking XML...");
        liveStatus.setTextSize(11f);
        liveStatus.setTypeface(Typeface.DEFAULT_BOLD);
        liveStatus.setTextColor(textMuted);
        liveStatus.setSingleLine(true);
        liveStatus.setEllipsize(TextUtils.TruncateAt.END);
        utilBar.addView(liveStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnWrap = makePillButton(activity, "Wrap", surfaceAlt, textSecondary, border, d1, dp(activity, 9));
        btnWrap.setTextSize(11f);
        btnWrap.setPadding(dp(activity, 10), 0, dp(activity, 10), 0);
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 28));
        wrapLp.setMarginStart(dp(activity, 8));
        wrapLp.setMarginEnd(dp(activity, 6));
        utilBar.addView(btnWrap, wrapLp);

        Button btnCopy = makePillButton(activity, "Copy", surfaceAlt, textSecondary, border, d1, dp(activity, 9));
        btnCopy.setTextSize(11f);
        btnCopy.setPadding(dp(activity, 10), 0, dp(activity, 10), 0);
        utilBar.addView(btnCopy, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 28)));

        root.addView(utilBar);

        // Code Editor Card
        LinearLayout editorCard = new LinearLayout(activity);
        editorCard.setOrientation(LinearLayout.VERTICAL);
        editorCard.setBackground(roundBox(surface, border, d1, dp(activity, 14)));
        editorCard.setPadding(d1, d1, d1, d1);

        ScrollView vScroll = new ScrollView(activity);
        vScroll.setFillViewport(true);

        LinearLayout codeRow = new LinearLayout(activity);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);

        float innerR = dp(activity, 13);
        GradientDrawable gutterBg = new GradientDrawable();
        gutterBg.setColor(surfaceAlt);
        gutterBg.setCornerRadii(new float[]{innerR, innerR, 0f, 0f, 0f, 0f, innerR, innerR});

        TextView lineNumbers = new TextView(activity);
        lineNumbers.setTypeface(Typeface.MONOSPACE);
        lineNumbers.setTextSize(12f);
        lineNumbers.setTextColor(textMuted);
        lineNumbers.setBackground(gutterBg);
        lineNumbers.setGravity(Gravity.END | Gravity.TOP);
        lineNumbers.setPadding(dp(activity, 10), dp(activity, 12), dp(activity, 8), dp(activity, 24));
        lineNumbers.setMinWidth(dp(activity, 38));

        View gutterLine = new View(activity);
        gutterLine.setBackgroundColor(border);

        HorizontalScrollView hScroll = new HorizontalScrollView(activity);
        hScroll.setFillViewport(true);

        EditText editor = new EditText(activity);
        editor.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(12f);
        editor.setTextColor(textPrimary);
        editor.setHintTextColor(textMuted);
        editor.setBackgroundColor(Color.TRANSPARENT);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 16), dp(activity, 28));
        editor.setHorizontallyScrolling(true);
        editor.setLineSpacing(dp(activity, 3.5f), 1f);
        lineNumbers.setLineSpacing(dp(activity, 3.5f), 1f);
        editor.setText(initialContent);

        hScroll.addView(editor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        codeRow.addView(lineNumbers, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        codeRow.addView(gutterLine, new LinearLayout.LayoutParams(d1, ViewGroup.LayoutParams.MATCH_PARENT));
        codeRow.addView(hScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        vScroll.addView(codeRow);
        editorCard.addView(vScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        cardLp.setMargins(dp(activity, 10), 0, dp(activity, 10), dp(activity, 8));
        root.addView(editorCard, cardLp);

        // Quick-Insert Chip Panel
        root.addView(divider(activity, border));
        HorizontalScrollView chipScroll = new HorizontalScrollView(activity);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setBackgroundColor(surface);

        LinearLayout chips = new LinearLayout(activity);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8));

        addChip(activity, chips, "+ Overlay", editor, "    <uses-permission android:name=\"android.permission.SYSTEM_ALERT_WINDOW\" />\n", surfaceAlt, border, textPrimary, accent, d1);
        addChip(activity, chips, "+ Foreground", editor, "    <uses-permission android:name=\"android.permission.FOREGROUND_SERVICE\" />\n", surfaceAlt, border, textPrimary, accent, d1);
        addChip(activity, chips, "+ Service", editor, "        <service\n            android:name=\".MyService\"\n            android:exported=\"false\" />\n", surfaceAlt, border, textPrimary, accent, d1);
        addChip(activity, chips, "+ Receiver", editor, "        <receiver\n            android:name=\".MyReceiver\"\n            android:exported=\"false\" />\n", surfaceAlt, border, textPrimary, accent, d1);
        addChip(activity, chips, "+ Queries", editor, "    <queries>\n        <intent>\n            <action android:name=\"android.intent.action.MAIN\" />\n        </intent>\n    </queries>\n", surfaceAlt, border, textPrimary, accent, d1);

        chipScroll.addView(chips);
        root.addView(chipScroll);

        // Status Bar
        TextView statusBar = new TextView(activity);
        statusBar.setBackgroundColor(surfaceAlt);
        statusBar.setTextColor(textMuted);
        statusBar.setTextSize(10.5f);
        statusBar.setSingleLine(true);
        statusBar.setEllipsize(TextUtils.TruncateAt.END);
        statusBar.setPadding(dp(activity, 12), dp(activity, 5), dp(activity, 12), dp(activity, 6));
        root.addView(statusBar);

        final boolean[] ready = {false};
        final boolean[] dirty = {false};
        final boolean[] wrapEnabled = {false};
        final String[] lastXmlError = {null};

        Runnable syncLines = () -> {
            String txt = editor.getText() != null ? editor.getText().toString() : "";
            int count = countLines(txt);
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i <= count; i++) {
                sb.append(i);
                if (i < count) sb.append('\n');
            }
            lineNumbers.setText(sb.toString());
            statusBar.setText("XML  •  UTF-8  •  " + count + " lines  •  Auto-merge"
                    + (dirty[0] ? "  •  Unsaved" : ""));
        };

        Runnable refreshLiveValidation = () -> {
            String txt = editor.getText() != null ? editor.getText().toString() : "";
            String err = validateXml(txt);
            lastXmlError[0] = err;
            if (err == null) {
                liveStatus.setText("● Valid XML");
                liveStatus.setTextColor(greenColor);
            } else {
                liveStatus.setText("● XML error: " + err);
                liveStatus.setTextColor(redColor);
            }
        };

        liveStatus.setOnClickListener(v -> {
            if (lastXmlError[0] != null) {
                Toast.makeText(activity, "XML error: " + lastXmlError[0], Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(activity, "XML valid & siap di-merge saat build", Toast.LENGTH_SHORT).show();
            }
        });

        Handler hlHandler = new Handler(Looper.getMainLooper());
        Runnable hlRunnable = () -> {
            if (editor.getText() != null) {
                applySyntaxXml(editor.getText(), dark);
            }
            refreshLiveValidation.run();
        };

        syncLines.run();
        hlRunnable.run();
        ready[0] = true;

        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (ready[0]) dirty[0] = true;
                syncLines.run();
                hlHandler.removeCallbacks(hlRunnable);
                hlHandler.postDelayed(hlRunnable, 180);
            }
        });

        hScroll.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (wrapEnabled[0]) {
                int w = right - left;
                if (w > 0 && editor.getMaxWidth() != w) {
                    editor.setMaxWidth(w);
                    ViewGroup.LayoutParams elp = editor.getLayoutParams();
                    if (elp != null && elp.width != w) {
                        elp.width = w;
                        editor.setLayoutParams(elp);
                    }
                }
            }
        });

        btnWrap.setOnClickListener(v -> {
            wrapEnabled[0] = !wrapEnabled[0];
            boolean wrap = wrapEnabled[0];
            lineNumbers.setVisibility(wrap ? View.GONE : View.VISIBLE);
            gutterLine.setVisibility(wrap ? View.GONE : View.VISIBLE);
            editor.setHorizontallyScrolling(!wrap);
            if (wrap) {
                int w = Math.max(hScroll.getWidth(), codeRow.getWidth() - d1);
                if (w <= 0) w = activity.getResources().getDisplayMetrics().widthPixels - dp(activity, 24);
                editor.setMaxWidth(w);
                ViewGroup.LayoutParams elp = editor.getLayoutParams();
                if (elp != null) {
                    elp.width = w;
                    editor.setLayoutParams(elp);
                }
                hScroll.scrollTo(0, 0);
            } else {
                editor.setMaxWidth(Integer.MAX_VALUE);
                ViewGroup.LayoutParams elp = editor.getLayoutParams();
                if (elp != null) {
                    elp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                    editor.setLayoutParams(elp);
                }
            }
            styleToggleButton(btnWrap, wrap, accent, surfaceAlt, border, textSecondary, d1, dp(activity, 9));
            btnWrap.setText(wrap ? "Wrap ✓" : "Wrap");
        });

        btnCopy.setOnClickListener(v -> copyText(activity, "AndroidManifest.xml",
                editor.getText() != null ? editor.getText().toString() : ""));

        btnValidate.setOnClickListener(v -> {
            refreshLiveValidation.run();
            if (lastXmlError[0] == null) {
                Toast.makeText(activity, "XML valid!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(activity, "XML error: " + lastXmlError[0], Toast.LENGTH_LONG).show();
            }
        });

        btnSave.setOnClickListener(v -> {
            String xml = editor.getText() != null ? editor.getText().toString() : "";
            String err = validateXml(xml);
            if (err != null) {
                Toast.makeText(activity, "Batal simpan — XML error: " + err, Toast.LENGTH_LONG).show();
                return;
            }
            if (writeFile(manifestFile, xml)) {
                dirty[0] = false;
                Toast.makeText(activity, "Tersimpan (otomatis di-merge saat build)", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            } else {
                Toast.makeText(activity, "Gagal menyimpan file", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.setOnDismissListener(d -> hlHandler.removeCallbacks(hlRunnable));
        dialog.setContentView(root);
        applyFullScreen(dialog, bg, surface, dark);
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

    private static void addChip(Activity activity, LinearLayout parent, String label, EditText target,
            String snippet, int bg, int border, int textColor, int accent, int strokePx) {
        Button b = makePillButton(activity, label, bg, textColor, border, strokePx, dp(activity, 999));
        if (label.startsWith("+")) {
            SpannableString ss = new SpannableString(label);
            ss.setSpan(new ForegroundColorSpan(accent), 0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setText(ss);
        }
        b.setTextSize(11f);
        b.setPadding(dp(activity, 12), 0, dp(activity, 12), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 31));
        lp.setMarginEnd(dp(activity, 6));
        b.setOnClickListener(v -> {
            int pos = Math.max(target.getSelectionStart(), 0);
            if (target.getText() != null) {
                target.getText().insert(pos, snippet);
            }
        });
        parent.addView(b, lp);
    }

    private static TextView makePillBadge(Activity a, String text, int bg, int fg, int stroke, int strokePx) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(10f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(fg);
        tv.setPadding(dp(a, 7), dp(a, 2), dp(a, 7), dp(a, 2));
        tv.setBackground(roundBox(bg, stroke, strokePx, dp(a, 999)));
        return tv;
    }

    private static Button makePillButton(Activity a, String text, int bg, int fg, int stroke, int strokePx, int radiusPx) {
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
        b.setTextColor(fg);
        b.setBackground(roundBox(bg, stroke, strokePx, radiusPx));
        b.setStateListAnimator(null);
        return b;
    }

    private static void styleToggleButton(Button b, boolean active, int accent,
            int surfaceAlt, int border, int textSecondary, int strokePx, int radiusPx) {
        if (active) {
            b.setBackground(roundBox(withAlpha(accent, 0x1A), accent, strokePx, radiusPx));
            b.setTextColor(accent);
        } else {
            b.setBackground(roundBox(surfaceAlt, border, strokePx, radiusPx));
            b.setTextColor(textSecondary);
        }
    }

    private static GradientDrawable roundBox(int bg, int stroke, int strokePx, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        if (strokePx > 0) d.setStroke(strokePx, stroke);
        d.setCornerRadius(radiusPx);
        return d;
    }

    private static View divider(Activity a, int color) {
        View v = new View(a);
        v.setBackgroundColor(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(dp(a, 1), 1)));
        return v;
    }

    private static void applyFullScreen(Dialog dialog, int bg, int barColor, boolean dark) {
        Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(bg));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            w.setStatusBarColor(barColor);
            w.setNavigationBarColor(barColor);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            View decor = w.getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                else flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    private static void applySyntaxXml(Editable text, boolean dark) {
        if (text == null || text.length() == 0) return;
        int len = text.length();
        for (ForegroundColorSpan span : text.getSpans(0, len, ForegroundColorSpan.class)) {
            text.removeSpan(span);
        }
        int cDecl = dark ? 0xFFD2A8FF : 0xFF953800;
        int cTag = dark ? 0xFF7EE787 : 0xFF0550AE;
        int cAttr = dark ? 0xFF79C0FF : 0xFF8250DF;
        int cString = dark ? 0xFFA5D6FF : 0xFF116329;
        int cComment = dark ? 0xFF8B949E : 0xFF6E7781;

        applyPattern(text, len, Pattern.compile("<\\?xml[^>]*\\?>"), cDecl);
        applyPattern(text, len, Pattern.compile("</?[A-Za-z0-9_.:-]+|/?>"), cTag);
        applyPattern(text, len, Pattern.compile("\\b[A-Za-z0-9_:-]+(?=\\s*=)"), cAttr);
        applyPattern(text, len, Pattern.compile("\"[^\"]*\""), cString);
        applyPattern(text, len, Pattern.compile("<!--[\\s\\S]*?-->"), cComment);
    }

    private static void applyPattern(Editable text, int len, Pattern pattern, int color) {
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            int start = m.start();
            int end = m.end();
            if (start >= 0 && end <= len && start < end) {
                text.setSpan(new ForegroundColorSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    private static void copyText(Activity activity, String label, String value) {
        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value));
            Toast.makeText(activity, "Disalin ke clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    private static String shortenPath(File file) {
        String path = file.getAbsolutePath();
        String root = Environment.getExternalStorageDirectory().getAbsolutePath();
        if (path.startsWith(root + File.separator)) {
            return path.substring(root.length() + 1);
        }
        return path;
    }

    private static boolean isDarkColor(int color) {
        double lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color);
        return lum < 128.0;
    }

    private static int darkOr(int bg, int darkVal, int lightVal) {
        return isDarkColor(bg) ? darkVal : lightVal;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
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
