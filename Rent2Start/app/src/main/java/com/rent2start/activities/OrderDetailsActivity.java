package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.gson.JsonObject;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Address;
import com.rent2start.common.models.Order;
import com.rent2start.common.models.OrderItem;
import com.rent2start.common.models.Product;
import com.rent2start.common.utils.OrderAmountUtils;
import com.rent2start.network.AddressesApi;
import com.rent2start.network.OrderItemsApi;
import com.rent2start.network.OrdersApi;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OrderDetailsActivity extends AppCompatActivity {
    private TextView orderIdText, orderStatusBadge, orderDateText, paymentStatusText;
    private LinearLayout itemsContainer, addressContainer;
    private TextView rentalChargeText, depositText, deliveryChargeText, taxText, totalText;
    private TextView platformFeeText, expressFeeText;
    private TextView contactText, paymentStatusDetailText;
    private MaterialButton trackOrderButton;
    private String orderId;
    private Order order;
    private Address address;
    private Map<String, Product> productMap = new HashMap<>();
    private double deliveryCharge = 200;
    private double platformFee = 20;
    private double expressFee = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_details);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        orderId = getIntent().getStringExtra("order_id");
        if (orderId == null) {
            finish();
            return;
        }

        deliveryCharge = getIntent().getDoubleExtra("delivery_charge", 200);
        platformFee = getIntent().getDoubleExtra("platform_fee", 20);
        expressFee = getIntent().getDoubleExtra("express_fee", 0);
        boolean expressDelivery = getIntent().getBooleanExtra("express_delivery", false);
        android.util.Log.d("OrderDetails", "deliveryCharge=" + deliveryCharge + " platformFee=" + platformFee + " expressFee=" + expressFee + " expressDelivery=" + expressDelivery);
        if (expressDelivery && expressFee == 0) {
            expressFee = 50;
        }
        android.util.Log.d("OrderDetails", "final expressFee=" + expressFee);
        // Also check if order from DB has express delivery
        // (will be populated after loadOrder, but we set default here)

        initViews();
        loadOrder();
    }

    private void initViews() {
        orderIdText = findViewById(R.id.orderIdText);
        orderStatusBadge = findViewById(R.id.orderStatusBadge);
        orderDateText = findViewById(R.id.orderDateText);
        paymentStatusText = findViewById(R.id.paymentStatusText);
        itemsContainer = findViewById(R.id.itemsContainer);
        addressContainer = findViewById(R.id.addressContainer);
        rentalChargeText = findViewById(R.id.rentalChargeText);
        depositText = findViewById(R.id.depositText);
        deliveryChargeText = findViewById(R.id.deliveryChargeText);
        taxText = findViewById(R.id.taxText);
        totalText = findViewById(R.id.totalText);
        platformFeeText = findViewById(R.id.platformFeeText);
        expressFeeText = findViewById(R.id.expressFeeText);
        contactText = findViewById(R.id.contactText);
        paymentStatusDetailText = findViewById(R.id.paymentStatusDetailText);
        trackOrderButton = findViewById(R.id.trackOrderButton);
        trackOrderButton.setText(getString(R.string.track_order));

        trackOrderButton.setOnClickListener(v -> {
            Intent i = new Intent(this, OrderTrackingActivity.class);
            i.putExtra("order_id", orderId);
            startActivity(i);
        });
    }

    private void loadOrder() {
        String userId = SessionManager.getInstance().getUserId();
        OrdersApi api = SupabaseClient.get().create(OrdersApi.class);
        api.list("(user_id.eq." + userId + ",id.eq." + orderId + ")", "*", "created_at.desc").enqueue(new Callback<List<Order>>() {
            @Override
            public void onResponse(Call<List<Order>> c, Response<List<Order>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    order = r.body().get(0);
                    loadOrderItems();
                } else {
                    Toast.makeText(OrderDetailsActivity.this, "Order not found", Toast.LENGTH_SHORT).show();
                    finish();
                }
            }

            @Override
            public void onFailure(Call<List<Order>> c, Throwable t) {
                Toast.makeText(OrderDetailsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void loadOrderItems() {
        OrderItemsApi api = SupabaseClient.get().create(OrderItemsApi.class);
        api.list("eq." + orderId, "*", "created_at.asc").enqueue(new Callback<List<OrderItem>>() {
            @Override
            public void onResponse(Call<List<OrderItem>> c, Response<List<OrderItem>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    order.items = r.body();
                }
                populateOrderHeader();
                populateCharges();
                loadAddress();
                loadProductDetails();
            }

            @Override
            public void onFailure(Call<List<OrderItem>> c, Throwable t) {
                populateOrderHeader();
                populateCharges();
                loadAddress();
                loadProductDetails();
            }
        });
    }

    private void loadProductDetails() {
        if (order.items == null || order.items.isEmpty()) {
            populateItems();
            return;
        }
        StringBuilder sb = new StringBuilder("in.(");
        for (int i = 0; i < order.items.size(); i++) {
            if (i > 0) sb.append(',');
            String pid = order.items.get(i).product_id;
            sb.append(pid != null ? pid : "");
        }
        sb.append(')');

        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list(sb.toString(), null, null, null, null, null, "*,product_images(*)", Integer.valueOf(order.items.size()), Integer.valueOf(0), null)
                .enqueue(new Callback<List<Product>>() {
                    @Override
                    public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                        if (r.isSuccessful() && r.body() != null) {
                            for (Product p : r.body()) {
                                if (p.id != null) productMap.put(p.id, p);
                            }
                        }
                        populateItems();
                    }

                    @Override
                    public void onFailure(Call<List<Product>> c, Throwable t) {
                        populateItems();
                    }
                });
    }

    private void populateOrderHeader() {
        orderIdText.setText("Order #" + order.id.substring(0, 8).toUpperCase());
        orderStatusBadge.setText(order.status);
        paymentStatusText.setText("Payment: " + order.payment_method);
        paymentStatusDetailText.setText(order.payment_method);

        try {
            SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
            SimpleDateFormat output = new SimpleDateFormat("MMM d, yyyy", Locale.US);
            Date date = input.parse(order.created_at);
            orderDateText.setText("Created: " + output.format(date));
        } catch (Exception e) {
            orderDateText.setText("Created: " + order.created_at);
        }
    }

    private void populateItems() {
        itemsContainer.removeAllViews();
        if (order.items == null || order.items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No items");
            empty.setTextColor(getColor(R.color.text_secondary));
            empty.setPadding(0, 32, 0, 32);
            itemsContainer.addView(empty);
            return;
        }

        for (OrderItem item : order.items) {
            View itemView = getLayoutInflater().inflate(R.layout.item_order_detail, itemsContainer, false);
            TextView titleText = itemView.findViewById(R.id.itemTitle);
            TextView detailsText = itemView.findViewById(R.id.itemDetails);
            TextView priceText = itemView.findViewById(R.id.itemPrice);
            ImageView productImage = itemView.findViewById(R.id.itemImage);

            Product p = productMap.get(item.product_id);
            if (p != null && p.title != null) {
                titleText.setText(p.title);
            } else {
                titleText.setText("Product: " + item.product_id.substring(0, 8).toUpperCase());
            }
            detailsText.setText(String.format(Locale.US, "Qty: %d  •  %s  •  %s to %s",
                    item.quantity, item.rental_plan, formatDate(item.start_at), formatDate(item.end_at)));
            priceText.setText(OrderAmountUtils.formatItemLine(item));

            if (productImage != null && p != null && p.images != null && !p.images.isEmpty()) {
                String imageUrl = p.images.get(0).image_url;
                if (imageUrl != null && !imageUrl.isEmpty()) {
                    Glide.with(this).load(imageUrl).into(productImage);
                }
            }

            itemsContainer.addView(itemView);
        }
    }

    private String formatDate(String iso) {
        if (TextUtils.isEmpty(iso)) return "-";
        try {
            SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
            SimpleDateFormat output = new SimpleDateFormat("MMM d", Locale.US);
            return output.format(input.parse(iso));
        } catch (Exception e) {
            return iso.length() > 10 ? iso.substring(0, 10) : iso;
        }
    }

    private void populateCharges() {
        // Use order's express delivery if available from DB
        if (order.expressDelivery && expressFee == 0) {
            expressFee = 50;
        }
        order.deliveryCharge = deliveryCharge;
        order.platformFee = platformFee;
        order.expressFee = expressFee;

        double rentalCharge = OrderAmountUtils.calculateRentalCharge(order);
        double deposit = OrderAmountUtils.calculateDeposit(order);
        double tax = OrderAmountUtils.calculateTax(rentalCharge);
        double total = OrderAmountUtils.calculateTotal(order);

        rentalChargeText.setText(OrderAmountUtils.formatAmount(rentalCharge));
        depositText.setText(OrderAmountUtils.formatAmount(deposit));
        deliveryChargeText.setText(OrderAmountUtils.formatAmount(deliveryCharge));
        platformFeeText.setText(OrderAmountUtils.formatAmount(platformFee));
        expressFeeText.setText(OrderAmountUtils.formatAmount(expressFee));
        taxText.setText(OrderAmountUtils.formatAmount(tax));
        totalText.setText(OrderAmountUtils.formatAmount(total));
    }

    private void loadAddress() {
        if (TextUtils.isEmpty(order.address_id)) {
            addressContainer.removeAllViews();
            TextView empty = new TextView(this);
            empty.setText("Address not available");
            empty.setTextColor(getColor(R.color.text_secondary));
            empty.setPadding(0, 16, 0, 16);
            addressContainer.addView(empty);
            if (!TextUtils.isEmpty(order.contact_number)) {
                contactText.setText(order.contact_number);
            }
            return;
        }

        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) {
            addressContainer.removeAllViews();
            TextView empty = new TextView(this);
            empty.setText("Address not available");
            empty.setTextColor(getColor(R.color.text_secondary));
            empty.setPadding(0, 16, 0, 16);
            addressContainer.addView(empty);
            if (!TextUtils.isEmpty(order.contact_number)) {
                contactText.setText(order.contact_number);
            }
            return;
        }

        try {
            AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
            api.list("eq." + userId, "*").enqueue(new Callback<List<Address>>() {
                @Override
                public void onResponse(Call<List<Address>> c, Response<List<Address>> r) {
                    if (r.isSuccessful() && r.body() != null) {
                        for (Address a : r.body()) {
                            if (order.address_id.equals(a.id)) {
                                address = a;
                                populateAddress();
                                return;
                            }
                        }
                    }
                    addressContainer.removeAllViews();
                    TextView empty = new TextView(OrderDetailsActivity.this);
                    empty.setText("Address not found");
                    empty.setTextColor(getColor(R.color.text_secondary));
                    empty.setPadding(0, 16, 0, 16);
                    addressContainer.addView(empty);
                    if (!TextUtils.isEmpty(order.contact_number)) {
                        contactText.setText(order.contact_number);
                    }
                }

                @Override
                public void onFailure(Call<List<Address>> c, Throwable t) {
                    addressContainer.removeAllViews();
                    TextView empty = new TextView(OrderDetailsActivity.this);
                    empty.setText("Failed to load address");
                    empty.setTextColor(getColor(R.color.text_secondary));
                    empty.setPadding(0, 16, 0, 16);
                    addressContainer.addView(empty);
                    if (!TextUtils.isEmpty(order.contact_number)) {
                        contactText.setText(order.contact_number);
                    }
                }
            });
        } catch (Exception e) {
            addressContainer.removeAllViews();
            TextView empty = new TextView(this);
            empty.setText("Address not available");
            empty.setTextColor(getColor(R.color.text_secondary));
            empty.setPadding(0, 16, 0, 16);
            addressContainer.addView(empty);
            if (!TextUtils.isEmpty(order.contact_number)) {
                contactText.setText(order.contact_number);
            }
        }
    }

    private void populateAddress() {
        addressContainer.removeAllViews();
        StringBuilder sb = new StringBuilder();
        sb.append(address.full_name).append("\n");
        sb.append(address.phone).append("\n");
        sb.append(address.line1);
        if (!TextUtils.isEmpty(address.line2)) sb.append(", ").append(address.line2);
        sb.append("\n").append(address.city).append(", ").append(address.state).append(" - ").append(address.pincode);

        TextView addressText = new TextView(this);
        addressText.setText(sb.toString());
        addressText.setTextSize(14f);
        addressText.setTextColor(getColor(R.color.text_primary));
        addressText.setLineSpacing(4, 1);
        addressContainer.addView(addressText);

        contactText.setText(address.phone);
    }
}
