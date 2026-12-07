package com.rent2start.renter.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.rent2start.R;
import com.rent2start.activities.OrderDetailsActivity;
import com.rent2start.activities.RenterMainActivity;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Order;
import com.rent2start.common.models.OrderItem;
import com.rent2start.common.models.Product;
import com.rent2start.network.OrderItemsApi;
import com.rent2start.network.OrdersApi;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.RentalsAdapter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RentalsFragment extends Fragment {

    private static final String TAG = "RentalsFragment";

    private static final int FILTER_ALL = 0;
    private static final int FILTER_PENDING = 1;
    private static final int FILTER_CONFIRMED = 2;
    private static final int FILTER_ACTIVE = 3;
    private static final int FILTER_COMPLETED = 4;
    private static final int FILTER_CANCELLED = 5;

    private RecyclerView recycler;
    private RentalsAdapter adapter;
    private ProgressBar progress;
    private SwipeRefreshLayout swipeRefresh;
    private LinearLayout emptyState;
    private LinearLayout errorState;
    private Button exploreButton;
    private Button retryButton;
    private ChipGroup filterChips;

    private final List<Order> allOrders = new ArrayList<>();
    private final Map<String, Product> productMap = new HashMap<>();
    private int currentFilter = FILTER_ALL;
    private boolean loading = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_rentals, container, false);
        SessionManager.init(requireContext());
        SupabaseClient.init(requireContext());

        recycler = v.findViewById(R.id.recycler);
        progress = v.findViewById(R.id.progress);
        swipeRefresh = v.findViewById(R.id.swipeRefresh);
        emptyState = v.findViewById(R.id.emptyState);
        errorState = v.findViewById(R.id.errorState);
        exploreButton = v.findViewById(R.id.exploreButton);
        retryButton = v.findViewById(R.id.retryButton);
        filterChips = v.findViewById(R.id.filterChips);

        recycler.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new RentalsAdapter(new ArrayList<>(), productMap, order -> {
            Intent i = new Intent(getContext(), OrderDetailsActivity.class);
            i.putExtra("order_id", order.id);
            i.putExtra("delivery_charge", order.deliveryCharge);
            i.putExtra("platform_fee", order.platformFee);
            i.putExtra("express_fee", order.expressFee);
            i.putExtra("express_delivery", order.expressDelivery);
            startActivity(i);
        });
        recycler.setAdapter(adapter);

        setupFilterChips();

        swipeRefresh.setOnRefreshListener(this::loadOrders);

        exploreButton.setOnClickListener(view -> {
            if (getActivity() instanceof RenterMainActivity) {
                ((RenterMainActivity) getActivity()).selectTab(R.id.nav_home);
            }
        });

        retryButton.setOnClickListener(v2 -> loadOrders());

        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadOrders();
    }

    private void setupFilterChips() {
        String[] labels = {
                getString(R.string.filter_all),
                getString(R.string.filter_pending),
                getString(R.string.filter_confirmed),
                getString(R.string.filter_active),
                getString(R.string.filter_completed),
                getString(R.string.filter_cancelled)
        };
        int[] filterIds = {
                FILTER_ALL, FILTER_PENDING, FILTER_CONFIRMED, FILTER_ACTIVE, FILTER_COMPLETED, FILTER_CANCELLED
        };
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            final int fId = filterIds[i];
            Chip chip = new Chip(requireContext());
            chip.setText(labels[idx]);
            chip.setCheckable(true);
            chip.setChecked(idx == 0);
            chip.setChipBackgroundColor(ContextCompat.getColorStateList(requireContext(), R.color.filter_chip_bg));
            chip.setTextColor(getContext().getColorStateList(R.color.filter_chip_text));
            chip.setOnClickListener(v -> {
                for (int j = 0; j < filterChips.getChildCount(); j++) {
                    Chip c = (Chip) filterChips.getChildAt(j);
                    c.setChecked(j == idx);
                }
                currentFilter = fId;
                applyFilter();
            });
            filterChips.addView(chip);
        }
    }

    private void applyFilter() {
        List<Order> filtered = new ArrayList<>();
        for (Order o : allOrders) {
            String status = o.status != null ? o.status.toUpperCase() : "";
            switch (currentFilter) {
                case FILTER_ALL:
                    filtered.add(o);
                    break;
                case FILTER_PENDING:
                    if (status.equals("PENDING") || status.equals("BOOKED") || status.equals("RESERVED")) filtered.add(o);
                    break;
                case FILTER_CONFIRMED:
                    if (status.equals("CONFIRMED")) filtered.add(o);
                    break;
                case FILTER_ACTIVE:
                    if (status.equals("ACTIVE") || status.equals("IN_PROGRESS") || status.equals("DELIVERED")) filtered.add(o);
                    break;
                case FILTER_COMPLETED:
                    if (status.equals("COMPLETED")) filtered.add(o);
                    break;
                case FILTER_CANCELLED:
                    if (status.equals("CANCELLED") || status.equals("REJECTED")) filtered.add(o);
                    break;
            }
        }
        adapter.setItems(filtered);
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        errorState.setVisibility(View.GONE);
        recycler.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void loadOrders() {
        if (loading) return;
        loading = true;
        swipeRefresh.setRefreshing(true);
        progress.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        errorState.setVisibility(View.GONE);
        recycler.setVisibility(View.GONE);

        String userId = SessionManager.getInstance().getUserId();
        Log.d(TAG, "loadOrders: userId=" + userId);
        if (TextUtils.isEmpty(userId)) {
            loading = false;
            swipeRefresh.setRefreshing(false);
            progress.setVisibility(View.GONE);
            errorState.setVisibility(View.VISIBLE);
            return;
        }

        OrdersApi api = SupabaseClient.get().create(OrdersApi.class);
        api.list("(user_id.eq." + userId + ")", "*", "created_at.desc").enqueue(new Callback<List<Order>>() {
            public void onResponse(Call<List<Order>> c, Response<List<Order>> r) {
                loading = false;
                swipeRefresh.setRefreshing(false);
                progress.setVisibility(View.GONE);
                if (!r.isSuccessful() || r.body() == null) {
                    Log.e(TAG, "loadOrders: unsuccessful or null body, code=" + r.code());
                    errorState.setVisibility(View.VISIBLE);
                    return;
                }
                Log.d(TAG, "loadOrders: got " + r.body().size() + " orders");
                allOrders.clear();
                allOrders.addAll(r.body());

                List<String> orderIds = new ArrayList<>();
                for (Order o : r.body()) {
                    if (o.id != null) orderIds.add(o.id);
                }

                if (orderIds.isEmpty()) {
                    applyFilter();
                } else {
                    loadOrderItems(orderIds);
                }
            }
            public void onFailure(Call<List<Order>> c, Throwable t) {
                loading = false;
                swipeRefresh.setRefreshing(false);
                progress.setVisibility(View.GONE);
                Log.e(TAG, "loadOrders: onFailure " + t.getMessage(), t);
                errorState.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadOrderItems(List<String> orderIds) {
        Log.d(TAG, "loadOrderItems: fetching items for " + orderIds.size() + " orders");
        String idFilter = "in.(" + TextUtils.join(",", orderIds) + ")";
        OrderItemsApi api = SupabaseClient.get().create(OrderItemsApi.class);
        api.list(idFilter, "*", "created_at.asc").enqueue(new Callback<List<OrderItem>>() {
            public void onResponse(Call<List<OrderItem>> c, Response<List<OrderItem>> r) {
                Map<String, List<OrderItem>> itemsByOrder = new HashMap<>();
                int totalItems = 0;
                if (r.isSuccessful() && r.body() != null) {
                    totalItems = r.body().size();
                    for (OrderItem it : r.body()) {
                        if (it.order_id != null) {
                            itemsByOrder.computeIfAbsent(it.order_id, k -> new ArrayList<>()).add(it);
                        }
                    }
                }
                Log.d(TAG, "loadOrderItems: got " + totalItems + " items");
                for (Order o : allOrders) {
                    o.items = itemsByOrder.get(o.id);
                    Log.d(TAG, "  order " + o.id.substring(0, 8) + " items=" + (o.items != null ? o.items.size() : 0));
                }

                Set<String> productIds = new HashSet<>();
                for (Order o : allOrders) {
                    if (o.items != null) {
                        for (OrderItem it : o.items) {
                            if (it.product_id != null) productIds.add(it.product_id);
                        }
                    }
                }

                if (productIds.isEmpty()) {
                    applyFilter();
                } else {
                    loadProducts(new ArrayList<>(productIds));
                }
            }
            public void onFailure(Call<List<OrderItem>> c, Throwable t) {
                Log.e(TAG, "loadOrderItems: onFailure " + t.getMessage(), t);
                applyFilter();
            }
        });
    }

    private void loadProducts(List<String> ids) {
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        String idFilter = "in.(" + TextUtils.join(",", ids) + ")";
        api.list(idFilter, null, null, null, null, null, "*,product_images(*)", Integer.valueOf(ids.size()), Integer.valueOf(0), null)
                .enqueue(new Callback<List<Product>>() {
                    public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                        if (r.isSuccessful() && r.body() != null) {
                            productMap.clear();
                            for (Product p : r.body()) {
                                if (p.id != null) productMap.put(p.id, p);
                            }
                        }
                        adapter.notifyDataSetChanged();
                        applyFilter();
                    }
                    public void onFailure(Call<List<Product>> c, Throwable t) {
                        applyFilter();
                    }
                });
    }
}
