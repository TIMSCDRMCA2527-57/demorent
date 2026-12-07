package com.rent2start.renter.fragments;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.activities.ProductDetailsActivity;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Product;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.ProductAdapter;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ActivityFragment extends Fragment {

    private static final String PREFS_ACTIVITY = "rent2start_activity";
    private static final String KEY_VIEWED_PRODUCTS = "viewed_products";

    private RecyclerView recycler;
    private ProductAdapter adapter;
    private ProgressBar progress;
    private TextView emptyState;

    private final List<Product> products = new ArrayList<>();
    private final List<String> productIds = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_activity, container, false);
        SessionManager.init(requireContext());
        SupabaseClient.init(requireContext());

        recycler = v.findViewById(R.id.recycler);
        progress = v.findViewById(R.id.progress);
        emptyState = v.findViewById(R.id.emptyState);

        recycler.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new ProductAdapter(product -> {
            IntentOpen(product);
        }, null);
        recycler.setAdapter(adapter);

        loadActivity();
        return v;
    }

    private void loadActivity() {
        Context ctx = getContext();
        if (ctx == null) return;
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS_ACTIVITY, Context.MODE_PRIVATE);
        String viewed = prefs.getString(KEY_VIEWED_PRODUCTS, "[]");
        try {
            JSONArray arr = new JSONArray(viewed);
            for (int i = 0; i < arr.length(); i++) {
                productIds.add(arr.getString(i));
            }
        } catch (Exception e) {
            // ignore parse errors
        }

        if (productIds.isEmpty()) {
            showEmpty(true);
            return;
        }

        loadProductsById(0);
    }

    private void loadProductsById(int index) {
        if (index >= productIds.size()) {
            adapter.setItems(products);
            showEmpty(products.isEmpty());
            return;
        }

        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list("eq." + productIds.get(index), null, null, null, null, null, "*,product_images(*)", Integer.valueOf(1), Integer.valueOf(0), null)
                .enqueue(new Callback<List<Product>>() {
                    @Override
                    public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                        if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                            products.add(response.body().get(0));
                        }
                        loadProductsById(index + 1);
                    }

                    @Override
                    public void onFailure(Call<List<Product>> call, Throwable t) {
                        loadProductsById(index + 1);
                    }
                });
    }

    private void showEmpty(boolean empty) {
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void IntentOpen(Product product) {
        android.content.Intent i = new android.content.Intent(getContext(), ProductDetailsActivity.class);
        i.putExtra("product_id", product.id);
        startActivity(i);
    }
}
