package com.rent2start.activities;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rent2start.BuildConfig;
import com.rent2start.R;
import com.rent2start.common.PricingEngine;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Category;
import com.rent2start.common.models.Product;
import com.rent2start.common.models.ProductImage;
import com.rent2start.network.CategoriesApi;
import com.rent2start.network.ProductImagesApi;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.StorageApi;
import com.rent2start.network.SupabaseClient;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AddProductActivity extends AppCompatActivity {
    private static final String TAG = "AddProduct";

    private EditText titleEdit, descEdit, priceMonthlyEdit, depositEdit, qtyEdit, totalQtyEdit;
    private TextView tierDailyValue, tierWeeklyValue, tierQuarterlyValue, tierSixMonthValue, tierYearlyValue;
    private Spinner categorySpinner;
    private ImageView imageView;
    private Button saveBtn;
    private ProgressBar progress;
    private TextView formError;
    private Uri imageUri = null;

    private final List<Category> categories = new ArrayList<>();

    private final ActivityResultLauncher<String> imagePicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                String type = getContentResolver().getType(uri);
                if (type == null || !type.startsWith("image/")) {
                    Toast.makeText(this, R.string.invalid_image, Toast.LENGTH_SHORT).show();
                    return;
                }
                imageUri = uri;
                Glide.with(this).load(uri).centerCrop().into(imageView);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_product);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        titleEdit = findViewById(R.id.titleEdit);
        descEdit = findViewById(R.id.descEdit);
        priceMonthlyEdit = findViewById(R.id.priceMonthlyEdit);
        tierDailyValue = findViewById(R.id.tierDailyValue);
        tierWeeklyValue = findViewById(R.id.tierWeeklyValue);
        tierQuarterlyValue = findViewById(R.id.tierQuarterlyValue);
        tierSixMonthValue = findViewById(R.id.tierSixMonthValue);
        tierYearlyValue = findViewById(R.id.tierYearlyValue);
        depositEdit = findViewById(R.id.depositEdit);
        qtyEdit = findViewById(R.id.qtyEdit);
        totalQtyEdit = findViewById(R.id.totalQtyEdit);
        categorySpinner = findViewById(R.id.categorySpinner);
        imageView = findViewById(R.id.imageView);
        saveBtn = findViewById(R.id.saveBtn);
        progress = findViewById(R.id.progress);
        formError = findViewById(R.id.formError);

        priceMonthlyEdit.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePricingTiers();
            }
            public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.pickImageBtn).setOnClickListener(v -> imagePicker.launch("image/*"));
        saveBtn.setOnClickListener(v -> save());
        loadCategories();
    }

    private void loadCategories() {
        CategoriesApi api = SupabaseClient.get().create(CategoriesApi.class);
        api.list("eq.true", "*", "sort_order.asc").enqueue(new Callback<List<Category>>() {
            public void onResponse(Call<List<Category>> c, Response<List<Category>> r) {
                List<String> names = new ArrayList<>();
                categories.clear();
                if (r.isSuccessful() && r.body() != null) {
                    for (Category cat : r.body()) { categories.add(cat); names.add(cat.name); }
                }
                if (names.isEmpty()) names.add("Other");
                setSpinnerAdapter(names);
            }
            public void onFailure(Call<List<Category>> c, Throwable t) {
                List<String> names = new ArrayList<>();
                names.add("Other");
                setSpinnerAdapter(names);
            }
        });
    }

    private void setSpinnerAdapter(List<String> names) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                AddProductActivity.this, R.layout.item_spinner_category, names);
        adapter.setDropDownViewResource(R.layout.item_spinner_category);
        categorySpinner.setAdapter(adapter);
    }

    private void save() {
        String title = titleEdit.getText().toString().trim();
        String desc = descEdit.getText().toString().trim();
        String priceMonthlyStr = priceMonthlyEdit.getText().toString().trim();
        String depositStr = depositEdit.getText().toString().trim();
        String qtyStr = qtyEdit.getText().toString().trim();
        String totalStr = totalQtyEdit.getText().toString().trim();

        if (TextUtils.isEmpty(title)) { showError("Product name required"); return; }
        if (TextUtils.isEmpty(priceMonthlyStr)) { showError("Monthly rental price required"); return; }
        if (TextUtils.isEmpty(qtyStr)) qtyStr = "1";
        if (TextUtils.isEmpty(totalStr)) totalStr = qtyStr;

        formError.setVisibility(View.GONE);
        setSaving(true);

        String userId = SessionManager.getInstance().getUserId();
        int pos = categorySpinner.getSelectedItemPosition();
        if (userId == null) {
            showError("User not logged in. Please log in again.");
            setSaving(false);
            return;
        }
        if (pos < 0 || pos >= categories.size() || categories.get(pos).id == null) {
            showError("Please select a valid category");
            setSaving(false);
            return;
        }

        Product p = new Product();
        p.lender_id = userId;
        p.title = title;
        p.description = desc;
        p.price_monthly = Double.parseDouble(priceMonthlyStr);
        PricingEngine.PricingTiers tiers = PricingEngine.calculate(p.price_monthly);
        p.price_daily = (double) tiers.daily;
        p.price_weekly = (double) tiers.weekly;
        p.price_quarterly = (double) tiers.quarterly;
        p.price_half_yearly = (double) tiers.halfYearly;
        p.price_yearly = (double) tiers.yearly;
        p.deposit_amount = TextUtils.isEmpty(depositStr) ? 0 : Double.parseDouble(depositStr);
        p.available_qty = Integer.parseInt(qtyStr);
        p.total_qty = Integer.parseInt(totalStr);
        p.status = "ACTIVE";
        p.category_id = categories.get(pos).id;

        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        Log.d(TAG, "Product create payload: " + new com.google.gson.Gson().toJson(p));
        api.createRaw(p).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    // PostgREST returns 201 with Location header, but body may be empty
                    // Fetch the created product using the title/lender_id to get the ID
                    fetchCreatedProduct(title);
                } else {
                    String errorBody = readBody(r);
                    String errorMsg = parseSupabaseError(errorBody, String.valueOf(r.code()));
                    Log.e(TAG, "Product create failed: HTTP " + r.code() + " " + errorMsg);
                    setSaving(false);
                    showError("Save failed (" + r.code() + "): " + errorMsg);
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Log.e(TAG, "Product create error", t);
                setSaving(false);
                showError("Network error: " + t.getMessage());
            }
        });
    }

    private String parseSupabaseError(String body, String httpCode) {
        try {
            if (body != null && !body.isEmpty()) {
                JsonElement el = new JsonParser().parse(body);
                if (el == null || el instanceof JsonNull || !el.isJsonObject()) {
                    return httpCode;
                }
                JsonObject obj = el.getAsJsonObject();
                String message = obj.has("message") && !obj.get("message").isJsonNull() ? obj.get("message").getAsString() : "";
                String code = obj.has("code") && !obj.get("code").isJsonNull() ? obj.get("code").getAsString() : "";
                String details = obj.has("details") && !obj.get("details").isJsonNull() ? obj.get("details").getAsString() : "";
                String hint = obj.has("hint") && !obj.get("hint").isJsonNull() ? obj.get("hint").getAsString() : "";

                StringBuilder sb = new StringBuilder();
                if (!message.isEmpty()) sb.append(message);
                if (!code.isEmpty() && !code.equals(message)) sb.append(" [").append(code).append("]");
                if (!details.isEmpty()) sb.append(" - ").append(details);
                if (!hint.isEmpty()) sb.append(" (").append(hint).append(")");
                String result = sb.toString().trim();
                return result.isEmpty() ? httpCode : result;
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse Supabase error body", e);
        }
        return httpCode;
    }

    private void updatePricingTiers() {
        String monthlyStr = priceMonthlyEdit.getText().toString().trim();
        double monthly;
        try {
            monthly = TextUtils.isEmpty(monthlyStr) ? 0.0 : Double.parseDouble(monthlyStr);
        } catch (NumberFormatException e) {
            monthly = 0.0;
        }
        if (monthly == 0.0 && TextUtils.isEmpty(monthlyStr)) {
            tierDailyValue.setText(R.string.enter_monthly_price);
            tierWeeklyValue.setText(R.string.enter_monthly_price);
            tierQuarterlyValue.setText(R.string.enter_monthly_price);
            tierSixMonthValue.setText(R.string.enter_monthly_price);
            tierYearlyValue.setText(R.string.enter_monthly_price);
            return;
        }
        PricingEngine.PricingTiers tiers = PricingEngine.calculate(monthly);
        tierDailyValue.setText(tierText(R.string.tier_daily, R.string.price_per_day, tiers.daily));
        tierWeeklyValue.setText(tierText(R.string.tier_weekly, R.string.price_per_week, tiers.weekly));
        tierQuarterlyValue.setText(tierText(R.string.tier_quarterly, R.string.price_per_quarter, tiers.quarterly));
        tierSixMonthValue.setText(tierText(R.string.tier_half_yearly, R.string.price_per_half_yearly, tiers.halfYearly));
        tierYearlyValue.setText(tierText(R.string.tier_yearly, R.string.price_per_year, tiers.yearly));
    }

    private String tierText(int labelRes, int formatRes, Integer value) {
        return String.format("%s: %s",
                getString(labelRes),
                String.format(getString(formatRes), value));
    }

    private void fetchCreatedProduct(String title) {
        String userId = SessionManager.getInstance().getUserId();
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list(null, null, null, "eq." + userId, "ilike." + title, null, "id", Integer.valueOf(1), Integer.valueOf(0), "created_at.desc").enqueue(new Callback<List<Product>>() {
            public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    String productId = r.body().get(0).id;
                    if (imageUri != null) {
                        uploadImage(productId);
                    } else {
                        finishSuccess();
                    }
                } else {
                    Log.e(TAG, "Failed to fetch created product");
                    finishSuccess(); // Product was created, just couldn't fetch ID
                }
            }
            public void onFailure(Call<List<Product>> c, Throwable t) {
                Log.e(TAG, "Fetch created product error", t);
                finishSuccess();
            }
        });
    }

    private void uploadImage(String productId) {
        try {
            String mimeType = getContentResolver().getType(imageUri);
            if (mimeType == null) mimeType = "image/jpeg";
            InputStream is = getContentResolver().openInputStream(imageUri);
            File f = new File(getCacheDir(), "product_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(f);
            byte[] buf = new byte[8192];
            int len;
            while ((len = is.read(buf)) > 0) fos.write(buf, 0, len);
            fos.close(); is.close();

            String userId = SessionManager.getInstance().getUserId();
            String path = userId + "/products/" + f.getName();
            MediaType mediaType = MediaType.parse(mimeType);
            RequestBody rb = RequestBody.create(mediaType, f);

            StorageApi storage = SupabaseClient.get().create(StorageApi.class);
            storage.uploadPhoto("product-images", path, mimeType, rb).enqueue(new Callback<Void>() {
                public void onResponse(Call<Void> c, Response<Void> r) {
                    if (r.isSuccessful()) {
                        String url = BuildConfig.SUPABASE_URL + "/storage/v1/object/public/product-images/" + path;
                        ProductImage img = new ProductImage();
                        img.product_id = productId;
                        img.image_url = url;
                        img.sort_order = 0;
                        ProductImagesApi imgs = SupabaseClient.get().create(ProductImagesApi.class);
                        imgs.add(img).enqueue(new Callback<ProductImage>() {
                            public void onResponse(Call<ProductImage> c2, Response<ProductImage> r2) { finishSuccess(); }
                            public void onFailure(Call<ProductImage> c2, Throwable t2) { finishSuccess(); }
                        });
                    } else {
                        Log.e(TAG, "Product image upload failed: HTTP " + r.code());
                        finishSuccess();
                    }
                }
                public void onFailure(Call<Void> c, Throwable t) {
                    Log.e(TAG, "Product image upload error", t);
                    finishSuccess();
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Image read error", e);
            finishSuccess();
        }
    }

    private void finishSuccess() {
        Toast.makeText(this, R.string.product_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private String readBody(Response<?> r) {
        try { return r.errorBody() != null ? r.errorBody().string() : ""; }
        catch (Exception e) { return ""; }
    }

    private void setSaving(boolean saving) {
        saveBtn.setEnabled(!saving);
        progress.setVisibility(saving ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        formError.setText(message);
        formError.setVisibility(View.VISIBLE);
    }
}