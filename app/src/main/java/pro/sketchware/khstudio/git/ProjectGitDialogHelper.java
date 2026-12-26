package pro.sketchware.khstudio.git;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.text.TextUtils;
import android.widget.EditText;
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
        return candidates[1];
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
