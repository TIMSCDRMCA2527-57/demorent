package com.rent2start.lender.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.rent2start.R;
import com.rent2start.common.models.Product;

import java.util.ArrayList;
import java.util.List;

public class LenderProductAdapter extends RecyclerView.Adapter<LenderProductAdapter.VH> {
    private List<Product> items = new ArrayList<>();
    private Context context;
    private OnProductActionListener listener;

    public interface OnProductActionListener {
        void onEdit(Product product);
        void onToggle(Product product);
        void onMoreOptions(Product product);
    }

    public LenderProductAdapter(Context context, OnProductActionListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<Product> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_lender_product, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Product product = items.get(position);

        h.titleText.setText(product.title != null ? product.title : "Untitled Product");

        // Price - prioritize monthly, then daily, weekly, quarterly, half_yearly, yearly
        String priceText = "";
        if (product.price_monthly != null) {
            priceText = "₹" + String.format("%.0f", product.price_monthly) + "/month";
        } else if (product.price_daily != null) {
            priceText = "₹" + String.format("%.0f", product.price_daily) + "/day";
        } else if (product.price_weekly != null) {
            priceText = "₹" + String.format("%.0f", product.price_weekly) + "/week";
        } else if (product.price_quarterly != null) {
            priceText = "₹" + String.format("%.0f", product.price_quarterly) + "/quarter";
        } else if (product.price_half_yearly != null) {
            priceText = "₹" + String.format("%.0f", product.price_half_yearly) + "/half-year";
        } else if (product.price_yearly != null) {
            priceText = "₹" + String.format("%.0f", product.price_yearly) + "/year";
        }
        h.priceText.setText(priceText);

        // Stock info
        int available = product.available_qty;
        int total = product.total_qty > 0 ? product.total_qty : available;
        h.stockText.setText(available + " of " + total + " available");

        // Status badge
        String status = product.status != null ? product.status : "UNKNOWN";
        h.statusBadge.setText(formatStatus(status));
        h.statusBadge.setVisibility(View.VISIBLE);
        h.statusBadge.setBackgroundResource(getStatusBackground(status));

        // Availability badge (based on stock)
        boolean inStock = available > 0;
        h.availabilityBadge.setText(inStock ? "In Stock" : "Out of Stock");
        h.availabilityBadge.setVisibility(View.VISIBLE);
        h.availabilityBadge.setBackgroundColor(inStock ? 0xFF16A34A : 0xFFDC2626);

        // Toggle button icon
        boolean isActive = "ACTIVE".equalsIgnoreCase(status);
        h.toggleButton.setImageResource(isActive ? R.drawable.ic_toggle_on : R.drawable.ic_toggle_off);
        h.toggleButton.setColorFilter(isActive ? 0xFF16A34A : 0xFF9CA3AF);

        // Load image
        if (product.images != null && !product.images.isEmpty() && product.images.get(0).image_url != null) {
            String imageUrl = normalizeImageUrl(product.images.get(0).image_url);
            Glide.with(h.itemView.getContext())
                    .load(imageUrl)
                    .apply(RequestOptions.centerCropTransform())
                    .placeholder(R.drawable.ic_category_placeholder)
                    .error(R.drawable.ic_category_placeholder)
                    .into(h.productImage);
        } else {
            h.productImage.setImageResource(R.drawable.ic_category_placeholder);
        }

        // Button listeners
        h.editButton.setOnClickListener(v -> {
            if (listener != null) listener.onEdit(product);
        });

        h.toggleButton.setOnClickListener(v -> {
            if (listener != null) listener.onToggle(product);
        });

        h.moreOptionsButton.setOnClickListener(v -> {
            if (listener != null) listener.onMoreOptions(product);
        });
    }

    private String formatStatus(String status) {
        if (status == null) return "Unknown";
        switch (status.toUpperCase()) {
            case "ACTIVE": return "Active";
            case "UNAVAILABLE": return "Unavailable";
            case "DRAFT": return "Draft";
            case "REMOVED": return "Removed";
            case "SUSPENDED": return "Suspended";
            default: return status;
        }
    }

    private int getStatusBackground(String status) {
        if (status == null) return R.drawable.bg_chip_gray;
        switch (status.toUpperCase()) {
            case "ACTIVE": return R.drawable.bg_chip_green;
            case "UNAVAILABLE": return R.drawable.bg_chip_blue;
            case "DRAFT": return R.drawable.bg_chip_gray;
            case "REMOVED": return R.drawable.bg_chip_red;
            case "SUSPENDED": return R.drawable.bg_chip_gray;
            default: return R.drawable.bg_chip_gray;
        }
    }

    private String normalizeImageUrl(String url) {
        if (url == null) return null;
        // If URL contains profile-photos but should be product-images, it's already stored correctly
        // Just ensure it's a full URL
        if (url.startsWith("http")) {
            return url;
        }
        // Relative path - prepend base URL
        return com.rent2start.BuildConfig.SUPABASE_URL + "/storage/v1/object/public/product-images/" + url;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView productImage;
        TextView statusBadge;
        TextView titleText;
        TextView priceText;
        TextView stockText;
        TextView availabilityBadge;
        ImageView editButton;
        ImageView toggleButton;
        ImageView moreOptionsButton;

        VH(View v) {
            super(v);
            productImage = v.findViewById(R.id.productImage);
            statusBadge = v.findViewById(R.id.productStatusBadge);
            titleText = v.findViewById(R.id.productTitle);
            priceText = v.findViewById(R.id.productPrice);
            stockText = v.findViewById(R.id.productStock);
            availabilityBadge = v.findViewById(R.id.productAvailabilityBadge);
            editButton = v.findViewById(R.id.editButton);
            toggleButton = v.findViewById(R.id.toggleButton);
            moreOptionsButton = v.findViewById(R.id.moreOptionsButton);
        }
    }
}