package com.rent2start.activities;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.rent2start.R;

public class DeliveryAgentMainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_delivery_agent);
        TextView tv = findViewById(R.id.title);
        tv.setText("Delivery Agent Dashboard");
    }
}
