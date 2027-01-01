package pro.sketchware.khstudio.git;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.text.TextUtils;
import android.widget.CheckBox;
import android.widget.EditText;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import mod.hilal.saif.activities.tools.AppSettings;

public class ProjectGitDialogHelper {

    public static void show(Activity activity, String scId, String appName) {
        SharedPreferences gitPrefs = activity.getSharedPreferences("khstudio_git_projects", Context.MODE_PRIVATE);
        SharedPreferences globalPrefs = activity.getSharedPreferences("khstudio_settings", Context.MODE_PRIVATE);

        String repo = gitPrefs.getString("scid_to_repo:" + scId, "").trim();
        String defaultBranch = globalPrefs.getString("git_default_branch", "main").trim();
        if (defaultBranch.isEmpty()) defaultBranch = "main";
        String branch = gitPrefs.getString("scid_to_branch:" + scId, defaultBranch).trim();
        String token = globalPrefs.getString("git_token", "").trim();

        File dir = resolveProjectDir(gitPrefs, scId);
        boolean isGit = LocalGitManager.isRepo(dir);
        String title = (appName == null || appName.isEmpty() ? "Project " + scId : appName) + " • Git";

        if (token.isEmpty()) {
            new MaterialAlertDialogBuilder(activity)
                    .setTitle(title)
                    .setMessage("GitHub token belum diisi di Settings. Buka Settings → Tools & Integration → Git & GitHub dulu.")
                    .setPositiveButton("Open Settings", (d, w) -> activity.startActivity(new Intent(activity, AppSettings.class)))
                    .setNegativeButton("Close", null)
                    .show();
            return;
        }

        List<String> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        if (repo.isEmpty()) {
            items.add("Create & Share on GitHub");
            actions.add(() -> showCreateRepoDialog(activity, scId, appName, branch, token, dir));

            items.add("Link to GitHub repository (owner/repo)");
            actions.add(() -> showLinkRepoDialog(activity, scId, appName, branch));
        } else {
            String cloneUrl = "https://github.com/" + repo + ".git";
            String htmlUrl = "https://github.com/" + repo;

            if (!isGit) {
                items.add("Git Init & Connect Remote (" + repo + ")");
                actions.add(() -> runTask(activity, "Init Git repo...", () -> LocalGitManager.initAndLink(dir, cloneUrl, branch)));
            } else {
                items.add("Git Status (changed files)");
                actions.add(() -> runStatus(activity, dir, title));

                items.add("Commit All Changes");
                actions.add(() -> showCommitDialog(activity, dir, title));

                items.add("Push to GitHub (" + branch + ")");
                final String targetBranch = branch;
                actions.add(() -> runTask(activity, "Pushing to origin/" + targetBranch + "...",
                        () -> LocalGitManager.push(activity, dir, cloneUrl, targetBranch)));

                items.add("Pull from GitHub");
                actions.add(() -> runTask(activity, "Pulling latest changes...",
                        () -> LocalGitManager.pull(activity, dir)));

                items.add("Branches (switch / create)");
                actions.add(() -> showBranchDialog(activity, dir, scId, appName, branch));

                items.add("Commit History (last 20)");
                actions.add(() -> runLog(activity, dir, title));
            }

            items.add("Set local folder path");
            actions.add(() -> showFolderDialog(activity, scId, dir));

            items.add("Open on GitHub");
            actions.add(() -> activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl))));

            items.add("Unlink repository (" + repo + ")");
            actions.add(() -> {
                gitPrefs.edit()
                        .remove("repo_to_scid:" + repo)
                        .remove("scid_to_repo:" + scId)
                        .remove("scid_to_branch:" + scId)
                        .apply();
                Toast.makeText(activity, "Unlinked " + repo, Toast.LENGTH_SHORT).show();
            });
        }

        new MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setItems(items.toArray(new String[0]), (d, which) -> actions.get(which).run())
                .setNegativeButton("Close", null)
                .show();
    }

    private static File resolveProjectDir(SharedPreferences prefs, String scId) {
        String custom = prefs.getString("scid_to_dir:" + scId, "").trim();
        if (!custom.isEmpty()) return new File(custom);
        File ext = Environment.getExternalStorageDirectory();
        File[] candidates = new File[]{
                new File(ext, ".khstudio/data/" + scId),
                new File(ext, ".sketchware/data/" + scId),
                new File(ext, ".sketchware/mysc/" + scId),
                new File(ext, "Sketchware/data/" + scId)
        };
        for (File c : candidates) {
            if (c.exists()) return c;
        }
        return candidates[0];
    }

    private static void showCreateRepoDialog(Activity activity, String scId, String appName, String defaultBranch, String token, File dir) {
        SharedPreferences gitPrefs = activity.getSharedPreferences("khstudio_git_projects", Context.MODE_PRIVATE);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        String suggested = (appName == null ? "app-" + scId : appName).replaceAll("[^A-Za-z0-9._-]+", "-").replaceAll("^-+|-+$", "");
        if (suggested.isEmpty()) suggested = "project-" + scId;

        EditText nameInput = new EditText(activity);
        nameInput.setHint("Repository name");
        nameInput.setText(suggested);
        nameInput.setSingleLine(true);
        wrap.addView(nameInput);

        EditText descInput = new EditText(activity);
        descInput.setHint("Description (optional)");
        descInput.setSingleLine(true);
        wrap.addView(descInput);

        CheckBox privateBox = new CheckBox(activity);
        privateBox.setText("Private repository");
        privateBox.setChecked(false);
        wrap.addView(privateBox);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Share on GitHub")
                .setView(wrap)
                .setPositiveButton("Create & Share", (d, w) -> {
                    String repoName = nameInput.getText().toString().trim();
                    String desc = descInput.getText().toString().trim();
                    boolean isPrivate = privateBox.isChecked();
                    if (repoName.isEmpty()) {
                        Toast.makeText(activity, "Nama repository tidak boleh kosong", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Toast.makeText(activity, "Creating " + repoName + " on GitHub...", Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        HttpURLConnection conn = null;
                        try {
                            JSONObject payload = new JSONObject();
                            payload.put("name", repoName);
                            payload.put("description", desc);
                            payload.put("private", isPrivate);
                            payload.put("auto_init", false);

                            conn = (HttpURLConnection) new URL("https://api.github.com/user/repos").openConnection();
                            conn.setRequestMethod("POST");
                            conn.setConnectTimeout(15000);
                            conn.setReadTimeout(20000);
                            conn.setDoOutput(true);
                            conn.setRequestProperty("Accept", "application/vnd.github+json");
                            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                            conn.setRequestProperty("User-Agent", "KHStudio-Code");
                            conn.setRequestProperty("Authorization", "Bearer " + token);

                            byte[] outBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
                            try (OutputStream os = conn.getOutputStream()) {
                                os.write(outBytes);
                            }

                            int code = conn.getResponseCode();
                            InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
                            StringBuilder sb = new StringBuilder();
                            if (is != null) {
                                try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                                    String line;
                                    while ((line = br.readLine()) != null) sb.append(line);
                                }
                            }
                            if (code < 200 || code >= 300) {
                                String errMsg = "HTTP " + code;
                                try {
                                    JSONObject errJson = new JSONObject(sb.toString());
                                    if (errJson.has("message")) errMsg += ": " + errJson.optString("message");
                                } catch (Exception ignored) {}
                                throw new Exception(errMsg);
                            }

                            JSONObject created = new JSONObject(sb.toString());
                            String fullName = created.optString("full_name", "");
                            String cloneUrl = created.optString("clone_url", "https://github.com/" + fullName + ".git");
                            String targetBranch = created.optString("default_branch", defaultBranch);
                            if (targetBranch.isEmpty()) targetBranch = "main";

                            gitPrefs.edit()
                                    .putString("repo_to_scid:" + fullName, scId)
                                    .putString("scid_to_repo:" + scId, fullName)
                                    .putString("scid_to_branch:" + scId, targetBranch)
                                    .apply();

                            final androidx.appcompat.app.AlertDialog[] progressRef = new androidx.appcompat.app.AlertDialog[1];
                            final android.widget.TextView[] statusRef = new android.widget.TextView[1];

                            String initMsg;
                            try {
                                updateShareProgress(activity, progressRef, statusRef, "1/3 Init Git lokal & remote...");
                                LocalGitManager.initAndLink(dir, cloneUrl, targetBranch);

                                updateShareProgress(activity, progressRef, statusRef, "2/3 Commit semua file project...");
                                LocalGitManager.commitAll(activity, dir, "Initial commit from KHStudio Code");

                                updateShareProgress(activity, progressRef, statusRef, "3/3 Push ke GitHub...");
                                LocalGitManager.push(activity, dir, cloneUrl, targetBranch);

                                initMsg = "Repo created & pushed!\n\n" + fullName + " (" + targetBranch + ")";
                            } catch (Exception pushEx) {
                                initMsg = "Repo created & linked: " + fullName + "\n\nNote: auto push skipped (" + pushEx.getMessage() + "). You can Push manually from the Git menu.";
                            }

                            final String finalMsg = initMsg;
                            activity.runOnUiThread(() -> {
                                if (progressRef[0] != null && progressRef[0].isShowing()) {
                                    progressRef[0].dismiss();
                                }
                                if (activity.isFinishing() || activity.isDestroyed()) return;
                                new MaterialAlertDialogBuilder(activity)
                                        .setTitle("GitHub Share")
                                        .setMessage(finalMsg)
                                        .setPositiveButton("OK", null)
                                        .show();
                            });
                        } catch (Exception e) {
                            String errMsg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                            if (errMsg.contains("422")) {
                                showResult(activity, "Repo Sudah Ada", "Nama repo ini sudah dipakai di akun GitHub kamu. Gunakan nama repo lain, atau langsung tautkan/push ke repo yang sudah ada.");
                            } else {
                                showResult(activity, "Create Repo Failed", errMsg);
                            }
                        } finally {
                            if (conn != null) conn.disconnect();
                        }
                    }).start();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void updateShareProgress(
            Activity activity,
            androidx.appcompat.app.AlertDialog[] dialogRef,
            android.widget.TextView[] textRef,
            String statusText) {
        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            if (dialogRef[0] == null) {
                float d = activity.getResources().getDisplayMetrics().density;
                android.widget.LinearLayout row = new android.widget.LinearLayout(activity);
                row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                int pad = (int) (20 * d);
                row.setPadding(pad, pad, pad, pad);

                android.widget.ProgressBar pb = new android.widget.ProgressBar(activity);
                row.addView(pb, new android.widget.LinearLayout.LayoutParams(
                        (int) (32 * d), (int) (32 * d)));

                android.widget.TextView tv = new android.widget.TextView(activity);
                tv.setText(statusText);
                tv.setTextSize(14f);
                android.widget.LinearLayout.LayoutParams tvLp = new android.widget.LinearLayout.LayoutParams(
                        0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                tvLp.leftMargin = (int) (16 * d);
                row.addView(tv, tvLp);

                textRef[0] = tv;
                dialogRef[0] = new MaterialAlertDialogBuilder(activity)
                        .setTitle("Sharing to GitHub")
                        .setView(row)
                        .setCancelable(false)
                        .create();
                dialogRef[0].show();
            } else if (textRef[0] != null) {
                textRef[0].setText(statusText);
            }
        });
    }

    private static void showLinkRepoDialog(Activity activity, String scId, String appName, String defaultBranch) {
        SharedPreferences gitPrefs = activity.getSharedPreferences("khstudio_git_projects", Context.MODE_PRIVATE);
        SharedPreferences globalPrefs = activity.getSharedPreferences("khstudio_settings", Context.MODE_PRIVATE);
        String user = globalPrefs.getString("git_username", "").trim();

        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        EditText repoInput = new EditText(activity);
        repoInput.setHint("owner/repo (e.g. " + (user.isEmpty() ? "username" : user) + "/MyApp)");
        repoInput.setSingleLine(true);
        wrap.addView(repoInput);

        EditText branchInput = new EditText(activity);
        branchInput.setHint("Branch (default: " + defaultBranch + ")");
        branchInput.setText(defaultBranch);
        branchInput.setSingleLine(true);
        wrap.addView(branchInput);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Link GitHub Repo")
                .setView(wrap)
                .setPositiveButton("Link", (d, w) -> {
                    String repo = repoInput.getText().toString().trim();
                    String br = branchInput.getText().toString().trim();
                    if (repo.isEmpty() || !repo.contains("/")) {
                        Toast.makeText(activity, "Format harus owner/repo", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    gitPrefs.edit()
                            .putString("repo_to_scid:" + repo, scId)
                            .putString("scid_to_repo:" + scId, repo)
                            .putString("scid_to_branch:" + scId, br.isEmpty() ? "main" : br)
                            .apply();
                    Toast.makeText(activity, "Linked to " + repo, Toast.LENGTH_SHORT).show();
                    show(activity, scId, appName);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void showFolderDialog(Activity activity, String scId, File currentDir) {
        SharedPreferences gitPrefs = activity.getSharedPreferences("khstudio_git_projects", Context.MODE_PRIVATE);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        EditText input = new EditText(activity);
        input.setText(currentDir.getAbsolutePath());
        wrap.addView(input);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Local Folder (ID " + scId + ")")
                .setView(wrap)
                .setPositiveButton("Save", (d, w) -> {
                    String path = input.getText().toString().trim();
                    if (!path.isEmpty()) {
                        gitPrefs.edit().putString("scid_to_dir:" + scId, path).apply();
                        Toast.makeText(activity, "Folder path updated", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void showCommitDialog(Activity activity, File dir, String title) {
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        EditText input = new EditText(activity);
        input.setHint("Commit message (e.g. feat: update UI)");
        wrap.addView(input);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Commit • " + title)
                .setView(wrap)
                .setPositiveButton("Commit", (d, w) -> {
                    String msg = input.getText().toString().trim();
                    runTask(activity, "Committing changes...", () -> LocalGitManager.commitAll(activity, dir, msg));
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void showBranchDialog(Activity activity, File dir, String scId, String appName, String currentBranch) {
        SharedPreferences gitPrefs = activity.getSharedPreferences("khstudio_git_projects", Context.MODE_PRIVATE);
        new Thread(() -> {
            try {
                List<String> branches = LocalGitManager.listBranches(dir);
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    List<String> options = new ArrayList<>(branches);
                    options.add("+ Create new branch");
                    new MaterialAlertDialogBuilder(activity)
                            .setTitle("Branches (current: " + currentBranch + ")")
                            .setItems(options.toArray(new String[0]), (d, which) -> {
                                if (which == branches.size()) {
                                    showCreateBranchDialog(activity, dir, scId, appName);
                                } else {
                                    String target = branches.get(which);
                                    runTask(activity, "Switching to " + target + "...", () -> {
                                        LocalGitManager.checkoutBranch(dir, target, false);
                                        gitPrefs.edit().putString("scid_to_branch:" + scId, target).apply();
                                        return "Switched to branch " + target;
                                    });
                                }
                            })
                            .setNegativeButton("Close", null)
                            .show();
                });
            } catch (Exception e) {
                showResult(activity, "Git Error", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            }
        }).start();
    }

    private static void showCreateBranchDialog(Activity activity, File dir, String scId, String appName) {
        SharedPreferences gitPrefs = activity.getSharedPreferences("khstudio_git_projects", Context.MODE_PRIVATE);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        EditText input = new EditText(activity);
        input.setHint("New branch name (e.g. feat/new-ui)");
        input.setSingleLine(true);
        wrap.addView(input);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Create Branch")
                .setView(wrap)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    runTask(activity, "Creating branch " + name + "...", () -> {
                        LocalGitManager.checkoutBranch(dir, name, true);
                        gitPrefs.edit().putString("scid_to_branch:" + scId, name).apply();
                        return "Created & switched to " + name;
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void runStatus(Activity activity, File dir, String title) {
        new Thread(() -> {
            try {
                LocalGitManager.StatusResult st = LocalGitManager.getStatus(dir);
                String branch = LocalGitManager.getCurrentBranch(dir);
                StringBuilder sb = new StringBuilder();
                sb.append("Branch: ").append(branch).append("\n");
                sb.append("Path: ").append(dir.getAbsolutePath()).append("\n\n");
                if (st.totalChanges() == 0) {
                    sb.append("Working tree clean.");
                } else {
                    appendList(sb, "Modified", st.modified);
                    appendList(sb, "Added", st.added);
                    appendList(sb, "Untracked", st.untracked);
                    appendList(sb, "Removed", st.removed);
                    appendList(sb, "Missing", st.missing);
                }
                showResult(activity, "Status • " + title, sb.toString().trim());
            } catch (Exception e) {
                showResult(activity, "Git Error", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            }
        }).start();
    }

    private static void runLog(Activity activity, File dir, String title) {
        new Thread(() -> {
            try {
                List<String> logs = LocalGitManager.getRecentLog(dir, 20);
                String msg = logs.isEmpty() ? "No commits yet." : TextUtils.join("\n\n", logs);
                showResult(activity, "History • " + title, msg);
            } catch (Exception e) {
                showResult(activity, "Git Error", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            }
        }).start();
    }

    private interface GitTask {
        String run() throws Exception;
    }

    private static void runTask(Activity activity, String loadingMsg, GitTask task) {
        Toast.makeText(activity, loadingMsg, Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                String res = task.run();
                showResult(activity, "Git Result", res);
            } catch (Exception e) {
                showResult(activity, "Git Error", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            }
        }).start();
    }

    private static void showResult(Activity activity, String title, String msg) {
        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            new MaterialAlertDialogBuilder(activity)
                    .setTitle(title)
                    .setMessage(msg)
                    .setPositiveButton("OK", null)
                    .show();
        });
    }

    private static void appendList(StringBuilder sb, String label, List<String> list) {
        if (list.isEmpty()) return;
        sb.append(label).append(" (").append(list.size()).append("):\n");
        int max = Math.min(list.size(), 15);
        for (int i = 0; i < max; i++) {
            sb.append("• ").append(list.get(i)).append("\n");
        }
        if (list.size() > max) {
            sb.append("... and ").append(list.size() - max).append(" more\n");
        }
        sb.append("\n");
    }
}
