package com.rent2start.lender.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.rent2start.R;
import com.rent2start.activities.AddProductActivity;
import com.rent2start.activities.LenderEarningsActivity;
import com.rent2start.activities.LenderProductsActivity;
import com.rent2start.activities.LenderProfileActivity;
import com.rent2start.activities.LenderTransactionsActivity;
import com.rent2start.activities.RentalRequestDetailsActivity;
import com.rent2start.activities.RentalRequestsActivity;
import com.rent2start.activities.EditProductActivity;
import com.rent2start.activities.RenterMainActivity;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.DashboardStat;
import com.rent2start.common.models.EarningItem;
import com.rent2start.common.models.LenderDashboardStats;
import com.rent2start.common.models.Product;
import com.rent2start.common.models.RentalRequest;
import com.rent2start.lender.adapters.DashboardStatAdapter;
import com.rent2start.lender.adapters.EarningAdapter;
import com.rent2start.lender.adapters.LenderProductAdapter;
import com.rent2start.lender.adapters.RentalRequestAdapter;
import com.rent2start.network.LenderApi;
import com.rent2start.network.ProfilesApi;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LenderDashboardFragment extends Fragment implements 
        RentalRequestAdapter.OnRequestActionListener,
        LenderProductAdapter.OnProductActionListener {

    // Views
    private TextView greetingText;
    private TextView lenderNameText;
    private RecyclerView statsRecyclerView;
    private RecyclerView earningsRecyclerView;
    private RecyclerView requestsRecyclerView;
    private RecyclerView productsRecyclerView;
    private ProgressBar progressBar;
    private View emptyState;
    private TextView emptyStateText;
    private View errorState;
    private TextView errorStateText;
    private View retryButton;
    private com.google.android.material.floatingactionbutton.FloatingActionButton fabAddProduct;

    // Adapters
    private DashboardStatAdapter statAdapter;
    private EarningAdapter earningAdapter;
    private RentalRequestAdapter requestAdapter;
    private LenderProductAdapter productAdapter;

    // Data
    private String userId;
    private String userEmail;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_lender_dashboard, container, false);
        initViews(v);
        setupAdapters();
        setupClickListeners(v);
        loadData();
        return v;
    }

    private void initViews(View v) {
        greetingText = v.findViewById(R.id.greetingText);
        lenderNameText = v.findViewById(R.id.lenderNameText);
        statsRecyclerView = v.findViewById(R.id.statsRecyclerView);
        earningsRecyclerView = v.findViewById(R.id.earningsRecyclerView);
        requestsRecyclerView = v.findViewById(R.id.requestsRecyclerView);
        productsRecyclerView = v.findViewById(R.id.productsRecyclerView);
        progressBar = v.findViewById(R.id.progressBar);
        emptyState = v.findViewById(R.id.emptyState);
        emptyStateText = v.findViewById(R.id.emptyStateText);
        errorState = v.findViewById(R.id.errorState);
        errorStateText = v.findViewById(R.id.errorStateText);
        retryButton = v.findViewById(R.id.retryButton);
        fabAddProduct = v.findViewById(R.id.fabAddProduct);

        // Initialize SessionManager and get user info
        SessionManager.init(requireContext());
        SupabaseClient.init(requireContext());
        userId = SessionManager.getInstance().getUserId();
        userEmail = SessionManager.getInstance().getEmail();
    }

    private void setupAdapters() {
        // Stats RecyclerView - vertical rows (one below the other)
        statAdapter = new DashboardStatAdapter();
        statsRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        statsRecyclerView.setAdapter(statAdapter);
        statsRecyclerView.setNestedScrollingEnabled(false);

        // Earnings RecyclerView - horizontal
        earningAdapter = new EarningAdapter();
        earningsRecyclerView.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        earningsRecyclerView.setAdapter(earningAdapter);
        earningsRecyclerView.setNestedScrollingEnabled(false);

        // Requests RecyclerView - vertical
        requestAdapter = new RentalRequestAdapter(requireContext(), this);
        requestsRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        requestsRecyclerView.setAdapter(requestAdapter);
        requestsRecyclerView.setNestedScrollingEnabled(false);

        // Products RecyclerView - 2 column grid
        productAdapter = new LenderProductAdapter(requireContext(), this);
        productsRecyclerView.setLayoutManager(new GridLayoutManager(getContext(), 2));
        productsRecyclerView.setAdapter(productAdapter);
        productsRecyclerView.setNestedScrollingEnabled(false);
    }

    private void setupClickListeners(View rootView) {
        // View All buttons
        rootView.findViewById(R.id.earningsViewAll).setOnClickListener(v -> 
            startActivity(new Intent(getContext(), LenderTransactionsActivity.class)));
        rootView.findViewById(R.id.requestsViewAll).setOnClickListener(v -> 
            startActivity(new Intent(getContext(), RentalRequestsActivity.class)));
        rootView.findViewById(R.id.productsViewAll).setOnClickListener(v -> 
            startActivity(new Intent(getContext(), LenderProductsActivity.class)));

        // FAB Add Product
        fabAddProduct.setOnClickListener(v -> 
            startActivity(new Intent(getContext(), AddProductActivity.class)));

        // Retry button
        retryButton.setOnClickListener(v -> loadData());

        // Top back arrow -> return to renter home
        MaterialToolbar toolbar = rootView.findViewById(R.id.toolbar);
        if (toolbar != null) {
            toolbar.setNavigationOnClickListener(v -> {
                Intent i = new Intent(getContext(), RenterMainActivity.class);
                i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                if (getActivity() != null) getActivity().finish();
            });
        }
    }

    private void loadData() {
        showLoading(true);
        loadLenderProfile();
        loadDashboardStats();
        loadRentalRequests();
        loadLenderProducts();
    }

    private void loadLenderProfile() {
        ProfilesApi api = SupabaseClient.get().create(ProfilesApi.class);
        api.getMyProfile("eq." + userId, "*").enqueue(new Callback<List<com.rent2start.common.models.Profile>>() {
            @Override
            public void onResponse(Call<List<com.rent2start.common.models.Profile>> call, Response<List<com.rent2start.common.models.Profile>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    com.rent2start.common.models.Profile profile = response.body().get(0);
                    String name = profile.full_name != null ? profile.full_name : "Lender";
                    lenderNameText.setText(name);
                    greetingText.setText(getString(R.string.lender_greeting, name));
                }
            }

            @Override
            public void onFailure(Call<List<com.rent2start.common.models.Profile>> call, Throwable t) {
                lenderNameText.setText("Lender");
                greetingText.setText(getString(R.string.lender_greeting, "Lender"));
            }
        });
    }

    private void loadDashboardStats() {
        LenderApi api = SupabaseClient.get().create(LenderApi.class);
        android.util.Log.d("LenderDashboard", "loadDashboardStats: calling RPC with userId=" + userId);
        api.getDashboardStats(userId).enqueue(new Callback<LenderDashboardStats>() {
            @Override
            public void onResponse(Call<LenderDashboardStats> call, Response<LenderDashboardStats> response) {
                android.util.Log.d("LenderDashboard", "Stats response: code=" + response.code() + ", body=" + response.body());
                if (response.isSuccessful() && response.body() != null) {
                    LenderDashboardStats stats = response.body();
                    setupStats(stats);
                    setupEarnings(stats);
                } else {
                    String errorBody = "";
                    try {
                        if (response.errorBody() != null) errorBody = response.errorBody().string();
                    } catch (Exception e) {}
                    android.util.Log.w("LenderDashboard", "Stats RPC failed: " + response.code() + " " + errorBody);
                    loadProductCountFallback();
                    setupDefaultEarnings();
                }
                checkEmptyState();
                showLoading(false);
            }

            @Override
            public void onFailure(Call<LenderDashboardStats> call, Throwable t) {
                android.util.Log.e("LenderDashboard", "Stats RPC error", t);
                loadProductCountFallback();
                setupDefaultEarnings();
                checkEmptyState();
                showLoading(false);
            }
        });
    }

    private void loadProductCountFallback() {
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list(null, null, null, "eq." + userId, null, null, "id", Integer.valueOf(20), Integer.valueOf(0), "created_at.desc").enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Product> products = response.body();
                    int total = products.size();
                    int active = 0;
                    int unavailable = 0;
                    int outOfStock = 0;
                    for (Product p : products) {
                        if ("ACTIVE".equals(p.status)) active++;
                        else if ("UNAVAILABLE".equals(p.status)) unavailable++;
                        else if (p.available_qty == 0 && !"REMOVED".equals(p.status) && !"DRAFT".equals(p.status)) outOfStock++;
                    }
                    LenderDashboardStats stats = new LenderDashboardStats();
                    stats.totalProductsListed = total;
                    stats.activeProducts = active;
                    stats.unavailableProducts = unavailable;
                    stats.outOfStockProducts = outOfStock;
                    stats.activeRentals = 0;
                    stats.pendingRequests = 0;
                    stats.totalEarnings = 0;
                    setupStats(stats);
                } else {
                    setupDefaultStats();
                }
                checkEmptyState();
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                android.util.Log.e("LenderDashboard", "Fallback product count failed", t);
                setupDefaultStats();
                checkEmptyState();
            }
        });
    }

    private void setupStats(LenderDashboardStats stats) {
        List<DashboardStat> statItems = new ArrayList<>();
        
        statItems.add(new DashboardStat(
            "Total Products", String.valueOf(stats.totalProductsListed), 
            R.drawable.ic_view_module, R.drawable.bg_chip_blue, "neutral"));
        
        statItems.add(new DashboardStat(
            "Active", String.valueOf(stats.activeProducts), 
            R.drawable.ic_check_circle, R.drawable.bg_chip_green, "neutral"));
        
        statItems.add(new DashboardStat(
            "Unavailable", String.valueOf(stats.unavailableProducts), 
            R.drawable.ic_pause_circle, R.drawable.bg_chip_blue, "neutral"));
        
        statItems.add(new DashboardStat(
            "Out of Stock", String.valueOf(stats.outOfStockProducts), 
            R.drawable.ic_block, R.drawable.bg_chip_red, "neutral"));
        
        statItems.add(new DashboardStat(
            "Active Rentals", String.valueOf(stats.activeRentals), 
            R.drawable.ic_assignment, R.drawable.bg_chip_green, "neutral"));
        
        statItems.add(new DashboardStat(
            "Pending Requests", String.valueOf(stats.pendingRequests), 
            R.drawable.ic_notifications, R.drawable.bg_chip_gray, "neutral"));
        
        statItems.add(new DashboardStat(
            "Total Earnings", String.format("₹%.0f", stats.totalEarnings), 
            R.drawable.ic_account_balance, R.drawable.bg_chip_blue, "neutral"));

        statAdapter.setItems(statItems);
    }

    private void setupDefaultStats() {
        List<DashboardStat> statItems = new ArrayList<>();
        statItems.add(new DashboardStat("Total Products", "0", R.drawable.ic_view_module, R.drawable.bg_chip_blue, "neutral"));
        statItems.add(new DashboardStat("Active", "0", R.drawable.ic_check_circle, R.drawable.bg_chip_green, "neutral"));
        statItems.add(new DashboardStat("Unavailable", "0", R.drawable.ic_pause_circle, R.drawable.bg_chip_blue, "neutral"));
        statItems.add(new DashboardStat("Out of Stock", "0", R.drawable.ic_block, R.drawable.bg_chip_red, "neutral"));
        statItems.add(new DashboardStat("Active Rentals", "0", R.drawable.ic_assignment, R.drawable.bg_chip_green, "neutral"));
        statItems.add(new DashboardStat("Pending Requests", "0", R.drawable.ic_notifications, R.drawable.bg_chip_gray, "neutral"));
        statItems.add(new DashboardStat("Total Earnings", "₹0", R.drawable.ic_account_balance, R.drawable.bg_chip_blue, "neutral"));
        statAdapter.setItems(statItems);
    }

    private void setupEarnings(LenderDashboardStats stats) {
        List<EarningItem> earningItems = new ArrayList<>();
        
        earningItems.add(new EarningItem("Total Earnings", "All Time", stats.totalEarnings, R.drawable.ic_account_balance, R.drawable.bg_chip_blue));
        earningItems.add(new EarningItem("This Month", "Current Month", stats.currentMonthEarnings, R.drawable.ic_calendar, R.drawable.bg_chip_green));
        earningItems.add(new EarningItem("Pending Payments", "Awaiting Settlement", stats.pendingPayments, R.drawable.ic_receipt, R.drawable.bg_chip_gray));
        earningItems.add(new EarningItem("Completed", "Confirmed Rentals", stats.completedRentalPayments, R.drawable.ic_check_circle, R.drawable.bg_chip_blue));

        earningAdapter.setItems(earningItems);
    }

    private void setupDefaultEarnings() {
        List<EarningItem> earningItems = new ArrayList<>();
        earningItems.add(new EarningItem("Total Earnings", "All Time", 0, R.drawable.ic_account_balance, R.drawable.bg_chip_blue));
        earningItems.add(new EarningItem("This Month", "Current Month", 0, R.drawable.ic_calendar, R.drawable.bg_chip_green));
        earningItems.add(new EarningItem("Pending Payments", "Awaiting Settlement", 0, R.drawable.ic_receipt, R.drawable.bg_chip_gray));
        earningItems.add(new EarningItem("Completed", "Confirmed Rentals", 0, R.drawable.ic_check_circle, R.drawable.bg_chip_blue));
        earningAdapter.setItems(earningItems);
    }

    private void loadRentalRequests() {
        LenderApi api = SupabaseClient.get().create(LenderApi.class);
        api.getRentalRequests(userId, null, 10, 0).enqueue(new Callback<List<RentalRequest>>() {
            @Override
            public void onResponse(Call<List<RentalRequest>> call, Response<List<RentalRequest>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    requestAdapter.setItems(response.body());
                } else {
                    requestAdapter.setItems(new ArrayList<>());
                }
                checkEmptyState();
            }

            @Override
            public void onFailure(Call<List<RentalRequest>> call, Throwable t) {
                requestAdapter.setItems(new ArrayList<>());
                checkEmptyState();
            }
        });
    }

    private void loadLenderProducts() {
        String currentUserId = SessionManager.getInstance().getUserId();
        android.util.Log.d("LenderDashboard", "loadLenderProducts: userId=" + userId + ", currentUserId=" + currentUserId);
        
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list(null, null, null, "eq." + userId, null, null, "*,product_images(*)", Integer.valueOf(20), Integer.valueOf(0), "created_at.desc").enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                android.util.Log.d("LenderDashboard", "Products response: code=" + response.code() + ", body=" + (response.body() != null ? response.body().size() : "null"));
                if (response.isSuccessful() && response.body() != null) {
                    productAdapter.setItems(response.body());
                    android.util.Log.d("LenderDashboard", "Set " + response.body().size() + " products to adapter");
                } else {
                    productAdapter.setItems(new ArrayList<>());
                    android.util.Log.w("LenderDashboard", "Products response not successful or empty");
                }
                checkEmptyState();
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                android.util.Log.e("LenderDashboard", "Products load failed", t);
                productAdapter.setItems(new ArrayList<>());
                checkEmptyState();
            }
        });
    }

    private void checkEmptyState() {
        boolean hasData = (statAdapter.getItemCount() > 0) || 
                          (earningAdapter.getItemCount() > 0) || 
                          (requestAdapter.getItemCount() > 0) || 
                          (productAdapter.getItemCount() > 0);
        
        if (hasData) {
            emptyState.setVisibility(View.GONE);
            errorState.setVisibility(View.GONE);
        } else {
            emptyState.setVisibility(View.VISIBLE);
            emptyStateText.setText("No data available. Start by adding your first product!");
        }
    }

    private void showLoading(boolean show) {
        if (progressBar != null) {
            progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    // RentalRequestAdapter.OnRequestActionListener
    @Override
    public void onAccept(RentalRequest request) {
        acceptRentalRequest(request);
    }

    @Override
    public void onReject(RentalRequest request) {
        rejectRentalRequest(request);
    }

    @Override
    public void onViewDetails(RentalRequest request) {
        Intent intent = new Intent(getContext(), RentalRequestDetailsActivity.class);
        intent.putExtra("request_id", request.id);
        startActivity(intent);
    }

    // LenderProductAdapter.OnProductActionListener
    @Override
    public void onEdit(Product product) {
        Intent intent = new Intent(getContext(), EditProductActivity.class);
        intent.putExtra("product_id", product.id);
        startActivity(intent);
    }

    @Override
    public void onToggle(Product product) {
        toggleProductStatus(product);
    }

    @Override
    public void onMoreOptions(Product product) {
        showProductOptionsMenu(product);
    }

    private void acceptRentalRequest(RentalRequest request) {
        LenderApi api = SupabaseClient.get().create(LenderApi.class);
        LenderApi.AcceptRequestBody body = new LenderApi.AcceptRequestBody();
        body.p_request_id = request.id;
        body.p_lender_id = userId;
        
        api.acceptRentalRequest(body).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(getContext(), "Request accepted successfully", Toast.LENGTH_SHORT).show();
                    loadRentalRequests();
                    loadDashboardStats(); // Refresh stats
                } else {
                    Toast.makeText(getContext(), "Failed to accept request", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(getContext(), "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void rejectRentalRequest(RentalRequest request) {
        // TODO: Show dialog for rejection reason
        LenderApi api = SupabaseClient.get().create(LenderApi.class);
        LenderApi.RejectRequestBody body = new LenderApi.RejectRequestBody();
        body.p_request_id = request.id;
        body.p_lender_id = userId;
        body.p_reason = "Rejected by lender";
        
        api.rejectRentalRequest(body).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(getContext(), "Request rejected", Toast.LENGTH_SHORT).show();
                    loadRentalRequests();
                    loadDashboardStats();
                } else {
                    Toast.makeText(getContext(), "Failed to reject request", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(getContext(), "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void toggleProductStatus(Product product) {
        String newStatus = "ACTIVE".equals(product.status) ? "UNAVAILABLE" : "ACTIVE";
        Product body = new Product();
        body.status = newStatus;
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.update("eq." + product.id, body).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(getContext(),
                            "ACTIVE".equals(newStatus) ? "Product activated" : "Product paused",
                            Toast.LENGTH_SHORT).show();
                    loadLenderProducts();
                    loadDashboardStats();
                } else {
                    Toast.makeText(getContext(), "Failed to update status", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(getContext(), "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void deleteProduct(Product product) {
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Delete product?")
                .setMessage("Delete \"" + product.title + "\"? This cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
                    api.delete("eq." + product.id).enqueue(new Callback<Void>() {
                        @Override
                        public void onResponse(Call<Void> call, Response<Void> response) {
                            if (response.isSuccessful()) {
                                Toast.makeText(getContext(), "Product deleted", Toast.LENGTH_SHORT).show();
                                loadLenderProducts();
                                loadDashboardStats();
                            } else {
                                Toast.makeText(getContext(), "Failed to delete", Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<Void> call, Throwable t) {
                            Toast.makeText(getContext(), "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void showProductOptionsMenu(Product product) {
        PopupMenu popup = new PopupMenu(getContext(), productsRecyclerView);
        popup.getMenuInflater().inflate(R.menu.menu_product_options, popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_edit) {
                onEdit(product);
                return true;
            } else if (id == R.id.action_toggle) {
                onToggle(product);
                return true;
            } else if (id == R.id.action_delete) {
                deleteProduct(product);
                return true;
            }
            return false;
        });
        popup.show();
    }
}