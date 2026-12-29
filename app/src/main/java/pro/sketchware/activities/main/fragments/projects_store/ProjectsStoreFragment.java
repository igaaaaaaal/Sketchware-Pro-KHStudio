package pro.sketchware.activities.main.fragments.projects_store;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import androidx.core.widget.NestedScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import mod.hilal.saif.activities.tools.AppSettings;
import pro.sketchware.khstudio.git.LocalGitManager;

public class ProjectsStoreFragment extends Fragment {

    private LinearLayout listContainer;
    private TextView statusText;
    private ProgressBar progressBar;
    private Button refreshButton;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Context ctx = requireContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int pad = (int) (16 * d);
        int sm = (int) (8 * d);
        int bottomPad = (int) (96 * d);

        NestedScrollView scroll = new NestedScrollView(ctx);
        scroll.setClipToPadding(false);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll, (v, insets) -> {
            androidx.core.graphics.Insets sysBars = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars());
            float d = ctx.getResources().getDisplayMetrics().density;
            v.setPadding(
                    sysBars.left,
                    sysBars.top + (int) (8 * d),
                    sysBars.right,
                    sysBars.bottom + (int) (88 * d));
            return insets;
        });
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(colorBg());

        LinearLayout rootContainer = new LinearLayout(ctx);
        rootContainer.setOrientation(LinearLayout.VERTICAL);
        rootContainer.setPadding(pad, pad, pad, bottomPad);
        scroll.addView(rootContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleWrap = new LinearLayout(ctx);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        header.addView(titleWrap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(ctx);
        title.setText("GitHub Hub");
        title.setTextColor(colorTextPrimary());
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleWrap.addView(title);

        statusText = new TextView(ctx);
        statusText.setText("Local Git (JGit) & GitHub sync");
        statusText.setTextColor(colorTextSecondary());
        statusText.setTextSize(12f);
        titleWrap.addView(statusText);

        refreshButton = new Button(ctx);
        refreshButton.setText("Refresh");
        refreshButton.setAllCaps(false);
        refreshButton.setTextColor(colorTextPrimary());
        refreshButton.setBackground(roundRect(colorBtnBg(), 10 * d, colorBtnStroke(), 1 * d));
        refreshButton.setOnClickListener(v -> loadGitHubState());
        header.addView(refreshButton);

        rootContainer.addView(header);

        progressBar = new ProgressBar(ctx);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.gravity = Gravity.CENTER_HORIZONTAL;
        pbLp.topMargin = pad;
        rootContainer.addView(progressBar, pbLp);

        listContainer = new LinearLayout(ctx);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listLp.topMargin = sm;
        rootContainer.addView(listContainer, listLp);

        return scroll;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadGitHubState();
    }

    private SharedPreferences getKhPrefs() {
        return requireContext().getSharedPreferences("khstudio_settings", Context.MODE_PRIVATE);
    }

    private SharedPreferences getProjectGitPrefs() {
        return requireContext().getSharedPreferences("khstudio_git_projects", Context.MODE_PRIVATE);
    }

    private File resolveProjectDir(String scId) {
        String custom = getProjectGitPrefs().getString("scid_to_dir:" + scId, "").trim();
        if (!custom.isEmpty()) {
            return new File(custom);
        }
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

    private void loadGitHubState() {
        if (!isAdded() || listContainer == null) return;
        listContainer.removeAllViews();

        SharedPreferences prefs = getKhPrefs();
        String token = prefs.getString("git_token", "").trim();
        String username = prefs.getString("git_username", "").trim();

        if (token.isEmpty()) {
            progressBar.setVisibility(View.GONE);
            refreshButton.setVisibility(View.GONE);
            statusText.setText("Not connected");
            showConnectCard();
            return;
        }

        refreshButton.setVisibility(View.VISIBLE);
        statusText.setText(username.isEmpty() ? "Loading repositories..." : "@" + username + " • Loading...");
        fetchRepositories(token, username);
    }

    private void showConnectCard() {
        Context ctx = requireContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int pad = (int) (20 * d);
        int sm = (int) (10 * d);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(roundRect(colorCard(), 16 * d, colorStroke(), 1 * d));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = pad;
        listContainer.addView(card, cardLp);

        TextView heading = new TextView(ctx);
        heading.setText("Connect GitHub Account");
        heading.setTextColor(colorTextPrimary());
        heading.setTextSize(17f);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(heading);

        TextView desc = new TextView(ctx);
        desc.setText("Add your GitHub Personal Access Token in Settings to view repositories and run full local Git (commit, push, pull, branch, log).");
        desc.setTextColor(colorTextSecondary());
        desc.setTextSize(13f);
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(0, sm, 0, pad);
        card.addView(desc);

        Button btn = new Button(ctx);
        btn.setText("Open Settings");
        btn.setAllCaps(false);
        btn.setTextColor(colorAccentBtnText());
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setBackground(roundRect(0xFFE6C27A, 12 * d, 0xFFE6C27A, 0));
        btn.setOnClickListener(v -> startActivity(new Intent(ctx, AppSettings.class)));
        card.addView(btn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void fetchRepositories(String token, String username) {
        progressBar.setVisibility(View.VISIBLE);
        refreshButton.setEnabled(false);

        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://api.github.com/user/repos?sort=updated&per_page=50");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(12000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("User-Agent", "KHStudio-Code");

                int code = conn.getResponseCode();
                InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (is != null) {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            sb.append(line);
                        }
                    }
                }
                String body = sb.toString();

                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> {
                    if (!isAdded()) return;
                    progressBar.setVisibility(View.GONE);
                    refreshButton.setEnabled(true);
                    listContainer.removeAllViews();

                    if (code >= 200 && code < 300) {
                        try {
                            JSONArray arr = new JSONArray(body);
                            String prefix = username.isEmpty() ? "" : "@" + username + " • ";
                            statusText.setText(prefix + arr.length() + " repositories");
                            if (arr.length() == 0) {
                                addMessageCard("No repositories found in this GitHub account.");
                                return;
                            }
                            for (int i = 0; i < arr.length(); i++) {
                                addRepoCard(arr.getJSONObject(i));
                            }
                        } catch (Exception e) {
                            statusText.setText("Parse error");
                            addMessageCard("Failed to parse GitHub response: " + e.getMessage());
                        }
                    } else if (code == 401) {
                        statusText.setText("Token expired / invalid");
                        showConnectCard();
                    } else {
                        statusText.setText("GitHub error (HTTP " + code + ")");
                        addMessageCard("Unable to load repositories (HTTP " + code + "). Check your token permissions.");
                    }
                });
            } catch (Exception e) {
                String err = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> {
                    if (!isAdded()) return;
                    progressBar.setVisibility(View.GONE);
                    refreshButton.setEnabled(true);
                    statusText.setText("Connection error");
                    listContainer.removeAllViews();
                    addMessageCard("Failed to reach GitHub: " + err);
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void addMessageCard(String message) {
        Context ctx = requireContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int pad = (int) (16 * d);

        TextView tv = new TextView(ctx);
        tv.setText(message);
        tv.setTextColor(colorTextSecondary());
        tv.setTextSize(13f);
        tv.setPadding(pad, pad, pad, pad);
        tv.setBackground(roundRect(colorCard(), 14 * d, colorStroke(), 1 * d));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (8 * d);
        listContainer.addView(tv, lp);
    }

    private void addRepoCard(JSONObject repo) {
        Context ctx = requireContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int pad = (int) (14 * d);

        String fullName = repo.optString("full_name", "unknown/repo");
        String defaultBranch = repo.optString("default_branch", "main");
        String htmlUrl = repo.optString("html_url", "");
        String cloneUrl = repo.optString("clone_url", htmlUrl);
        String language = repo.optString("language", "");
        boolean isPrivate = repo.optBoolean("private", false);
        String linkedScId = getProjectGitPrefs().getString("repo_to_scid:" + fullName, "");
        String activeBranch = linkedScId.isEmpty()
                ? defaultBranch
                : getProjectGitPrefs().getString("scid_to_branch:" + linkedScId, defaultBranch);
        boolean hasLocalGit = !linkedScId.isEmpty() && LocalGitManager.isRepo(resolveProjectDir(linkedScId));

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(android.view.Gravity.CENTER_VERTICAL);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(roundRect(colorCard(), 14 * d, linkedScId.isEmpty() ? colorStroke() : colorAccent(), 1 * d));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = (int) (10 * d);
        listContainer.addView(card, cardLp);

        int iconSize = (int) (36 * d);
        android.widget.ImageView iconView = new android.widget.ImageView(ctx);
        int icRes = ctx.getResources().getIdentifier("ic_github", "drawable", ctx.getPackageName());
        if (icRes != 0) {
            iconView.setImageResource(icRes);
            iconView.setColorFilter(linkedScId.isEmpty() ? colorTextPrimary() : colorAccent());
        }
        int iconPad = (int) (7 * d);
        iconView.setPadding(iconPad, iconPad, iconPad, iconPad);
        iconView.setBackground(roundRect(linkedScId.isEmpty() ? (colorTextSecondary() & 0x00FFFFFF) | 0x1A000000 : (colorAccent() & 0x00FFFFFF) | 0x22000000, 10 * d, 0, 0));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.rightMargin = (int) (12 * d);
        card.addView(iconView, iconLp);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView nameView = new TextView(ctx);
        nameView.setText(fullName);
        nameView.setTextColor(colorTextPrimary());
        nameView.setTextSize(14.5f);
        nameView.setTypeface(Typeface.DEFAULT_BOLD);
        nameView.setSingleLine(true);
        nameView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        textCol.addView(nameView);

        StringBuilder meta = new StringBuilder();
        meta.append(isPrivate ? "Private" : "Public");
        meta.append(" • ").append(activeBranch);
        if (!language.isEmpty() && !"null".equals(language)) {
            meta.append(" • ").append(language);
        }
        if (!linkedScId.isEmpty()) {
            meta.append(" • ID ").append(linkedScId).append(hasLocalGit ? " (.git OK)" : " (not init)");
        }

        TextView metaView = new TextView(ctx);
        metaView.setText(meta.toString());
        metaView.setTextColor(linkedScId.isEmpty() ? colorTextSecondary() : colorAccent());
        metaView.setTextSize(12f);
        metaView.setPadding(0, (int) (4 * d), 0, 0);
        textCol.addView(metaView);

        TextView chevron = new TextView(ctx);
        chevron.setText("›");
        chevron.setTextSize(22f);
        chevron.setTextColor(colorTextSecondary());
        chevron.setPadding((int) (8 * d), 0, (int) (2 * d), 0);
        card.addView(chevron);

        card.setOnClickListener(v -> showRepoActionsDialog(fullName, activeBranch, htmlUrl, cloneUrl, linkedScId));
    }

    private void showRepoActionsDialog(String fullName, String activeBranch, String htmlUrl, String cloneUrl, String linkedScId) {
        Context ctx = requireContext();
        List<String> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        if (linkedScId.isEmpty()) {
            items.add("Link to local project (sc_id)");
            actions.add(() -> showLinkProjectDialog(fullName, activeBranch));
        } else {
            File dir = resolveProjectDir(linkedScId);
            boolean isGit = LocalGitManager.isRepo(dir);

            if (!isGit) {
                items.add("Git Init & Connect Remote");
                actions.add(() -> runGitTask("Init Git repo...", () -> LocalGitManager.initAndLink(dir, cloneUrl, activeBranch)));
            } else {
                items.add("Git Status (changed files)");
                actions.add(() -> runGitStatus(dir, fullName));

                items.add("Commit All Changes");
                actions.add(() -> showCommitDialog(dir, fullName));

                items.add("Push to GitHub (" + activeBranch + ")");
                actions.add(() -> runGitTask("Pushing to origin/" + activeBranch + "...",
                        () -> LocalGitManager.push(requireContext(), dir, cloneUrl, activeBranch)));

                items.add("Pull from GitHub");
                actions.add(() -> runGitTask("Pulling latest changes...",
                        () -> LocalGitManager.pull(requireContext(), dir)));

                items.add("Branches (switch / create)");
                actions.add(() -> showBranchDialog(dir, linkedScId, activeBranch));

                items.add("Commit History (last 20)");
                actions.add(() -> runGitLog(dir, fullName));
            }

            items.add("Set local folder path");
            actions.add(() -> showFolderPathDialog(linkedScId, dir));

            items.add("Unlink from project ID " + linkedScId);
            actions.add(() -> {
                getProjectGitPrefs().edit()
                        .remove("repo_to_scid:" + fullName)
                        .remove("scid_to_repo:" + linkedScId)
                        .remove("scid_to_branch:" + linkedScId)
                        .apply();
                Toast.makeText(ctx, "Unlinked " + fullName, Toast.LENGTH_SHORT).show();
                loadGitHubState();
            });
        }

        items.add("Open repository (in-app)");
        actions.add(() -> {
            String ghToken = ctx.getSharedPreferences("khstudio_settings", Context.MODE_PRIVATE).getString("git_token", "");
            pro.sketchware.khstudio.git.KhStudioRepoBrowserDialog.show(ctx, fullName, "", ghToken);
        });

        items.add("Copy clone URL");
        actions.add(() -> {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Git Clone URL", cloneUrl));
                Toast.makeText(ctx, "Clone URL copied", Toast.LENGTH_SHORT).show();
            }
        });

        if (!htmlUrl.isEmpty()) {
            items.add("Open in browser");
            actions.add(() -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl))));
        }

        new MaterialAlertDialogBuilder(ctx)
                .setTitle(fullName)
                .setItems(items.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .setNegativeButton("Close", null)
                .show();
    }

    private void showLinkProjectDialog(String fullName, String defaultBranch) {
        Context ctx = requireContext();
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        EditText input = new EditText(ctx);
        input.setHint("Local Project ID (e.g. 602)");
        input.setSingleLine(true);
        wrap.addView(input);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Link " + fullName)
                .setView(wrap)
                .setPositiveButton("Link", (d, w) -> {
                    String scId = input.getText().toString().trim();
                    if (scId.isEmpty()) {
                        Toast.makeText(ctx, "Enter a project ID first", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    getProjectGitPrefs().edit()
                            .putString("repo_to_scid:" + fullName, scId)
                            .putString("scid_to_repo:" + scId, fullName)
                            .putString("scid_to_branch:" + scId, defaultBranch)
                            .apply();
                    Toast.makeText(ctx, "Linked to project ID " + scId, Toast.LENGTH_SHORT).show();
                    loadGitHubState();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showFolderPathDialog(String scId, File currentDir) {
        Context ctx = requireContext();
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        EditText input = new EditText(ctx);
        input.setHint("/storage/emulated/0/.sketchware/data/" + scId);
        input.setText(currentDir.getAbsolutePath());
        wrap.addView(input);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Local Folder (ID " + scId + ")")
                .setView(wrap)
                .setPositiveButton("Save", (d, w) -> {
                    String path = input.getText().toString().trim();
                    if (!path.isEmpty()) {
                        getProjectGitPrefs().edit().putString("scid_to_dir:" + scId, path).apply();
                        Toast.makeText(ctx, "Folder path updated", Toast.LENGTH_SHORT).show();
                        loadGitHubState();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showCommitDialog(File dir, String fullName) {
        Context ctx = requireContext();
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        EditText input = new EditText(ctx);
        input.setHint("Commit message (e.g. feat: update UI)");
        wrap.addView(input);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Commit • " + fullName)
                .setView(wrap)
                .setPositiveButton("Commit", (d, w) -> {
                    String msg = input.getText().toString().trim();
                    runGitTask("Committing changes...", () -> LocalGitManager.commitAll(requireContext(), dir, msg));
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showBranchDialog(File dir, String scId, String currentBranch) {
        progressBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                List<String> branches = LocalGitManager.listBranches(dir);
                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> {
                    if (!isAdded()) return;
                    progressBar.setVisibility(View.GONE);
                    List<String> options = new ArrayList<>(branches);
                    options.add("+ Create new branch");

                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Branches (current: " + currentBranch + ")")
                            .setItems(options.toArray(new String[0]), (d, which) -> {
                                if (which == branches.size()) {
                                    showCreateBranchDialog(dir, scId);
                                } else {
                                    String target = branches.get(which);
                                    runGitTask("Switching to " + target + "...", () -> {
                                        LocalGitManager.checkoutBranch(dir, target, false);
                                        getProjectGitPrefs().edit().putString("scid_to_branch:" + scId, target).apply();
                                        return "Switched to branch " + target;
                                    });
                                }
                            })
                            .setNegativeButton("Close", null)
                            .show();
                });
            } catch (Exception e) {
                showAsyncError(e);
            }
        }).start();
    }

    private void showCreateBranchDialog(File dir, String scId) {
        Context ctx = requireContext();
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(pad, pad / 2, pad, 0);

        EditText input = new EditText(ctx);
        input.setHint("New branch name (e.g. feat/new-ui)");
        input.setSingleLine(true);
        wrap.addView(input);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Create Branch")
                .setView(wrap)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    runGitTask("Creating branch " + name + "...", () -> {
                        LocalGitManager.checkoutBranch(dir, name, true);
                        getProjectGitPrefs().edit().putString("scid_to_branch:" + scId, name).apply();
                        return "Created & switched to " + name;
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void runGitStatus(File dir, String fullName) {
        progressBar.setVisibility(View.VISIBLE);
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
                showResultDialog("Status • " + fullName, sb.toString().trim());
            } catch (Exception e) {
                showAsyncError(e);
            }
        }).start();
    }

    private void runGitLog(File dir, String fullName) {
        progressBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                List<String> logs = LocalGitManager.getRecentLog(dir, 20);
                String msg = logs.isEmpty() ? "No commits yet." : TextUtils.join("\n\n", logs);
                showResultDialog("History • " + fullName, msg);
            } catch (Exception e) {
                showAsyncError(e);
            }
        }).start();
    }

    private interface GitTask {
        String run() throws Exception;
    }

    private void runGitTask(String loadingMsg, GitTask task) {
        progressBar.setVisibility(View.VISIBLE);
        Toast.makeText(requireContext(), loadingMsg, Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                String result = task.run();
                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> {
                    if (!isAdded()) return;
                    progressBar.setVisibility(View.GONE);
                    showResultDialog("Git Result", result);
                    loadGitHubState();
                });
            } catch (Exception e) {
                showAsyncError(e);
            }
        }).start();
    }

    private void showResultDialog(String title, String message) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> {
            if (!isAdded()) return;
            progressBar.setVisibility(View.GONE);
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(title)
                    .setMessage(message)
                    .setPositiveButton("OK", null)
                    .show();
        });
    }

    private void showAsyncError(Exception e) {
        String err = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        showResultDialog("Git Error", err);
    }

    private void appendList(StringBuilder sb, String label, List<String> list) {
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

    private boolean isDarkMode() {
        int mode = requireContext().getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    private int colorBg() { return isDarkMode() ? 0xFF0A0E17 : 0xFFF7F9FC; }
    private int colorCard() { return isDarkMode() ? 0xFF101726 : 0xFFFFFFFF; }
    private int colorStroke() { return isDarkMode() ? 0xFF26334D : 0xFFDCE3EE; }
    private int colorTextPrimary() { return isDarkMode() ? 0xFFF3F6FA : 0xFF111827; }
    private int colorTextSecondary() { return isDarkMode() ? 0xFF8FA0B5 : 0xFF5A6577; }
    private int colorBtnBg() { return isDarkMode() ? 0xFF172033 : 0xFFEBF0F7; }
    private int colorBtnStroke() { return isDarkMode() ? 0xFF2B3852 : 0xFFCDD6E4; }
    private int colorAccent() { return isDarkMode() ? 0xFFE6C27A : 0xFFB88424; }
    private int colorAccentBtnText() { return 0xFF0A0E17; }

    private GradientDrawable roundRect(int fill, float radius, int stroke, float strokeWidth) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(radius);
        if (strokeWidth > 0) {
            gd.setStroke((int) strokeWidth, stroke);
        }
        return gd;
    }
}
