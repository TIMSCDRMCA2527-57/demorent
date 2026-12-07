package com.rent2start.renter.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.common.models.Product;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.ProductAdapter;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CategoryFragment extends Fragment {
    private static final String ARG_CAT = "cat";
    private RecyclerView recycler;
    private ProductAdapter adapter;
    private TextView empty;

    public static CategoryFragment newInstance(String categoryId) {
        CategoryFragment f = new CategoryFragment();
        Bundle b = new Bundle(); b.putString(ARG_CAT, categoryId); f.setArguments(b); return f;
    }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_category, container, false);
        recycler = v.findViewById(R.id.recycler);
        empty = v.findViewById(R.id.empty);
        recycler.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new ProductAdapter(
                (product) -> {
                    // Navigate to product details
                },
                (product, inWishlist) -> {
                    // Toggle wishlist
                }
        );
        recycler.setAdapter(adapter);
        load();
        return v;
    }

    private void load() {
        String cat = getArguments() != null ? getArguments().getString(ARG_CAT) : null;
        String filter = cat != null ? "eq." + cat : null;
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        // products has no category filter param in current API signature; note gap: add category_id filter support.
        api.list(null, "eq.ACTIVE", null, null, null, null, "*,product_images(*)", Integer.valueOf(40), Integer.valueOf(0), "created_at.desc").enqueue(new Callback<List<Product>>() {
            public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                List<Product> filtered = new ArrayList<>();
                if (r.isSuccessful() && r.body() != null) {
                    for (Product p : r.body()) if (cat == null || cat.equals(p.category_id)) filtered.add(p);
                }
                adapter.setItems(filtered);
                empty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
            }
            public void onFailure(Call<List<Product>> c, Throwable t) { empty.setText(t.getMessage()); empty.setVisibility(View.VISIBLE); }
        });
    }
}
