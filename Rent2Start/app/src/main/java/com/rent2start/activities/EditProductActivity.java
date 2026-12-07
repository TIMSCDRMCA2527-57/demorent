package com.rent2start.activities;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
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
import com.rent2start.BuildConfig;
import com.rent2start.R;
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

public class EditProductActivity extends AppCompatActivity {
    private static final String TAG = "EditProduct";

    private EditText titleEdit, descEdit, priceEdit, depositEdit, qtyEdit, totalQtyEdit;
    private Spinner categorySpinner;
    private ImageView imageView;
    private Button saveBtn;
    private ProgressBar progress;
    private TextView formError;
    private Uri imageUri = null;

    private String productId;
    private Product product;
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
        setContentView(R.layout.activity_edit_product);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        productId = getIntent().getStringExtra("product_id");
        if (productId == null) { finish(); return; }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        titleEdit = findViewById(R.id.titleEdit);
        descEdit = findViewById(R.id.descEdit);
        priceEdit = findViewById(R.id.priceEdit);
        depositEdit = findViewById(R.id.depositEdit);
        qtyEdit = findViewById(R.id.qtyEdit);
        totalQtyEdit = findViewById(R.id.totalQtyEdit);
        categorySpinner = findViewById(R.id.categorySpinner);
        imageView = findViewById(R.id.imageView);
        saveBtn = findViewById(R.id.saveBtn);
        progress = findViewById(R.id.progress);
        formError = findViewById(R.id.formError);

        findViewById(R.id.pickImageBtn).setOnClickListener(v -> imagePicker.launch("image/*"));
        saveBtn.setOnClickListener(v -> save());
        loadCategories();
        loadProduct();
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
                categorySpinner.setAdapter(new ArrayAdapter<>(EditProductActivity.this,
                        android.R.layout.simple_spinner_dropdown_item, names));
                if (product != null) prefillCategory();
            }
            public void onFailure(Call<List<Category>> c, Throwable t) { }
        });
    }

    private void loadProduct() {
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list("eq." + productId, null, null, null, null, null, "*,product_images(*)", Integer.valueOf(1), Integer.valueOf(0), null).enqueue(new Callback<List<Product>>() {
            public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    product = r.body().get(0);
                    titleEdit.setText(product.title);
                    descEdit.setText(product.description);
                    if (product.price_daily != null) priceEdit.setText(String.valueOf(product.price_daily));
                    depositEdit.setText(String.valueOf((int) product.deposit_amount));
                    qtyEdit.setText(String.valueOf(product.available_qty));
                    totalQtyEdit.setText(String.valueOf(product.total_qty));
                    if (product.images != null && !product.images.isEmpty()) {
                        Glide.with(EditProductActivity.this).load(product.images.get(0).image_url).centerCrop().into(imageView);
                    }
                    prefillCategory();
                }
            }
            public void onFailure(Call<List<Product>> c, Throwable t) { }
        });
    }

    private void prefillCategory() {
        if (product == null || product.category_id == null) return;
        for (int i = 0; i < categories.size(); i++) {
            if (categories.get(i).id.equals(product.category_id)) {
                categorySpinner.setSelection(i);
                return;
            }
        }
    }

    private void save() {
        String title = titleEdit.getText().toString().trim();
        String priceStr = priceEdit.getText().toString().trim();
        if (TextUtils.isEmpty(title)) { showError("Product name required"); return; }
        if (TextUtils.isEmpty(priceStr)) { showError("Rental price required"); return; }

        formError.setVisibility(View.GONE);
        setSaving(true);

        Product p = new Product();
        p.title = title;
        p.description = descEdit.getText().toString().trim();
        p.price_daily = Double.parseDouble(priceStr);
        p.deposit_amount = TextUtils.isEmpty(depositEdit.getText().toString().trim())
                ? 0 : Double.parseDouble(depositEdit.getText().toString().trim());
        p.available_qty = Integer.parseInt(qtyEdit.getText().toString().trim().isEmpty()
                ? "1" : qtyEdit.getText().toString().trim());
        p.total_qty = Integer.parseInt(totalQtyEdit.getText().toString().trim().isEmpty()
                ? "1" : totalQtyEdit.getText().toString().trim());
        int pos = categorySpinner.getSelectedItemPosition();
        if (pos >= 0 && pos < categories.size()) p.category_id = categories.get(pos).id;

        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.update("eq." + productId, p).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    if (imageUri != null) uploadImage();
                    else finishSuccess();
                } else {
                    String body = readBody(r);
                    Log.e(TAG, "Product update failed: HTTP " + r.code() + " " + body);
                    setSaving(false);
                    showError("Update failed (" + r.code() + ")");
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Log.e(TAG, "Product update error", t);
                setSaving(false);
                showError("Network error: " + t.getMessage());
            }
        });
    }

    private void uploadImage() {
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
            RequestBody rb = RequestBody.create(MediaType.parse(mimeType), f);
            StorageApi storage = SupabaseClient.get().create(StorageApi.class);
            storage.uploadPhoto("product-images", path, mimeType, rb).enqueue(new Callback<Void>() {
                public void onResponse(Call<Void> c, Response<Void> r) {
                    if (r.isSuccessful()) {
                        String url = BuildConfig.SUPABASE_URL + "/storage/v1/object/public/product-images/" + path;
                        ProductImage img = new ProductImage();
                        img.product_id = productId;
                        img.image_url = url;
                        img.sort_order = 0;
                        SupabaseClient.get().create(ProductImagesApi.class).add(img)
                                .enqueue(new Callback<ProductImage>() {
                                    public void onResponse(Call<ProductImage> c2, Response<ProductImage> r2) { finishSuccess(); }
                                    public void onFailure(Call<ProductImage> c2, Throwable t2) { finishSuccess(); }
                                });
                    } else { finishSuccess(); }
                }
                public void onFailure(Call<Void> c, Throwable t) { finishSuccess(); }
            });
        } catch (Exception e) { finishSuccess(); }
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