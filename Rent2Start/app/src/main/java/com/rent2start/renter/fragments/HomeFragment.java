package com.rent2start.renter.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.rent2start.R;
import com.rent2start.activities.CategoryActivity;
import com.rent2start.activities.ProductDetailsActivity;
import com.rent2start.activities.SearchActivity;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Banner;
import com.rent2start.common.models.Category;
import com.rent2start.common.models.Product;
import com.rent2start.common.models.StarterKit;
import com.rent2start.common.models.WishlistItem;
import com.rent2start.network.HomeApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.network.WishlistApi;
import com.rent2start.renter.adapters.CategoryAdapter;
import com.rent2start.renter.adapters.ProductAdapter;
import com.rent2start.renter.adapters.StarterKitAdapter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeFragment extends Fragment {

    // Views
    private RecyclerView categoriesRecyclerView;
    private RecyclerView popularRentalsRecyclerView;
    private RecyclerView starterKitsRecyclerView;
    private RecyclerView recentlyAddedRecyclerView;
    private View promotionalBanner;
    private ImageView bannerImage;
    private TextView bannerHeadline;
    private TextView bannerSubheadline;
    private TextView notificationBadge;
    private ProgressBar progressBar;

    // Adapters
    private CategoryAdapter categoryAdapter;
    private ProductAdapter popularAdapter;
    private StarterKitAdapter starterKitAdapter;
    private ProductAdapter recentAdapter;

    // Data
    private List<Banner> banners = new ArrayList<>();
    private int currentBannerIndex = 0;
    private final Set<String> wishlistIds = new HashSet<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_home_new, container, false);
        initViews(v);
        setupAdapters();
        setupClickListeners(v);
        loadAllData();
        return v;
    }

    private void initViews(View v) {
        categoriesRecyclerView = v.findViewById(R.id.categoriesRecyclerView);
        popularRentalsRecyclerView = v.findViewById(R.id.popularRentalsRecyclerView);
        starterKitsRecyclerView = v.findViewById(R.id.starterKitsRecyclerView);
        recentlyAddedRecyclerView = v.findViewById(R.id.recentlyAddedRecyclerView);
        promotionalBanner = v.findViewById(R.id.promotionalBanner);
        bannerImage = promotionalBanner != null ? promotionalBanner.findViewById(R.id.bannerImage) : null;
        bannerHeadline = promotionalBanner != null ? promotionalBanner.findViewById(R.id.bannerHeadline) : null;
        bannerSubheadline = promotionalBanner != null ? promotionalBanner.findViewById(R.id.bannerSubheadline) : null;
        notificationBadge = v.findViewById(R.id.notificationBadge);
        progressBar = v.findViewById(R.id.progressBar);
    }

    private void setupAdapters() {
        // Categories - horizontal
        categoryAdapter = new CategoryAdapter(category -> {
            Intent intent = new Intent(getContext(), CategoryActivity.class);
            intent.putExtra("category_id", category.id);
            intent.putExtra("category_name", category.name);
            startActivity(intent);
        });
        categoriesRecyclerView.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        categoriesRecyclerView.setAdapter(categoryAdapter);
        categoriesRecyclerView.setNestedScrollingEnabled(false);

        // Popular Rentals - 2 column grid
        popularAdapter = new ProductAdapter(
                (product) -> navigateToProductDetails(product),
                (product, inWishlist) -> toggleWishlist(product, inWishlist)
        );
        popularRentalsRecyclerView.setLayoutManager(new GridLayoutManager(getContext(), 2));
        popularRentalsRecyclerView.setAdapter(popularAdapter);
        popularRentalsRecyclerView.setNestedScrollingEnabled(false);

        // Starter Kits - horizontal
        starterKitAdapter = new StarterKitAdapter(kit -> {
            Intent intent = new Intent(getContext(), CategoryActivity.class);
            intent.putExtra("category_id", kit.category_id);
            intent.putExtra("category_name", kit.name);
            startActivity(intent);
        });
        starterKitsRecyclerView.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        starterKitsRecyclerView.setAdapter(starterKitAdapter);
        starterKitsRecyclerView.setNestedScrollingEnabled(false);

        // Recently Added - horizontal
        recentAdapter = new ProductAdapter(
                (product) -> navigateToProductDetails(product),
                (product, inWishlist) -> toggleWishlist(product, inWishlist)
        );
        recentlyAddedRecyclerView.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        recentlyAddedRecyclerView.setAdapter(recentAdapter);
        recentlyAddedRecyclerView.setNestedScrollingEnabled(false);
    }

    private void setupClickListeners(View v) {
        // Search
        View searchInput = v.findViewById(R.id.searchInput);
        if (searchInput != null) {
            searchInput.setOnClickListener(view -> {
                Intent intent = new Intent(getContext(), SearchActivity.class);
                startActivity(intent);
            });
        }

        // Filter
        View filterButton = v.findViewById(R.id.filterButton);
        if (filterButton != null) {
            filterButton.setOnClickListener(view -> {
                Toast.makeText(getContext(), "Filter coming soon", Toast.LENGTH_SHORT).show();
            });
        }

        // Notifications
        View notificationButton = v.findViewById(R.id.notificationButton);
        if (notificationButton != null) {
            notificationButton.setOnClickListener(view -> {
                Toast.makeText(getContext(), "Notifications coming soon", Toast.LENGTH_SHORT).show();
            });
        }

        // View All buttons
        View categoriesViewAll = v.findViewById(R.id.categoriesViewAll);
        if (categoriesViewAll != null) {
            categoriesViewAll.setOnClickListener(view -> {
                Intent intent = new Intent(getContext(), CategoryActivity.class);
                startActivity(intent);
            });
        }

        View popularViewAll = v.findViewById(R.id.popularViewAll);
        if (popularViewAll != null) {
            popularViewAll.setOnClickListener(view -> {
                Intent intent = new Intent(getContext(), SearchActivity.class);
                startActivity(intent);
            });
        }

        View starterKitsViewAll = v.findViewById(R.id.starterKitsViewAll);
        if (starterKitsViewAll != null) {
            starterKitsViewAll.setOnClickListener(view -> {
                Intent intent = new Intent(getContext(), CategoryActivity.class);
                startActivity(intent);
            });
        }

        View recentViewAll = v.findViewById(R.id.recentViewAll);
        if (recentViewAll != null) {
            recentViewAll.setOnClickListener(view -> {
                Intent intent = new Intent(getContext(), SearchActivity.class);
                startActivity(intent);
            });
        }

        // Banner CTA
        View bannerCtaButton = promotionalBanner != null ? promotionalBanner.findViewById(R.id.bannerCtaButton) : null;
        if (bannerCtaButton != null) {
            bannerCtaButton.setOnClickListener(view -> {
                if (currentBannerIndex < banners.size()) {
                    Banner banner = banners.get(currentBannerIndex);
                    handleBannerAction(banner);
                }
            });
        }
    }

    private void loadAllData() {
        showLoading(true);
        loadBanners();
        loadCategories();
        loadPopularRentals();
        loadStarterKits();
        loadRecentlyAdded();
        loadNotifications();
        loadWishlist();
        // Hide loading after a short delay (data loads async)
        if (progressBar != null) {
            progressBar.setVisibility(View.GONE);
        }
    }
    
    private void loadBanners() {
        HomeApi api = SupabaseClient.get().create(HomeApi.class);
        api.getBanners("eq.true", "*", "sort_order.asc").enqueue(new Callback<List<Banner>>() {
            @Override
            public void onResponse(Call<List<Banner>> call, Response<List<Banner>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    banners = response.body();
                    displayBanner(banners.get(0));
                } else {
                    displayDefaultBanner();
                }
            }

            @Override
            public void onFailure(Call<List<Banner>> call, Throwable t) {
                displayDefaultBanner();
            }
        });
    }

    private void displayBanner(Banner banner) {
        if (getContext() == null || bannerHeadline == null || bannerSubheadline == null || bannerImage == null) return;
        bannerHeadline.setText(banner.title != null ? banner.title : getString(R.string.banner_headline));
        bannerSubheadline.setText(banner.subtitle != null ? banner.subtitle : getString(R.string.banner_subheadline));
        if (banner.image_url != null && !banner.image_url.isEmpty()) {
            Glide.with(bannerImage.getContext())
                    .load(banner.image_url)
                    .apply(new com.bumptech.glide.request.RequestOptions().centerCrop())
                    .into(bannerImage);
        }
    }

    private void displayDefaultBanner() {
        if (bannerHeadline != null) bannerHeadline.setText(R.string.banner_headline);
        if (bannerSubheadline != null) bannerSubheadline.setText(R.string.banner_subheadline);
    }

    private void handleBannerAction(Banner banner) {
        if (banner.cta_action != null && banner.cta_value != null) {
            switch (banner.cta_action) {
                case "navigate_to_category":
                    Intent catIntent = new Intent(getContext(), CategoryActivity.class);
                    catIntent.putExtra("category_id", banner.cta_value);
                    startActivity(catIntent);
                    break;
                case "navigate_to_product":
                    // Would need product details activity
                    break;
                case "external_url":
                    // Open in browser
                    break;
            }
        }
    }

    private void loadCategories() {
        HomeApi api = SupabaseClient.get().create(HomeApi.class);
        api.getCategories("eq.true", "*", "sort_order.asc").enqueue(new Callback<List<Category>>() {
            @Override
            public void onResponse(Call<List<Category>> call, Response<List<Category>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    categoryAdapter.setItems(response.body());
                }
            }

            @Override
            public void onFailure(Call<List<Category>> call, Throwable t) {
                // Error handled silently
            }
        });
    }

    private void loadPopularRentals() {
        HomeApi api = SupabaseClient.get().create(HomeApi.class);
        api.getPopularRentals("eq.ACTIVE", "*", 20, "total_rentals.desc,id.asc").enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    popularAdapter.setItems(response.body());
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                // Error handled
            }
        });
    }

    private void loadStarterKits() {
        HomeApi api = SupabaseClient.get().create(HomeApi.class);
        api.getStarterKits(null, "eq.ACTIVE", "*", 10, "created_at.desc").enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<StarterKit> kits = new ArrayList<>();
                    for (Product p : response.body()) {
                        StarterKit kit = new StarterKit();
                        kit.id = p.id;
                        kit.name = p.title;
                        kit.description = p.description;
                        kit.image_url = (p.images != null && !p.images.isEmpty()) ? p.images.get(0).image_url : null;
                        kit.price = p.price_daily != null ? p.price_daily : 0;
                        kit.price_unit = "day";
                        kit.category_id = p.category_id;
                        kit.active = "ACTIVE".equals(p.status);
                        kit.created_at = p.created_at;
                        kits.add(kit);
                    }
                    starterKitAdapter.setItems(kits);
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                // Error handled
            }
        });
    }

    private void loadRecentlyAdded() {
        HomeApi api = SupabaseClient.get().create(HomeApi.class);
        api.getRecentlyAdded("eq.ACTIVE", "*", 20, "created_at.desc,id.asc").enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    recentAdapter.setItems(response.body());
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                // Error handled
            }
        });
    }

    private void loadNotifications() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;

        HomeApi api = SupabaseClient.get().create(HomeApi.class);
        api.getNotifications("eq." + userId, "*", "created_at.desc", 5).enqueue(new Callback<List<com.rent2start.common.models.Notification>>() {
            @Override
            public void onResponse(Call<List<com.rent2start.common.models.Notification>> call, Response<List<com.rent2start.common.models.Notification>> response) {
                if (response.isSuccessful() && response.body() != null && notificationBadge != null) {
                    long unreadCount = 0;
                    for (com.rent2start.common.models.Notification n : response.body()) {
                        if (!n.read) unreadCount++;
                    }
                    if (unreadCount > 0) {
                        notificationBadge.setText(String.valueOf(unreadCount > 99 ? 99 : unreadCount));
                        notificationBadge.setVisibility(View.VISIBLE);
                    } else {
                        notificationBadge.setVisibility(View.GONE);
                    }
                }
            }

            @Override
            public void onFailure(Call<List<com.rent2start.common.models.Notification>> call, Throwable t) {
                // Error handled
            }
        });
    }

    private void navigateToProductDetails(Product product) {
        Intent intent = new Intent(getContext(), ProductDetailsActivity.class);
        intent.putExtra("product_id", product.id);
        startActivity(intent);
    }

    private void toggleWishlist(Product product, boolean currentlyInWishlist) {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        WishlistApi api = SupabaseClient.get().create(WishlistApi.class);
        if (currentlyInWishlist) {
            api.removeFromWishlist("eq." + userId, "eq." + product.id).enqueue(new retrofit2.Callback<Void>() {
                public void onResponse(retrofit2.Call<Void> c, retrofit2.Response<Void> r) {
                    wishlistIds.remove(product.id);
                    popularAdapter.setWishlistIds(wishlistIds);
                    recentAdapter.setWishlistIds(wishlistIds);
                    Toast.makeText(getContext(), R.string.removed_from_wishlist, Toast.LENGTH_SHORT).show();
                }
                public void onFailure(retrofit2.Call<Void> c, Throwable t) {
                    Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            WishlistItem item = new WishlistItem();
            item.user_id = userId;
            item.product_id = product.id;
            api.addToWishlist(item).enqueue(new retrofit2.Callback<Void>() {
                public void onResponse(retrofit2.Call<Void> c, retrofit2.Response<Void> r) {
                    wishlistIds.add(product.id);
                    popularAdapter.setWishlistIds(wishlistIds);
                    recentAdapter.setWishlistIds(wishlistIds);
                    Toast.makeText(getContext(), R.string.added_to_wishlist, Toast.LENGTH_SHORT).show();
                }
                public void onFailure(retrofit2.Call<Void> c, Throwable t) {
                    Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void loadWishlist() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        WishlistApi api = SupabaseClient.get().create(WishlistApi.class);
        api.getWishlist("eq." + userId, "product_id").enqueue(new retrofit2.Callback<List<WishlistItem>>() {
            public void onResponse(retrofit2.Call<List<WishlistItem>> c, retrofit2.Response<List<WishlistItem>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    wishlistIds.clear();
                    for (WishlistItem item : r.body()) if (item.product_id != null) wishlistIds.add(item.product_id);
                    popularAdapter.setWishlistIds(wishlistIds);
                    recentAdapter.setWishlistIds(wishlistIds);
                }
            }
            public void onFailure(retrofit2.Call<List<WishlistItem>> c, Throwable t) {}
        });
    }

    private void showLoading(boolean show) {
        if (progressBar != null) {
            progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }
}