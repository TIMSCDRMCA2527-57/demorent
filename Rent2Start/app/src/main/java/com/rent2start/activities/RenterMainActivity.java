package com.rent2start.activities;

import android.text.TextUtils;
import android.os.Bundle;
import java.util.List;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.badge.BadgeDrawable;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.network.AdminApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.common.models.Cart;
import com.rent2start.common.models.CartItem;
import com.rent2start.common.models.WishlistItem;
import com.rent2start.network.CartItemsApi;
import com.rent2start.network.CartsApi;
import com.rent2start.network.WishlistApi;
import com.rent2start.renter.fragments.CategoriesFragment;
import com.rent2start.renter.fragments.CartFragment;
import com.rent2start.renter.fragments.HomeFragment;
import com.rent2start.renter.fragments.ProfileFragment;
import com.rent2start.renter.fragments.RentalsFragment;
import com.rent2start.renter.fragments.WishlistFragment;

public class RenterMainActivity extends AppCompatActivity {

    private static final String STATE_TAB = "state_tab";
    private BottomNavigationView nav;
    private BadgeDrawable cartBadge, wishlistBadge;
    private int currentTabId = R.id.nav_home;
    private boolean adminChecked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_renter);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        nav = findViewById(R.id.bottomNavigationView);

        if (savedInstanceState != null) {
            currentTabId = savedInstanceState.getInt(STATE_TAB, R.id.nav_home);
        }

        if (savedInstanceState == null) {
            showFragment(currentTabId);
        } else {
            nav.setSelectedItemId(currentTabId);
        }

        nav.setOnItemSelectedListener(item -> {
            currentTabId = item.getItemId();
            showFragment(currentTabId);
            return true;
        });

        updateBadges();

        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (currentTabId != R.id.nav_home) {
                    selectTab(R.id.nav_home);
                } else {
                    finish();
                }
            }
        });
    }

    private void showFragment(int tabId) {
        Fragment f;
        if (tabId == R.id.nav_categories) {
            f = new CategoriesFragment();
        } else if (tabId == R.id.nav_cart) {
            f = new CartFragment();
        } else if (tabId == R.id.nav_rentals) {
            f = new RentalsFragment();
        } else if (tabId == R.id.nav_wishlist) {
            f = new WishlistFragment();
        } else if (tabId == R.id.nav_profile) {
            f = new ProfileFragment();
        } else {
            f = new HomeFragment();
        }
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, f)
                .commit();
    }

    public void selectTab(int tabId) {
        if (tabId == currentTabId) {
            showFragment(tabId);
            return;
        }
        currentTabId = tabId;
        nav.setSelectedItemId(tabId);
        showFragment(tabId);
    }

    private void updateBadges() {
        if (nav == null) return;
        cartBadge = nav.getOrCreateBadge(R.id.nav_cart);
        wishlistBadge = nav.getOrCreateBadge(R.id.nav_wishlist);
        String userId = SessionManager.getInstance().getUserId();
        if (TextUtils.isEmpty(userId)) {
            cartBadge.setVisible(false);
            wishlistBadge.setVisible(false);
            return;
        }

        CartsApi carts = SupabaseClient.get().create(CartsApi.class);
        carts.getMyCart("eq." + userId, "*").enqueue(new retrofit2.Callback<List<Cart>>() {
            @Override public void onResponse(retrofit2.Call<List<Cart>> call, retrofit2.Response<List<Cart>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    String cartId = response.body().get(0).id;
                    CartItemsApi itemsApi = SupabaseClient.get().create(CartItemsApi.class);
                    itemsApi.list("eq." + cartId, "*").enqueue(new retrofit2.Callback<List<CartItem>>() {
                        @Override public void onResponse(retrofit2.Call<List<CartItem>> call, retrofit2.Response<List<CartItem>> res) {
                            int count = res.isSuccessful() && res.body() != null ? res.body().size() : 0;
                            if (count > 0) {
                                cartBadge.setVisible(true);
                                cartBadge.setNumber(count);
                            } else {
                                cartBadge.setVisible(false);
                            }
                        }
                        @Override public void onFailure(retrofit2.Call<List<CartItem>> call, Throwable t) {
                            cartBadge.setVisible(false);
                        }
                    });
                } else {
                    cartBadge.setVisible(false);
                }
            }
            @Override public void onFailure(retrofit2.Call<List<Cart>> call, Throwable t) {
                cartBadge.setVisible(false);
            }
        });

        WishlistApi wishlistApi = SupabaseClient.get().create(WishlistApi.class);
        wishlistApi.getWishlist("eq." + userId, "*").enqueue(new retrofit2.Callback<List<WishlistItem>>() {
            @Override public void onResponse(retrofit2.Call<List<WishlistItem>> call, retrofit2.Response<List<WishlistItem>> response) {
                int count = response.isSuccessful() && response.body() != null ? response.body().size() : 0;
                if (count > 0) {
                    wishlistBadge.setVisible(true);
                    wishlistBadge.setNumber(count);
                } else {
                    wishlistBadge.setVisible(false);
                }
            }
            @Override public void onFailure(retrofit2.Call<List<WishlistItem>> call, Throwable t) {
                wishlistBadge.setVisible(false);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateBadges();
        if (!adminChecked) {
            adminChecked = true;
            SupabaseClient.get().create(AdminApi.class).isAdmin().enqueue(new retrofit2.Callback<Boolean>() {
                @Override
                public void onResponse(retrofit2.Call<Boolean> call, retrofit2.Response<Boolean> response) {
                    if (response.isSuccessful() && Boolean.TRUE.equals(response.body())) {
                        android.content.Intent i = new android.content.Intent(RenterMainActivity.this, AdminMainActivity.class);
                        i.setFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                        finish();
                    }
                }
                @Override
                public void onFailure(retrofit2.Call<Boolean> call, Throwable t) {}
            });
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, currentTabId);
    }
}