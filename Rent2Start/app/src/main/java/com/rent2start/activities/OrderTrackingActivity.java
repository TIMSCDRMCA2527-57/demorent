package com.rent2start.activities;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonObject;
import com.rent2start.R;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OrderTrackingActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_tracking);
        String orderId = getIntent().getStringExtra("order_id");
        JsonObject body = new JsonObject();
        body.addProperty("p_order_id", orderId);
        SupabaseClient.get().create(RpcApi.class).getOrderTracking(body).enqueue(new Callback<JsonObject>() {
            public void onResponse(Call<JsonObject> c, Response<JsonObject> r) {
                if (r.isSuccessful() && r.body() != null) {
                    JsonObject d = r.body();
                    // Map statuses to steps (simplified)
                    TextView s1 = findViewById(R.id.step1);
                    s1.setText("Order Confirmed: " + (d.has("created_at") ? d.get("created_at").getAsString() : ""));
                }
            }
            public void onFailure(Call<JsonObject> c, Throwable t) { Toast.makeText(OrderTrackingActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
    }
}
