package com.rent2start.renter.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.common.models.Order;
import com.rent2start.common.utils.OrderAmountUtils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.VH> {
    public interface Listener { void onClick(Order order); }
    private List<Order> items;
    private Listener listener;

    public OrderAdapter(List<Order> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    public void setItems(List<Order> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_order, parent, false);
        return new VH(v, listener);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Order o = items.get(position);
        h.bind(o);
    }

    @Override
    public int getItemCount() { return items == null ? 0 : items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView orderId, status, date, amount;
        final Listener listener;
        VH(View v, Listener l) {
            super(v);
            listener = l;
            orderId = v.findViewById(R.id.orderId);
            status = v.findViewById(R.id.status);
            date = v.findViewById(R.id.date);
            amount = v.findViewById(R.id.amount);
        }
        void bind(Order o) {
            orderId.setText("Order #" + o.id.substring(0, 8).toUpperCase());
            status.setText(o.status);
            status.setTextColor(itemView.getContext().getColor(getStatusColor(o.status)));
            try {
                SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
                SimpleDateFormat out = new SimpleDateFormat("MMM d, yyyy", Locale.US);
                date.setText(out.format(in.parse(o.created_at)));
            } catch (Exception e) {
                date.setText(o.created_at.substring(0, Math.min(10, o.created_at.length())));
            }
            double total = OrderAmountUtils.calculateTotal(o);
            amount.setText(OrderAmountUtils.formatAmount(total));
            itemView.setOnClickListener(v -> { if (listener != null) listener.onClick(o); });
        }
        private int getStatusColor(String status) {
            if (status == null) return R.color.text_secondary;
            switch (status) {
                case "CONFIRMED": return R.color.primary;
                case "IN_PROGRESS": return R.color.warning;
                case "DELIVERED": return R.color.success;
                case "COMPLETED": return R.color.success;
                case "CANCELLED": return R.color.error;
                default: return R.color.text_secondary;
            }
        }
    }
}