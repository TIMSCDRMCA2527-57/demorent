package com.rent2start.activities;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.rent2start.R;

public class StubActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stub);
        String title = getIntent().getStringExtra("title");
        TextView tv = findViewById(R.id.title);
        tv.setText(title != null ? title : "Coming soon");
    }
}
