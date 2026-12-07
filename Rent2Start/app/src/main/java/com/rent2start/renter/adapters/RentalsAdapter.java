package com.rent2start.renter.adapters;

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
import com.rent2start.common.models.Order;
import com.rent2start.common.models.OrderItem;
import com.rent2start.common.models.Product;
import com.rent2start.common.utils.OrderAmountUtils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class RentalsAdapter extends RecyclerView.Adapter<RentalsAdapter.VH> {

    public interface Listener { void onClick(Order order); }

    private List<Order> items;
    private final Map<String, Product> productMap;
    private final Listener listener;

    public RentalsAdapter(List<Order> items, Map<String, Product> productMap, Listener listener) {
        this.items = items;
        this.productMap = productMap;
        this.listener = listener;
    }

    public void setItems(List<Order> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_rental, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        h.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items == null ? 0 : items.size();
    }

    class VH extends RecyclerView.ViewHolder {
        ImageView image;
        TextView name, rentalId, dates, duration, status, amount, productCount;
        Button details;

        VH(View v) {
            super(v);
            image = v.findViewById(R.id.productImage);
            name = v.findViewById(R.id.productName);
            rentalId = v.findViewById(R.id.rentalId);
            dates = v.findViewById(R.id.rentalDates);
            duration = v.findViewById(R.id.rentalDuration);
            status = v.findViewById(R.id.statusBadge);
            amount = v.findViewById(R.id.amount);
            productCount = v.findViewById(R.id.productCount);
            details = v.findViewById(R.id.viewDetailsButton);
        }

        void bind(Order o) {
            String productName = "Equipment";
            String imageUrl = null;
            String start = null, end = null;
            int itemCount = 0;

            if (o.items != null) {
                for (OrderItem it : o.items) {
                    Product p = productMap != null ? productMap.get(it.product_id) : null;
                    if (p != null) {
                        if (productName.equals("Equipment") && p.title != null) {
                            productName = p.title;
                        }
                        if (imageUrl == null && p.images != null && !p.images.isEmpty()) {
                            imageUrl = p.images.get(0).image_url;
                        }
                    }
                    if (start == null) start = it.start_at;
                    if (it.end_at != null) end = it.end_at;
                    itemCount += it.quantity;
                }
            }

            name.setText(productName);
            rentalId.setText(getString(R.string.rental_id) + " #" + o.id.substring(0, Math.min(8, o.id.length())).toUpperCase());
            dates.setText(formatRange(start, end));
            duration.setText(getString(R.string.duration) + ": " + durationText(start, end));
            status.setText(o.status != null ? o.status : "-");
            status.setBackgroundResource(getStatusBg(o.status));
            amount.setText(OrderAmountUtils.formatAmount(OrderAmountUtils.calculateTotal(o)));

            if (productCount != null) {
                if (itemCount > 1) {
                    productCount.setText(getString(R.string.items_count, itemCount));
                    productCount.setVisibility(View.VISIBLE);
                } else {
                    productCount.setVisibility(View.GONE);
                }
            }

            if (imageUrl != null) {
                Glide.with(image.getContext()).load(imageUrl).centerCrop().into(image);
                image.setImageDrawable(null);
            } else {
                image.setImageResource(android.R.color.darker_gray);
            }

            details.setOnClickListener(v -> { if (listener != null) listener.onClick(o); });
            itemView.setOnClickListener(v -> { if (listener != null) listener.onClick(o); });
        }

        private String getString(int resId) {
            return itemView.getContext().getString(resId);
        }

        private String getString(int resId, Object... formatArgs) {
            return itemView.getContext().getString(resId, formatArgs);
        }

        private String formatRange(String start, String end) {
            return formatDate(start) + " → " + formatDate(end);
        }

        private String formatDate(String iso) {
            if (iso == null || iso.isEmpty()) return "-";
            try {
                SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
                SimpleDateFormat out = new SimpleDateFormat("MMM d", Locale.US);
                return out.format(in.parse(iso));
            } catch (Exception e) {
                return iso.length() >= 10 ? iso.substring(0, 10) : iso;
            }
        }

        private String durationText(String start, String end) {
            if (start == null || end == null) return "-";
            try {
                SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
                Date s = in.parse(start);
                Date e = in.parse(end);
                long days = (e.getTime() - s.getTime()) / (1000 * 60 * 60 * 24);
                if (days <= 0) return "1 day";
                return days + " days";
            } catch (Exception ex) {
                return "-";
            }
        }

        private int getStatusBg(String status) {
            if (status == null) return R.drawable.bg_chip_gray;
            switch (status.toUpperCase()) {
                case "PENDING":
                case "BOOKED":
                case "RESERVED": return R.drawable.bg_chip_orange;
                case "CONFIRMED": return R.drawable.bg_chip_blue;
                case "ACTIVE":
                case "IN_PROGRESS":
                case "DELIVERED": return R.drawable.bg_chip_green;
                case "COMPLETED": return R.drawable.bg_chip_green;
                case "CANCELLED":
                case "REJECTED": return R.drawable.bg_chip_red;
                default: return R.drawable.bg_chip_gray;
            }
        }
    }
}
