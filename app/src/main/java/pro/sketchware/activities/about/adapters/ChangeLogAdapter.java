package pro.sketchware.activities.about.adapters;

import static pro.sketchware.utility.UI.advancedCorners;
import static pro.sketchware.utility.UI.shadAnim;

import android.annotation.SuppressLint;
import android.content.Context;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import pro.sketchware.khstudio.ide.KhStudioTheme;
import android.text.util.Linkify;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import pro.sketchware.activities.about.models.AboutResponseModel;
import pro.sketchware.databinding.AboutChangelogBinding;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;

public class ChangeLogAdapter extends RecyclerView.Adapter<ChangeLogAdapter.ViewHolder> {

    private final ArrayList<AboutResponseModel.ChangeLogs> changelog;
    private final Set<Integer> showingAdditionalInfoPositions = new HashSet<>();

    public ChangeLogAdapter(ArrayList<AboutResponseModel.ChangeLogs> data) {
        changelog = data;
    }

    @Override
    @NonNull
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        AboutChangelogBinding binding = AboutChangelogBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    private static final Pattern BRAND_PATTERN = Pattern.compile(
            "(?i)(https?://\\S+)|\\bsketchware(?:[\\s-]+pro)?\\b"
    );

    private static String sanitizeBrand(String text) {
        if (text == null || text.isEmpty()) return "";
        Matcher m = BRAND_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            if (m.group(1) != null) {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1)));
            } else {
                m.appendReplacement(sb, "KHStudio Code");
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AboutResponseModel.ChangeLogs release = changelog.get(position);
        Context ctx = holder.itemView.getContext();

        int surface = KhStudioTheme.surface(ctx);
        int border = KhStudioTheme.border(ctx);
        int textPrimary = KhStudioTheme.textPrimary(ctx);
        int textSecondary = KhStudioTheme.textSecondary(ctx);
        int textMuted = KhStudioTheme.textMuted(ctx);
        int accent = KhStudioTheme.accent(ctx);

        holder.binding.logBackground.setCardBackgroundColor(surface);
        holder.binding.logBackground.setStrokeColor(border);
        holder.binding.tvVariant.setTextColor(textMuted);
        holder.binding.tvTitle.setTextColor(textPrimary);
        holder.binding.tvReleaseNote.setTextColor(textMuted);
        holder.binding.tvSubTitle.setTextColor(textSecondary);
        holder.binding.tvSubTitle.setLinkTextColor(accent);
        holder.binding.icArrow.setColorFilter(textMuted);

        boolean isTitled = release.isTitled();
        if (isTitled) {
            String titleText = release.getTitle();
            if (titleText != null) {
                holder.binding.tvTitle.setText(sanitizeBrand(titleText));
                holder.binding.tvTitle.setVisibility(View.VISIBLE);
            } else {
                holder.binding.tvTitle.setText(R.string.change_log_changelog_invalid_title);
                holder.binding.tvTitle.setVisibility(View.VISIBLE);
            }
        } else {
            holder.binding.tvTitle.setVisibility(View.GONE);
        }

        boolean isBetaVersion = release.isBeta();
        boolean previousIsBetaValueDiffers = true;
        if (position != 0) {
            boolean previousIsBeta = changelog.get(position - 1).isBeta();
            previousIsBetaValueDiffers = previousIsBeta != isBetaVersion;
        }

        holder.binding.tvVariant.setVisibility(previousIsBetaValueDiffers ? View.VISIBLE : View.GONE);
        if (previousIsBetaValueDiffers) {
            holder.binding.tvVariant.setText(isBetaVersion ? R.string.change_log_beta : R.string.change_log_official);
        }

        long releaseDate = release.getReleaseDate();
        if (releaseDate > 0) {
            holder.binding.tvReleaseNote.setVisibility(View.VISIBLE);
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            holder.binding.tvReleaseNote.setText(Helper.getResString(R.string.change_log_released_on, formatter.format(new Date(releaseDate))));
        } else {
            holder.binding.tvReleaseNote.setVisibility(View.GONE);
        }

        String description = release.getDescription();
        if (description != null) {
            holder.binding.tvSubTitle.setText(sanitizeBrand(description));
            Linkify.addLinks(holder.binding.tvSubTitle, Linkify.WEB_URLS);
        } else {
            holder.binding.tvSubTitle.setText(R.string.change_log_changelog_invalid_description);
        }

        boolean showingAdditionalInfo = showingAdditionalInfoPositions.contains(position);

        holder.binding.viewAdditionalInfo.setVisibility(showingAdditionalInfo ? View.VISIBLE : View.GONE);
        holder.binding.icArrow.setRotation(showingAdditionalInfo ? 0 : 180);

        holder.binding.icArrow.setOnClickListener(v -> holder.binding.logBackground.performClick());

        holder.binding.logBackground.setOnClickListener(v -> {
            int adapterPosition = holder.getAdapterPosition();
            if (adapterPosition == RecyclerView.NO_POSITION) return;
            if (showingAdditionalInfoPositions.remove(adapterPosition)) {
                shadAnim(holder.binding.icArrow, "rotation", 180, 220);
            } else {
                showingAdditionalInfoPositions.add(adapterPosition);
                shadAnim(holder.binding.icArrow, "rotation", 0, 220);
            }
            notifyItemChanged(adapterPosition);
        });

        if (position == 0) {
            advancedCorners(holder.binding.viewLeftline, accent);
        } else {
            holder.binding.viewLeftline.setBackground(null);
        }
    }

    @Override
    public int getItemCount() {
        return changelog.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public final AboutChangelogBinding binding;

        public ViewHolder(@NonNull AboutChangelogBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
