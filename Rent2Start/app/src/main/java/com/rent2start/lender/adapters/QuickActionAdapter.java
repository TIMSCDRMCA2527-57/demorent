package com.rent2start.lender.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.common.models.QuickAction;

import java.util.ArrayList;
import java.util.List;

public class QuickActionAdapter extends RecyclerView.Adapter<QuickActionAdapter.VH> {
    private List<QuickAction> items = new ArrayList<>();
    private Context context;
    private OnQuickActionListener listener;

    public interface OnQuickActionListener {
        void onQuickActionClick(QuickAction action);
    }

    public QuickActionAdapter(Context context, OnQuickActionListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<QuickAction> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quick_action, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        QuickAction action = items.get(position);
        h.titleText.setText(action.title);
        h.subtitleText.setText(action.subtitle);
        h.icon.setImageResource(action.iconRes);
        h.iconContainer.setBackgroundResource(action.containerColorRes);
        h.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onQuickActionClick(action);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        FrameLayout iconContainer;
        ImageView icon;
        TextView titleText;
        TextView subtitleText;

        VH(View v) {
            super(v);
            iconContainer = v.findViewById(R.id.actionIconContainer);
            icon = v.findViewById(R.id.actionIcon);
            titleText = v.findViewById(R.id.actionTitle);
            subtitleText = v.findViewById(R.id.actionSubtitle);
        }
    }
}