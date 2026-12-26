package mod.hilal.saif.activities.tools;

import static com.besome.sketch.editor.view.ViewEditor.shakeView;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.util.Pair;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.editor.manage.library.LibraryCategoryView;
import com.besome.sketch.editor.manage.library.LibraryItemView;
import com.besome.sketch.help.StorageUsageActivity;
import com.besome.sketch.help.SystemSettingActivity;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import dev.aldi.sayuti.editor.manage.ManageLocalLibraryActivity;
import dev.pranav.filepicker.FilePickerCallback;
import dev.pranav.filepicker.FilePickerDialogFragment;
import dev.pranav.filepicker.FilePickerOptions;
import dev.pranav.filepicker.SelectionMode;
import mod.alucard.tn.apksigner.ApkSigner;
import mod.hey.studios.code.SrcCodeEditor;
import mod.hey.studios.util.Helper;
import mod.khaled.logcat.LogReaderActivity;
import pro.sketchware.R;
import pro.sketchware.activities.editor.component.ManageCustomComponentActivity;
import pro.sketchware.activities.settings.SettingsActivity;
import pro.sketchware.databinding.ActivityAppSettingsBinding;
import pro.sketchware.databinding.DialogSelectApkToSignBinding;
import pro.sketchware.khstudio.ai.AiSettingsDialog;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;

public class AppSettings extends BaseAppCompatActivity {
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        var binding = ActivityAppSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        {
            View view = binding.appBarLayout;
            int left = view.getPaddingLeft();
            int top = view.getPaddingTop();
            int right = view.getPaddingRight();
            int bottom = view.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(view, (v, i) -> {
                Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(left + insets.left, top + insets.top, right + insets.right, bottom + insets.bottom);
                return i;
            });
        }

        {
            View view = binding.contentScroll;
            int left = view.getPaddingLeft();
            int top = view.getPaddingTop();
            int right = view.getPaddingRight();
            int bottom = view.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(view, (v, i) -> {
                Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(left, top, right, bottom + insets.bottom);
                return i;
            });
        }

        binding.topAppBar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));
        setupPreferences(binding.content);
    }

    private void setupPreferences(ViewGroup content) {
        var preferences = new ArrayList<LibraryCategoryView>();

        LibraryCategoryView managersCategory = new LibraryCategoryView(this);
        managersCategory.setTitle(getString(R.string.common_word_managers));
        preferences.add(managersCategory);

        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_block, getString(R.string.app_settings_block_manager), getString(R.string.app_settings_block_manager_desc), new ActivityLauncher(BlocksManager.class)), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_pull_down, getString(R.string.app_settings_block_selector_menu_manager), getString(R.string.app_settings_block_selector_menu_manager_desc), openSettingsActivity(SettingsActivity.BLOCK_SELECTOR_MANAGER_FRAGMENT)), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_component, getString(R.string.developer_tools_component_manager), getString(R.string.app_settings_component_manager_desc), new ActivityLauncher(ManageCustomComponentActivity.class)), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_list, getString(R.string.app_settings_event_manager), getString(R.string.app_settings_event_manager_desc), openSettingsActivity(SettingsActivity.EVENTS_MANAGER_FRAGMENT)), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_box, getString(R.string.app_settings_local_library_manager), getString(R.string.app_settings_local_library_manager_desc), new ActivityLauncher(ManageLocalLibraryActivity.class, new Pair<>("sc_id", "system"))), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_article, Helper.getResString(R.string.design_drawer_menu_title_logcat_reader), Helper.getResString(R.string.design_drawer_menu_subtitle_logcat_reader), new ActivityLauncher(LogReaderActivity.class)), false);

        LibraryCategoryView generalCategory = new LibraryCategoryView(this);
        generalCategory.setTitle(getString(R.string.common_word_general));
        preferences.add(generalCategory);

        generalCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_settings_applications, getString(R.string.app_settings), getString(R.string.app_settings_desc), new ActivityLauncher(ConfigActivity.class)), true);
        generalCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_palette, Helper.getResString(R.string.settings_appearance), Helper.getResString(R.string.settings_appearance_description), openSettingsActivity(SettingsActivity.SETTINGS_APPEARANCE_FRAGMENT)), true);
        generalCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_folder, getString(R.string.app_settings_open_working_directory), getString(R.string.app_settings_open_working_directory_desc), v -> openWorkingDirectory()), true);
        generalCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_apk_document, getString(R.string.app_settings_sign_apk_with_testkey), getString(R.string.app_settings_sign_apk_with_testkey_desc), v -> signApkFileDialog()), true);
        generalCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_settings, Helper.getResString(R.string.main_drawer_title_system_settings), getString(R.string.app_settings_system_settings_desc), new ActivityLauncher(SystemSettingActivity.class)), false);

        LibraryCategoryView deviceCategory = new LibraryCategoryView(this);
        deviceCategory.setTitle(getString(R.string.app_settings_device_category));
        preferences.add(deviceCategory);

        deviceCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_folder, Helper.getResString(R.string.main_drawer_title_storage), getString(R.string.app_settings_storage_desc), new ActivityLauncher(StorageUsageActivity.class)), true);

        LibraryCategoryView editorCategory = new LibraryCategoryView(this);
        editorCategory.setTitle("Editor & Code Style");
        preferences.add(editorCategory);

        editorCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_article, "Editor & Syntax Preferences", "Font size, tab size, word wrap, line numbers & syntax theme", v -> showEditorPrefsDialog()), true);
        editorCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_palette, "Editor Syntax Theme", "Set code highlighting theme separately from app theme", v -> showSyntaxThemeDialog()), false);

        LibraryCategoryView toolsCategory = new LibraryCategoryView(this);
        toolsCategory.setTitle("Tools & Integration");
        preferences.add(toolsCategory);

        toolsCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_component, "AI Provider & BYOK", "Configure OpenAI, Gemini, Groq, OpenRouter or custom endpoint", v -> AiSettingsDialog.show(this)), true);
        toolsCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_settings_applications, "Git & GitHub", "Default branch and access token for repository integration", v -> showGitConfigDialog()), false);

        LibraryCategoryView keymapCategory = new LibraryCategoryView(this);
        keymapCategory.setTitle("Keymap & Shortcuts");
        preferences.add(keymapCategory);

        keymapCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_list, "Keyboard Shortcuts", "View and customize shortcuts for external keyboards", v -> showKeymapDialog()), false);

        LibraryCategoryView backupCategory = new LibraryCategoryView(this);
        backupCategory.setTitle("Backup & Build Cache");
        preferences.add(backupCategory);

        backupCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_box, ".khs Backup Preferences", "Default export folder and auto-backup before build", v -> showBackupPrefsDialog()), true);
        backupCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_folder, "Clear Build Cache", "Free up space by removing temporary cache files", v -> clearBuildCacheDialog()), false);

        preferences.forEach(content::addView);
    }

    private View.OnClickListener openSettingsActivity(String fragmentTag) {
        return v -> {
            Intent intent = new Intent(v.getContext(), SettingsActivity.class);
            intent.putExtra(SettingsActivity.FRAGMENT_TAG_EXTRA, fragmentTag);
            v.getContext().startActivity(intent);
        };
    }

    private LibraryItemView createPreference(int icon, String title, String desc, View.OnClickListener listener) {
        LibraryItemView preference = new LibraryItemView(this);
        preference.enabled.setVisibility(View.GONE);
        preference.icon.setImageResource(icon);
        preference.title.setText(title);
        preference.description.setText(desc);
        preference.setOnClickListener(listener);
        return preference;
    }

    private void openWorkingDirectory() {
        FilePickerOptions options = new FilePickerOptions();
        options.setSelectionMode(SelectionMode.BOTH);
        options.setMultipleSelection(true);
        options.setTitle(getString(R.string.app_settings_select_entry_to_modify));
        options.setInitialDirectory(getFilesDir().getParentFile().getAbsolutePath());

        FilePickerCallback callback = new FilePickerCallback() {
            @Override
            public void onFilesSelected(@NotNull List<? extends File> files) {
                boolean isDirectory = files.get(0).isDirectory();
                if (files.size() > 1 || isDirectory) {
                    new MaterialAlertDialogBuilder(AppSettings.this)
                            .setTitle(R.string.app_settings_select_an_action)
                            .setSingleChoiceItems(new String[]{getString(R.string.common_word_delete)}, -1, (actionDialog, which) -> {
                                new MaterialAlertDialogBuilder(AppSettings.this)
                                        .setTitle(isDirectory ? R.string.app_settings_delete_folder_title : R.string.app_settings_delete_file_title)
                                        .setMessage(isDirectory ? R.string.app_settings_delete_folder_permanently_message : R.string.app_settings_delete_file_permanently_message)
                                        .setPositiveButton(R.string.common_word_delete, (deleteConfirmationDialog, pressedButton) -> {
                                            for (File file : files) {
                                                FileUtil.deleteFile(file.getAbsolutePath());
                                                deleteConfirmationDialog.dismiss();
                                            }
                                        })
                                        .setNegativeButton(R.string.common_word_cancel, null)
                                        .show();
                                actionDialog.dismiss();
                            })
                            .show();
                } else {
                    new MaterialAlertDialogBuilder(AppSettings.this)
                            .setTitle(R.string.app_settings_select_an_action)
                            .setSingleChoiceItems(new String[]{getString(R.string.common_word_edit), getString(R.string.common_word_delete)}, -1, (actionDialog, which) -> {
                                switch (which) {
                                    case 0 -> {
                                        Intent intent = new Intent(getApplicationContext(), SrcCodeEditor.class);
                                        intent.putExtra("title", Uri.fromFile(files.get(0)).getLastPathSegment());
                                        intent.putExtra("content", files.get(0).getAbsolutePath());
                                        intent.putExtra("xml", "");
                                        startActivity(intent);
                                    }
                                    case 1 -> new MaterialAlertDialogBuilder(AppSettings.this)
                                            .setTitle(R.string.app_settings_delete_file_title)
                                            .setMessage(R.string.app_settings_delete_file_permanently_message)
                                            .setPositiveButton(R.string.common_word_delete, (deleteDialog, pressedButton) ->
                                                    FileUtil.deleteFile(files.get(0).getAbsolutePath()))
                                            .setNegativeButton(R.string.common_word_cancel, null)
                                            .show();
                                }
                                actionDialog.dismiss();
                            })
                            .show();
                }
            }
        };

        new FilePickerDialogFragment(options, callback).show(getSupportFragmentManager(), "file_picker");
    }

    private void signApkFileDialog() {
        boolean[] isAPKSelected = {false};
        MaterialAlertDialogBuilder apkPathDialog = new MaterialAlertDialogBuilder(this);
        apkPathDialog.setTitle(R.string.title_sign_apk_with_testkey);

        DialogSelectApkToSignBinding binding = DialogSelectApkToSignBinding.inflate(getLayoutInflater());
        View testkey_root = binding.getRoot();
        TextView apk_path_txt = binding.apkPathTxt;

        binding.selectFile.setOnClickListener(v -> {
            FilePickerOptions options = new FilePickerOptions();
            options.setExtensions(new String[]{"apk"});
            FilePickerCallback callback = new FilePickerCallback() {
                @Override
                public void onFileSelected(File file) {
                    isAPKSelected[0] = true;
                    apk_path_txt.setText(file.getAbsolutePath());
                }
            };
            FilePickerDialogFragment dialog = new FilePickerDialogFragment(options, callback);
            dialog.show(getSupportFragmentManager(), "file_picker");
        });

        apkPathDialog.setPositiveButton(R.string.common_word_continue, (v, which) -> {
            if (!isAPKSelected[0]) {
                SketchwareUtil.toast(getString(R.string.app_settings_select_apk_to_sign), Toast.LENGTH_SHORT);
                shakeView(binding.selectFile);
                return;
            }
            String input_apk_path = Helper.getText(apk_path_txt);
            String output_apk_file_name = Uri.fromFile(new File(input_apk_path)).getLastPathSegment();
            String output_apk_path = new File(Environment.getExternalStorageDirectory(),
                    "khstudio/signed_apk/" + output_apk_file_name).getAbsolutePath();

            if (new File(output_apk_path).exists()) {
                MaterialAlertDialogBuilder confirmOverwrite = new MaterialAlertDialogBuilder(this);
                confirmOverwrite.setIcon(R.drawable.color_save_as_new_96);
                confirmOverwrite.setTitle(R.string.common_word_file_exists);
                confirmOverwrite.setMessage(getString(R.string.app_settings_signed_apk_exists_overwrite, output_apk_file_name));

                confirmOverwrite.setNegativeButton(R.string.common_word_cancel, null);
                confirmOverwrite.setPositiveButton(R.string.common_word_overwrite, (view, which1) -> {
                    v.dismiss();
                    signApkFileWithDialog(input_apk_path, output_apk_path, true,
                            null, null, null, null);
                });
                confirmOverwrite.show();
            } else {
                signApkFileWithDialog(input_apk_path, output_apk_path, true,
                        null, null, null, null);
            }
        });

        apkPathDialog.setNegativeButton(R.string.common_word_cancel, null);

        apkPathDialog.setView(testkey_root);
        apkPathDialog.setCancelable(false);
        apkPathDialog.show();
    }

    private void signApkFileWithDialog(String inputApkPath, String outputApkPath, boolean useTestkey, String keyStorePath, String keyStorePassword, String keyStoreKeyAlias, String keyPassword) {
        View building_root = getLayoutInflater().inflate(R.layout.build_progress_msg_box, null, false);
        LinearLayout layout_quiz = building_root.findViewById(R.id.layout_quiz);
        TextView tv_progress = building_root.findViewById(R.id.tv_progress);

        ScrollView scroll_view = new ScrollView(this);
        TextView tv_log = new TextView(this);
        scroll_view.addView(tv_log);
        layout_quiz.addView(scroll_view);

        tv_progress.setText(R.string.app_settings_signing_apk);

        AlertDialog building_dialog = new MaterialAlertDialogBuilder(this)
                .setView(building_root)
                .create();

        ApkSigner signer = new ApkSigner();
        new Thread() {
            @Override
            public void run() {
                super.run();

                ApkSigner.LogCallback callback = line -> runOnUiThread(() ->
                        tv_log.setText(Helper.getText(tv_log) + line));

                if (useTestkey) {
                    signer.signWithTestKey(inputApkPath, outputApkPath, callback);
                } else {
                    signer.signWithKeyStore(inputApkPath, outputApkPath,
                            keyStorePath, keyStorePassword, keyStoreKeyAlias, keyPassword, callback);
                }

                runOnUiThread(() -> {
                    if (ApkSigner.LogCallback.errorCount.get() == 0) {
                        building_dialog.dismiss();
                        SketchwareUtil.toast(getString(R.string.app_settings_signed_apk_saved_to,
                                        Uri.fromFile(new File(outputApkPath)).getLastPathSegment()),
                                Toast.LENGTH_LONG);
                    } else {
                        tv_progress.setText(R.string.app_settings_error_check_log);
                    }
                });
            }
        }.start();

        building_dialog.show();
    }

    private SharedPreferences getKhPrefs() {
        return getSharedPreferences("khstudio_settings", Context.MODE_PRIVATE);
    }

    private void showEditorPrefsDialog() {
        SharedPreferences prefs = getKhPrefs();
        String[] options = {
                "Font size: " + prefs.getInt("editor_font_size", 14) + " sp",
                "Tab size: " + prefs.getInt("editor_tab_size", 4) + " spaces",
                "Word wrap: " + (prefs.getBoolean("editor_word_wrap", false) ? "ON" : "OFF"),
                "Line numbers: " + (prefs.getBoolean("editor_line_numbers", true) ? "ON" : "OFF"),
                "Auto-indent: " + (prefs.getBoolean("editor_auto_indent", true) ? "ON" : "OFF")
        };

        new MaterialAlertDialogBuilder(this)
                .setTitle("Editor & Code Style")
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0 -> {
                            int current = prefs.getInt("editor_font_size", 14);
                            int next = switch (current) {
                                case 12 -> 14;
                                case 14 -> 16;
                                case 16 -> 18;
                                default -> 12;
                            };
                            prefs.edit().putInt("editor_font_size", next).apply();
                            SketchwareUtil.toast("Font size set to " + next + " sp", Toast.LENGTH_SHORT);
                        }
                        case 1 -> {
                            int current = prefs.getInt("editor_tab_size", 4);
                            int next = current == 4 ? 2 : 4;
                            prefs.edit().putInt("editor_tab_size", next).apply();
                            SketchwareUtil.toast("Tab size set to " + next + " spaces", Toast.LENGTH_SHORT);
                        }
                        case 2 -> {
                            boolean next = !prefs.getBoolean("editor_word_wrap", false);
                            prefs.edit().putBoolean("editor_word_wrap", next).apply();
                            SketchwareUtil.toast("Word wrap: " + (next ? "ON" : "OFF"), Toast.LENGTH_SHORT);
                        }
                        case 3 -> {
                            boolean next = !prefs.getBoolean("editor_line_numbers", true);
                            prefs.edit().putBoolean("editor_line_numbers", next).apply();
                            SketchwareUtil.toast("Line numbers: " + (next ? "ON" : "OFF"), Toast.LENGTH_SHORT);
                        }
                        case 4 -> {
                            boolean next = !prefs.getBoolean("editor_auto_indent", true);
                            prefs.edit().putBoolean("editor_auto_indent", next).apply();
                            SketchwareUtil.toast("Auto-indent: " + (next ? "ON" : "OFF"), Toast.LENGTH_SHORT);
                        }
                    }
                    showEditorPrefsDialog();
                })
                .setPositiveButton("Done", null)
                .show();
    }

    private void showSyntaxThemeDialog() {
        SharedPreferences prefs = getKhPrefs();
        String[] themes = {"Follow App Theme", "Dark Luxury", "Dracula", "Monokai", "GitHub Light"};
        int current = prefs.getInt("editor_syntax_theme", 0);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Editor Syntax Theme")
                .setSingleChoiceItems(themes, current, (dialog, which) -> {
                    prefs.edit().putInt("editor_syntax_theme", which).apply();
                    SketchwareUtil.toast("Syntax theme: " + themes[which], Toast.LENGTH_SHORT);
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showGitConfigDialog() {
        SharedPreferences prefs = getKhPrefs();
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText usernameInput = new EditText(this);
        usernameInput.setHint("GitHub username (auto-filled on test)");
        usernameInput.setText(prefs.getString("git_username", ""));
        usernameInput.setSingleLine(true);
        layout.addView(usernameInput);

        EditText branchInput = new EditText(this);
        branchInput.setHint("Default branch (e.g. main)");
        branchInput.setText(prefs.getString("git_default_branch", "main"));
        branchInput.setSingleLine(true);
        layout.addView(branchInput);

        EditText tokenInput = new EditText(this);
        tokenInput.setHint("GitHub Personal Access Token (PAT)");
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tokenInput.setText(prefs.getString("git_token", ""));
        tokenInput.setSingleLine(true);
        layout.addView(tokenInput);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Git & GitHub Configuration")
                .setView(layout)
                .setPositiveButton(R.string.common_word_save, (d, w) -> {
                    String username = usernameInput.getText().toString().trim();
                    String branch = branchInput.getText().toString().trim();
                    String token = tokenInput.getText().toString().trim();
                    prefs.edit()
                            .putString("git_username", username)
                            .putString("git_default_branch", branch.isEmpty() ? "main" : branch)
                            .putString("git_token", token)
                            .apply();
                    SketchwareUtil.toast("Git settings saved", Toast.LENGTH_SHORT);
                })
                .setNeutralButton("Test Connection", null)
                .setNegativeButton(R.string.common_word_cancel, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            String token = tokenInput.getText().toString().trim();
            if (token.isEmpty()) {
                SketchwareUtil.toast("Enter GitHub Personal Access Token first", Toast.LENGTH_SHORT);
                return;
            }
            v.setEnabled(false);
            testGitHubConnection(token, usernameInput, v);
        }));

        dialog.show();
    }

    private void testGitHubConnection(String token, EditText usernameInput, View testButton) {
        SketchwareUtil.toast("Testing GitHub connection...", Toast.LENGTH_SHORT);
        new Thread(() -> {
            java.net.HttpURLConnection conn = null;
            try {
                java.net.URL url = new java.net.URL("https://api.github.com/user");
                conn = (java.net.HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("User-Agent", "KHStudio-Code");

                int code = conn.getResponseCode();
                java.io.InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (is != null) {
                    try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(is))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            sb.append(line);
                        }
                    }
                }

                String finalResult = sb.toString();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    testButton.setEnabled(true);
                    if (code >= 200 && code < 300) {
                        try {
                            org.json.JSONObject json = new org.json.JSONObject(finalResult);
                            String login = json.optString("login", "");
                            if (!login.isEmpty()) {
                                usernameInput.setText(login);
                                getKhPrefs().edit().putString("git_username", login).apply();
                            }
                            String msg = login.isEmpty() ? "Connected to GitHub (HTTP " + code + ")" : "Connected as @" + login;
                            SketchwareUtil.toast(msg, Toast.LENGTH_LONG);
                        } catch (Exception e) {
                            SketchwareUtil.toast("Connected to GitHub (HTTP " + code + ")", Toast.LENGTH_SHORT);
                        }
                    } else if (code == 401) {
                        SketchwareUtil.toast("Invalid or expired token (HTTP 401)", Toast.LENGTH_LONG);
                    } else {
                        SketchwareUtil.toast("GitHub error: HTTP " + code, Toast.LENGTH_LONG);
                    }
                });
            } catch (Exception e) {
                String err = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    testButton.setEnabled(true);
                    SketchwareUtil.toast("Connection failed: " + err, Toast.LENGTH_LONG);
                });
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }).start();
    }

    private void showKeymapDialog() {
        SharedPreferences prefs = getKhPrefs();
        String[] actions = {"Save File", "Autocomplete", "Run / Build APK", "Format Code"};
        String[] keys = {"key_save", "key_autocomplete", "key_build", "key_format"};
        String[] defaults = {"Ctrl+S", "Ctrl+Space", "F9", "Ctrl+Alt+L"};

        String[] items = new String[actions.length];
        for (int i = 0; i < actions.length; i++) {
            items[i] = actions[i] + "  —  " + prefs.getString(keys[i], defaults[i]);
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Keyboard Shortcuts")
                .setItems(items, (dialog, which) -> {
                    EditText input = new EditText(this);
                    input.setText(prefs.getString(keys[which], defaults[which]));
                    input.setHint("e.g. " + defaults[which]);
                    int pad = (int) (20 * getResources().getDisplayMetrics().density);
                    LinearLayout wrap = new LinearLayout(this);
                    wrap.setPadding(pad, pad / 2, pad, 0);
                    wrap.addView(input, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Shortcut: " + actions[which])
                            .setView(wrap)
                            .setPositiveButton(R.string.common_word_save, (d, w) -> {
                                String val = input.getText().toString().trim();
                                prefs.edit().putString(keys[which], val.isEmpty() ? defaults[which] : val).apply();
                                showKeymapDialog();
                            })
                            .setNegativeButton(R.string.common_word_cancel, null)
                            .show();
                })
                .setPositiveButton("Done", null)
                .show();
    }

    private void showBackupPrefsDialog() {
        SharedPreferences prefs = getKhPrefs();
        boolean autoBackup = prefs.getBoolean("auto_backup_before_build", false);
        String backupDir = prefs.getString("backup_export_dir", "/.khstudio/backups");

        String[] items = {
                "Auto-backup (.khs) before build: " + (autoBackup ? "ON" : "OFF"),
                "Export folder: " + backupDir
        };

        new MaterialAlertDialogBuilder(this)
                .setTitle(".khs Backup Preferences")
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        boolean next = !autoBackup;
                        prefs.edit().putBoolean("auto_backup_before_build", next).apply();
                        SketchwareUtil.toast("Auto-backup: " + (next ? "ON" : "OFF"), Toast.LENGTH_SHORT);
                        showBackupPrefsDialog();
                    } else {
                        EditText input = new EditText(this);
                        input.setText(backupDir);
                        int pad = (int) (20 * getResources().getDisplayMetrics().density);
                        LinearLayout wrap = new LinearLayout(this);
                        wrap.setPadding(pad, pad / 2, pad, 0);
                        wrap.addView(input, new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("Default Export Folder")
                                .setView(wrap)
                                .setPositiveButton(R.string.common_word_save, (d, w) -> {
                                    String val = input.getText().toString().trim();
                                    prefs.edit().putString("backup_export_dir", val.isEmpty() ? "/.khstudio/backups" : val).apply();
                                    showBackupPrefsDialog();
                                })
                                .setNegativeButton(R.string.common_word_cancel, null)
                                .show();
                    }
                })
                .setPositiveButton("Done", null)
                .show();
    }

    private void clearBuildCacheDialog() {
        long sizeBytes = getFolderSize(getCacheDir());
        File extCache = getExternalCacheDir();
        if (extCache != null) {
            sizeBytes += getFolderSize(extCache);
        }
        String sizeMb = String.format(java.util.Locale.US, "%.2f MB", sizeBytes / (1024f * 1024f));

        new MaterialAlertDialogBuilder(this)
                .setTitle("Clear Build Cache")
                .setMessage("Remove temporary cache files (" + sizeMb + ")? Your projects in .khstudio/ will not be deleted.")
                .setPositiveButton("Clear", (dialog, which) -> {
                    deleteDirContents(getCacheDir());
                    if (extCache != null) {
                        deleteDirContents(extCache);
                    }
                    SketchwareUtil.toast("Build cache cleared", Toast.LENGTH_SHORT);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private long getFolderSize(File dir) {
        if (dir == null || !dir.exists()) return 0L;
        long total = 0L;
        File[] files = dir.listFiles();
        if (files == null) return 0L;
        for (File f : files) {
            total += f.isDirectory() ? getFolderSize(f) : f.length();
        }
        return total;
    }

    private void deleteDirContents(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                deleteDirContents(f);
            }
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    private class ActivityLauncher implements View.OnClickListener {
        private final Intent launchIntent;
        private Pair<String, String> optionalExtra;

        ActivityLauncher(Class<? extends BaseAppCompatActivity> activityClass) {
            launchIntent = new Intent(getApplicationContext(), activityClass);
        }

        ActivityLauncher(Class<? extends BaseAppCompatActivity> activityClass, Pair<String, String> optionalExtra) {
            this(activityClass);
            this.optionalExtra = optionalExtra;
        }

        @Override
        public void onClick(View v) {
            if (optionalExtra != null) {
                launchIntent.putExtra(optionalExtra.first, optionalExtra.second);
            }
            startActivity(launchIntent);
        }
    }
}
