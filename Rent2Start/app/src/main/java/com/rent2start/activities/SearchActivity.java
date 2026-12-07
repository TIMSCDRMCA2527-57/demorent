package com.rent2start.activities;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.common.models.Product;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.ProductAdapter;
import com.rent2start.renter.fragments.FilterBottomSheet;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SearchActivity extends AppCompatActivity {
    private EditText searchBox;
    private RecyclerView recycler;
    private ProductAdapter adapter;
    private Integer offset = 0;
    private final Integer limit = 20;
    private String currentQuery = null;
    private String currentSort = "created_at.desc,id.asc";
    private String minPrice = "";
    private String maxPrice = "";
    private Button filterBtn;
    private LinearLayout chips;
    private Spinner sortSpinner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);
        searchBox = findViewById(R.id.searchBox);
        recycler = findViewById(R.id.recycler);
        filterBtn = findViewById(R.id.filterBtn);
        chips = findViewById(R.id.chips);
        sortSpinner = findViewById(R.id.sortSpinner);
        recycler.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new ProductAdapter(
                (product) -> {
                    // Navigate to product details
                },
                (product, inWishlist) -> {
                    // Toggle wishlist
                }
        );
        recycler.setAdapter(adapter);

        String[] opts = {"Recently added","Price low-high","Price high-low","Most popular","Highest rated"};
        sortSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, opts));
        sortSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                switch (pos) {
                    case 0: currentSort = "created_at.desc,id.asc"; break;
                    case 1: currentSort = "lowest_price.asc,id.asc"; break;
                    case 2: currentSort = "lowest_price.desc,id.asc"; break;
                    case 3: currentSort = "total_rentals.desc,id.asc"; break;
                    case 4: currentSort = "rating.desc.nullslast,id.asc"; break;
                }
                offset = 0;
                adapter.setItems(new ArrayList<>());
                load();
            }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });

        searchBox.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable s) {
                currentQuery = s.toString().trim();
                offset = 0;
                adapter.setItems(new ArrayList<>());
                load();
            }
        });
        filterBtn.setOnClickListener(v -> {
            FilterBottomSheet bs = FilterBottomSheet.newInstance((mn, mx) -> {
                minPrice = mn; maxPrice = mx;
                offset = 0;
                adapter.setItems(new ArrayList<>());
                updateChips();
                load();
            });
            bs.show(getSupportFragmentManager(), "filter");
        });
        load();
    }

    private void updateChips() {
        chips.removeAllViews();
        if (!minPrice.isEmpty()) { TextView t = new TextView(this); t.setText("Min " + minPrice); chips.addView(t); }
        if (!maxPrice.isEmpty()) { TextView t = new TextView(this); t.setText("Max " + maxPrice); chips.addView(t); }
    }

    private void load() {
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        String titleFilter = null;
        if (currentQuery != null && !currentQuery.isEmpty()) {
            try {
                titleFilter = "ilike.*" + URLEncoder.encode(currentQuery, "UTF-8") + "*";
            } catch (java.io.UnsupportedEncodingException e) {
                titleFilter = "ilike.*" + currentQuery + "*";
            }
        }
        String priceFilter = null;
        if (!minPrice.isEmpty()) priceFilter = "gte." + minPrice;
        api.list(null, "eq.ACTIVE", null, null, titleFilter, priceFilter, "*,product_images(*)", limit, offset, currentSort).enqueue(new Callback<List<Product>>() {
            public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    List<Product> cur = new ArrayList<>(adapter.getItems());
                    cur.addAll(r.body());
                    adapter.setItems(cur);
                    offset += r.body().size();
                }
            }
            public void onFailure(Call<List<Product>> c, Throwable t) { Toast.makeText(SearchActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
    }
}
