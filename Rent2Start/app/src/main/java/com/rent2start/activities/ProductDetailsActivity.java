package com.rent2start.activities;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.rent2start.R;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProductDetailsActivity extends AppCompatActivity {
    private static final String PREFS_ACTIVITY = "rent2start_activity";
    private static final String KEY_VIEWED_PRODUCTS = "viewed_products";

    private String productId;
    private Product product;
    private boolean inWishlist = false;
    private ImageView wishlistButton;
    private TextView tierDailyValue, tierWeeklyValue, tierQuarterlyValue, tierHalfYearlyValue, tierYearlyValue;
    private TextView priceView;
    private LinearLayout planButtonRow;
    private Button btnDaily, btnWeekly, btnMonthly, btnQuarterly, btnHalfYearly, btnYearly;
    private Button addToCartButton;
    private String selectedRentalPlan = "DAILY";
    private boolean addingToCart = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_details);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        productId = getIntent().getStringExtra("product_id");
        if (productId == null) { finish(); return; }

        wishlistButton = findViewById(R.id.wishlistButton);
        addToCartButton = findViewById(R.id.addToCartButton);
        priceView = findViewById(R.id.price);
        tierDailyValue = findViewById(R.id.tierDailyValue);
        tierWeeklyValue = findViewById(R.id.tierWeeklyValue);
        tierQuarterlyValue = findViewById(R.id.tierQuarterlyValue);
        tierHalfYearlyValue = findViewById(R.id.tierHalfYearlyValue);
        tierYearlyValue = findViewById(R.id.tierYearlyValue);
        planButtonRow = findViewById(R.id.planButtonRow);
        btnDaily = findViewById(R.id.btnDaily);
        btnWeekly = findViewById(R.id.btnWeekly);
        btnMonthly = findViewById(R.id.btnMonthly);
        btnQuarterly = findViewById(R.id.btnQuarterly);
        btnHalfYearly = findViewById(R.id.btnHalfYearly);
        btnYearly = findViewById(R.id.btnYearly);

        wishlistButton.setOnClickListener(v -> toggleWishlist());
        addToCartButton.setOnClickListener(v -> addToCart());

        setupPlanButtons();

        trackProductView();
        loadProduct();
        checkWishlist();
    }

    private void setupPlanButtons() {
        List<Button> allButtons = new ArrayList<>();
        allButtons.add(btnDaily);
        allButtons.add(btnWeekly);
        allButtons.add(btnMonthly);
        allButtons.add(btnQuarterly);
        allButtons.add(btnHalfYearly);
        allButtons.add(btnYearly);

        btnDaily.setOnClickListener(v -> selectPlan("DAILY", btnDaily, allButtons));
        btnWeekly.setOnClickListener(v -> {
            if (product != null && product.price_weekly == null) return;
            selectPlan("WEEKLY", btnWeekly, allButtons);
        });
        btnMonthly.setOnClickListener(v -> {
            if (product != null && product.price_monthly == null) return;
            selectPlan("MONTHLY", btnMonthly, allButtons);
        });
        btnQuarterly.setOnClickListener(v -> {
            if (product != null && product.price_quarterly == null) return;
            selectPlan("QUARTERLY", btnQuarterly, allButtons);
        });
        btnHalfYearly.setOnClickListener(v -> {
            if (product != null && product.price_half_yearly == null) return;
            selectPlan("HALF_YEARLY", btnHalfYearly, allButtons);
        });
        btnYearly.setOnClickListener(v -> {
            if (product != null && product.price_yearly == null) return;
            selectPlan("YEARLY", btnYearly, allButtons);
        });

        // Initially only enable plans with prices
        updatePlanButtonAvailability();
    }

    private void updatePlanButtonAvailability() {
        if (product == null) return;
        setButtonEnabled(btnDaily, product.price_daily != null);
        setButtonEnabled(btnWeekly, product.price_weekly != null);
        setButtonEnabled(btnMonthly, product.price_monthly != null);
        setButtonEnabled(btnQuarterly, product.price_quarterly != null);
        setButtonEnabled(btnHalfYearly, product.price_half_yearly != null);
        setButtonEnabled(btnYearly, product.price_yearly != null);
    }

    private void setButtonEnabled(Button b, boolean enabled) {
        b.setEnabled(enabled);
        b.setAlpha(enabled ? 1.0f : 0.5f);
    }

    private void selectPlan(String plan, Button selected, List<Button> allButtons) {
        selectedRentalPlan = plan;
        for (Button b : allButtons) {
            boolean isSelected = b == selected;
            b.setSelected(isSelected);
            if (isSelected) {
                b.setBackgroundResource(R.drawable.bg_button_primary);
                b.setTextColor(ContextCompat.getColor(this, android.R.color.white));
            } else {
                b.setBackgroundResource(R.drawable.bg_button_outline);
                b.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            }
        }
        populatePrice();
    }

    private void loadProduct() {
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list("eq." + productId, null, null, null, null, null, "*,product_images(*)", Integer.valueOf(1), Integer.valueOf(0), null).enqueue(new Callback<List<Product>>() {
            public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    product = r.body().get(0);
                    populate();
                    setupPlanButtons();
                    updatePlanButtonAvailability();
                    selectInitialPlan();
                } else {
                    Toast.makeText(ProductDetailsActivity.this, "Product not found", Toast.LENGTH_SHORT).show();
                    finish();
                }
            }
            public void onFailure(Call<List<Product>> c, Throwable t) {
                Toast.makeText(ProductDetailsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void selectInitialPlan() {
        if (product == null) return;
        List<Button> allButtons = new ArrayList<>();
        allButtons.add(btnDaily);
        allButtons.add(btnWeekly);
        allButtons.add(btnMonthly);
        allButtons.add(btnQuarterly);
        allButtons.add(btnHalfYearly);
        allButtons.add(btnYearly);

        Button defaultBtn = btnDaily;
        if (product.price_daily == null) {
            if (product.price_weekly != null) defaultBtn = btnWeekly;
            else if (product.price_monthly != null) defaultBtn = btnMonthly;
            else if (product.price_quarterly != null) defaultBtn = btnQuarterly;
            else if (product.price_half_yearly != null) defaultBtn = btnHalfYearly;
            else if (product.price_yearly != null) defaultBtn = btnYearly;
        }
        selectPlan("DAILY".equals(getPlanKey(defaultBtn)) ? "DAILY" : getPlanKey(defaultBtn), defaultBtn, allButtons);
    }

    private String getPlanKey(Button b) {
        if (b == btnDaily) return "DAILY";
        if (b == btnWeekly) return "WEEKLY";
        if (b == btnMonthly) return "MONTHLY";
        if (b == btnQuarterly) return "QUARTERLY";
        if (b == btnHalfYearly) return "HALF_YEARLY";
        if (b == btnYearly) return "YEARLY";
        return "DAILY";
    }

    private void populate() {
        ((TextView) findViewById(R.id.title)).setText(product.title != null ? product.title : "");
        ((TextView) findViewById(R.id.desc)).setText(product.description != null ? product.description : "");

        populatePrice();

        tierDailyValue.setText(product.price_daily != null ? String.format("Daily: ₹%.0f/day", product.price_daily) : "Daily: —");
        tierWeeklyValue.setText(product.price_weekly != null ? String.format("Weekly: ₹%.0f/week", product.price_weekly) : "Weekly: —");
        tierQuarterlyValue.setText(product.price_quarterly != null ? String.format("Quarterly (3 months): ₹%.0f", product.price_quarterly) : "Quarterly: —");
        tierHalfYearlyValue.setText(product.price_half_yearly != null ? String.format("Half Yearly (6 months): ₹%.0f", product.price_half_yearly) : "Half Yearly: —");
        tierYearlyValue.setText(product.price_yearly != null ? String.format("Yearly (12 months): ₹%.0f/year", product.price_yearly) : "Yearly: —");

        TextView availability = findViewById(R.id.availability);
        if (product.available_qty > 0) {
            availability.setText(R.string.available);
            availability.setTextColor(getColor(R.color.success));
            availability.setVisibility(android.view.View.VISIBLE);
        } else {
            availability.setText(R.string.out_of_stock);
            availability.setTextColor(getColor(R.color.error));
            availability.setVisibility(android.view.View.VISIBLE);
        }

        ImageView img = findViewById(R.id.productImage);
        if (product.images != null && !product.images.isEmpty() && product.images.get(0).image_url != null) {
            Glide.with(this).load(product.images.get(0).image_url).centerCrop().into(img);
        }
    }

    private void populatePrice() {
        double planPrice = 0;
        boolean hasPrice = false;
        switch (selectedRentalPlan) {
            case "DAILY": if (product.price_daily != null) { planPrice = product.price_daily; hasPrice = true; } break;
            case "WEEKLY": if (product.price_weekly != null) { planPrice = product.price_weekly; hasPrice = true; } break;
            case "MONTHLY": if (product.price_monthly != null) { planPrice = product.price_monthly; hasPrice = true; } break;
            case "QUARTERLY": if (product.price_quarterly != null) { planPrice = product.price_quarterly; hasPrice = true; } break;
            case "HALF_YEARLY": if (product.price_half_yearly != null) { planPrice = product.price_half_yearly; hasPrice = true; } break;
            case "YEARLY": if (product.price_yearly != null) { planPrice = product.price_yearly; hasPrice = true; } break;
        }
        if (hasPrice) priceView.setText("₹" + String.format("%.0f", planPrice) + "/" + selectedRentalPlan.toLowerCase().replace("_", " "));
        else if (product.price_daily != null) priceView.setText("₹" + String.format("%.0f", product.price_daily) + "/day");
        else if (product.price_weekly != null) priceView.setText("₹" + String.format("%.0f", product.price_weekly) + "/week");
        else if (product.price_monthly != null) priceView.setText("₹" + String.format("%.0f", product.price_monthly) + "/month");
        else if (product.price_quarterly != null) priceView.setText("₹" + String.format("%.0f", product.price_quarterly) + "/quarter");
        else if (product.price_half_yearly != null) priceView.setText("₹" + String.format("%.0f", product.price_half_yearly) + "/half-year");
        else if (product.price_yearly != null) priceView.setText("₹" + String.format("%.0f", product.price_yearly) + "/year");
        else priceView.setText("");
    }

    private void checkWishlist() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        WishlistApi api = SupabaseClient.get().create(WishlistApi.class);
        api.getWishlist("eq." + userId, "product_id").enqueue(new Callback<List<WishlistItem>>() {
            public void onResponse(Call<List<WishlistItem>> c, Response<List<WishlistItem>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    for (WishlistItem item : r.body()) {
                        if (productId.equals(item.product_id)) { inWishlist = true; break; }
                    }
                    updateWishlistIcon();
                }
            }
            public void onFailure(Call<List<WishlistItem>> c, Throwable t) {}
        });
    }

    private void updateWishlistIcon() {
        wishlistButton.setImageResource(inWishlist ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
    }

    private void toggleWishlist() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        WishlistApi api = SupabaseClient.get().create(WishlistApi.class);
        if (inWishlist) {
            api.removeFromWishlist("eq." + userId, "eq." + productId).enqueue(new Callback<Void>() {
                public void onResponse(Call<Void> c, Response<Void> r) {
                    inWishlist = false;
                    updateWishlistIcon();
                    Toast.makeText(ProductDetailsActivity.this, R.string.removed_from_wishlist, Toast.LENGTH_SHORT).show();
                }
                public void onFailure(Call<Void> c, Throwable t) {}
            });
        } else {
            WishlistItem item = new WishlistItem();
            item.user_id = userId;
            item.product_id = productId;
            api.addToWishlist(item).enqueue(new Callback<Void>() {
                public void onResponse(Call<Void> c, Response<Void> r) {
                    inWishlist = true;
                    updateWishlistIcon();
                    Toast.makeText(ProductDetailsActivity.this, R.string.added_to_wishlist, Toast.LENGTH_SHORT).show();
                }
                public void onFailure(Call<Void> c, Throwable t) {}
            });
        }
    }

    private void trackProductView() {
        SharedPreferences prefs = getSharedPreferences(PREFS_ACTIVITY, Context.MODE_PRIVATE);
        String viewed = prefs.getString(KEY_VIEWED_PRODUCTS, "[]");
        try {
            org.json.JSONArray arr = new org.json.JSONArray(viewed);
            boolean alreadyViewed = false;
            for (int i = 0; i < arr.length(); i++) {
                if (arr.getString(i).equals(productId)) { alreadyViewed = true; break; }
            }
            if (!alreadyViewed) {
                arr.put(productId);
                prefs.edit().putString(KEY_VIEWED_PRODUCTS, arr.toString()).apply();
            }
        } catch (Exception e) {
            org.json.JSONArray arr = new org.json.JSONArray();
            arr.put(productId);
            prefs.edit().putString(KEY_VIEWED_PRODUCTS, arr.toString()).apply();
        }
    }

    private void addToCart() {
        if (addingToCart) return;
        if (product == null) return;
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) {
            Toast.makeText(this, "Please log in", Toast.LENGTH_SHORT).show();
            return;
        }
        if (product.available_qty <= 0) {
            Toast.makeText(this, R.string.out_of_stock, Toast.LENGTH_SHORT).show();
            return;
        }
        addingToCart = true;
        addToCartButton.setEnabled(false);
        CartsApi carts = SupabaseClient.get().create(CartsApi.class);
        carts.getMyCart("eq." + userId, "*").enqueue(new Callback<List<Cart>>() {
            public void onResponse(Call<List<Cart>> c, Response<List<Cart>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    addCartItem(r.body().get(0).id);
                } else {
                    Cart cart = new Cart();
                    cart.user_id = userId;
                    carts.createCart(cart).enqueue(new Callback<Void>() {
                        public void onResponse(Call<Void> cc, Response<Void> rr) {
                            if (!rr.isSuccessful()) {
                                Toast.makeText(ProductDetailsActivity.this, "Failed to create cart", Toast.LENGTH_SHORT).show();
                                resetAddToCart();
                                return;
                            }
                            carts.getMyCart("eq." + userId, "*").enqueue(new Callback<List<Cart>>() {
                                public void onResponse(Call<List<Cart>> c2, Response<List<Cart>> r2) {
                                    if (r2.isSuccessful() && r2.body() != null && !r2.body().isEmpty()) addCartItem(r2.body().get(0).id);
                                    else { Toast.makeText(ProductDetailsActivity.this, "Failed to get cart", Toast.LENGTH_SHORT).show(); resetAddToCart(); }
                                }
                                public void onFailure(Call<List<Cart>> c2, Throwable t2) { Toast.makeText(ProductDetailsActivity.this, t2.getMessage(), Toast.LENGTH_SHORT).show(); resetAddToCart(); }
                            });
                        }
                        public void onFailure(Call<Void> cc, Throwable t) { Toast.makeText(ProductDetailsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); resetAddToCart(); }
                    });
                }
            }
            public void onFailure(Call<List<Cart>> c, Throwable t) { Toast.makeText(ProductDetailsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); resetAddToCart(); }
        });
    }

    private void resetAddToCart() {
        addingToCart = false;
        addToCartButton.setEnabled(true);
    }

    private void addCartItem(String cartId) {
        CartItemsApi api = SupabaseClient.get().create(CartItemsApi.class);
        api.list("eq." + cartId, "*").enqueue(new Callback<List<CartItem>>() {
            public void onResponse(Call<List<CartItem>> c, Response<List<CartItem>> r) {
                CartItem existing = null;
                if (r.isSuccessful() && r.body() != null) {
                    for (CartItem ci : r.body()) {
                        if (productId != null && productId.equals(ci.product_id)) {
                            existing = ci;
                            break;
                        }
                    }
                }
                if (existing != null) {
                    CartItem update = new CartItem();
                    update.quantity = existing.quantity + 1;
                    update.rental_plan = selectedRentalPlan;
                    update.start_at = existing.start_at;
                    update.end_at = existing.end_at;
                    api.update("eq." + existing.id, update).enqueue(new Callback<Void>() {
                        public void onResponse(Call<Void> cc, Response<Void> rr) {
                            resetAddToCart();
                            if (rr.isSuccessful()) {
                                Toast.makeText(ProductDetailsActivity.this, "Quantity updated in cart", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(ProductDetailsActivity.this, "Failed to update cart", Toast.LENGTH_SHORT).show();
                            }
                        }
                        public void onFailure(Call<Void> cc, Throwable t) { resetAddToCart(); Toast.makeText(ProductDetailsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
                    });
                } else {
                    CartItem item = new CartItem();
                    item.cart_id = cartId;
                    item.product_id = productId;
                    item.rental_plan = selectedRentalPlan;
                    item.quantity = 1;
                    SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                    Calendar cal = Calendar.getInstance();
                    item.start_at = fmt.format(cal.getTime());
                    cal.add(Calendar.DAY_OF_MONTH, 1);
                    item.end_at = fmt.format(cal.getTime());
                    api.add(item).enqueue(new Callback<Void>() {
                        public void onResponse(Call<Void> cc, Response<Void> rr) {
                            resetAddToCart();
                            if (rr.isSuccessful()) {
                                Toast.makeText(ProductDetailsActivity.this, R.string.added_to_cart, Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(ProductDetailsActivity.this, "Failed to add to cart", Toast.LENGTH_SHORT).show();
                            }
                        }
                        public void onFailure(Call<Void> cc, Throwable t) { resetAddToCart(); Toast.makeText(ProductDetailsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
                    });
                }
            }
            public void onFailure(Call<List<CartItem>> c, Throwable t) { resetAddToCart(); Toast.makeText(ProductDetailsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
    }
}
