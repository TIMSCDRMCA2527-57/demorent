package com.rent2start.renter.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.rent2start.R;
import com.rent2start.common.models.Product;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.VH> {
    private List<Product> items = new ArrayList<>();
    private OnProductClickListener listener;
    private OnWishlistClickListener wishlistListener;
    private final Set<String> wishlistIds = new HashSet<>();

    public void setWishlistIds(Set<String> ids) {
        wishlistIds.clear();
        if (ids != null) wishlistIds.addAll(ids);
        notifyDataSetChanged();
    }

    public interface OnProductClickListener {
        void onProductClick(Product product);
    }

    public interface OnWishlistClickListener {
        void onWishlistClick(Product product, boolean currentlyInWishlist);
    }

    public ProductAdapter(OnProductClickListener listener, OnWishlistClickListener wishlistListener) {
        this.listener = listener;
        this.wishlistListener = wishlistListener;
    }

    public void setItems(List<Product> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void updateWishlistState(String productId, boolean inWishlist) {
        for (int i = 0; i < items.size(); i++) {
            if (productId.equals(items.get(i).id)) {
                notifyItemChanged(i);
                break;
            }
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_product_card, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Product p = items.get(position);
        h.title.setText(p.title);

        // Price - use daily price as default, fallback to weekly, monthly, quarterly, half_yearly, yearly
        String priceText = "";
        if (p.price_daily != null) {
            priceText = "₹" + String.format("%.0f", p.price_daily) + "/day";
        } else if (p.price_weekly != null) {
            priceText = "₹" + String.format("%.0f", p.price_weekly) + "/week";
        } else if (p.price_monthly != null) {
            priceText = "₹" + String.format("%.0f", p.price_monthly) + "/month";
        } else if (p.price_quarterly != null) {
            priceText = "₹" + String.format("%.0f", p.price_quarterly) + "/quarter";
        } else if (p.price_half_yearly != null) {
            priceText = "₹" + String.format("%.0f", p.price_half_yearly) + "/half-year";
        } else if (p.price_yearly != null) {
            priceText = "₹" + String.format("%.0f", p.price_yearly) + "/year";
        }
        h.price.setText(priceText);

        // Image
        if (p.images != null && !p.images.isEmpty() && p.images.get(0).image_url != null) {
            String imageUrl = normalizeImageUrl(p.images.get(0).image_url);
            Glide.with(h.img.getContext())
                    .load(imageUrl)
                    .apply(new RequestOptions().centerCrop())
                    .placeholder(android.R.color.darker_gray)
                    .error(android.R.color.darker_gray)
                    .into(h.img);
        } else {
            h.img.setImageResource(android.R.color.darker_gray);
        }

        // Rating
        // Note: Product model doesn't have rating field yet, would need to be added
        // For now, hide rating container
        h.ratingContainer.setVisibility(View.GONE);

        // Availability
        if (p.available_qty > 0) {
            h.availabilityBadge.setText(R.string.available);
            h.availabilityBadge.setBackgroundColor(h.availabilityBadge.getContext().getColor(R.color.success));
            h.availabilityBadge.setVisibility(View.VISIBLE);
            h.rentNowButton.setEnabled(true);
        } else {
            h.availabilityBadge.setText(R.string.out_of_stock);
            h.availabilityBadge.setBackgroundColor(h.availabilityBadge.getContext().getColor(R.color.error));
            h.availabilityBadge.setVisibility(View.VISIBLE);
            h.rentNowButton.setEnabled(false);
        }

        // Wishlist button - reflect current wishlist state
        boolean inWishlist = p.id != null && wishlistIds.contains(p.id);
        h.wishlistButton.setImageResource(inWishlist ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);

        // Click listeners
        h.rentNowButton.setOnClickListener(v -> {
            if (listener != null && p.available_qty > 0) {
                listener.onProductClick(p);
            }
        });

        h.viewDetailsButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onProductClick(p);
            }
        });

        h.wishlistButton.setOnClickListener(v -> {
            if (wishlistListener != null) {
                wishlistListener.onWishlistClick(p, inWishlist);
            }
        });

        h.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onProductClick(p);
            }
        });
    }

    private String normalizeImageUrl(String url) {
        if (url == null) return null;
        if (url.startsWith("http")) {
            return url;
        }
        return com.rent2start.BuildConfig.SUPABASE_URL + "/storage/v1/object/public/product-images/" + url;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public List<Product> getItems() {
        return items == null ? new ArrayList<>() : items;
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView img;
        ImageView wishlistButton;
        TextView availabilityBadge;
        TextView title;
        TextView price;
        LinearLayout ratingContainer;
        TextView ratingText;
        TextView reviewCountText;
        Button rentNowButton;
        Button viewDetailsButton;

        VH(View v) {
            super(v);
            img = v.findViewById(R.id.productImage);
            wishlistButton = v.findViewById(R.id.wishlistButton);
            availabilityBadge = v.findViewById(R.id.availabilityBadge);
            title = v.findViewById(R.id.productTitle);
            price = v.findViewById(R.id.productPrice);
            ratingContainer = v.findViewById(R.id.ratingContainer);
            ratingText = v.findViewById(R.id.ratingText);
            reviewCountText = v.findViewById(R.id.reviewCountText);
            rentNowButton = v.findViewById(R.id.rentNowButton);
            viewDetailsButton = v.findViewById(R.id.viewDetailsButton);
        }
    }
}