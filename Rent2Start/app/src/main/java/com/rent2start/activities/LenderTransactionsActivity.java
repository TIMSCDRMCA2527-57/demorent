package com.rent2start.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Transaction;
import com.rent2start.lender.adapters.TransactionAdapter;
import com.rent2start.network.LenderApi;
import com.rent2start.network.SupabaseClient;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LenderTransactionsActivity extends AppCompatActivity {
    private RecyclerView recycler;
    private TransactionAdapter adapter;
    private ProgressBar progress;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lender_transactions);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        recycler = findViewById(R.id.recycler);
        progress = findViewById(R.id.progress);
        empty = findViewById(R.id.empty);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TransactionAdapter();
        recycler.setAdapter(adapter);
        load();
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        String userId = SessionManager.getInstance().getUserId();
        LenderApi api = SupabaseClient.get().create(LenderApi.class);
        api.getTransactions(userId, null, 50, 0).enqueue(new Callback<List<Transaction>>() {
            public void onResponse(Call<List<Transaction>> c, Response<List<Transaction>> r) {
                progress.setVisibility(View.GONE);
                List<Transaction> list = r.isSuccessful() && r.body() != null ? r.body() : new java.util.ArrayList<>();
                adapter.setItems(list);
                empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            }
            public void onFailure(Call<List<Transaction>> c, Throwable t) {
                progress.setVisibility(View.GONE);
                empty.setVisibility(View.VISIBLE);
            }
        });
    }
}