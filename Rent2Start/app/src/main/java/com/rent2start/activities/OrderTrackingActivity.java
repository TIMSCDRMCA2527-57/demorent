package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonObject;
import com.rent2start.R;
import com.rent2start.network.RpcApi;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Address;
import com.rent2start.network.AddressesApi;
import com.rent2start.network.SupabaseClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OrderTrackingActivity extends AppCompatActivity {

    private String orderId;
    private LinearLayout stepperContainer;
    private TextView orderIdText;
    private TextView statusBadge;
    private TextView etaText;
    private TextView addressText;
    private String addressId;

    private static final String[] STEPS = {
            "Order Confirmed",
            "Pickup Task Created",
            "Agent Assigned",
            "Product Picked Up",
            "In Transit",
            "Out for Delivery",
            "Delivered",
            "Rental Active"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_tracking);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        orderId = getIntent().getStringExtra("order_id");

        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Track Order");
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationOnClickListener(v -> finish());

        orderIdText = findViewById(R.id.orderIdText);
        statusBadge = findViewById(R.id.statusBadge);
        etaText = findViewById(R.id.etaText);
        addressText = findViewById(R.id.addressText);
        stepperContainer = findViewById(R.id.stepperContainer);

        if (orderId == null || orderId.isEmpty()) {
            Toast.makeText(this, "Order ID not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        orderIdText.setText("Order #" + orderId.substring(0, Math.min(8, orderId.length())).toUpperCase());

        findViewById(R.id.refreshBtn).setOnClickListener(v -> loadTracking());

        loadTracking();
    }

    private void loadTracking() {
        if (orderId == null) return;

        JsonObject body = new JsonObject();
        body.addProperty("p_order_id", orderId);
        SupabaseClient.get().create(RpcApi.class).getOrderTracking(body).enqueue(new Callback<JsonObject>() {
            public void onResponse(Call<JsonObject> c, Response<JsonObject> r) {
                if (r.isSuccessful() && r.body() != null) {
                    JsonObject d = r.body();
                    updateUI(d);
                } else {
                    Toast.makeText(OrderTrackingActivity.this, "Failed to load tracking", Toast.LENGTH_SHORT).show();
                    buildStepper(0);
                }
            }
            public void onFailure(Call<JsonObject> c, Throwable t) {
                Toast.makeText(OrderTrackingActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show();
                buildStepper(0);
            }
        });
    }

    private void updateUI(JsonObject d) {
        // Determine current step from status
        String status = (d.has("status") && !d.get("status").isJsonNull()) ? d.get("status").getAsString() : "CONFIRMED";
        int currentStep = statusToStep(status);

        // Update status badge
        statusBadge.setText(status);

        // Update ETA
        if (d.has("estimated_delivery") && !d.get("estimated_delivery").isJsonNull()) {
            etaText.setText(d.get("estimated_delivery").getAsString());
        } else {
            etaText.setText("In progress");
        }

        // Update address
        if (d.has("delivery_address") && !d.get("delivery_address").isJsonNull()) {
            addressId = d.get("delivery_address").getAsString();
            loadAddress();
        } else {
            addressText.setText("-");
        }

        // Build stepper
        buildStepper(currentStep);
    }

    private int statusToStep(String status) {
        if (status == null) return 0;
        switch (status.toUpperCase()) {
            case "PENDING":
            case "BOOKED":
            case "RESERVED":
            case "CONFIRMED":
                return 0;
            case "PICKUP_CREATED":
                return 1;
            case "AGENT_ASSIGNED":
                return 2;
            case "PICKED_UP":
                return 3;
            case "IN_TRANSIT":
                return 4;
            case "OUT_FOR_DELIVERY":
                return 5;
            case "DELIVERED":
                return 6;
            case "ACTIVE":
            case "RENTAL_ACTIVE":
                return 7;
            case "COMPLETED":
                return 7;
            default:
                return 0;
        }
    }

    private void loadAddress() {
        if (addressId == null || addressId.isEmpty()) { addressText.setText("-"); return; }
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) { addressText.setText(addressId); return; }
        AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
        api.list("eq." + userId, "*").enqueue(new retrofit2.Callback<java.util.List<Address>>() {
            public void onResponse(retrofit2.Call<java.util.List<Address>> c, retrofit2.Response<java.util.List<Address>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    for (Address a : r.body()) {
                        if (addressId.equals(a.id)) {
                            StringBuilder sb = new StringBuilder();
                            if (a.full_name != null) sb.append(a.full_name).append("\n");
                            if (a.line1 != null) sb.append(a.line1);
                            if (a.line2 != null && !a.line2.isEmpty()) sb.append(", ").append(a.line2);
                            sb.append("\n");
                            if (a.city != null) sb.append(a.city);
                            if (a.state != null) sb.append(", ").append(a.state);
                            if (a.pincode != null) sb.append(" - ").append(a.pincode);
                            addressText.setText(sb.toString().trim());
                            return;
                        }
                    }
                    addressText.setText(addressId);
                } else {
                    addressText.setText(addressId);
                }
            }
            public void onFailure(retrofit2.Call<java.util.List<Address>> c, Throwable t) {
                addressText.setText(addressId);
            }
        });
    }
    private void buildStepper(int currentStep) {
        stepperContainer.removeAllViews();
        for (int i = 0; i < STEPS.length; i++) {
            View stepView = getLayoutInflater().inflate(R.layout.item_tracking_step, stepperContainer, false);

            View circle = stepView.findViewById(R.id.stepCircle);
            View line = stepView.findViewById(R.id.stepLine);
            TextView label = stepView.findViewById(R.id.stepLabel);

            label.setText(STEPS[i]);

            if (i < currentStep) {
                // Completed
                circle.setBackgroundResource(R.drawable.bg_step_completed);
                label.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.text_primary));
                label.setAlpha(1.0f);
            } else if (i == currentStep) {
                // Current
                circle.setBackgroundResource(R.drawable.bg_step_active);
                label.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.primary));
                label.setAlpha(1.0f);
            } else {
                // Upcoming
                circle.setBackgroundResource(R.drawable.bg_step_inactive);
                label.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary));
                label.setAlpha(0.6f);
            }

            // Hide line after last step
            if (i == STEPS.length - 1) {
                line.setVisibility(View.GONE);
            } else if (i < currentStep) {
                line.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this, R.color.primary));
            } else {
                line.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this, R.color.divider));
            }

            stepperContainer.addView(stepView);
        }
    }
}
