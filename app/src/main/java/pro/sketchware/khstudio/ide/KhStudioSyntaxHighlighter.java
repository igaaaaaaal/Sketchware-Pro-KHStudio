package pro.sketchware.khstudio.ide;

import android.graphics.Color;
import android.text.Editable;
import android.text.Spannable;
import android.text.style.ForegroundColorSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class KhStudioSyntaxHighlighter {

    // GitHub Dark inspired palette
    private static final int COLOR_TAG = Color.parseColor("#7EE787");       // XML tag name
    private static final int COLOR_ATTR = Color.parseColor("#79C0FF");      // XML attr / Gradle key
    private static final int COLOR_STRING = Color.parseColor("#A5D6FF");    // "..." or '...'
    private static final int COLOR_COMMENT = Color.parseColor("#8B949E");   // <!-- --> or // /* */
    private static final int COLOR_KEYWORD = Color.parseColor("#FF7B72");   // Gradle keywords
    private static final int COLOR_NUMBER = Color.parseColor("#D2A8FF");    // Numbers / versions
    private static final int COLOR_BRACKET = Color.parseColor("#94A3B8");   // < > / = { }

    // XML Patterns
    private static final Pattern XML_BRACKET = Pattern.compile("[<>]|/>|</|\\?>");
    private static final Pattern XML_TAG = Pattern.compile("(?<=</?|\\?)[a-zA-Z_][\\w:.-]*");
    private static final Pattern XML_ATTR = Pattern.compile("\\b[a-zA-Z_][\\w:.-]*(?=\\s*=)");
    private static final Pattern XML_STRING = Pattern.compile("\"[^\"\\n]*\"");
    private static final Pattern XML_COMMENT = Pattern.compile("<!--([\\s\\S]*?)-->");

    // Gradle Patterns
    private static final Pattern GRADLE_KEYWORD = Pattern.compile(
            "\\b(repositories|dependencies|maven|mavenCentral|google|jcenter|url|"
                    + "implementation|api|compileOnly|runtimeOnly|testImplementation|"
                    + "androidTestImplementation|annotationProcessor|kapt|plugins|id|version|"
                    + "android|defaultConfig|buildTypes|compileOptions|release|debug|true|false)\\b");
    private static final Pattern GRADLE_STRING = Pattern.compile("'[^'\\n]*'|\"[^\"\\n]*\"");
    private static final Pattern GRADLE_COMMENT = Pattern.compile("//[^\\n]*|/\\*[\\s\\S]*?\\*/");
    private static final Pattern GRADLE_NUMBER = Pattern.compile("\\b\\d+(\\.\\d+)*\\b");
    private static final Pattern GRADLE_BRACKET = Pattern.compile("[{}()]");

    public static void highlightXml(Editable text) {
        if (text == null || text.length() == 0) return;
        clearSpans(text);
        apply(text, XML_BRACKET, COLOR_BRACKET);
        apply(text, XML_TAG, COLOR_TAG);
        apply(text, XML_ATTR, COLOR_ATTR);
        apply(text, XML_STRING, COLOR_STRING);
        apply(text, XML_COMMENT, COLOR_COMMENT);
    }

    public static void highlightGradle(Editable text) {
        if (text == null || text.length() == 0) return;
        clearSpans(text);
        apply(text, GRADLE_BRACKET, COLOR_BRACKET);
        apply(text, GRADLE_NUMBER, COLOR_NUMBER);
        apply(text, GRADLE_KEYWORD, COLOR_KEYWORD);
        apply(text, GRADLE_STRING, COLOR_STRING);
        apply(text, GRADLE_COMMENT, COLOR_COMMENT);
    }

    private static void clearSpans(Editable text) {
        ForegroundColorSpan[] spans = text.getSpans(0, text.length(), ForegroundColorSpan.class);
        for (ForegroundColorSpan span : spans) {
            text.removeSpan(span);
        }
    }

    private static void apply(Editable text, Pattern pattern, int color) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            text.setSpan(
                    new ForegroundColorSpan(color),
                    matcher.start(),
                    matcher.end(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }
    }
}
