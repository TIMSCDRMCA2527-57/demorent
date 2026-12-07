package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.RentalRequest;
import com.rent2start.lender.adapters.RentalRequestAdapter;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RentalRequestsActivity extends AppCompatActivity {
    private RecyclerView recycler;
    private ProgressBar progress;
    private TextView empty;
    private RentalRequestAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rental_requests);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());
        recycler = findViewById(R.id.recycler);
        progress = findViewById(R.id.progress);
        empty = findViewById(R.id.empty);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RentalRequestAdapter(this, new RentalRequestAdapter.OnRequestActionListener() {
            public void onAccept(RentalRequest request) { acceptRequest(request.id); }
            public void onReject(RentalRequest request) { rejectRequest(request.id); }
            public void onViewDetails(RentalRequest request) {
                Intent i = new Intent(RentalRequestsActivity.this, RentalRequestDetailsActivity.class);
                i.putExtra("request_id", request.id);
                startActivity(i);
            }
        });
        recycler.setAdapter(adapter);
        load();
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        String userId = SessionManager.getInstance().getUserId();
        JsonObject body = new JsonObject();
        body.addProperty("p_lender_id", userId);
        body.addProperty("p_status", (String) null);
        body.addProperty("p_limit", 50);
        body.addProperty("p_offset", 0);
        SupabaseClient.get().create(RpcApi.class).getLenderRentalRequests(body).enqueue(new Callback<JsonArray>() {
            public void onResponse(Call<JsonArray> c, Response<JsonArray> r) {
                progress.setVisibility(View.GONE);
                if (r.isSuccessful() && r.body() != null) {
                    List<RentalRequest> requests = new ArrayList<>();
                    for (int i = 0; i < r.body().size(); i++) {
                        JsonObject o = r.body().get(i).getAsJsonObject();
                        RentalRequest req = new RentalRequest();
                        req.id = o.get("id").getAsString();
                        req.order_id = o.get("order_id").getAsString();
                        req.product_id = o.get("product_id").getAsString();
                        req.lender_id = o.get("lender_id").getAsString();
                        req.renter_id = o.get("renter_id").getAsString();
                        req.renter_name = o.get("renter_name").getAsString();
                        req.renter_phone = o.get("renter_phone").getAsString();
                        req.renter_avatar_url = o.get("renter_avatar_url").getAsString();
                        req.product_title = o.get("product_title").getAsString();
                        req.product_image_url = o.get("product_image_url").getAsString();
                        req.start_at = o.get("start_at").getAsString();
                        req.end_at = o.get("end_at").getAsString();
                        req.rental_plan = o.get("rental_plan").getAsString();
                        req.unit_price = o.get("unit_price").getAsDouble();
                        req.deposit = o.get("deposit").getAsDouble();
                        req.quantity = o.get("quantity").getAsInt();
                        req.status = o.get("status").getAsString();
                        req.created_at = o.get("created_at").getAsString();
                        req.updated_at = o.get("updated_at").getAsString();
                        requests.add(req);
                    }
                    adapter.setItems(requests);
                    if (requests.isEmpty()) empty.setVisibility(View.VISIBLE);
                } else {
                    Toast.makeText(RentalRequestsActivity.this, "Failed to load requests", Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<JsonArray> c, Throwable t) {
                progress.setVisibility(View.GONE);
                Toast.makeText(RentalRequestsActivity.this, "Error loading requests", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void acceptRequest(String id) {
        JsonObject body = new JsonObject();
        body.addProperty("p_request_id", id);
        body.addProperty("p_lender_id", SessionManager.getInstance().getUserId());
        SupabaseClient.get().create(RpcApi.class).acceptRentalRequest(body).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) { Toast.makeText(RentalRequestsActivity.this, "Request accepted", Toast.LENGTH_SHORT).show(); load(); }
                else Toast.makeText(RentalRequestsActivity.this, "Failed to accept", Toast.LENGTH_SHORT).show();
            }
            public void onFailure(Call<Void> c, Throwable t) { Toast.makeText(RentalRequestsActivity.this, "Error", Toast.LENGTH_SHORT).show(); }
        });
    }

    private void rejectRequest(String id) {
        JsonObject body = new JsonObject();
        body.addProperty("p_request_id", id);
        body.addProperty("p_lender_id", SessionManager.getInstance().getUserId());
        body.addProperty("p_reason", "Rejected by lender");
        SupabaseClient.get().create(RpcApi.class).rejectRentalRequest(body).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) { Toast.makeText(RentalRequestsActivity.this, "Request rejected", Toast.LENGTH_SHORT).show(); load(); }
                else Toast.makeText(RentalRequestsActivity.this, "Failed to reject", Toast.LENGTH_SHORT).show();
            }
            public void onFailure(Call<Void> c, Throwable t) { Toast.makeText(RentalRequestsActivity.this, "Error", Toast.LENGTH_SHORT).show(); }
        });
    }
}
