package com.besome.sketch.editor.manage.library;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

import pro.sketchware.databinding.ManageLibraryCategoryItemBinding;
import pro.sketchware.khstudio.ide.KhStudioTheme;

public class LibraryCategoryView extends FrameLayout {

    private final ManageLibraryCategoryItemBinding binding;

    public LibraryCategoryView(@NonNull Context context) {
        super(context);
        binding = ManageLibraryCategoryItemBinding.inflate(LayoutInflater.from(context), this, true);
        applyTheme(context);
    }

    private void applyTheme(Context context) {
        binding.title.setTextColor(KhStudioTheme.accent(context));
        binding.card.setCardBackgroundColor(KhStudioTheme.surface(context));
        binding.card.setStrokeColor(KhStudioTheme.border(context));
        binding.card.setStrokeWidth(Math.max(1, KhStudioTheme.dp(context, 1)));
        binding.card.setRadius(KhStudioTheme.dp(context, 16));
        binding.card.setCardElevation(0f);
    }

    public void setTitle(@Nullable CharSequence charSequence) {
        if (charSequence == null || charSequence.length() == 0) {
            binding.title.setVisibility(View.GONE);
            return;
        }
        binding.title.setVisibility(View.VISIBLE);
        binding.title.setText(charSequence.toString().toUpperCase(Locale.ROOT));
    }

    public void addLibraryItem(LibraryItemView libraryItemView, boolean addDivider) {
        binding.container.addView(libraryItemView);
        libraryItemView.showDivider(addDivider);
    }
}
