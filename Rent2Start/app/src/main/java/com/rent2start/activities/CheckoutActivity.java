package com.rent2start.activities;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.android.material.card.MaterialCardView;
import com.rent2start.BuildConfig;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Address;
import com.rent2start.common.models.Cart;
import com.rent2start.common.models.CartItem;
import com.rent2start.common.models.Product;
import com.rent2start.common.utils.OrderAmountUtils;
import com.rent2start.network.AddressesApi;
import com.rent2start.network.CartsApi;
import com.rent2start.network.CartItemsApi;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CheckoutActivity extends AppCompatActivity {
    private Toolbar toolbar;
    private MaterialCardView cardDeliveryAddress;
    private LinearLayout emptyAddressState;
    private MaterialCardView cardRentalDetails;
    private MaterialCardView cardPriceBreakdown;
    private LinearLayout rentalItemsContainer;
    private LinearLayout priceRowsContainer;
    private TextView addressLabelText;
    private TextView addressFullText;
    private TextView addressPhoneText;
    private TextView addressDefaultTag;
    private TextView rentalEmptyText;
    private TextView totalPayableValue;
    private Button emptyAddAddressBtn;
    private Button continueBtn;
    private String addressId = null;
    private JsonObject lastQuote = null;
    private JsonArray cartItemsJson = new JsonArray();
    private List<CartItem> cartItems = new ArrayList<>();
    private Map<String, Product> productMap = new HashMap<>();
    private boolean submitting = false;

    // Delivery date selection
    private TextView deliveryDateText;
    private MaterialCardView deliveryDateSection;
    private String selectedDeliveryDate = null;
    private boolean expressDelivery = false;

    private final ActivityResultLauncher<Intent> picker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), res -> {
                if (res.getResultCode() == RESULT_OK && res.getData() != null) {
                    String id = res.getData().getStringExtra("address_id");
                    if (id != null) {
                        addressId = id;
                        fetchAddressDetails(addressId);
                        fetchQuote();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            SessionManager.init(getApplicationContext());
        } catch (Exception e) {
        }
        try {
            SupabaseClient.init(getApplicationContext());
        } catch (Exception e) {
        }
        setContentView(R.layout.activity_checkout);

        toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setHomeAsUpIndicator(R.drawable.ic_arrow_back);
            }
            toolbar.setNavigationOnClickListener(v -> finish());
        }

        cardDeliveryAddress = findViewById(R.id.card_delivery_address);
        emptyAddressState = findViewById(R.id.empty_address_state);
        cardRentalDetails = findViewById(R.id.card_rental_details);
        cardPriceBreakdown = findViewById(R.id.card_price_breakdown);
        rentalItemsContainer = findViewById(R.id.rental_items_container);
        priceRowsContainer = findViewById(R.id.price_rows_container);
        addressLabelText = findViewById(R.id.address_label_text);
        addressFullText = findViewById(R.id.address_full_text);
        addressPhoneText = findViewById(R.id.address_phone_text);
        addressDefaultTag = findViewById(R.id.address_default_tag);
        rentalEmptyText = findViewById(R.id.rental_empty_text);
        totalPayableValue = findViewById(R.id.total_payable_value);
        emptyAddAddressBtn = findViewById(R.id.empty_add_address_btn);
        continueBtn = findViewById(R.id.continueBtn);

        // Delivery date views
        deliveryDateSection = findViewById(R.id.delivery_date_section);
        deliveryDateText = findViewById(R.id.delivery_date_text);

        if (deliveryDateSection != null && deliveryDateText != null) {
            deliveryDateSection.setOnClickListener(v -> showDatePicker());
        }

        if (emptyAddAddressBtn != null) {
            emptyAddAddressBtn.setOnClickListener(v -> {
                Intent i = new Intent(CheckoutActivity.this, AddAddressActivity.class);
                startActivity(i);
            });
        }

        if (cardDeliveryAddress != null) {
            cardDeliveryAddress.setOnClickListener(v -> openAddressPicker());
        }

        continueBtn.setOnClickListener(v -> {
            if (submitting) {
                Toast.makeText(CheckoutActivity.this, "Order already being placed", Toast.LENGTH_SHORT).show();
                return;
            }
            if (addressId == null) {
                Toast.makeText(CheckoutActivity.this, R.string.select_delivery_address, Toast.LENGTH_SHORT).show();
                return;
            }
            if (selectedDeliveryDate == null) {
                Toast.makeText(CheckoutActivity.this, "Please select a delivery date", Toast.LENGTH_SHORT).show();
                return;
            }
            if (cartItemsJson == null || cartItemsJson.size() == 0) {
                Toast.makeText(CheckoutActivity.this, R.string.checkout_empty_cart, Toast.LENGTH_SHORT).show();
                return;
            }

            String contact = "";
            if (addressPhoneText != null) {
                contact = addressPhoneText.getText().toString().trim();
            }
            if (TextUtils.isEmpty(contact) || contact.length() != 10 || !contact.matches("\\d+")) {
                Toast.makeText(CheckoutActivity.this, "Enter a valid 10-digit contact number", Toast.LENGTH_SHORT).show();
                return;
            }

            submitting = true;
            continueBtn.setEnabled(false);

            try {
                String idempotencyKey = UUID.randomUUID().toString();
                JsonObject quoteToSend = lastQuote != null ? lastQuote : buildLocalQuote();
                // Add express delivery fee to quote
                if (expressDelivery) {
                    double currentTotal = getSafeDouble(quoteToSend, "total", 0);
                    quoteToSend.addProperty("express_delivery_fee", 50);
                    quoteToSend.addProperty("total", currentTotal + 50);
                    quoteToSend.addProperty("delivery_date", selectedDeliveryDate);
                } else {
                    quoteToSend.addProperty("express_delivery_fee", 0);
                    quoteToSend.addProperty("delivery_date", selectedDeliveryDate);
                }
                Intent i = new Intent(CheckoutActivity.this, PaymentActivity.class);
                i.putExtra("quote", quoteToSend.toString());
                i.putExtra("address_id", addressId);
                i.putExtra("contact", contact);
                i.putExtra("idempotency_key", idempotencyKey);
                i.putExtra("cart_items", cartItemsJson != null ? cartItemsJson.toString() : "[]");
                i.putExtra("delivery_date", selectedDeliveryDate);
                i.putExtra("express_delivery", expressDelivery);
                startActivity(i);
            } catch (Exception e) {
                submitting = false;
                continueBtn.setEnabled(true);
                Toast.makeText(CheckoutActivity.this, "Checkout error: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });

        loadCart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        submitting = false;
        if (continueBtn != null) continueBtn.setEnabled(true);
    }

    private void openAddressPicker() {
        Intent i = new Intent(this, AddressListActivity.class);
        i.putExtra("select_mode", true);
        picker.launch(i);
    }

    private void showDatePicker() {
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, selectedYear, selectedMonth, selectedDay) -> {
                    Calendar selectedCal = Calendar.getInstance();
                    selectedCal.set(selectedYear, selectedMonth, selectedDay);
                    selectedCal.set(Calendar.HOUR_OF_DAY, 0);
                    selectedCal.set(Calendar.MINUTE, 0);
                    selectedCal.set(Calendar.SECOND, 0);
                    selectedCal.set(Calendar.MILLISECOND, 0);

                    Calendar tomorrow = Calendar.getInstance();
                    tomorrow.add(Calendar.DAY_OF_MONTH, 1);
                    tomorrow.set(Calendar.HOUR_OF_DAY, 0);
                    tomorrow.set(Calendar.MINUTE, 0);
                    tomorrow.set(Calendar.SECOND, 0);
                    tomorrow.set(Calendar.MILLISECOND, 0);

                    if (!selectedCal.after(today)) {
                        Toast.makeText(CheckoutActivity.this,
                                "Delivery cannot be scheduled for today. Please select a future date.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    long diffMillis = selectedCal.getTimeInMillis() - today.getTimeInMillis();
                    long diffDays = diffMillis / (1000 * 60 * 60 * 24);
                    expressDelivery = (diffDays == 1);

                    String dateStr = String.format(Locale.US, "%02d/%02d/%04d",
                            selectedDay, selectedMonth + 1, selectedYear);
                    selectedDeliveryDate = String.format(Locale.US, "%04d-%02d-%02d",
                            selectedYear, selectedMonth + 1, selectedDay);

                    if (deliveryDateText != null) {
                        deliveryDateText.setText(dateStr);
                        if (expressDelivery) {
                            deliveryDateText.setText(dateStr + " (Express +₹50)");
                            Toast.makeText(CheckoutActivity.this,
                                    "Express delivery selected: +₹50 fee applied",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                    renderPriceBreakdown(cartItems);
                },
                year, month, day
        );
        datePickerDialog.getDatePicker().setMinDate(today.getTimeInMillis());
        datePickerDialog.show();
    }

    private void fetchAddressDetails(String id) {
        String userId = safeGetUserId();
        if (userId == null) return;
        try {
            AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
            api.list("eq." + userId, "*").enqueue(new Callback<List<Address>>() {
                public void onResponse(Call<List<Address>> c, Response<List<Address>> r) {
                    if (r.isSuccessful() && r.body() != null) {
                        for (Address a : r.body()) {
                            if (id.equals(a.id)) {
                                displayAddress(a);
                                break;
                            }
                        }
                    }
                }
                public void onFailure(Call<List<Address>> c, Throwable t) { }
            });
        } catch (Exception e) {
        }
    }

    private void displayAddress(Address a) {
        if (cardDeliveryAddress == null || emptyAddressState == null) return;
        cardDeliveryAddress.setVisibility(View.VISIBLE);
        emptyAddressState.setVisibility(View.GONE);

        if (addressLabelText != null) {
            if (a.label != null && !a.label.isEmpty()) {
                addressLabelText.setText(a.label);
                addressLabelText.setVisibility(View.VISIBLE);
            } else {
                addressLabelText.setVisibility(View.GONE);
            }
        }

        StringBuilder fullAddr = new StringBuilder();
        if (a.line1 != null && !a.line1.isEmpty()) fullAddr.append(a.line1);
        if (a.line2 != null && !a.line2.isEmpty()) {
            if (fullAddr.length() > 0) fullAddr.append(", ");
            fullAddr.append(a.line2);
        }
        if (a.city != null && !a.city.isEmpty()) {
            if (fullAddr.length() > 0) fullAddr.append(", ");
            fullAddr.append(a.city);
        }
        if (a.state != null && !a.state.isEmpty()) {
            if (fullAddr.length() > 0) fullAddr.append(", ");
            fullAddr.append(a.state);
        }
        if (a.pincode != null && !a.pincode.isEmpty()) {
            if (fullAddr.length() > 0) fullAddr.append(" - ");
            fullAddr.append(a.pincode);
        }
        if (addressFullText != null) {
            addressFullText.setText(fullAddr.toString());
            addressFullText.setVisibility(View.VISIBLE);
        }

        if (addressPhoneText != null) {
            if (a.phone != null && !a.phone.isEmpty()) {
                addressPhoneText.setText(a.phone);
                addressPhoneText.setVisibility(View.VISIBLE);
            } else {
                addressPhoneText.setVisibility(View.GONE);
            }
        }

        if (addressDefaultTag != null) {
            addressDefaultTag.setVisibility(a.is_default ? View.VISIBLE : View.GONE);
        }
    }

    private void showEmptyAddress() {
        if (cardDeliveryAddress == null || emptyAddressState == null) return;
        cardDeliveryAddress.setVisibility(View.GONE);
        emptyAddressState.setVisibility(View.VISIBLE);
    }

    private String safeGetUserId() {
        try {
            return SessionManager.getInstance().getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private void loadCart() {
        String userId = safeGetUserId();
        if (userId == null) {
            if (rentalEmptyText != null) {
                rentalEmptyText.setText("Not logged in");
                rentalEmptyText.setVisibility(View.VISIBLE);
            }
            if (continueBtn != null) continueBtn.setEnabled(false);
            return;
        }
        try {
            CartsApi api = SupabaseClient.get().create(CartsApi.class);
            api.getMyCart("eq." + userId, "*").enqueue(new Callback<List<Cart>>() {
                public void onResponse(Call<List<Cart>> c, Response<List<Cart>> r) {
                    if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                        String cartId = r.body().get(0).id;
                        loadCartItems(cartId);
                    } else {
                        if (rentalEmptyText != null) rentalEmptyText.setVisibility(View.VISIBLE);
                        if (continueBtn != null) continueBtn.setEnabled(false);
                    }
                }
                public void onFailure(Call<List<Cart>> c, Throwable t) {
                    if (rentalEmptyText != null) rentalEmptyText.setVisibility(View.VISIBLE);
                    if (continueBtn != null) continueBtn.setEnabled(false);
                }
            });
        } catch (Exception e) {
            if (rentalEmptyText != null) rentalEmptyText.setVisibility(View.VISIBLE);
            if (continueBtn != null) continueBtn.setEnabled(false);
        }
    }

    private void loadCartItems(String cartId) {
        try {
            CartItemsApi api = SupabaseClient.get().create(CartItemsApi.class);
            api.list("eq." + cartId, "*").enqueue(new Callback<List<CartItem>>() {
                public void onResponse(Call<List<CartItem>> c, Response<List<CartItem>> r) {
                    if (r.isSuccessful() && r.body() != null) {
                        cartItems = r.body();
                        cartItemsJson = new JsonArray();
                        for (CartItem ci : cartItems) {
                            JsonObject o = new JsonObject();
                            o.addProperty("product_id", ci.product_id);
                            o.addProperty("rental_plan", ci.rental_plan);
                            o.addProperty("start_at", ci.start_at);
                            o.addProperty("end_at", ci.end_at);
                            o.addProperty("quantity", ci.quantity);
                            cartItemsJson.add(o);
                        }
                        loadProducts(cartItems);
                        if (addressId == null) {
                            loadDefaultAddress();
                        } else {
                            fetchQuote();
                        }
                    } else {
                        if (rentalEmptyText != null) rentalEmptyText.setVisibility(View.VISIBLE);
                        if (continueBtn != null) continueBtn.setEnabled(false);
                    }
                }
                public void onFailure(Call<List<CartItem>> c, Throwable t) {
                    if (rentalEmptyText != null) rentalEmptyText.setVisibility(View.VISIBLE);
                    if (continueBtn != null) continueBtn.setEnabled(false);
                }
            });
        } catch (Exception e) {
            if (rentalEmptyText != null) rentalEmptyText.setVisibility(View.VISIBLE);
            if (continueBtn != null) continueBtn.setEnabled(false);
        }
    }

    private void loadDefaultAddress() {
        String userId = safeGetUserId();
        if (userId == null) {
            showEmptyAddress();
            return;
        }
        try {
            AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
            api.list("eq." + userId, "*").enqueue(new Callback<List<Address>>() {
                public void onResponse(Call<List<Address>> c, Response<List<Address>> r) {
                    if (r.isSuccessful() && r.body() != null) {
                        for (Address a : r.body()) {
                            if (a.is_default) {
                                addressId = a.id;
                                displayAddress(a);
                                fetchQuote();
                                return;
                            }
                        }
                        showEmptyAddress();
                    } else {
                        showEmptyAddress();
                    }
                }
                public void onFailure(Call<List<Address>> c, Throwable t) {
                    showEmptyAddress();
                }
            });
        } catch (Exception e) {
            showEmptyAddress();
        }
    }

    private void loadProducts(List<CartItem> items) {
        if (items == null || items.isEmpty()) {
            if (rentalEmptyText != null) rentalEmptyText.setVisibility(View.VISIBLE);
            if (continueBtn != null) continueBtn.setEnabled(false);
            return;
        }
        StringBuilder sb = new StringBuilder("in.(");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            String pid = items.get(i).product_id;
            sb.append(pid != null ? pid : "");
        }
        sb.append(')');

        try {
            ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
            api.list(sb.toString(), null, null, null, null, null, "*", null, null, null).enqueue(new Callback<List<Product>>() {
                public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                    productMap.clear();
                    if (r.isSuccessful() && r.body() != null) {
                        for (Product p : r.body()) {
                            if (p != null && p.id != null) productMap.put(p.id, p);
                        }
                    }
                    renderRentalItems(items);
                    renderPriceBreakdown(items);
                    if (continueBtn != null) continueBtn.setEnabled(true);
                }
                public void onFailure(Call<List<Product>> c, Throwable t) {
                    renderRentalItems(items);
                    renderPriceBreakdown(items);
                    if (continueBtn != null) continueBtn.setEnabled(true);
                }
            });
        } catch (Exception e) {
            renderRentalItems(items);
            renderPriceBreakdown(items);
            if (continueBtn != null) continueBtn.setEnabled(true);
        }
    }

    private void renderRentalItems(List<CartItem> items) {
        if (rentalItemsContainer == null) return;
        rentalItemsContainer.removeAllViews();
        if (rentalEmptyText != null) rentalEmptyText.setVisibility(View.GONE);
        if (cardRentalDetails != null) cardRentalDetails.setVisibility(View.VISIBLE);

        LayoutInflater inflater = LayoutInflater.from(this);
        for (CartItem item : items) {
            Product p = productMap.get(item.product_id);
            View row = inflater.inflate(R.layout.item_checkout_rental, rentalItemsContainer, false);

            ImageView productImage = row.findViewById(R.id.checkout_product_image);
            TextView productName = row.findViewById(R.id.checkout_product_name);
            TextView productPlan = row.findViewById(R.id.checkout_product_plan);
            TextView productQty = row.findViewById(R.id.checkout_product_qty);
            TextView productPrice = row.findViewById(R.id.checkout_product_price);

            if (p != null) {
                if (productName != null) productName.setText(p.title != null ? p.title : "Product");
                String planLabel = item.rental_plan != null ? item.rental_plan : "DAILY";
                if (productPlan != null) productPlan.setText(planLabel);
                if (productQty != null) productQty.setText(getString(R.string.quantity_label, item.quantity));

                double price = 0;
                switch (planLabel) {
                    case "DAILY": price = p.price_daily != null ? p.price_daily : 0; break;
                    case "WEEKLY": price = p.price_weekly != null ? p.price_weekly : 0; break;
                    case "MONTHLY": price = p.price_monthly != null ? p.price_monthly : 0; break;
                    case "QUARTERLY": price = p.price_quarterly != null ? p.price_quarterly : 0; break;
                    case "HALF_YEARLY": price = p.price_half_yearly != null ? p.price_half_yearly : 0; break;
                    case "YEARLY": price = p.price_yearly != null ? p.price_yearly : 0; break;
                }
                if (productPrice != null) productPrice.setText(OrderAmountUtils.formatAmount(price * item.quantity));

                if (productImage != null && p.images != null && !p.images.isEmpty()) {
                    String imageUrl = p.images.get(0).image_url;
                    if (imageUrl != null && !imageUrl.isEmpty()) {
                        Glide.with(this).load(imageUrl).into(productImage);
                    }
                }
            } else {
                if (productName != null) productName.setText("Product");
                if (productPlan != null) productPlan.setText("-");
                if (productQty != null) productQty.setText(getString(R.string.quantity_label, item.quantity));
                if (productPrice != null) productPrice.setText("-");
            }

            rentalItemsContainer.addView(row);
        }
    }

    private void renderPriceBreakdown(List<CartItem> items) {
        if (priceRowsContainer == null) return;
        priceRowsContainer.removeAllViews();
        if (cardPriceBreakdown != null) cardPriceBreakdown.setVisibility(View.VISIBLE);

        double subtotal = 0;
        double totalDeposit = 0;
        for (CartItem it : items) {
            Product p = productMap.get(it.product_id);
            if (p == null) continue;
            String plan = it.rental_plan != null ? it.rental_plan : "DAILY";
            double price = 0;
            switch (plan) {
                case "DAILY": price = p.price_daily != null ? p.price_daily : 0; break;
                case "WEEKLY": price = p.price_weekly != null ? p.price_weekly : 0; break;
                case "MONTHLY": price = p.price_monthly != null ? p.price_monthly : 0; break;
                case "QUARTERLY": price = p.price_quarterly != null ? p.price_quarterly : 0; break;
                case "HALF_YEARLY": price = p.price_half_yearly != null ? p.price_half_yearly : 0; break;
                case "YEARLY": price = p.price_yearly != null ? p.price_yearly : 0; break;
            }
            subtotal += price * it.quantity;
            totalDeposit += p.deposit_amount * it.quantity;
        }

        double tax = OrderAmountUtils.calculateTax(subtotal);
        double delivery = 200;
        double discount = 0;
        double platformFee = 20;
        double expressFee = expressDelivery ? 50 : 0;
        double total = Math.ceil(subtotal + totalDeposit + tax + delivery + platformFee - discount + expressFee);

        addPriceRow(R.string.rental_subtotal, OrderAmountUtils.formatAmount(subtotal), false);
        addPriceRow(R.string.security_deposit, OrderAmountUtils.formatAmount(totalDeposit), false);
        addPriceRow(R.string.delivery_charge_label, OrderAmountUtils.formatAmount(delivery), false);
        addPriceRow(R.string.platform_fee_label, OrderAmountUtils.formatAmount(platformFee), false);
        addPriceRow(R.string.tax_label, OrderAmountUtils.formatAmount(tax), false);
        if (expressDelivery) {
            addPriceRow(R.string.express_delivery_fee, "₹50", false);
        }
        if (discount > 0) {
            addPriceRow(R.string.discount_label, "- " + OrderAmountUtils.formatAmount(discount), false);
        }

        if (totalPayableValue != null) {
            totalPayableValue.setText(OrderAmountUtils.formatAmount(total));
        }
    }

    private void addPriceRow(int labelRes, String value, boolean bold) {
        if (priceRowsContainer == null) return;
        View row = LayoutInflater.from(this).inflate(R.layout.item_checkout_price_row, priceRowsContainer, false);
        TextView label = row.findViewById(R.id.price_row_label);
        TextView valueView = row.findViewById(R.id.price_row_value);
        if (label != null) label.setText(labelRes);
        if (valueView != null) valueView.setText(value);
        if (bold) {
            if (label != null) label.setTypeface(null, android.graphics.Typeface.BOLD);
            if (valueView != null) valueView.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        priceRowsContainer.addView(row);
    }

    private void fetchQuote() {
        if (addressId == null) return;
        try {
            JsonObject body = new JsonObject();
            body.add("p_items", cartItemsJson != null ? cartItemsJson : new JsonArray());
            body.addProperty("p_address_id", addressId);
            SupabaseClient.get().create(RpcApi.class).quoteOrder(body).enqueue(new Callback<JsonObject>() {
                public void onResponse(Call<JsonObject> c, Response<JsonObject> r) {
                    if (r.isSuccessful() && r.body() != null) {
                        lastQuote = r.body();
                    }
                }
                public void onFailure(Call<JsonObject> c, Throwable t) { lastQuote = null; }
            });
        } catch (Exception e) {
            lastQuote = null;
        }
    }

    private double getSafeDouble(JsonObject obj, String key, double defaultValue) {
        if (obj == null || !obj.has(key)) return defaultValue;
        try {
            JsonElement el = obj.get(key);
            if (el != null && el.isJsonPrimitive()) {
                JsonPrimitive prim = el.getAsJsonPrimitive();
                if (prim.isNumber()) return prim.getAsDouble();
                if (prim.isString()) {
                    String s = prim.getAsString().replace("₹", "").replace(",", "").trim();
                    if (!s.isEmpty()) return Double.parseDouble(s);
                }
            }
        } catch (Exception e) {
            // fall through to default
        }
        return defaultValue;
    }

    private JsonObject buildLocalQuote() {
        JsonObject quote = new JsonObject();
        double subtotal = 0;
        double totalDeposit = 0;
        if (cartItems == null) {
            cartItems = new ArrayList<>();
        }
        for (CartItem it : cartItems) {
            Product p = productMap.get(it.product_id);
            if (p == null) continue;
            String plan = it.rental_plan != null ? it.rental_plan : "DAILY";
            double price = 0;
            switch (plan) {
                case "DAILY": price = p.price_daily != null ? p.price_daily : 0; break;
                case "WEEKLY": price = p.price_weekly != null ? p.price_weekly : 0; break;
                case "MONTHLY": price = p.price_monthly != null ? p.price_monthly : 0; break;
                case "QUARTERLY": price = p.price_quarterly != null ? p.price_quarterly : 0; break;
                case "HALF_YEARLY": price = p.price_half_yearly != null ? p.price_half_yearly : 0; break;
                case "YEARLY": price = p.price_yearly != null ? p.price_yearly : 0; break;
            }
            subtotal += price * it.quantity;
            totalDeposit += p.deposit_amount * it.quantity;
        }
        double tax = OrderAmountUtils.calculateTax(subtotal);
        double total = Math.ceil(subtotal + totalDeposit + tax);
        quote.addProperty("rental_charge", subtotal);
        quote.addProperty("deposit", totalDeposit);
        quote.addProperty("delivery_charge", 0);
        quote.addProperty("tax", tax);
        quote.addProperty("total", total);
        return quote;
    }
}
