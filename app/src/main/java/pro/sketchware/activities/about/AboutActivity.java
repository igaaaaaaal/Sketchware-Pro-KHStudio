package pro.sketchware.activities.about;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.activities.about.fragments.BetaChangesFragment;
import pro.sketchware.activities.about.fragments.ChangeLogFragment;
import pro.sketchware.activities.about.fragments.TeamFragment;
import pro.sketchware.activities.about.models.AboutAppViewModel;
import pro.sketchware.activities.about.models.AboutResponseModel;
import pro.sketchware.databinding.ActivityAboutAppBinding;
import pro.sketchware.khstudio.ide.KhStudioTheme;
import pro.sketchware.utility.Network;

public class AboutActivity extends BaseAppCompatActivity {

    private final Network network = new Network();
    public AboutAppViewModel aboutAppData;
    private ActivityAboutAppBinding binding;
    private SharedPreferences sharedPref;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);

        binding = ActivityAboutAppBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        aboutAppData = new ViewModelProvider(this).get(AboutAppViewModel.class);
        sharedPref = getSharedPreferences("AppData", Activity.MODE_PRIVATE);

        initViews();
        initData();
    }

    private void initViews() {
        binding.toolbar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));
        binding.discordButton.setVisibility(android.view.View.GONE);
        AboutAdapter adapter = new AboutAdapter(this);
        binding.viewPager.setOffscreenPageLimit(2);
        binding.viewPager.setAdapter(adapter);

        String[] tabTitles = new String[]{
                Helper.getResString(R.string.about_team_title),
                Helper.getResString(R.string.about_changelog_title)
        };

        new TabLayoutMediator(binding.tabLayout, binding.viewPager, (tab, position) -> tab.setText(tabTitles[position])).attach();

        // discordButton disembunyikan di KHStudio Code
        binding.getRoot().setBackgroundColor(KhStudioTheme.bg(this));
        binding.toolbar.setBackgroundColor(KhStudioTheme.consoleBg(this));
        binding.toolbar.setTitleTextColor(KhStudioTheme.textPrimary(this));
        android.graphics.drawable.Drawable navIcon = binding.toolbar.getNavigationIcon();
        if (navIcon != null) {
            navIcon = androidx.core.graphics.drawable.DrawableCompat.wrap(navIcon.mutate());
            androidx.core.graphics.drawable.DrawableCompat.setTint(navIcon, KhStudioTheme.textPrimary(this));
            binding.toolbar.setNavigationIcon(navIcon);
        }
        android.view.ViewParent toolbarParent = binding.toolbar.getParent();
        if (toolbarParent instanceof android.view.View && toolbarParent != binding.getRoot()) {
            android.view.View tp = (android.view.View) toolbarParent;
            if (tp.getClass().getSimpleName().contains("AppBar")) {
                tp.setBackgroundColor(KhStudioTheme.consoleBg(this));
            }
        }
        binding.tabLayout.setBackgroundColor(KhStudioTheme.consoleBg(this));
        binding.tabLayout.setTabTextColors(KhStudioTheme.textMuted(this), KhStudioTheme.blueText(this));
        binding.tabLayout.setSelectedTabIndicatorColor(KhStudioTheme.accent(this));
        binding.tabLayout.setTabRippleColor(android.content.res.ColorStateList.valueOf(KhStudioTheme.blueBg(this)));
        binding.viewPager.setBackgroundColor(KhStudioTheme.bg(this));

        String toSelect = getIntent().getStringExtra("select");
        if (toSelect != null) {
            if ("changelog".equals(toSelect)) {
                binding.viewPager.setCurrentItem(1);
            }
        }
    }

    private void initData() {
        String localAboutJson = "{"
                + "\"discordInviteLink\": \"\","
                + "\"team\": ["
                + "  {\"user_username\": \"Igal Gumelar\", \"description\": \"Founder & Lead Developer\", \"user_img\": \"\", \"is_core_team\": true, \"is_active\": true},"
                + "  {\"user_username\": \"Aldy\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Irfan\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Mahrom\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Ardian\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Galih\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Alfath\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Zaky\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Rizky\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Apit\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Encang\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Bima\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Toriq\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Faqih\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Adam\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Dimas\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Zhulham\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true},"
                + "  {\"user_username\": \"Yasrin\", \"description\": \"KHStudio Code Team\", \"user_img\": \"\", \"is_core_team\": false, \"is_active\": true}"
                + "],"
                + "\"changelog\": ["
                + "  {\"title\": \"KHStudio Code\", \"description\": \"Custom IDE rebrand with .khstudio storage migration and .khs backup support.\", \"releaseDate\": 1798243200000, \"isBeta\": false, \"isTitled\": true}"
                + "]"
                + "}";

        Gson gson = new Gson();
        try {
            AboutResponseModel aboutResponseModel = gson.fromJson(localAboutJson, AboutResponseModel.class);
            aboutAppData.setDiscordInviteLink("");
            aboutAppData.setTeamMembers(aboutResponseModel.getTeam());
            aboutAppData.setChangelog(aboutResponseModel.getChangelog());
        } catch (JsonSyntaxException ignored) {
        }
    }

    // ----------------- classes ----------------- //

    public static class AboutAdapter extends FragmentStateAdapter {
        public AboutAdapter(AppCompatActivity activity) {
            super(activity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            return switch (position) {
                case 1 -> new ChangeLogFragment();
                default -> new TeamFragment();
            };
        }

        @Override
        public int getItemCount() {
            return 2;
        }
    }
}
