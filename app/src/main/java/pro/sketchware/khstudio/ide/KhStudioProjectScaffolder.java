package pro.sketchware.khstudio.ide;

import android.os.Environment;
import android.text.TextUtils;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class KhStudioProjectScaffolder {

    private static final String TAG = "KHStudioScaffold";
    private static final String[] ABIS = {"arm64-v8a", "armeabi-v7a"};

    private KhStudioProjectScaffolder() {
    }

    public static void scaffold(
            String scId,
            String stack,
            String template,
            String packageName,
            String appName,
            String primaryHex,
            String accentHex
    ) {
        if (TextUtils.isEmpty(scId)) return;
        String safePkg = TextUtils.isEmpty(packageName) ? "com.my.app" : packageName.trim();
        String safeApp = TextUtils.isEmpty(appName) ? "KHStudio App" : appName.trim();
        String safePrimary = normalizeHex(primaryHex, "#0084C2");
        String safeAccent = normalizeHex(accentHex, "#0084C2");

        File filesDir = new File(
                Environment.getExternalStorageDirectory(),
                ".khstudio/data/" + scId.trim() + "/files"
        );

        try {
            if (KhStudioNewProjectHelper.STACK_CPP.equals(stack)) {
                scaffoldCpp(filesDir, template, safePkg, safeApp);
            } else if (KhStudioNewProjectHelper.STACK_PYTHON.equals(stack)) {
                scaffoldPython(filesDir, template, safeApp);
            } else if (KhStudioNewProjectHelper.STACK_WEB.equals(stack)) {
                scaffoldWeb(filesDir, template, safeApp, safePrimary, safeAccent);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed scaffolding " + stack + "/" + template + " for project " + scId, e);
        }
    }

    private static void scaffoldCpp(File filesDir, String template, String pkgName, String appName)
            throws Exception {
        File cppDir = new File(filesDir, "cpp");
        File nativeLibsDir = new File(filesDir, "native_libs");
        if (!cppDir.exists()) cppDir.mkdirs();
        for (String abi : ABIS) {
            File abiDir = new File(nativeLibsDir, abi);
            if (!abiDir.exists()) abiDir.mkdirs();
        }

        String jniPrefix = toJniPackagePrefix(pkgName);
        String cApp = escapeCString(appName);

        if ("Game Loop".equals(template)) {
            writeIfMissing(new File(cppDir, "CMakeLists.txt"), buildGameCMake());
            writeIfMissing(new File(cppDir, "game_engine.h"), buildGameEngineHeader());
            writeIfMissing(new File(cppDir, "game_engine.cpp"), buildGameEngineSource());
            writeIfMissing(new File(cppDir, "native-lib.cpp"), buildGameNativeLib(jniPrefix, cApp));
        } else {
            // JNI Lib
            writeIfMissing(new File(cppDir, "CMakeLists.txt"), buildJniCMake());
            writeIfMissing(new File(cppDir, "native-lib.cpp"), buildJniNativeLib(jniPrefix, cApp));
        }

        writeIfMissing(new File(cppDir, "ndk-build.yml"), KhStudioNdkDialog.WORKFLOW_TEMPLATE);
    }

    private static void scaffoldPython(File filesDir, String template, String appName)
            throws Exception {
        File pyDir = new File(filesDir, "python");
        if (!pyDir.exists()) pyDir.mkdirs();
        String pyApp = escapeQuoted(appName);

        if ("App Bridge".equals(template)) {
            writeIfMissing(new File(pyDir, "kh_bridge.py"), buildPythonBridgeHelper());
            writeIfMissing(new File(pyDir, "main.py"), buildPythonBridgeMain(pyApp));
        } else {
            // CLI Script
            writeIfMissing(new File(pyDir, "main.py"), buildPythonCliMain(pyApp));
        }

        writeIfMissing(new File(pyDir, "requirements.txt"),
                "# Daftar package pip (1 per baris)\n"
                        + "# contoh:\n"
                        + "# requests\n"
                        + "# pillow\n");
    }

    private static void scaffoldWeb(
            File filesDir,
            String template,
            String appName,
            String primaryHex,
            String accentHex
    ) throws Exception {
        File wwwDir = new File(filesDir, "assets/www");
        if (!wwwDir.exists()) wwwDir.mkdirs();
        boolean withBridge = "JS Bridge".equals(template);

        writeIfMissing(new File(wwwDir, "index.html"),
                buildWebHtml(escapeHtml(appName), withBridge));
        writeIfMissing(new File(wwwDir, "style.css"),
                buildWebCss(primaryHex, accentHex));
        writeIfMissing(new File(wwwDir, "app.js"),
                buildWebJs(escapeQuoted(appName), withBridge));

        if (withBridge) {
            File noteDir = new File(filesDir, "web_bridge");
            if (!noteDir.exists()) noteDir.mkdirs();
            writeIfMissing(new File(noteDir, "WebViewBridgeSnippet.txt"), buildJavaBridgeSnippet());
        }
    }

    private static String buildJniCMake() {
        return "cmake_minimum_required(VERSION 3.22.1)\n"
                + "project(\"khstudio_jni\")\n\n"
                + "set(CMAKE_CXX_STANDARD 17)\n"
                + "set(CMAKE_CXX_STANDARD_REQUIRED ON)\n\n"
                + "add_library(native-lib SHARED\n"
                + "    native-lib.cpp\n"
                + ")\n\n"
                + "find_library(log-lib log)\n\n"
                + "target_link_libraries(native-lib\n"
                + "    ${log-lib}\n"
                + ")\n";
    }

    private static String buildJniNativeLib(String jniPrefix, String cApp) {
        return "#include <jni.h>\n"
                + "#include <string>\n"
                + "#include <android/log.h>\n\n"
                + "#define LOG_TAG \"KHStudioJNI\"\n"
                + "#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)\n\n"
                + "// Java usage:\n"
                + "// static { System.loadLibrary(\"native-lib\"); }\n"
                + "// public native String stringFromJNI();\n"
                + "// public native int addNative(int a, int b);\n\n"
                + "extern \"C\" JNIEXPORT jstring JNICALL\n"
                + "Java_" + jniPrefix + "_MainActivity_stringFromJNI(\n"
                + "        JNIEnv* env,\n"
                + "        jobject /* this */) {\n"
                + "    std::string msg = \"Hello from C++ JNI - " + cApp + "\";\n"
                + "    LOGI(\"%s\", msg.c_str());\n"
                + "    return env->NewStringUTF(msg.c_str());\n"
                + "}\n\n"
                + "extern \"C\" JNIEXPORT jint JNICALL\n"
                + "Java_" + jniPrefix + "_MainActivity_addNative(\n"
                + "        JNIEnv* /* env */,\n"
                + "        jobject /* this */,\n"
                + "        jint a,\n"
                + "        jint b) {\n"
                + "    return a + b;\n"
                + "}\n";
    }

    private static String buildGameCMake() {
        return "cmake_minimum_required(VERSION 3.22.1)\n"
                + "project(\"khstudio_game\")\n\n"
                + "set(CMAKE_CXX_STANDARD 17)\n"
                + "set(CMAKE_CXX_STANDARD_REQUIRED ON)\n\n"
                + "add_library(native-lib SHARED\n"
                + "    native-lib.cpp\n"
                + "    game_engine.cpp\n"
                + ")\n\n"
                + "find_library(log-lib log)\n"
                + "find_library(android-lib android)\n"
                + "# Aktifkan saat mulai memakai rendering OpenGL ES:\n"
                + "# find_library(gles-lib GLESv2)\n"
                + "# find_library(egl-lib EGL)\n\n"
                + "target_link_libraries(native-lib\n"
                + "    ${log-lib}\n"
                + "    ${android-lib}\n"
                + ")\n";
    }

    private static String buildGameEngineHeader() {
        return "#pragma once\n\n"
                + "#include <cstdint>\n\n"
                + "namespace khstudio {\n\n"
                + "struct GameState {\n"
                + "    int width = 0;\n"
                + "    int height = 0;\n"
                + "    float playerX = 160.0f;\n"
                + "    float playerY = 240.0f;\n"
                + "    float velX = 120.0f;\n"
                + "    float velY = 95.0f;\n"
                + "    float targetX = -1.0f;\n"
                + "    float targetY = -1.0f;\n"
                + "    float elapsedSec = 0.0f;\n"
                + "    float fps = 0.0f;\n"
                + "    uint64_t frameCount = 0;\n"
                + "    bool running = true;\n"
                + "};\n\n"
                + "class GameEngine {\n"
                + "public:\n"
                + "    void init(int width, int height);\n"
                + "    void resize(int width, int height);\n"
                + "    void step(float deltaSeconds);\n"
                + "    void onTouch(float x, float y, int action);\n"
                + "    void setRunning(bool running);\n"
                + "    const GameState& state() const { return state_; }\n\n"
                + "private:\n"
                + "    void fixedUpdate(float fixedDt);\n"
                + "    GameState state_;\n"
                + "    float accumulator_ = 0.0f;\n"
                + "};\n\n"
                + "} // namespace khstudio\n";
    }

    private static String buildGameEngineSource() {
        return "#include \"game_engine.h\"\n\n"
                + "#include <algorithm>\n"
                + "#include <cmath>\n"
                + "#include <android/log.h>\n\n"
                + "#define KH_TAG \"KHStudioGame\"\n\n"
                + "namespace khstudio {\n\n"
                + "namespace {\n"
                + "constexpr float kFixedDt = 1.0f / 60.0f;\n"
                + "constexpr float kMaxFrameDt = 0.1f;\n"
                + "constexpr float kMargin = 24.0f;\n"
                + "}\n\n"
                + "void GameEngine::init(int width, int height) {\n"
                + "    state_ = GameState{};\n"
                + "    resize(width, height);\n"
                + "    state_.playerX = state_.width * 0.5f;\n"
                + "    state_.playerY = state_.height * 0.5f;\n"
                + "    accumulator_ = 0.0f;\n"
                + "    __android_log_print(ANDROID_LOG_INFO, KH_TAG, \"Engine init %dx%d\", state_.width, state_.height);\n"
                + "}\n\n"
                + "void GameEngine::resize(int width, int height) {\n"
                + "    state_.width = std::max(width, 64);\n"
                + "    state_.height = std::max(height, 64);\n"
                + "}\n\n"
                + "void GameEngine::setRunning(bool running) {\n"
                + "    state_.running = running;\n"
                + "}\n\n"
                + "void GameEngine::onTouch(float x, float y, int action) {\n"
                + "    // action: 0=DOWN, 1=UP, 2=MOVE\n"
                + "    if (action == 1) {\n"
                + "        state_.targetX = -1.0f;\n"
                + "        state_.targetY = -1.0f;\n"
                + "        return;\n"
                + "    }\n"
                + "    state_.targetX = x;\n"
                + "    state_.targetY = y;\n"
                + "}\n\n"
                + "void GameEngine::step(float deltaSeconds) {\n"
                + "    if (!state_.running) return;\n"
                + "    float dt = std::max(0.0f, std::min(deltaSeconds, kMaxFrameDt));\n"
                + "    if (dt > 0.0001f) {\n"
                + "        float instFps = 1.0f / dt;\n"
                + "        state_.fps = state_.fps <= 0.0f ? instFps : (state_.fps * 0.9f + instFps * 0.1f);\n"
                + "    }\n"
                + "    accumulator_ += dt;\n"
                + "    while (accumulator_ >= kFixedDt) {\n"
                + "        fixedUpdate(kFixedDt);\n"
                + "        accumulator_ -= kFixedDt;\n"
                + "    }\n"
                + "    state_.frameCount++;\n"
                + "}\n\n"
                + "void GameEngine::fixedUpdate(float fixedDt) {\n"
                + "    state_.elapsedSec += fixedDt;\n"
                + "    if (state_.targetX >= 0.0f && state_.targetY >= 0.0f) {\n"
                + "        float dx = state_.targetX - state_.playerX;\n"
                + "        float dy = state_.targetY - state_.playerY;\n"
                + "        float dist = std::hypot(dx, dy);\n"
                + "        if (dist > 2.0f) {\n"
                + "            float speed = 260.0f * fixedDt;\n"
                + "            float move = std::min(speed, dist);\n"
                + "            state_.playerX += (dx / dist) * move;\n"
                + "            state_.playerY += (dy / dist) * move;\n"
                + "        }\n"
                + "    } else {\n"
                + "        state_.playerX += state_.velX * fixedDt;\n"
                + "        state_.playerY += state_.velY * fixedDt;\n"
                + "        if (state_.playerX < kMargin || state_.playerX > state_.width - kMargin) {\n"
                + "            state_.velX = -state_.velX;\n"
                + "        }\n"
                + "        if (state_.playerY < kMargin || state_.playerY > state_.height - kMargin) {\n"
                + "            state_.velY = -state_.velY;\n"
                + "        }\n"
                + "    }\n"
                + "    state_.playerX = std::max(kMargin, std::min(state_.playerX, static_cast<float>(state_.width) - kMargin));\n"
                + "    state_.playerY = std::max(kMargin, std::min(state_.playerY, static_cast<float>(state_.height) - kMargin));\n"
                + "}\n\n"
                + "} // namespace khstudio\n";
    }

    private static String buildGameNativeLib(String jniPrefix, String cApp) {
        return "#include <jni.h>\n"
                + "#include <cstdio>\n"
                + "#include <mutex>\n"
                + "#include <string>\n"
                + "#include \"game_engine.h\"\n\n"
                + "// Java usage:\n"
                + "// static { System.loadLibrary(\"native-lib\"); }\n"
                + "// public native void nativeInit(int width, int height);\n"
                + "// public native void nativeStep(float deltaSeconds);\n"
                + "// public native void nativeTouch(float x, float y, int action);\n"
                + "// public native void nativeSetRunning(boolean running);\n"
                + "// public native String nativeGetStatus();\n\n"
                + "static std::mutex gEngineMutex;\n"
                + "static khstudio::GameEngine gEngine;\n\n"
                + "extern \"C\" JNIEXPORT jstring JNICALL\n"
                + "Java_" + jniPrefix + "_MainActivity_stringFromJNI(JNIEnv* env, jobject) {\n"
                + "    return env->NewStringUTF(\"KHStudio Game Loop Ready - " + cApp + "\");\n"
                + "}\n\n"
                + "extern \"C\" JNIEXPORT void JNICALL\n"
                + "Java_" + jniPrefix + "_MainActivity_nativeInit(JNIEnv*, jobject, jint width, jint height) {\n"
                + "    std::lock_guard<std::mutex> lock(gEngineMutex);\n"
                + "    gEngine.init(width, height);\n"
                + "}\n\n"
                + "extern \"C\" JNIEXPORT void JNICALL\n"
                + "Java_" + jniPrefix + "_MainActivity_nativeStep(JNIEnv*, jobject, jfloat deltaSeconds) {\n"
                + "    std::lock_guard<std::mutex> lock(gEngineMutex);\n"
                + "    gEngine.step(deltaSeconds);\n"
                + "}\n\n"
                + "extern \"C\" JNIEXPORT void JNICALL\n"
                + "Java_" + jniPrefix + "_MainActivity_nativeTouch(JNIEnv*, jobject, jfloat x, jfloat y, jint action) {\n"
                + "    std::lock_guard<std::mutex> lock(gEngineMutex);\n"
                + "    gEngine.onTouch(x, y, action);\n"
                + "}\n\n"
                + "extern \"C\" JNIEXPORT void JNICALL\n"
                + "Java_" + jniPrefix + "_MainActivity_nativeSetRunning(JNIEnv*, jobject, jboolean running) {\n"
                + "    std::lock_guard<std::mutex> lock(gEngineMutex);\n"
                + "    gEngine.setRunning(running == JNI_TRUE);\n"
                + "}\n\n"
                + "extern \"C\" JNIEXPORT jstring JNICALL\n"
                + "Java_" + jniPrefix + "_MainActivity_nativeGetStatus(JNIEnv* env, jobject) {\n"
                + "    std::lock_guard<std::mutex> lock(gEngineMutex);\n"
                + "    const auto& s = gEngine.state();\n"
                + "    char buf[160];\n"
                + "    std::snprintf(\n"
                + "            buf,\n"
                + "            sizeof(buf),\n"
                + "            \"FPS: %.1f | Frame: %llu | Pos: (%.0f, %.0f)\",\n"
                + "            static_cast<double>(s.fps),\n"
                + "            static_cast<unsigned long long>(s.frameCount),\n"
                + "            static_cast<double>(s.playerX),\n"
                + "            static_cast<double>(s.playerY));\n"
                + "    return env->NewStringUTF(buf);\n"
                + "}\n";
    }

    private static String buildPythonCliMain(String pyApp) {
        return "APP_NAME = \"" + pyApp + "\"\n\n"
                + "def hello(name=APP_NAME):\n"
                + "    return f\"Hello from Python, {name}!\"\n\n"
                + "def add(a, b):\n"
                + "    return a + b\n\n"
                + "def run_task(text=\"\"):\n"
                + "    cleaned = (text or \"\").strip()\n"
                + "    return {\n"
                + "        \"app\": APP_NAME,\n"
                + "        \"length\": len(cleaned),\n"
                + "        \"upper\": cleaned.upper(),\n"
                + "    }\n\n"
                + "if __name__ == \"__main__\":\n"
                + "    print(hello())\n";
    }

    private static String buildPythonBridgeHelper() {
        return "import json\n\n"
                + "def ok(data):\n"
                + "    return json.dumps({\"ok\": True, \"data\": data}, ensure_ascii=False)\n\n"
                + "def err(message):\n"
                + "    return json.dumps({\"ok\": False, \"error\": str(message)}, ensure_ascii=False)\n\n"
                + "def parse_payload(payload_json):\n"
                + "    if not payload_json:\n"
                + "        return {}\n"
                + "    return json.loads(payload_json)\n";
    }

    private static String buildPythonBridgeMain(String pyApp) {
        return "import datetime\n"
                + "import platform\n"
                + "from kh_bridge import ok, err, parse_payload\n\n"
                + "APP_NAME = \"" + pyApp + "\"\n\n"
                + "def handle_command(cmd, payload_json=\"{}\"):\n"
                + "    try:\n"
                + "        data = parse_payload(payload_json)\n"
                + "        if cmd == \"ping\":\n"
                + "            return ok({\"message\": \"pong\", \"app\": APP_NAME})\n"
                + "        if cmd == \"info\":\n"
                + "            return ok({\n"
                + "                \"app\": APP_NAME,\n"
                + "                \"python\": platform.python_version(),\n"
                + "                \"time\": datetime.datetime.utcnow().isoformat() + \"Z\",\n"
                + "            })\n"
                + "        if cmd == \"calc\":\n"
                + "            a = float(data.get(\"a\", 0))\n"
                + "            b = float(data.get(\"b\", 0))\n"
                + "            return ok({\"sum\": a + b, \"product\": a * b})\n"
                + "        return err(f\"Unknown command: {cmd}\")\n"
                + "    except Exception as exc:\n"
                + "        return err(exc)\n\n"
                + "if __name__ == \"__main__\":\n"
                + "    print(handle_command(\"info\"))\n";
    }

    private static String buildWebHtml(String htmlApp, boolean withBridge) {
        String bridgeBtn = withBridge
                ? "      <button id=\"btn-bridge\" class=\"btn btn-primary\">Call AndroidBridge</button>\n"
                : "      <button id=\"btn-count\" class=\"btn btn-primary\">Tap Count: 0</button>\n";
        String subText = withBridge
                ? "Starter WebView + JS Bridge (window.KHBridge)"
                : "Starter responsive HTML/CSS/JS wrapper";
        String statusLine = withBridge
                ? "    <pre id=\"output\" class=\"console\">Ready. Checking AndroidBridge...</pre>\n"
                : "    <pre id=\"output\" class=\"console\">Local state tersimpan otomatis via localStorage.</pre>\n";
        return "<!DOCTYPE html>\n"
                + "<html lang=\"en\">\n"
                + "<head>\n"
                + "  <meta charset=\"UTF-8\">\n"
                + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
                + "  <title>" + htmlApp + "</title>\n"
                + "  <link rel=\"stylesheet\" href=\"style.css\">\n"
                + "</head>\n"
                + "<body>\n"
                + "  <main class=\"shell\">\n"
                + "    <section class=\"card\">\n"
                + "      <span class=\"badge\">KHStudio Web</span>\n"
                + "      <h1>" + htmlApp + "</h1>\n"
                + "      <p class=\"sub\">" + subText + "</p>\n"
                + "      <div class=\"actions\">\n"
                + bridgeBtn
                + "        <button id=\"btn-reset\" class=\"btn btn-ghost\">Reset</button>\n"
                + "      </div>\n"
                + statusLine
                + "    </section>\n"
                + "  </main>\n"
                + "  <script src=\"app.js\"></script>\n"
                + "</body>\n"
                + "</html>\n";
    }

    private static String buildWebCss(String primaryHex, String accentHex) {
        return ":root {\n"
                + "  --primary: " + primaryHex + ";\n"
                + "  --accent: " + accentHex + ";\n"
                + "  --bg: #f1f5f9;\n"
                + "  --surface: #ffffff;\n"
                + "  --border: #e2e8f0;\n"
                + "  --text: #0f172a;\n"
                + "  --muted: #64748b;\n"
                + "}\n"
                + "@media (prefers-color-scheme: dark) {\n"
                + "  :root {\n"
                + "    --bg: #0b1220;\n"
                + "    --surface: #111827;\n"
                + "    --border: #1e293b;\n"
                + "    --text: #f8fafc;\n"
                + "    --muted: #94a3b8;\n"
                + "  }\n"
                + "}\n"
                + "* { box-sizing: border-box; margin: 0; padding: 0; }\n"
                + "body {\n"
                + "  font-family: system-ui, -apple-system, sans-serif;\n"
                + "  background: var(--bg);\n"
                + "  color: var(--text);\n"
                + "  min-height: 100vh;\n"
                + "  display: grid;\n"
                + "  place-items: center;\n"
                + "  padding: 20px;\n"
                + "}\n"
                + ".shell { width: 100%; max-width: 440px; }\n"
                + ".card {\n"
                + "  background: var(--surface);\n"
                + "  border: 1px solid var(--border);\n"
                + "  border-radius: 16px;\n"
                + "  padding: 22px;\n"
                + "}\n"
                + ".badge {\n"
                + "  display: inline-block;\n"
                + "  font-size: 11px;\n"
                + "  font-weight: 700;\n"
                + "  color: var(--primary);\n"
                + "  border: 1px solid var(--primary);\n"
                + "  border-radius: 999px;\n"
                + "  padding: 3px 10px;\n"
                + "  margin-bottom: 12px;\n"
                + "}\n"
                + "h1 { font-size: 22px; margin-bottom: 6px; }\n"
                + ".sub { font-size: 13px; color: var(--muted); margin-bottom: 18px; }\n"
                + ".actions { display: flex; gap: 10px; margin-bottom: 14px; }\n"
                + ".btn {\n"
                + "  border: none;\n"
                + "  border-radius: 10px;\n"
                + "  padding: 10px 14px;\n"
                + "  font-weight: 600;\n"
                + "  cursor: pointer;\n"
                + "}\n"
                + ".btn-primary { background: var(--accent); color: #fff; flex: 1; }\n"
                + ".btn-ghost { background: transparent; color: var(--muted); border: 1px solid var(--border); }\n"
                + ".console {\n"
                + "  background: var(--bg);\n"
                + "  border: 1px solid var(--border);\n"
                + "  border-radius: 10px;\n"
                + "  padding: 12px;\n"
                + "  font-family: ui-monospace, monospace;\n"
                + "  font-size: 12px;\n"
                + "  white-space: pre-wrap;\n"
                + "}\n";
    }

    private static String buildWebJs(String jsApp, boolean withBridge) {
        if (withBridge) {
            return "window.KHBridge = {\n"
                    + "  isNative() {\n"
                    + "    return typeof window.AndroidBridge === \"object\" && window.AndroidBridge !== null;\n"
                    + "  },\n"
                    + "  call(action, payload = {}) {\n"
                    + "    if (this.isNative() && typeof window.AndroidBridge.postMessage === \"function\") {\n"
                    + "      return window.AndroidBridge.postMessage(JSON.stringify({ action, payload }));\n"
                    + "    }\n"
                    + "    return JSON.stringify({ ok: true, mode: \"browser-mock\", action, app: \"" + jsApp + "\" });\n"
                    + "  }\n"
                    + "};\n\n"
                    + "const out = document.getElementById(\"output\");\n"
                    + "out.textContent = \"Mode: \" + (window.KHBridge.isNative() ? \"Android WebView\" : \"Browser Preview\");\n\n"
                    + "document.getElementById(\"btn-bridge\").addEventListener(\"click\", () => {\n"
                    + "  out.textContent = window.KHBridge.call(\"ping\", { ts: Date.now() });\n"
                    + "});\n\n"
                    + "document.getElementById(\"btn-reset\").addEventListener(\"click\", () => {\n"
                    + "  out.textContent = \"Reset ok.\";\n"
                    + "});\n";
        }
        return "const KEY = \"khstudio_web_count\";\n"
                + "let count = Number(localStorage.getItem(KEY) || 0);\n"
                + "const btn = document.getElementById(\"btn-count\");\n"
                + "const out = document.getElementById(\"output\");\n\n"
                + "function render() {\n"
                + "  btn.textContent = `Tap Count: ${count}`;\n"
                + "  out.textContent = `App: " + jsApp + "\\nSaved count: ${count}`;\n"
                + "}\n\n"
                + "btn.addEventListener(\"click\", () => {\n"
                + "  count += 1;\n"
                + "  localStorage.setItem(KEY, String(count));\n"
                + "  render();\n"
                + "});\n\n"
                + "document.getElementById(\"btn-reset\").addEventListener(\"click\", () => {\n"
                + "  count = 0;\n"
                + "  localStorage.setItem(KEY, \"0\");\n"
                + "  render();\n"
                + "});\n\n"
                + "render();\n";
    }

    private static String buildJavaBridgeSnippet() {
        return "// Pasang di Activity WebView:\n"
                + "webView.getSettings().setJavaScriptEnabled(true);\n"
                + "webView.getSettings().setDomStorageEnabled(true);\n"
                + "webView.addJavascriptInterface(new Object() {\n"
                + "    @android.webkit.JavascriptInterface\n"
                + "    public String postMessage(String json) {\n"
                + "        return \"{\\\"ok\\\":true,\\\"echo\\\":\" + json + \"}\";\n"
                + "    }\n"
                + "}, \"AndroidBridge\");\n"
                + "webView.loadUrl(\"file:///android_asset/www/index.html\");\n";
    }

    private static void writeIfMissing(File target, String content) throws Exception {
        if (target.exists() && target.length() > 0) return;
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (FileOutputStream fos = new FileOutputStream(target)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static String toJniPackagePrefix(String pkg) {
        String clean = pkg.replaceAll("[^A-Za-z0-9_.]", "");
        if (clean.isEmpty()) clean = "com.my.app";
        clean = clean.replace("_", "_1").replace(".", "_");
        if (Character.isDigit(clean.charAt(0))) {
            clean = "app_" + clean;
        }
        return clean;
    }

    private static String normalizeHex(String raw, String fallback) {
        if (raw == null) return fallback;
        String s = raw.trim().toUpperCase(Locale.ROOT);
        return s.matches("#[0-9A-F]{6}") ? s : fallback;
    }

    private static String escapeCString(String s) {
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    private static String escapeQuoted(String s) {
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("'", "\\'")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
