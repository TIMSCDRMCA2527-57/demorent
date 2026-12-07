package com.rent2start.admin.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.rent2start.R;
import com.rent2start.common.models.AdminApplication;

import java.util.ArrayList;
import java.util.List;

public class AdminApplicationAdapter extends RecyclerView.Adapter<AdminApplicationAdapter.VH> {

    public interface Listener {
        void onApprove(AdminApplication app);
        void onReject(AdminApplication app);
        void onView(AdminApplication app);
    }

    private List<AdminApplication> items = new ArrayList<>();
    private final Listener listener;

    public AdminApplicationAdapter(Listener listener) { this.listener = listener; }

    public void setItems(List<AdminApplication> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_application, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) { h.bind(items.get(position)); }

    @Override
    public int getItemCount() { return items.size(); }

    class VH extends RecyclerView.ViewHolder {
        ImageView avatar;
        TextView name, sub, badge;
        Button approve, reject, details;
        View actionRow;

        VH(View v) {
            super(v);
            avatar = v.findViewById(R.id.avatar);
            name = v.findViewById(R.id.applicantName);
            sub = v.findViewById(R.id.applicantSub);
            badge = v.findViewById(R.id.statusBadge);
            approve = v.findViewById(R.id.approveBtn);
            reject = v.findViewById(R.id.rejectBtn);
            details = v.findViewById(R.id.detailsBtn);
            actionRow = v.findViewById(R.id.actionRow);
        }

        void bind(AdminApplication a) {
            name.setText(a.full_name != null && !a.full_name.isEmpty() ? a.full_name : "Applicant");

            String business = "";
            if (a.notes != null && a.notes.has("businessName") && !a.notes.get("businessName").isJsonNull()) {
                business = a.notes.get("businessName").getAsString();
            }
            String sub = a.phone != null ? a.phone : "";
            if (!business.isEmpty()) sub = business + (sub.isEmpty() ? "" : " • " + sub);
            this.sub.setText(sub);

            String status = a.status != null ? a.status : "PENDING";
            badge.setText(status);
            badge.setBackgroundResource(getBadgeBg(status));

            boolean pending = "PENDING".equalsIgnoreCase(status);
            actionRow.setVisibility(pending ? View.VISIBLE : View.GONE);

            if (a.avatar_url != null && !a.avatar_url.isEmpty()) {
                Glide.with(avatar.getContext()).load(a.avatar_url).circleCrop().into(avatar);
            } else {
                avatar.setImageResource(R.drawable.ic_person);
            }

            approve.setOnClickListener(v -> { if (listener != null) listener.onApprove(a); });
            reject.setOnClickListener(v -> { if (listener != null) listener.onReject(a); });
            details.setOnClickListener(v -> { if (listener != null) listener.onView(a); });
            itemView.setOnClickListener(v -> { if (listener != null) listener.onView(a); });
        }

        private int getBadgeBg(String status) {
            if (status == null) return R.drawable.bg_chip_gray;
            switch (status.toUpperCase()) {
                case "APPROVED": return R.drawable.bg_chip_green;
                case "REJECTED": return R.drawable.bg_chip_red;
                default: return R.drawable.bg_chip_gray;
            }
        }
    }
}