package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PaymentActivity extends AppCompatActivity {
    private TextView totalText;
    private Button payBtn;
    private RadioGroup paymentMethodGroup;
    private RadioButton rbCod, rbUpi;
    private String idempotencyKey;
    private String addressId;
    private String contact;
    private String deliveryDate;
    private JsonObject quote;
    private boolean inFlight = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        totalText = findViewById(R.id.totalText);
        payBtn = findViewById(R.id.payBtn);
        paymentMethodGroup = findViewById(R.id.payment_method_group);
        rbCod = findViewById(R.id.rb_cod);
        rbUpi = findViewById(R.id.rb_upi);

        String quoteStr = getIntent().getStringExtra("quote");
        addressId = getIntent().getStringExtra("address_id");
        contact = getIntent().getStringExtra("contact");
        idempotencyKey = getIntent().getStringExtra("idempotency_key");
        deliveryDate = getIntent().getStringExtra("delivery_date");

        quote = new JsonObject();
        if (quoteStr != null && !quoteStr.isEmpty()) {
            try {
                quote = new JsonParser().parse(quoteStr).getAsJsonObject();
            } catch (Exception e) {
                quote = new JsonObject();
            }
        }

        String totalVal = quote.has("total") && !quote.get("total").isJsonNull()
                ? quote.get("total").getAsString()
                : "0";
        totalText.setText("Total: \u20B9" + totalVal);

        rbCod.setChecked(true);

        payBtn.setOnClickListener(v -> {
            if (inFlight) return;
            int checkedId = paymentMethodGroup.getCheckedRadioButtonId();
            String paymentMethod;
            if (checkedId == R.id.rb_cod) {
                paymentMethod = "COD";
            } else if (checkedId == R.id.rb_upi) {
                paymentMethod = "UPI";
            } else {
                paymentMethod = "COD";
            }

            inFlight = true;
            payBtn.setEnabled(false);

            String cartItemsStr = getIntent().getStringExtra("cart_items");
            JsonArray cartItemsJson;
            try {
                cartItemsJson = cartItemsStr != null && !cartItemsStr.isEmpty()
                        ? new JsonParser().parse(cartItemsStr).getAsJsonArray()
                        : new JsonArray();
            } catch (Exception e) {
                inFlight = false;
                payBtn.setEnabled(true);
                Toast.makeText(PaymentActivity.this, "Invalid cart data", Toast.LENGTH_SHORT).show();
                return;
            }
            if (cartItemsJson == null || cartItemsJson.size() == 0) {
                inFlight = false;
                payBtn.setEnabled(true);
                Toast.makeText(PaymentActivity.this, "Cart is empty", Toast.LENGTH_SHORT).show();
                return;
            }
            placeOrder(cartItemsJson, paymentMethod);
        });
    }

    private void placeOrder(JsonArray cartItemsJson, String paymentMethod) {
        JsonObject body = new JsonObject();
        body.addProperty("p_idempotency_key", idempotencyKey);
        body.add("p_items", cartItemsJson);
        body.addProperty("p_address_id", addressId);
        body.addProperty("p_payment_method", paymentMethod);
        body.addProperty("p_contact_number", contact);

        SupabaseClient.get().create(RpcApi.class).placeOrder(body).enqueue(new Callback<String>() {
            @Override
            public void onResponse(Call<String> c, Response<String> r) {
                inFlight = false;
                payBtn.setEnabled(true);
                if (r.isSuccessful() && r.body() != null) {
                    String orderId = r.body();
                    double deliveryCharge = 200;
                    double platformFee = 20;
                    double expressFee = 0;
                    if (quote.has("express_delivery_fee")) {
                        try {
                            expressFee = quote.get("express_delivery_fee").getAsDouble();
                        } catch (Exception e) {
                            expressFee = 0;
                        }
                    }
                    Intent i = new Intent(PaymentActivity.this, OrderConfirmationActivity.class);
                    i.putExtra("order_id", orderId);
                    i.putExtra("payment_method", paymentMethod);
                    i.putExtra("address_id", addressId);
                    i.putExtra("contact", contact);
                    i.putExtra("delivery_date", deliveryDate);
                    i.putExtra("delivery_charge", deliveryCharge);
                    i.putExtra("platform_fee", platformFee);
                    i.putExtra("express_fee", expressFee);
                    startActivity(i);
                    finish();
                } else {
                    String err = r.errorBody() != null ? r.errorBody().toString() : "Order failed";
                    Toast.makeText(PaymentActivity.this, "Order failed: " + err, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<String> c, Throwable t) {
                inFlight = false;
                payBtn.setEnabled(true);
                Toast.makeText(PaymentActivity.this, "Order failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
