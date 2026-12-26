package pro.sketchware.khstudio.git;

import android.content.Context;
import android.content.SharedPreferences;

import org.eclipse.jgit.api.CreateBranchCommand;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.PullResult;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.transport.PushResult;
import org.eclipse.jgit.transport.RemoteRefUpdate;
import org.eclipse.jgit.transport.URIish;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;

import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;

public class LocalGitManager {

    private static final String DEFAULT_GITIGNORE = String.join("\n",
            "*.jks",
            "*.keystore",
            "*.apk",
            "*.aab",
            "local.properties",
            "build/",
            ".gradle/",
            ""
    );

    public static boolean isRepo(File dir) {
        return dir != null && new File(dir, ".git").isDirectory();
    }

    public static void ensureGitIgnore(File dir) throws Exception {
        File gi = new File(dir, ".gitignore");
        if (!gi.exists()) {
            try (FileWriter fw = new FileWriter(gi)) {
                fw.write(DEFAULT_GITIGNORE);
            }
        }
    }

    private static UsernamePasswordCredentialsProvider getCreds(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences("khstudio_settings", Context.MODE_PRIVATE);
        String user = prefs.getString("git_username", "token").trim();
        String token = prefs.getString("git_token", "").trim();
        if (token.isEmpty()) return null;
        return new UsernamePasswordCredentialsProvider(user.isEmpty() ? "x-access-token" : user, token);
    }

    public static String initAndLink(File dir, String remoteUrl, String branch) throws Exception {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Cannot create directory: " + dir.getAbsolutePath());
        }
        ensureGitIgnore(dir);
        try (Git git = isRepo(dir) ? Git.open(dir) : Git.init().setDirectory(dir).setInitialBranch(branch).call()) {
            if (remoteUrl != null && !remoteUrl.trim().isEmpty()) {
                StoredConfig config = git.getRepository().getConfig();
                config.setString("remote", "origin", "url", remoteUrl.trim());
                config.setString("remote", "origin", "fetch", "+refs/heads/*:refs/remotes/origin/*");
                config.save();
            }
            return "Initialized Git repo (" + branch + ")";
        }
    }

    public static String cloneRepo(Context ctx, String remoteUrl, File targetDir, String branch) throws Exception {
        var cmd = Git.cloneRepository()
                .setURI(remoteUrl)
                .setDirectory(targetDir)
                .setCredentialsProvider(getCreds(ctx));
        if (branch != null && !branch.trim().isEmpty()) {
            cmd.setBranch(branch.trim());
        }
        try (Git git = cmd.call()) {
            return "Cloned " + git.getRepository().getBranch();
        }
    }

    public static String getCurrentBranch(File dir) throws Exception {
        try (Git git = Git.open(dir)) {
            return git.getRepository().getBranch();
        }
    }

    public static List<String> listBranches(File dir) throws Exception {
        List<String> out = new ArrayList<>();
        try (Git git = Git.open(dir)) {
            for (Ref ref : git.branchList().call()) {
                String name = ref.getName();
                out.add(name.replace("refs/heads/", ""));
            }
        }
        return out;
    }

    public static void checkoutBranch(File dir, String branchName, boolean createIfMissing) throws Exception {
        try (Git git = Git.open(dir)) {
            List<String> existing = listBranches(dir);
            if (existing.contains(branchName)) {
                git.checkout().setName(branchName).call();
            } else if (createIfMissing) {
                git.checkout()
                        .setCreateBranch(true)
                        .setName(branchName)
                        .setUpstreamMode(CreateBranchCommand.SetupUpstreamMode.SET_UPSTREAM)
                        .call();
            } else {
                throw new IllegalArgumentException("Branch not found: " + branchName);
            }
        }
    }

    public static StatusResult getStatus(File dir) throws Exception {
        try (Git git = Git.open(dir)) {
            Status s = git.status().call();
            return new StatusResult(
                    new ArrayList<>(s.getAdded()),
                    new ArrayList<>(s.getModified()),
                    new ArrayList<>(s.getUntracked()),
                    new ArrayList<>(s.getRemoved()),
                    new ArrayList<>(s.getMissing())
            );
        }
    }

    public static String commitAll(Context ctx, File dir, String message) throws Exception {
        ensureGitIgnore(dir);
        SharedPreferences prefs = ctx.getSharedPreferences("khstudio_settings", Context.MODE_PRIVATE);
        String user = prefs.getString("git_username", "KHStudio User").trim();
        String email = user.isEmpty() ? "khstudio@local" : user + "@users.noreply.github.com";

        try (Git git = Git.open(dir)) {
            git.add().addFilepattern(".").call();
            git.add().addFilepattern(".").setUpdate(true).call();
            RevCommit commit = git.commit()
                    .setMessage(message.trim().isEmpty() ? "Update from KHStudio Code" : message.trim())
                    .setAuthor(user.isEmpty() ? "KHStudio User" : user, email)
                    .call();
            return commit.abbreviate(7).name() + " - " + commit.getShortMessage();
        }
    }

    public static String push(Context ctx, File dir, String remoteUrl, String branch) throws Exception {
        try (Git git = Git.open(dir)) {
            if (remoteUrl != null && !remoteUrl.trim().isEmpty()) {
                git.remoteSetUrl().setRemoteName("origin").setRemoteUri(new URIish(remoteUrl.trim())).call();
            }
            var cmd = git.push()
                    .setRemote("origin")
                    .setCredentialsProvider(getCreds(ctx));
            if (branch != null && !branch.trim().isEmpty()) {
                cmd.add(branch.trim());
            }
            StringBuilder sb = new StringBuilder();
            for (PushResult pr : cmd.call()) {
                for (RemoteRefUpdate upd : pr.getRemoteUpdates()) {
                    sb.append(upd.getRemoteName()).append(": ").append(upd.getStatus()).append("\n");
                }
            }
            return sb.length() == 0 ? "Push completed" : sb.toString().trim();
        }
    }

    public static String pull(Context ctx, File dir) throws Exception {
        try (Git git = Git.open(dir)) {
            PullResult result = git.pull()
                    .setCredentialsProvider(getCreds(ctx))
                    .call();
            return result.isSuccessful()
                    ? "Pull success (" + result.getMergeResult().getMergeStatus() + ")"
                    : "Pull finished with issues";
        }
    }

    public static List<String> getRecentLog(File dir, int limit) throws Exception {
        List<String> logs = new ArrayList<>();
        try (Git git = Git.open(dir)) {
            for (RevCommit c : git.log().setMaxCount(limit).call()) {
                logs.add(c.abbreviate(7).name() + " • " + c.getShortMessage() + " (" + c.getAuthorIdent().getName() + ")");
            }
        }
        return logs;
    }

    public static class StatusResult {
        public final List<String> added;
        public final List<String> modified;
        public final List<String> untracked;
        public final List<String> removed;
        public final List<String> missing;

        public StatusResult(List<String> added, List<String> modified, List<String> untracked, List<String> removed, List<String> missing) {
            this.added = added;
            this.modified = modified;
            this.untracked = untracked;
            this.removed = removed;
            this.missing = missing;
        }

        public int totalChanges() {
            return added.size() + modified.size() + untracked.size() + removed.size() + missing.size();
        }
    }
}
