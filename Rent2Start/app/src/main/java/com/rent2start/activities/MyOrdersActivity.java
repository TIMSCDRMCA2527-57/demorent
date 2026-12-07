package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Order;
import com.rent2start.network.OrdersApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.OrderAdapter;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MyOrdersActivity extends AppCompatActivity {
    private RecyclerView recycler;
    private OrderAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_orders);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());
        recycler = findViewById(R.id.recycler);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new OrderAdapter(new java.util.ArrayList<>(), order -> {
            Intent i = new Intent(this, OrderDetailsActivity.class);
            i.putExtra("order_id", order.id);
            startActivity(i);
        });
        recycler.setAdapter(adapter);
        load();
    }

    private void load() {
        String userId = SessionManager.getInstance().getUserId();
        OrdersApi api = SupabaseClient.get().create(OrdersApi.class);
        api.list("(user_id.eq." + userId + ")", "*", "created_at.desc").enqueue(new Callback<List<Order>>() {
            @Override
            public void onResponse(Call<List<Order>> c, Response<List<Order>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    adapter.setItems(r.body());
                }
            }
            @Override
            public void onFailure(Call<List<Order>> c, Throwable t) {}
        });
    }
}
