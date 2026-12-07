package com.rent2start.renter.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.google.gson.JsonObject;
import com.rent2start.R;
import com.rent2start.activities.AddressListActivity;
import com.rent2start.activities.CartActivity;
import com.rent2start.activities.EditProfileActivity;
import com.rent2start.activities.LenderApplicationActivity;
import com.rent2start.activities.LenderMainActivity;
import com.rent2start.activities.LoginActivity;
import com.rent2start.activities.RenterMainActivity;
import com.rent2start.activities.StubActivity;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Profile;
import com.rent2start.network.AuthApi;
import com.rent2start.network.LenderApplicationApi;
import com.rent2start.network.ProfilesApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.ProfileMenuAdapter;
import com.rent2start.renter.fragments.ActivityFragment;


import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileFragment extends Fragment {

    private ImageView avatarImage;
    private TextView nameText, emailText, phoneText;
    private Button editProfileButton, logoutButton;
    private RecyclerView menuRecycler;
    private LinearLayout lenderCardContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_profile, container, false);
        SessionManager.init(requireContext());
        SupabaseClient.init(requireContext());

        avatarImage = v.findViewById(R.id.avatarImage);
        nameText = v.findViewById(R.id.nameText);
        emailText = v.findViewById(R.id.emailText);
        phoneText = v.findViewById(R.id.phoneText);
        editProfileButton = v.findViewById(R.id.editProfileButton);
        logoutButton = v.findViewById(R.id.logoutButton);
        menuRecycler = v.findViewById(R.id.menuRecycler);
        lenderCardContainer = v.findViewById(R.id.lenderCardContainer);

        String email = SessionManager.getInstance().getEmail();
        nameText.setText(R.string.renter_name);
        emailText.setText(email != null ? email : getString(R.string.not_available));

        setupMenu();
        loadProfile();

        editProfileButton.setOnClickListener(view -> startActivity(new Intent(getContext(), EditProfileActivity.class)));
        logoutButton.setOnClickListener(view -> logout());
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (nameText != null) {
            String email = SessionManager.getInstance().getEmail();
            emailText.setText(email != null ? email : getString(R.string.not_available));
            loadProfile();
            loadLenderStatus();
        }
    }

    private void loadLenderStatus() {
        LenderApplicationApi api = SupabaseClient.get().create(LenderApplicationApi.class);
        api.getStatus().enqueue(new Callback<JsonObject>() {
            public void onResponse(Call<JsonObject> c, Response<JsonObject> r) {
                if (r.isSuccessful() && r.body() != null) {
                    renderLenderCard(r.body());
                } else {
                    renderLenderCard(null);
                }
            }
            public void onFailure(Call<JsonObject> c, Throwable t) { renderLenderCard(null); }
        });
    }

    private void renderLenderCard(JsonObject status) {
        if (lenderCardContainer == null) return;
        String state = "NOT_APPLIED";
        if (status != null && status.has("applicationStatus") && !status.get("applicationStatus").isJsonNull()) {
            state = status.get("applicationStatus").getAsString();
        }

        View card = getLayoutInflater().inflate(R.layout.item_lender_card, lenderCardContainer, false);
        TextView title = card.findViewById(R.id.lenderTitle);
        TextView desc = card.findViewById(R.id.lenderDesc);
        ImageView icon = card.findViewById(R.id.lenderIcon);
        Button action = card.findViewById(R.id.lenderActionButton);

        switch (state) {
            case "APPROVED":
                title.setText(R.string.lender_dashboard);
                desc.setText(R.string.lender_dashboard_desc);
                icon.setImageResource(R.drawable.ic_dashboard);
                action.setText(R.string.open_dashboard);
                action.setOnClickListener(v -> startActivity(new Intent(getContext(), LenderMainActivity.class)));
                break;
            case "PENDING":
                title.setText(R.string.application_under_review);
                desc.setText(R.string.application_pending_desc);
                icon.setImageResource(R.drawable.ic_assignment);
                action.setVisibility(View.GONE);
                break;
            case "REJECTED":
                title.setText(R.string.application_rejected);
                desc.setText(R.string.application_rejected_desc);
                icon.setImageResource(R.drawable.ic_error);
                action.setText(R.string.reapply);
                action.setOnClickListener(v -> startActivity(new Intent(getContext(), LenderApplicationActivity.class)));
                break;
            default:
                title.setText(R.string.become_a_lender);
                desc.setText(R.string.become_lender_desc);
                icon.setImageResource(R.drawable.ic_business);
                action.setText(R.string.start_lending);
                action.setOnClickListener(v -> startActivity(new Intent(getContext(), LenderApplicationActivity.class)));
                break;
        }
        lenderCardContainer.removeAllViews();
        lenderCardContainer.addView(card);
    }

    private void setupMenu() {
        menuRecycler.setLayoutManager(new LinearLayoutManager(getContext()));
        ProfileMenuAdapter adapter = new ProfileMenuAdapter(this::handleMenu);
        menuRecycler.setAdapter(adapter);

        List<ProfileMenuAdapter.Item> items = new ArrayList<>();
        items.add(ProfileMenuAdapter.Item.header(getString(R.string.my_account)));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.saved_addresses), R.drawable.ic_location, "saved_addresses"));

        items.add(ProfileMenuAdapter.Item.header(getString(R.string.my_activity)));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.my_rentals_menu), R.drawable.ic_rentals, "my_rentals"));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.my_wishlist_menu), R.drawable.ic_wishlist, "my_wishlist"));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.cart), R.drawable.ic_shopping_cart, "cart"));

        items.add(ProfileMenuAdapter.Item.header(getString(R.string.support)));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.help_and_support), R.drawable.ic_help, "help"));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.contact_us), R.drawable.ic_contact, "contact"));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.about_rent2start), R.drawable.ic_info, "about"));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.terms_and_conditions), R.drawable.ic_terms, "terms"));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.privacy_policy), R.drawable.ic_privacy, "privacy"));

        items.add(ProfileMenuAdapter.Item.header(getString(R.string.account)));
        items.add(ProfileMenuAdapter.Item.row(getString(R.string.settings), R.drawable.ic_settings, "settings"));
        adapter.setItems(items);
    }

    private void handleMenu(String key) {
        switch (key) {
            case "saved_addresses":
                startActivity(new Intent(getContext(), AddressListActivity.class));
                break;
            case "my_rentals":
                if (getActivity() instanceof RenterMainActivity) ((RenterMainActivity) getActivity()).selectTab(R.id.nav_rentals);
                break;
            case "my_wishlist":
                if (getActivity() instanceof RenterMainActivity) ((RenterMainActivity) getActivity()).selectTab(R.id.nav_wishlist);
                break;
            case "my_activity":
                openFragment(new ActivityFragment());
                break;
            case "cart":
                startActivity(new Intent(getContext(), CartActivity.class));
                break;
            case "help":
                openStub(R.string.help_and_support);
                break;
            case "contact":
                openStub(R.string.contact_us);
                break;
            case "about":
                openStub(R.string.about_rent2start);
                break;
            case "terms":
                openStub(R.string.terms_and_conditions);
                break;
            case "privacy":
                openStub(R.string.privacy_policy);
                break;
            case "settings":
                openStub(R.string.settings);
                break;
            default:
                break;
        }
    }

    private void openStub(int titleRes) {
        Intent i = new Intent(getContext(), StubActivity.class);
        i.putExtra("title", getString(titleRes));
        startActivity(i);
    }

    private void openFragment(Fragment fragment) {
        requireActivity().getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, fragment)
                .addToBackStack(null)
                .commit();
    }

    private void loadProfile() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) {
            android.util.Log.w("Profile", "loadProfile: userId is null (not logged in?)");
            return;
        }
        ProfilesApi api = SupabaseClient.get().create(ProfilesApi.class);
        api.getMyProfile("eq." + userId, "*").enqueue(new Callback<List<Profile>>() {
            public void onResponse(Call<List<Profile>> c, Response<List<Profile>> r) {
                android.util.Log.d("Profile", "getMyProfile code=" + r.code() + " size=" + (r.body() != null ? r.body().size() : -1));
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    Profile p = r.body().get(0);
                    nameText.setText(p.full_name != null ? p.full_name : getString(R.string.renter_name));
                    String phone = (p.phone != null && !p.phone.isEmpty()) ? p.phone : p.mobile;
                    if (phone != null && !phone.isEmpty()) {
                        phoneText.setText(phone);
                        phoneText.setVisibility(View.VISIBLE);
                    }
                    android.util.Log.d("Profile", "avatar_url raw=" + p.avatar_url);
                    if (p.avatar_url != null && !p.avatar_url.isEmpty()) {
                        String url = normalizeStorageUrl(p.avatar_url);
                        android.util.Log.d("Profile", "avatar_url normalized=" + url);
                        Glide.with(ProfileFragment.this)
                                .load(url)
                                .apply(RequestOptions.circleCropTransform())
                                .placeholder(R.drawable.ic_person)
                                .error(R.drawable.ic_person)
                                .listener(new com.bumptech.glide.request.RequestListener<android.graphics.drawable.Drawable>() {
                                    @Override
                                    public boolean onLoadFailed(com.bumptech.glide.load.engine.GlideException e, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, boolean isFirstResource) {
                                        android.util.Log.e("Profile", "Glide load failed for " + model, e);
                                        return false;
                                    }
                                    @Override
                                    public boolean onResourceReady(android.graphics.drawable.Drawable resource, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, com.bumptech.glide.load.DataSource dataSource, boolean isFirstResource) {
                                        android.util.Log.d("Profile", "Glide loaded avatar " + model);
                                        return false;
                                    }
                                })
                                .into(avatarImage);
                    } else {
                        android.util.Log.w("Profile", "avatar_url is null/empty; showing default");
                        avatarImage.setImageResource(R.drawable.ic_person);
                    }
                } else {
                    android.util.Log.w("Profile", "getMyProfile empty or failed: code=" + r.code());
                }
            }
            public void onFailure(Call<List<Profile>> c, Throwable t) {
                android.util.Log.e("Profile", "getMyProfile error", t);
            }
        });
    }

    private String normalizeStorageUrl(String url) {
        if (url == null) return null;
        if (url.startsWith("http")) {
            int idx = url.indexOf("/storage/v1/object/public/");
            if (idx >= 0) {
                return com.rent2start.BuildConfig.SUPABASE_URL + url.substring(idx);
            }
            return url;
        }
        return com.rent2start.BuildConfig.SUPABASE_URL + "/storage/v1/object/public/profile-photos/" + url;
    }

    private void logout() {
        String accessToken = SessionManager.getInstance().getAccessToken();
        if (accessToken != null) {
            SupabaseClient.get().create(AuthApi.class).logout("Bearer " + accessToken).enqueue(new Callback<Void>() {
                public void onResponse(Call<Void> call, Response<Void> response) { performLogout(); }
                public void onFailure(Call<Void> call, Throwable t) { performLogout(); }
            });
        } else {
            performLogout();
        }
    }

    private void performLogout() {
        SessionManager.getInstance().clear();
        Intent i = new Intent(getContext(), LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        if (getActivity() != null) getActivity().finish();
    }
}