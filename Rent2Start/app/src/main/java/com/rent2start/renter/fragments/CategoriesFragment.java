package com.rent2start.renter.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.activities.CategoryActivity;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Category;
import com.rent2start.common.models.Product;
import com.rent2start.network.CategoriesApi;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.CategoryAdapter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CategoriesFragment extends Fragment {

    private RecyclerView recycler;
    private CategoryAdapter adapter;
    private ProgressBar progress;
    private View emptyState;
    private EditText searchInput;

    private List<Category> allCategories = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_categories, container, false);
        SessionManager.init(requireContext());
        SupabaseClient.init(requireContext());

        recycler = v.findViewById(R.id.recycler);
        progress = v.findViewById(R.id.progress);
        emptyState = v.findViewById(R.id.emptyState);
        searchInput = v.findViewById(R.id.searchCategories);

        recycler.setLayoutManager(new GridLayoutManager(getContext(), 2));
        adapter = new CategoryAdapter(category -> {
            Intent intent = new Intent(getContext(), CategoryActivity.class);
            intent.putExtra("category_id", category.id);
            intent.putExtra("category_name", category.name);
            startActivity(intent);
        });
        recycler.setAdapter(adapter);

        searchInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { applyFilter(s.toString()); }
        });

        loadCategories();
        return v;
    }

    private void loadCategories() {
        progress.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        CategoriesApi api = SupabaseClient.get().create(CategoriesApi.class);
        api.list("eq.true", "*", "sort_order.asc").enqueue(new Callback<List<Category>>() {
            public void onResponse(Call<List<Category>> c, Response<List<Category>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    allCategories = r.body();
                    loadProductCounts();
                } else {
                    finishLoading(allCategories);
                }
            }
            public void onFailure(Call<List<Category>> c, Throwable t) { finishLoading(allCategories); }
        });
    }

    private void loadProductCounts() {
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list(null, "eq.ACTIVE", null, null, null, null, "id,category_id", Integer.valueOf(1000), Integer.valueOf(0), null)
                .enqueue(new Callback<List<Product>>() {
                    public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                        Map<String, Integer> counts = new HashMap<>();
                        if (r.isSuccessful() && r.body() != null) {
                            for (Product p : r.body()) {
                                if (p.category_id == null) continue;
                                Integer current = counts.get(p.category_id);
                                counts.put(p.category_id, (current != null ? current : 0) + 1);
                            }
                        }
                        for (Category cat : allCategories) {
                            Integer cnt = counts.get(cat.id);
                            cat.product_count = cnt != null ? cnt : 0;
                        }
                        finishLoading(allCategories);
                    }
                    public void onFailure(Call<List<Product>> c, Throwable t) { finishLoading(allCategories); }
                });
    }

    private void finishLoading(List<Category> list) {
        progress.setVisibility(View.GONE);
        adapter.setItems(list);
        if (list.isEmpty()) emptyState.setVisibility(View.VISIBLE);
        applyFilter(searchInput.getText().toString());
    }

    private void applyFilter(String query) {
        if (allCategories == null) return;
        String q = query == null ? "" : query.trim().toLowerCase();
        List<Category> filtered = new ArrayList<>();
        for (Category c : allCategories) {
            if (q.isEmpty() || (c.name != null && c.name.toLowerCase().contains(q))) {
                filtered.add(c);
            }
        }
        adapter.setItems(filtered);
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }
}