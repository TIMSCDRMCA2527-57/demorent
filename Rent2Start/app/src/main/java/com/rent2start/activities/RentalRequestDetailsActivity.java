package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonObject;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RentalRequestDetailsActivity extends AppCompatActivity {
    private String requestId;
    private ProgressBar progress;
    private Button btnAccept, btnReject;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rental_request_details);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());
        requestId = getIntent().getStringExtra("request_id");
        progress = findViewById(R.id.progress);
        btnAccept = findViewById(R.id.btnAccept);
        btnReject = findViewById(R.id.btnReject);
        TextView title = findViewById(R.id.title);
        title.setText("Request Details");

        btnAccept.setOnClickListener(v -> { progress.setVisibility(View.VISIBLE); acceptRequest(); });
        btnReject.setOnClickListener(v -> { progress.setVisibility(View.VISIBLE); rejectRequest(); });

        loadDetails();
    }

    private void loadDetails() {
        // Details are shown in the list; this screen handles accept/reject actions
        progress.setVisibility(View.GONE);
    }

    private void acceptRequest() {
        JsonObject body = new JsonObject();
        body.addProperty("p_request_id", requestId);
        body.addProperty("p_lender_id", SessionManager.getInstance().getUserId());
        SupabaseClient.get().create(RpcApi.class).acceptRentalRequest(body).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                progress.setVisibility(View.GONE);
                if (r.isSuccessful()) {
                    Toast.makeText(RentalRequestDetailsActivity.this, "Request accepted", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                } else {
                    Toast.makeText(RentalRequestDetailsActivity.this, "Failed to accept", Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                progress.setVisibility(View.GONE);
                Toast.makeText(RentalRequestDetailsActivity.this, "Error", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void rejectRequest() {
        JsonObject body = new JsonObject();
        body.addProperty("p_request_id", requestId);
        body.addProperty("p_lender_id", SessionManager.getInstance().getUserId());
        body.addProperty("p_reason", "Rejected by lender");
        SupabaseClient.get().create(RpcApi.class).rejectRentalRequest(body).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                progress.setVisibility(View.GONE);
                if (r.isSuccessful()) {
                    Toast.makeText(RentalRequestDetailsActivity.this, "Request rejected", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                } else {
                    Toast.makeText(RentalRequestDetailsActivity.this, "Failed to reject", Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                progress.setVisibility(View.GONE);
                Toast.makeText(RentalRequestDetailsActivity.this, "Error", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
