package com.rent2start.renter.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.activities.CheckoutActivity;
import com.rent2start.activities.RenterMainActivity;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Cart;
import com.rent2start.common.models.CartItem;
import com.rent2start.common.models.Product;
import com.rent2start.network.CartItemsApi;
import com.rent2start.network.CartsApi;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.CartAdapter;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CartFragment extends Fragment {

    private ProgressBar progress;
    private View emptyState;
    private View errorState;
    private Button retryButton;
    private Button exploreButton;
    private RecyclerView recycler;
    private Button checkoutButton;
    private CartAdapter adapter;
    private TextView subtotalView, totalView, deliveryView, depositView, discountView, taxView, platformFeeView;
    private TextView itemCountView;
    private View orderSummaryCard;
    private final Map<String, Product> productMap = new HashMap<>();
    private List<CartItem> cartItems = new ArrayList<>();
    private String cartId;
    private String userId;
    private boolean loading = false;
    private boolean viewDestroyed = false;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_cart, container, false);
        SessionManager.init(requireContext());
        SupabaseClient.init(requireContext());

        progress = v.findViewById(R.id.progress);
        emptyState = v.findViewById(R.id.emptyState);
        errorState = v.findViewById(R.id.errorState);
        retryButton = v.findViewById(R.id.retryButton);
        exploreButton = v.findViewById(R.id.exploreButton);
        recycler = v.findViewById(R.id.recycler);
        checkoutButton = v.findViewById(R.id.checkoutButton);
        subtotalView = v.findViewById(R.id.subtotalValue);
        totalView = v.findViewById(R.id.totalValue);
        deliveryView = v.findViewById(R.id.deliveryValue);
        depositView = v.findViewById(R.id.depositValue);
        discountView = v.findViewById(R.id.discountValue);
        taxView = v.findViewById(R.id.taxValue);
        platformFeeView = v.findViewById(R.id.platformFeeValue);
        itemCountView = v.findViewById(R.id.cartItemCount);
        orderSummaryCard = v.findViewById(R.id.orderSummaryCard);

        recycler.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new CartAdapter(productMap);
        recycler.setAdapter(adapter);

        adapter.setOnItemActionListener(new CartAdapter.OnItemActionListener() {
            public void onRemove(CartItem item) { removeItem(item); }
            public void onQuantityChanged(CartItem item, int newQty) { updateQuantity(item, newQty); }
        });

        checkoutButton.setOnClickListener(view -> {
            if (getContext() == null) return;
            if (cartItems == null || cartItems.isEmpty()) {
                Toast.makeText(getContext(), R.string.cart_empty, Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(getContext(), CheckoutActivity.class));
        });

        retryButton.setOnClickListener(view -> loadCart());

        exploreButton.setOnClickListener(view -> {
            if (getActivity() instanceof RenterMainActivity) {
                ((RenterMainActivity) getActivity()).selectTab(R.id.nav_home);
            }
        });

        loadCart();
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        viewDestroyed = false;
        if (!loading) {
            loadCart();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        viewDestroyed = true;
    }

    private boolean viewValid() { return isAdded() && !viewDestroyed; }

    private void loadCart() {
        if (!viewValid()) return;
        userId = SessionManager.getInstance().getUserId();
        if (userId == null) {
            progress.setVisibility(View.GONE);
            emptyState.setVisibility(View.VISIBLE);
            errorState.setVisibility(View.GONE);
            recycler.setVisibility(View.GONE);
            checkoutButton.setVisibility(View.GONE);
            return;
        }
        loading = true;
        progress.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        errorState.setVisibility(View.GONE);
        recycler.setVisibility(View.GONE);
        checkoutButton.setVisibility(View.GONE);

        CartsApi api = SupabaseClient.get().create(CartsApi.class);
        api.getMyCart("eq." + userId, "*").enqueue(new Callback<List<Cart>>() {
            public void onResponse(Call<List<Cart>> c, Response<List<Cart>> r) {
                loading = false;
                if (!viewValid()) return;
                progress.setVisibility(View.GONE);
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    cartId = r.body().get(0).id;
                    loadCartItems(cartId);
                } else {
                    emptyState.setVisibility(View.VISIBLE);
                    recycler.setVisibility(View.GONE);
                    checkoutButton.setVisibility(View.GONE);
                    orderSummaryCard.setVisibility(View.GONE);
                    updateTotals(new ArrayList<>());
                }
            }
            public void onFailure(Call<List<Cart>> c, Throwable t) {
                loading = false;
                if (!viewValid()) return;
                progress.setVisibility(View.GONE);
                errorState.setVisibility(View.VISIBLE);
                recycler.setVisibility(View.GONE);
                checkoutButton.setVisibility(View.GONE);
            }
        });
    }

    private void loadCartItems(String cartId) {
        if (!viewValid()) return;
        CartItemsApi api = SupabaseClient.get().create(CartItemsApi.class);
        api.list("eq." + cartId, "*").enqueue(new Callback<List<CartItem>>() {
            public void onResponse(Call<List<CartItem>> c, Response<List<CartItem>> r) {
                if (!viewValid()) return;
                progress.setVisibility(View.GONE);
                List<CartItem> items = r.isSuccessful() && r.body() != null ? r.body() : new ArrayList<>();
                cartItems = items;

                productMap.clear();
                if (items.isEmpty()) {
                    emptyState.setVisibility(View.VISIBLE);
                    checkoutButton.setVisibility(View.GONE);
                    recycler.setVisibility(View.GONE);
                    orderSummaryCard.setVisibility(View.GONE);
                    updateTotals(items);
                    return;
                }
                loadProducts(items);
                adapter.setItems(items);
                emptyState.setVisibility(View.GONE);
                checkoutButton.setVisibility(View.VISIBLE);
                recycler.setVisibility(View.VISIBLE);
                orderSummaryCard.setVisibility(View.VISIBLE);
                updateTotals(items);
            }
            public void onFailure(Call<List<CartItem>> c, Throwable t) {
                if (!viewValid()) return;
                progress.setVisibility(View.GONE);
                errorState.setVisibility(View.VISIBLE);
                recycler.setVisibility(View.GONE);
                checkoutButton.setVisibility(View.GONE);
            }
        });
    }

    private void loadProducts(List<CartItem> items) {
        if (!viewValid()) return;
        StringBuilder sb = new StringBuilder("in.(");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(items.get(i).product_id);
        }
        sb.append(')');

        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list(sb.toString(), null, null, null, null, null, "*", null, null, null).enqueue(new Callback<List<Product>>() {
            public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                if (!viewValid()) return;
                if (r.isSuccessful() && r.body() != null) {
                    for (Product p : r.body()) {
                        if (p.id != null) productMap.put(p.id, p);
                    }
                    adapter.setItems(cartItems);
                    updateTotals(cartItems);
                }
            }
            public void onFailure(Call<List<Product>> c, Throwable t) { }
        });
    }

    private void removeItem(CartItem item) {
        if (!viewValid()) return;
        CartItemsApi api = SupabaseClient.get().create(CartItemsApi.class);
        api.remove("eq." + item.id).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (!viewValid()) return;
                if (r.isSuccessful()) {
                    cartItems.remove(item);
                    productMap.remove(item.product_id);
                    adapter.setItems(cartItems);
                    updateTotals(cartItems);
                    if (cartItems.isEmpty()) {
                        emptyState.setVisibility(View.VISIBLE);
                        checkoutButton.setVisibility(View.GONE);
                        recycler.setVisibility(View.GONE);
                        orderSummaryCard.setVisibility(View.GONE);
                    }
                    Toast.makeText(getContext(), R.string.item_removed, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(getContext(), R.string.remove_failed, Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) { Toast.makeText(getContext(), R.string.remove_failed, Toast.LENGTH_SHORT).show(); }
        });
    }

    private long lastQtyUpdateTime = 0;

    private void updateQuantity(CartItem item, int newQty) {
        if (newQty < 1) return;
        // Debounce: ignore rapid taps within 500ms
        long now = System.currentTimeMillis();
        if (now - lastQtyUpdateTime < 500) return;
        lastQtyUpdateTime = now;
        Product p = productMap.get(item.product_id);
        if (p != null && newQty > p.available_qty) {
            Toast.makeText(getContext(), "Only " + p.available_qty + " available", Toast.LENGTH_SHORT).show();
            return;
        }
        CartItem update = new CartItem();
        update.quantity = newQty;
        update.rental_plan = item.rental_plan;
        update.start_at = item.start_at;
        update.end_at = item.end_at;
        CartItemsApi api = SupabaseClient.get().create(CartItemsApi.class);
        api.update("eq." + item.id, update).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (!viewValid()) return;
                progress.setVisibility(View.GONE);
                if (r.isSuccessful()) {
                    String itemId = item.id;
                    for (int i = 0; i < cartItems.size(); i++) {
                        CartItem ci = cartItems.get(i);
                        if (ci.id != null && ci.id.equals(itemId)) {
                            ci.quantity = newQty;
                            break;
                        }
                    }
                    adapter.setItems(cartItems);
                    updateTotals(cartItems);
                } else {
                    Toast.makeText(getContext(), R.string.update_failed, Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) { Toast.makeText(getContext(), R.string.update_failed, Toast.LENGTH_SHORT).show(); }
        });
    }

    private void updateTotals(List<CartItem> items) {
        int totalUnits = 0;
        double subtotal = 0;
        double totalDeposit = 0;
        for (CartItem it : items) {
            Product p = productMap.get(it.product_id);
            if (p == null) continue;
            totalUnits += it.quantity;
            double price = 0;
            String plan = it.rental_plan != null ? it.rental_plan : "DAILY";
            switch (plan) {
                case "DAILY": price = p.price_daily != null ? p.price_daily : 0; break;
                case "WEEKLY": price = p.price_weekly != null ? p.price_weekly : 0; break;
                case "MONTHLY": price = p.price_monthly != null ? p.price_monthly : 0; break;
                case "QUARTERLY": price = p.price_quarterly != null ? p.price_quarterly : 0; break;
                case "HALF_YEARLY": price = p.price_half_yearly != null ? p.price_half_yearly : 0; break;
                case "SIX_MONTH": price = p.price_half_yearly != null ? p.price_half_yearly : 0; break;
                case "YEARLY": price = p.price_yearly != null ? p.price_yearly : 0; break;
            }
            subtotal += price * it.quantity;
            totalDeposit += p.deposit_amount * it.quantity;
        }
        itemCountView.setText(getString(R.string.cart_items_count, totalUnits));
        double tax = subtotal * 0.18;
        double delivery = 200;
        double discount = 0;
        double platformFee = 20;
        double total = subtotal + totalDeposit + Math.ceil(tax) + delivery + platformFee - discount;
        NumberFormat fmt = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));
        subtotalView.setText(fmt.format(subtotal));
        deliveryView.setText(fmt.format(delivery));
        depositView.setText(fmt.format(totalDeposit));
        discountView.setText("- " + fmt.format(discount));
        taxView.setText(fmt.format(Math.ceil(tax)));
        platformFeeView.setText(fmt.format(platformFee));
        totalView.setText(fmt.format(total));
    }
}
