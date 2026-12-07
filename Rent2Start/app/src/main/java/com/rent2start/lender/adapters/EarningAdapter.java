package com.rent2start.lender.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.common.models.EarningItem;

import java.util.ArrayList;
import java.util.List;

public class EarningAdapter extends RecyclerView.Adapter<EarningAdapter.VH> {
    private List<EarningItem> items = new ArrayList<>();

    public void setItems(List<EarningItem> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_earning, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        EarningItem earning = items.get(position);
        h.labelText.setText(earning.label);
        h.periodText.setText(earning.period);
        h.valueText.setText(String.format("₹%.0f", earning.value));
        h.icon.setImageResource(earning.iconRes);
        h.iconContainer.setBackgroundResource(earning.containerColorRes);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        FrameLayout iconContainer;
        ImageView icon;
        TextView labelText;
        TextView periodText;
        TextView valueText;

        VH(View v) {
            super(v);
            iconContainer = v.findViewById(R.id.earningIconContainer);
            icon = v.findViewById(R.id.earningIcon);
            labelText = v.findViewById(R.id.earningLabel);
            periodText = v.findViewById(R.id.earningPeriod);
            valueText = v.findViewById(R.id.earningValue);
        }
    }
}