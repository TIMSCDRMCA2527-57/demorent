package com.rent2start.admin.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.JsonObject;
import com.rent2start.R;
import com.rent2start.activities.AdminApplicationDetailsActivity;
import com.rent2start.admin.adapters.AdminApplicationAdapter;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.AdminApplication;
import com.rent2start.network.AdminApi;
import com.rent2start.network.SupabaseClient;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminApplicationsFragment extends Fragment {

    private RecyclerView recycler;
    private AdminApplicationAdapter adapter;
    private ProgressBar progress;
    private TextView empty;
    private EditText searchInput;

    private String selectedStatus = null;
    private final List<Button> filterButtons = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_admin_applications, container, false);
        SessionManager.init(requireContext());
        SupabaseClient.init(requireContext());

        recycler = v.findViewById(R.id.recycler);
        progress = v.findViewById(R.id.progress);
        empty = v.findViewById(R.id.empty);
        searchInput = v.findViewById(R.id.searchInput);

        recycler.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new AdminApplicationAdapter(new AdminApplicationAdapter.Listener() {
            public void onApprove(AdminApplication app) { approve(app); }
            public void onReject(AdminApplication app) { confirmReject(app); }
            public void onView(AdminApplication app) {
                Intent i = new Intent(getContext(), AdminApplicationDetailsActivity.class);
                i.putExtra("id", app.id);
                i.putExtra("name", app.full_name);
                i.putExtra("phone", app.phone);
                i.putExtra("status", app.status);
                i.putExtra("notes", app.notes != null ? app.notes.toString() : "");
                i.putExtra("created_at", app.created_at);
                startActivity(i);
            }
        });
        recycler.setAdapter(adapter);

        setupFilters(v);
        searchInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { load(); }
        });

        load();
        return v;
    }

    private void setupFilters(View v) {
        filterButtons.add(v.findViewById(R.id.filterAll));
        filterButtons.add(v.findViewById(R.id.filterPending));
        filterButtons.add(v.findViewById(R.id.filterApproved));
        filterButtons.add(v.findViewById(R.id.filterRejected));

        v.findViewById(R.id.filterAll).setOnClickListener(view -> selectFilter(null));
        v.findViewById(R.id.filterPending).setOnClickListener(view -> selectFilter("PENDING"));
        v.findViewById(R.id.filterApproved).setOnClickListener(view -> selectFilter("APPROVED"));
        v.findViewById(R.id.filterRejected).setOnClickListener(view -> selectFilter("REJECTED"));
        updateFilterStyles();
    }

    private void selectFilter(String status) {
        selectedStatus = status;
        updateFilterStyles();
        load();
    }

    private void updateFilterStyles() {
        int[][] ids = {{R.id.filterAll}, {R.id.filterPending}, {R.id.filterApproved}, {R.id.filterRejected}};
        String[] values = {null, "PENDING", "APPROVED", "REJECTED"};
        for (int i = 0; i < ids.length; i++) {
            Button b = getView() != null ? getView().findViewById(ids[i][0]) : null;
            if (b == null) continue;
            boolean sel = (values[i] == null && selectedStatus == null) || (values[i] != null && values[i].equals(selectedStatus));
            b.setBackgroundResource(sel ? R.drawable.bg_button_primary : R.drawable.bg_button_outline);
            b.setTextColor(getContext().getColor(sel ? R.color.white : R.color.text_secondary));
        }
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        String search = searchInput.getText().toString().trim();
        AdminApi api = SupabaseClient.get().create(AdminApi.class);
        api.listApplications(selectedStatus, search.isEmpty() ? null : search, 50, 0)
                .enqueue(new Callback<List<AdminApplication>>() {
                    public void onResponse(Call<List<AdminApplication>> c, Response<List<AdminApplication>> r) {
                        progress.setVisibility(View.GONE);
                        List<AdminApplication> list = r.isSuccessful() && r.body() != null
                                ? r.body() : new ArrayList<>();
                        adapter.setItems(list);
                        empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                    public void onFailure(Call<List<AdminApplication>> c, Throwable t) {
                        progress.setVisibility(View.GONE);
                        empty.setVisibility(View.VISIBLE);
                        Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void approve(AdminApplication app) {
        JsonObject body = new JsonObject();
        body.addProperty("p_application_id", app.id);
        body.addProperty("p_decision", "APPROVE");
        review(body, "Application approved");
    }

    private void confirmReject(AdminApplication app) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Reject application?")
                .setMessage("Reject " + (app.full_name != null ? app.full_name : "this applicant") + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reject", (d, w) -> {
                    JsonObject body = new JsonObject();
                    body.addProperty("p_application_id", app.id);
                    body.addProperty("p_decision", "REJECT");
                    review(body, "Application rejected");
                })
                .show();
    }

    private void review(JsonObject body, String successMsg) {
        AdminApi api = SupabaseClient.get().create(AdminApi.class);
        api.reviewApplication(body).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    Toast.makeText(getContext(), successMsg, Toast.LENGTH_SHORT).show();
                    load();
                } else {
                    Toast.makeText(getContext(), "Action failed (" + r.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Toast.makeText(getContext(), t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}