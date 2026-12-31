package pro.sketchware.activities.about.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import pro.sketchware.activities.about.adapters.ChangeLogAdapter;
import pro.sketchware.activities.about.models.AboutAppViewModel;
import pro.sketchware.databinding.FragmentAboutAppBinding;
import pro.sketchware.khstudio.ide.KhStudioTheme;

public class ChangeLogFragment extends Fragment {
    private FragmentAboutAppBinding binding;
    private AboutAppViewModel aboutAppData;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAboutAppBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        aboutAppData = new ViewModelProvider(requireActivity()).get(AboutAppViewModel.class);

        initViews(view);
    }

    private void initViews(View root) {
        Context ctx = requireContext();
        root.setBackgroundColor(KhStudioTheme.bg(ctx));
        binding.list.setBackgroundColor(KhStudioTheme.bg(ctx));
        binding.list.setClipToPadding(false);
        binding.list.setOverScrollMode(View.OVER_SCROLL_NEVER);

        final int baseLeft = binding.list.getPaddingLeft();
        final int baseTop = binding.list.getPaddingTop();
        final int baseRight = binding.list.getPaddingRight();
        final int baseBottom = Math.max(binding.list.getPaddingBottom(), KhStudioTheme.dp(ctx, 24));
        binding.list.setPadding(baseLeft, baseTop, baseRight, baseBottom);

        ViewCompat.setOnApplyWindowInsetsListener(binding.list, (v, insets) -> {
            Insets navInsets = insets.getInsets(
                    WindowInsetsCompat.Type.navigationBars()
                            | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(baseLeft, baseTop, baseRight, baseBottom + navInsets.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(binding.list);

        aboutAppData.getChangelog().observe(getViewLifecycleOwner(), changeLogsArrayList -> {
            if (changeLogsArrayList != null && !changeLogsArrayList.isEmpty()) {
                binding.list.setAdapter(new ChangeLogAdapter(changeLogsArrayList));
            }
        });
    }
}
