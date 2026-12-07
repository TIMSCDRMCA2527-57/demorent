package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.rent2start.R;

public class OrderConfirmationActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_confirmation);
        String orderId = getIntent().getStringExtra("order_id");
        double deliveryCharge = getIntent().getDoubleExtra("delivery_charge", 200);
        double platformFee = getIntent().getDoubleExtra("platform_fee", 20);
        double expressFeeRaw = getIntent().getDoubleExtra("express_fee", 0);
        boolean expressDelivery = getIntent().getBooleanExtra("express_delivery", false);
        final double expressFee = (expressDelivery && expressFeeRaw == 0) ? 50 : expressFeeRaw;
        String deliveryDate = getIntent().getStringExtra("delivery_date");
        TextView tv = findViewById(R.id.orderId);
        tv.setText("Order ID: " + orderId);
        Button track = findViewById(R.id.trackBtn);
        Button view = findViewById(R.id.viewBtn);
        track.setOnClickListener(v -> {
            Intent i = new Intent(OrderConfirmationActivity.this, OrderTrackingActivity.class);
            i.putExtra("order_id", orderId);
            startActivity(i);
        });
        view.setOnClickListener(v -> {
            Intent i = new Intent(OrderConfirmationActivity.this, OrderDetailsActivity.class);
            i.putExtra("order_id", orderId);
            i.putExtra("delivery_charge", deliveryCharge);
            i.putExtra("platform_fee", platformFee);
            i.putExtra("express_fee", expressFee);
            i.putExtra("express_delivery", expressDelivery);
            i.putExtra("delivery_date", deliveryDate);
            startActivity(i);
        });
    }
}
