package com.rent2start.lender.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.rent2start.R;
import com.rent2start.common.models.DashboardStat;

import java.util.ArrayList;
import java.util.List;

public class DashboardStatAdapter extends RecyclerView.Adapter<DashboardStatAdapter.VH> {
    private List<DashboardStat> items = new ArrayList<>();

    public void setItems(List<DashboardStat> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dashboard_stat, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        DashboardStat stat = items.get(position);
        h.valueText.setText(stat.value);
        h.labelText.setText(stat.label);
        h.icon.setImageResource(stat.iconRes);
        h.iconContainer.setBackgroundResource(stat.containerColorRes);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        FrameLayout iconContainer;
        ImageView icon;
        TextView valueText;
        TextView labelText;

        VH(View v) {
            super(v);
            iconContainer = v.findViewById(R.id.iconContainer);
            icon = v.findViewById(R.id.statIcon);
            valueText = v.findViewById(R.id.statValue);
            labelText = v.findViewById(R.id.statLabel);
        }
    }
}