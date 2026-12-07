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
import com.rent2start.common.models.Product;
import com.rent2start.common.models.WishlistItem;

import java.util.ArrayList;
import java.util.List;

public class WishlistAdapter extends RecyclerView.Adapter<WishlistAdapter.VH> {

    public interface Listener {
        void onRemove(WishlistItem item);
        void onView(Product product);
        void onAddToCart(Product product);
    }

    private List<WishlistItem> items = new ArrayList<>();
    private final Listener listener;

    public WishlistAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<WishlistItem> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void removeItem(String productId) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).product_id != null && items.get(i).product_id.equals(productId)) {
                items.remove(i);
                notifyItemRemoved(i);
                return;
            }
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_wishlist, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        h.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class VH extends RecyclerView.ViewHolder {
        ImageView image;
        ImageView remove;
        TextView title, price, availability;
        Button addToCart;

        VH(View v) {
            super(v);
            image = v.findViewById(R.id.productImage);
            remove = v.findViewById(R.id.removeButton);
            title = v.findViewById(R.id.productTitle);
            price = v.findViewById(R.id.productPrice);
            availability = v.findViewById(R.id.availability);
            addToCart = v.findViewById(R.id.addToCartButton);
        }

        void bind(WishlistItem item) {
            Product p = item.product;
            if (p == null) {
                title.setText("Product unavailable");
                price.setText("");
                availability.setVisibility(View.GONE);
                image.setImageResource(android.R.color.darker_gray);
            } else {
                title.setText(p.title);
                price.setText(priceText(p));
                if (p.available_qty > 0) {
                    availability.setText(itemView.getContext().getString(R.string.available));
                    availability.setTextColor(itemView.getContext().getColor(R.color.success));
                    availability.setVisibility(View.VISIBLE);
                    addToCart.setEnabled(true);
                } else {
                    availability.setText(itemView.getContext().getString(R.string.out_of_stock));
                    availability.setTextColor(itemView.getContext().getColor(R.color.error));
                    availability.setVisibility(View.VISIBLE);
                    addToCart.setEnabled(false);
                }
                if (p.images != null && !p.images.isEmpty() && p.images.get(0).image_url != null) {
                    Glide.with(image.getContext()).load(p.images.get(0).image_url).centerCrop().into(image);
                } else {
                    image.setImageResource(android.R.color.darker_gray);
                }
            }

            remove.setOnClickListener(v -> { if (listener != null) listener.onRemove(item); });
            addToCart.setOnClickListener(v -> { if (listener != null && p != null) listener.onAddToCart(p); });
            itemView.setOnClickListener(v -> { if (listener != null && p != null) listener.onView(p); });
        }

        private String priceText(Product p) {
            if (p.price_daily != null) return "₹" + String.format("%.0f", p.price_daily) + "/day";
            if (p.price_weekly != null) return "₹" + String.format("%.0f", p.price_weekly) + "/week";
            if (p.price_monthly != null) return "₹" + String.format("%.0f", p.price_monthly) + "/month";
            if (p.price_quarterly != null) return "₹" + String.format("%.0f", p.price_quarterly) + "/quarter";
            if (p.price_half_yearly != null) return "₹" + String.format("%.0f", p.price_half_yearly) + "/half-year";
            if (p.price_yearly != null) return "₹" + String.format("%.0f", p.price_yearly) + "/year";
            return "";
        }
    }
}