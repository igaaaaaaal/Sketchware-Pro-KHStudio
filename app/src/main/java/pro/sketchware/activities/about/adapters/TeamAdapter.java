package pro.sketchware.activities.about.adapters;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Locale;

import a.a.a.UiUtils;
import pro.sketchware.R;
import pro.sketchware.activities.about.models.AboutResponseModel;
import pro.sketchware.khstudio.ide.KhStudioTheme;

public class TeamAdapter extends RecyclerView.Adapter<TeamAdapter.ViewHolder> {

    private final ArrayList<AboutResponseModel.TeamMember> team;
    private final int coreCount;
    private final int contributorCount;

    public TeamAdapter(ArrayList<AboutResponseModel.TeamMember> data) {
        this.team = data != null ? data : new ArrayList<>();
        int core = 0;
        int contrib = 0;
        for (AboutResponseModel.TeamMember m : this.team) {
            if (m != null && m.isCoreTeamMember()) {
                core++;
            } else if (m != null) {
                contrib++;
            }
        }
        this.coreCount = core;
        this.contributorCount = contrib;
    }

    @Override
    @NonNull
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        Context ctx = parent.getContext();
        int dp1 = KhStudioTheme.dp(ctx, 1);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Section header (label + member count pill)
        LinearLayout headerRow = new LinearLayout(ctx);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvSectionTitle = new TextView(ctx);
        tvSectionTitle.setTextColor(KhStudioTheme.textMuted(ctx));
        tvSectionTitle.setTextSize(10.5f);
        tvSectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvSectionTitle.setLetterSpacing(0.08f);
        headerRow.addView(tvSectionTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvSectionCount = new TextView(ctx);
        tvSectionCount.setTextSize(9.5f);
        tvSectionCount.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvSectionCount.setPadding(
                KhStudioTheme.dp(ctx, 7),
                KhStudioTheme.dp(ctx, 2),
                KhStudioTheme.dp(ctx, 7),
                KhStudioTheme.dp(ctx, 2));
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countLp.setMarginStart(KhStudioTheme.dp(ctx, 8));
        headerRow.addView(tvSectionCount, countLp);

        root.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Member card
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setMinimumHeight(KhStudioTheme.dp(ctx, 64));
        card.setPadding(
                KhStudioTheme.dp(ctx, 12),
                KhStudioTheme.dp(ctx, 11),
                KhStudioTheme.dp(ctx, 12),
                KhStudioTheme.dp(ctx, 11));
        card.setClickable(true);
        card.setFocusable(true);

        // Inside-card vertical accent pill
        View leftAccent = new View(ctx);
        LinearLayout.LayoutParams accentLp = new LinearLayout.LayoutParams(
                KhStudioTheme.dp(ctx, 3), KhStudioTheme.dp(ctx, 28));
        accentLp.setMarginEnd(KhStudioTheme.dp(ctx, 10));
        card.addView(leftAccent, accentLp);

        // Monogram avatar box
        FrameLayout avatarBox = new FrameLayout(ctx);
        int avatarSize = KhStudioTheme.dp(ctx, 42);
        LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(avatarSize, avatarSize);
        avatarLp.setMarginEnd(KhStudioTheme.dp(ctx, 12));

        TextView tvInitials = new TextView(ctx);
        tvInitials.setTextSize(13.5f);
        tvInitials.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvInitials.setGravity(Gravity.CENTER);
        avatarBox.addView(tvInitials, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        card.addView(avatarBox, avatarLp);

        // Name + role column
        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout nameRow = new LinearLayout(ctx);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvName = new TextView(ctx);
        tvName.setTextColor(KhStudioTheme.textPrimary(ctx));
        tvName.setTextSize(14.5f);
        tvName.setTypeface(Typeface.DEFAULT_BOLD);
        tvName.setSingleLine(true);
        tvName.setEllipsize(TextUtils.TruncateAt.END);
        nameRow.addView(tvName, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvCoreBadge = new TextView(ctx);
        tvCoreBadge.setText("CORE");
        tvCoreBadge.setTextSize(8.5f);
        tvCoreBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvCoreBadge.setPadding(
                KhStudioTheme.dp(ctx, 5),
                KhStudioTheme.dp(ctx, 1),
                KhStudioTheme.dp(ctx, 5),
                KhStudioTheme.dp(ctx, 1));
        tvCoreBadge.setTextColor(KhStudioTheme.blueText(ctx));
        tvCoreBadge.setBackground(KhStudioTheme.roundRect(
                KhStudioTheme.blueBg(ctx),
                KhStudioTheme.blueBorder(ctx),
                dp1,
                KhStudioTheme.dp(ctx, 99)));
        LinearLayout.LayoutParams coreLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        coreLp.setMarginStart(KhStudioTheme.dp(ctx, 6));
        nameRow.addView(tvCoreBadge, coreLp);

        textCol.addView(nameRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvDesc = new TextView(ctx);
        tvDesc.setTextColor(KhStudioTheme.textSecondary(ctx));
        tvDesc.setTextSize(11.5f);
        tvDesc.setSingleLine(true);
        tvDesc.setEllipsize(TextUtils.TruncateAt.END);
        tvDesc.setPadding(0, KhStudioTheme.dp(ctx, 2), 0, 0);
        textCol.addView(tvDesc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMarginEnd(KhStudioTheme.dp(ctx, 8));
        card.addView(textCol, colLp);

        // Status pill
        LinearLayout statusPill = new LinearLayout(ctx);
        statusPill.setOrientation(LinearLayout.HORIZONTAL);
        statusPill.setGravity(Gravity.CENTER_VERTICAL);
        statusPill.setPadding(
                KhStudioTheme.dp(ctx, 8),
                KhStudioTheme.dp(ctx, 3),
                KhStudioTheme.dp(ctx, 8),
                KhStudioTheme.dp(ctx, 3));

        View statusDot = new View(ctx);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                KhStudioTheme.dp(ctx, 5), KhStudioTheme.dp(ctx, 5));
        dotLp.setMarginEnd(KhStudioTheme.dp(ctx, 5));
        statusPill.addView(statusDot, dotLp);

        TextView tvStatus = new TextView(ctx);
        tvStatus.setTextSize(9.5f);
        tvStatus.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        statusPill.addView(tvStatus, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        card.addView(statusPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return new ViewHolder(root, headerRow, tvSectionTitle, tvSectionCount,
                card, leftAccent, avatarBox, tvInitials, tvName, tvCoreBadge,
                tvDesc, statusPill, statusDot, tvStatus);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Context ctx = holder.itemView.getContext();
        AboutResponseModel.TeamMember member = team.get(position);
        int dp1 = KhStudioTheme.dp(ctx, 1);
        int dp99 = KhStudioTheme.dp(ctx, 99);

        String name = member.getMemberUsername() != null ? member.getMemberUsername().trim() : "";
        String desc = member.getDescription() != null ? member.getDescription() : "";
        boolean isCore = member.isCoreTeamMember();
        boolean isActive = member.isActive();

        // Section header
        boolean isTitled = position == 0 || !member.getTitle().equals(team.get(position - 1).getTitle());
        if (isTitled) {
            holder.headerRow.setVisibility(View.VISIBLE);
            holder.headerRow.setPadding(
                    KhStudioTheme.dp(ctx, 4),
                    position == 0 ? KhStudioTheme.dp(ctx, 4) : KhStudioTheme.dp(ctx, 18),
                    KhStudioTheme.dp(ctx, 4),
                    KhStudioTheme.dp(ctx, 8));
            holder.tvSectionTitle.setText(member.getTitle().toUpperCase(Locale.US));
            holder.tvSectionCount.setText(String.valueOf(isCore ? coreCount : contributorCount));
            int cBg = isCore ? KhStudioTheme.blueBg(ctx) : KhStudioTheme.greenBg(ctx);
            int cBorder = isCore ? KhStudioTheme.blueBorder(ctx) : KhStudioTheme.greenBorder(ctx);
            int cText = isCore ? KhStudioTheme.blueText(ctx) : KhStudioTheme.greenText(ctx);
            holder.tvSectionCount.setTextColor(cText);
            holder.tvSectionCount.setBackground(KhStudioTheme.roundRect(cBg, cBorder, dp1, dp99));
        } else {
            holder.headerRow.setVisibility(View.GONE);
        }

        // Card surface + margin
        LinearLayout.LayoutParams cardLp = (LinearLayout.LayoutParams) holder.card.getLayoutParams();
        cardLp.bottomMargin = position == getItemCount() - 1 ? 0 : KhStudioTheme.dp(ctx, 8);
        holder.card.setLayoutParams(cardLp);
        holder.card.setBackground(KhStudioTheme.rippleRect(
                ctx,
                KhStudioTheme.surface(ctx),
                isCore ? KhStudioTheme.blueBorder(ctx) : KhStudioTheme.border(ctx),
                dp1,
                KhStudioTheme.dp(ctx, 16)));

        // Left accent bar
        int accentColor;
        if (isCore) {
            accentColor = KhStudioTheme.accent(ctx);
        } else if (isActive) {
            accentColor = KhStudioTheme.greenText(ctx);
        } else {
            accentColor = MaterialColors.getColor(holder.leftAccent, R.attr.colorOnAmberContainer);
        }
        GradientDrawable accentBar = new GradientDrawable();
        accentBar.setShape(GradientDrawable.RECTANGLE);
        accentBar.setCornerRadius(dp99);
        accentBar.setColor(accentColor);
        holder.leftAccent.setBackground(accentBar);

        // Tonal monogram avatar
        int avatarBg;
        int avatarBorder;
        int avatarText;
        if (isCore) {
            avatarBg = KhStudioTheme.blueBg(ctx);
            avatarBorder = KhStudioTheme.blueBorder(ctx);
            avatarText = KhStudioTheme.blueText(ctx);
        } else {
            int variant = Math.abs(name.hashCode()) % 3;
            switch (variant) {
                case 0:
                    avatarBg = KhStudioTheme.cyanBg(ctx);
                    avatarBorder = KhStudioTheme.cyanBorder(ctx);
                    avatarText = KhStudioTheme.cyanText(ctx);
                    break;
                case 1:
                    avatarBg = KhStudioTheme.blueBg(ctx);
                    avatarBorder = KhStudioTheme.blueBorder(ctx);
                    avatarText = KhStudioTheme.blueText(ctx);
                    break;
                default:
                    avatarBg = KhStudioTheme.greenBg(ctx);
                    avatarBorder = KhStudioTheme.greenBorder(ctx);
                    avatarText = KhStudioTheme.greenText(ctx);
                    break;
            }
        }
        holder.avatarBox.setBackground(KhStudioTheme.roundRect(
                avatarBg, avatarBorder, dp1, KhStudioTheme.dp(ctx, 12)));
        holder.tvInitials.setText(buildInitials(name));
        holder.tvInitials.setTextColor(avatarText);

        // Name & role
        holder.tvName.setText(name);
        holder.tvCoreBadge.setVisibility(isCore ? View.VISIBLE : View.GONE);
        holder.tvDesc.setText(desc);

        // Status pill
        int sBg;
        int sBorder;
        int sText;
        if (isActive) {
            holder.tvStatus.setText(R.string.common_word_active);
            sBg = KhStudioTheme.greenBg(ctx);
            sBorder = KhStudioTheme.greenBorder(ctx);
            sText = KhStudioTheme.greenText(ctx);
        } else {
            holder.tvStatus.setText(R.string.common_word_inactive);
            sBg = MaterialColors.getColor(holder.tvStatus, R.attr.colorAmberContainer);
            sText = MaterialColors.getColor(holder.tvStatus, R.attr.colorOnAmberContainer);
            sBorder = sText;
        }
        holder.statusPill.setBackground(KhStudioTheme.roundRect(sBg, sBorder, dp1, dp99));
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(sText);
        holder.statusDot.setBackground(dot);
        holder.tvStatus.setTextColor(sText);

        holder.card.setOnClickListener(view -> openMemberGithubProfile(view.getContext(), name));
    }

    private String buildInitials(String name) {
        if (name == null) return "?";
        String trimmed = name.trim();
        if (trimmed.isEmpty()) return "?";
        String[] parts = trimmed.split("\\s+");
        if (parts.length >= 2) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.US);
        }
        if (trimmed.length() >= 2) {
            return trimmed.substring(0, 2).toUpperCase(Locale.US);
        }
        return trimmed.toUpperCase(Locale.US);
    }

    private void openMemberGithubProfile(Context context, String username) {
        if (TextUtils.isEmpty(username)) return;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.setData(Uri.parse("https://github.com/" + Uri.encode(username.trim())));
            context.startActivity(intent);
        } catch (Exception e) {
            showGoogleChromeNotice(context);
        }
    }

    private void showGoogleChromeNotice(Context context) {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(context);
        dialog.setIcon(R.drawable.chrome_96);
        dialog.setTitle(R.string.title_compatible_chrome_browser);
        dialog.setMessage(R.string.message_compatible_chrome_brower);
        dialog.setPositiveButton(R.string.common_word_ok, (v, which) -> {
            if (!UiUtils.a()) {
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setData(Uri.parse("market://details?id=com.android.chrome"));
                context.startActivity(intent);
                v.dismiss();
            }
        });
        dialog.setNegativeButton(R.string.common_word_cancel, null);
        dialog.show();
    }

    @Override
    public int getItemCount() {
        return team.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final LinearLayout headerRow;
        final TextView tvSectionTitle;
        final TextView tvSectionCount;
        final LinearLayout card;
        final View leftAccent;
        final FrameLayout avatarBox;
        final TextView tvInitials;
        final TextView tvName;
        final TextView tvCoreBadge;
        final TextView tvDesc;
        final LinearLayout statusPill;
        final View statusDot;
        final TextView tvStatus;

        public ViewHolder(
                @NonNull View itemView,
                LinearLayout headerRow,
                TextView tvSectionTitle,
                TextView tvSectionCount,
                LinearLayout card,
                View leftAccent,
                FrameLayout avatarBox,
                TextView tvInitials,
                TextView tvName,
                TextView tvCoreBadge,
                TextView tvDesc,
                LinearLayout statusPill,
                View statusDot,
                TextView tvStatus) {
            super(itemView);
            this.headerRow = headerRow;
            this.tvSectionTitle = tvSectionTitle;
            this.tvSectionCount = tvSectionCount;
            this.card = card;
            this.leftAccent = leftAccent;
            this.avatarBox = avatarBox;
            this.tvInitials = tvInitials;
            this.tvName = tvName;
            this.tvCoreBadge = tvCoreBadge;
            this.tvDesc = tvDesc;
            this.statusPill = statusPill;
            this.statusDot = statusDot;
            this.tvStatus = tvStatus;
        }
    }
}
