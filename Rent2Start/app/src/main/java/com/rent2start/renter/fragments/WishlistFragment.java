package com.rent2start.renter.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.activities.ProductDetailsActivity;
import com.rent2start.activities.RenterMainActivity;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Cart;
import com.rent2start.common.models.CartItem;
import com.rent2start.common.models.Product;
import com.rent2start.common.models.WishlistItem;
import com.rent2start.network.CartItemsApi;
import com.rent2start.network.CartsApi;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.network.WishlistApi;
import com.rent2start.renter.adapters.WishlistAdapter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class WishlistFragment extends Fragment {

    private RecyclerView recycler;
    private WishlistAdapter adapter;
    private ProgressBar progress;
    private View emptyState;
    private View errorState;
    private Button retryButton;
    private Button exploreButton;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_wishlist, container, false);
        SessionManager.init(requireContext());
        SupabaseClient.init(requireContext());

        recycler = v.findViewById(R.id.recycler);
        progress = v.findViewById(R.id.progress);
        emptyState = v.findViewById(R.id.emptyState);
        errorState = v.findViewById(R.id.errorState);
        retryButton = v.findViewById(R.id.retryButton);
        exploreButton = v.findViewById(R.id.exploreButton);

        recycler.setLayoutManager(new GridLayoutManager(getContext(), 2));
        adapter = new WishlistAdapter(new WishlistAdapter.Listener() {
            public void onRemove(WishlistItem item) { removeWishlist(item); }
            public void onView(Product product) {
                Intent i = new Intent(getContext(), ProductDetailsActivity.class);
                i.putExtra("product_id", product.id);
                startActivity(i);
            }
            public void onAddToCart(Product product) { addToCart(product); }
        });
        recycler.setAdapter(adapter);

        exploreButton.setOnClickListener(view -> {
            if (getActivity() instanceof RenterMainActivity) {
                ((RenterMainActivity) getActivity()).selectTab(R.id.nav_home);
            }
        });

        retryButton.setOnClickListener(view -> loadWishlist());

        loadWishlist();
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadWishlist();
    }

    private void loadWishlist() {
        progress.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        errorState.setVisibility(View.GONE);
        String userId = SessionManager.getInstance().getUserId();
        if (TextUtils.isEmpty(userId)) {
            progress.setVisibility(View.GONE);
            emptyState.setVisibility(View.VISIBLE);
            return;
        }
        WishlistApi api = SupabaseClient.get().create(WishlistApi.class);
        api.getWishlist("eq." + userId, "*").enqueue(new Callback<List<WishlistItem>>() {
            public void onResponse(Call<List<WishlistItem>> c, Response<List<WishlistItem>> r) {
                progress.setVisibility(View.GONE);
                if (r.isSuccessful() && r.body() != null) {
                    List<WishlistItem> list = new ArrayList<>(r.body());
                    adapter.setItems(list);
                    loadProducts(list);
                    emptyState.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                } else {
                    errorState.setVisibility(View.VISIBLE);
                }
            }
            public void onFailure(Call<List<WishlistItem>> c, Throwable t) {
                progress.setVisibility(View.GONE);
                errorState.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadProducts(List<WishlistItem> list) {
        StringBuilder sb = new StringBuilder("in.(");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(list.get(i).product_id);
        }
        sb.append(')');

        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list(sb.toString(), null, null, null, null, null, "*", null, null, null).enqueue(new Callback<List<Product>>() {
            public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    for (Product p : r.body()) {
                        if (p.id != null) {
                            for (WishlistItem item : list) {
                                if (item.product_id != null && item.product_id.equals(p.id)) {
                                    item.product = p;
                                    break;
                                }
                            }
                        }
                    }
                    adapter.setItems(list);
                }
            }
            public void onFailure(Call<List<Product>> c, Throwable t) { }
        });
    }

    private void removeWishlist(WishlistItem item) {
        String userId = SessionManager.getInstance().getUserId();
        if (TextUtils.isEmpty(userId)) return;
        WishlistApi api = SupabaseClient.get().create(WishlistApi.class);
        api.removeFromWishlist("eq." + userId, "eq." + item.product_id).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    adapter.removeItem(item.product_id);
                    if (adapter.getItemCount() == 0) emptyState.setVisibility(View.VISIBLE);
                    Toast.makeText(getContext(), R.string.removed_from_wishlist, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(getContext(), R.string.remove_failed, Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addToCart(Product product) {
        if (product == null) return;
        String userId = SessionManager.getInstance().getUserId();
        if (TextUtils.isEmpty(userId)) {
            Toast.makeText(getContext(), "Please log in", Toast.LENGTH_SHORT).show();
            return;
        }
        if (product.available_qty <= 0) {
            Toast.makeText(getContext(), R.string.out_of_stock, Toast.LENGTH_SHORT).show();
            return;
        }
        CartsApi carts = SupabaseClient.get().create(CartsApi.class);
        carts.getMyCart("eq." + userId, "*").enqueue(new Callback<List<Cart>>() {
            public void onResponse(Call<List<Cart>> c, Response<List<Cart>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    addCartItem(r.body().get(0).id, product);
                } else {
                    Cart cart = new Cart();
                    cart.user_id = userId;
                    carts.createCart(cart).enqueue(new Callback<Void>() {
                        public void onResponse(Call<Void> cc, Response<Void> rr) {
                            if (!rr.isSuccessful()) {
                                Toast.makeText(getContext(), "Failed to create cart", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            carts.getMyCart("eq." + userId, "*").enqueue(new Callback<List<Cart>>() {
                                public void onResponse(Call<List<Cart>> c2, Response<List<Cart>> r2) {
                                    if (r2.isSuccessful() && r2.body() != null && !r2.body().isEmpty()) {
                                        addCartItem(r2.body().get(0).id, product);
                                    } else {
                                        Toast.makeText(getContext(), "Failed to get cart", Toast.LENGTH_SHORT).show();
                                    }
                                }
                                public void onFailure(Call<List<Cart>> c2, Throwable t2) {
                                    Toast.makeText(getContext(), t2.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                        public void onFailure(Call<Void> cc, Throwable t) {
                            Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
            public void onFailure(Call<List<Cart>> c, Throwable t) {
                Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addCartItem(String cartId, Product product) {
        CartItemsApi api = SupabaseClient.get().create(CartItemsApi.class);
        api.list("eq." + cartId, "*").enqueue(new Callback<List<CartItem>>() {
            public void onResponse(Call<List<CartItem>> c, Response<List<CartItem>> r) {
                CartItem existing = null;
                if (r.isSuccessful() && r.body() != null) {
                    for (CartItem ci : r.body()) {
                        if (product.id != null && product.id.equals(ci.product_id)) {
                            existing = ci;
                            break;
                        }
                    }
                }
                String plan = product.price_daily != null ? "DAILY" : "WEEKLY";
                if (existing != null) {
                    CartItem update = new CartItem();
                    update.quantity = existing.quantity + 1;
                    update.rental_plan = plan;
                    update.start_at = existing.start_at;
                    update.end_at = existing.end_at;
                    api.update("eq." + existing.id, update).enqueue(new Callback<Void>() {
                        public void onResponse(Call<Void> cc, Response<Void> rr) {
                            if (rr.isSuccessful()) {
                                Toast.makeText(getContext(), "Quantity updated in cart", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(getContext(), "Failed to update cart", Toast.LENGTH_SHORT).show();
                            }
                        }
                        public void onFailure(Call<Void> cc, Throwable t) {
                            Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    CartItem item = new CartItem();
                    item.cart_id = cartId;
                    item.product_id = product.id;
                    item.rental_plan = plan;
                    item.quantity = 1;
                    SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                    Calendar cal = Calendar.getInstance();
                    item.start_at = fmt.format(cal.getTime());
                    cal.add(Calendar.DAY_OF_MONTH, 1);
                    item.end_at = fmt.format(cal.getTime());
                    api.add(item).enqueue(new Callback<Void>() {
                        public void onResponse(Call<Void> cc, Response<Void> rr) {
                            if (rr.isSuccessful()) {
                                Toast.makeText(getContext(), R.string.added_to_cart, Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(getContext(), "Failed to add to cart", Toast.LENGTH_SHORT).show();
                            }
                        }
                        public void onFailure(Call<Void> cc, Throwable t) {
                            Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
            public void onFailure(Call<List<CartItem>> c, Throwable t) {
                Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
