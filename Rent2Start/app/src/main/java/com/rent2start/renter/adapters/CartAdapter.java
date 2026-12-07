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
import com.rent2start.BuildConfig;
import com.rent2start.R;
import com.rent2start.common.models.CartItem;
import com.rent2start.common.models.Product;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.VH> {

    private List<CartItem> items = new ArrayList<>();
    private final Map<String, Product> productMap;
    private OnItemActionListener listener;

    public interface OnItemActionListener {
        void onRemove(CartItem item);
        void onQuantityChanged(CartItem item, int newQty);
    }

    public CartAdapter(Map<String, Product> productMap) {
        this.productMap = productMap;
    }

    public void setOnItemActionListener(OnItemActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<CartItem> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_cart, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CartItem item = items.get(position);
        Product p = productMap != null ? productMap.get(item.product_id) : null;

        if (p != null) {
            h.name.setText(p.title != null ? p.title : "Product");
            h.name.setVisibility(View.VISIBLE);
            if (p.available_qty <= 0) {
                h.availability.setVisibility(View.VISIBLE);
                h.availability.setText(R.string.out_of_stock);
                h.availability.setTextColor(h.availability.getContext().getColor(R.color.error));
            } else {
                h.availability.setVisibility(View.VISIBLE);
                h.availability.setText(h.availability.getContext().getString(R.string.available));
                h.availability.setTextColor(h.availability.getContext().getColor(R.color.success));
            }
            if (p.images != null && !p.images.isEmpty() && p.images.get(0).image_url != null) {
                String imageUrl = normalizeImageUrl(p.images.get(0).image_url);
                Glide.with(h.image.getContext())
                        .load(imageUrl)
                        .centerCrop()
                        .placeholder(android.R.color.darker_gray)
                        .error(android.R.color.darker_gray)
                        .into(h.image);
            } else {
                h.image.setImageResource(android.R.color.darker_gray);
            }
        } else {
            h.name.setText("Product");
            h.name.setVisibility(View.VISIBLE);
            h.availability.setVisibility(View.GONE);
            h.image.setImageResource(android.R.color.darker_gray);
        }

        // Line total price
        double unitPrice = 0;
        if (p != null) {
            String plan = item.rental_plan != null ? item.rental_plan : "DAILY";
            switch (plan) {
                case "DAILY": unitPrice = p.price_daily != null ? p.price_daily : 0; break;
                case "WEEKLY": unitPrice = p.price_weekly != null ? p.price_weekly : 0; break;
                case "MONTHLY": unitPrice = p.price_monthly != null ? p.price_monthly : 0; break;
                case "QUARTERLY": unitPrice = p.price_quarterly != null ? p.price_quarterly : 0; break;
                case "HALF_YEARLY": unitPrice = p.price_half_yearly != null ? p.price_half_yearly : 0; break;
                case "SIX_MONTH": unitPrice = p.price_half_yearly != null ? p.price_half_yearly : 0; break;
                case "YEARLY": unitPrice = p.price_yearly != null ? p.price_yearly : 0; break;
            }
        }
        NumberFormat fmt = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));
        h.lineTotal.setText(fmt.format(unitPrice * item.quantity));

        // Unit price with plan period
        String planLabel = item.rental_plan != null ? item.rental_plan : "DAILY";
        String periodText = switchPeriodLabel(planLabel);
        h.unitPrice.setText(fmt.format(unitPrice) + " " + periodText);

        // Quantity
        h.qty.setText(String.valueOf(item.quantity));

        h.btnRemove.setOnClickListener(v -> {
            if (listener != null) listener.onRemove(item);
        });
        h.btnQtyMinus.setOnClickListener(v -> {
            if (listener != null && item.quantity > 1) listener.onQuantityChanged(item, item.quantity - 1);
        });
        h.btnQtyPlus.setOnClickListener(v -> {
            if (listener != null) listener.onQuantityChanged(item, item.quantity + 1);
        });
    }

    private String switchPeriodLabel(String plan) {
        switch (plan) {
            case "DAILY": return "/day";
            case "WEEKLY": return "/week";
            case "MONTHLY": return "/month";
            case "QUARTERLY": return "/quarter";
            case "HALF_YEARLY": return "/half-year";
            case "SIX_MONTH": return "/6 months";
            case "YEARLY": return "/year";
            default: return "/day";
        }
    }

    @Override
    public int getItemCount() { return items.size(); }

    private String normalizeImageUrl(String url) {
        if (url == null) return null;
        if (url.startsWith("http")) return url;
        return BuildConfig.SUPABASE_URL + "/storage/v1/object/public/product-images/" + url;
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView image;
        ImageView btnRemove;
        TextView name, qty, unitPrice, lineTotal, availability;
        Button btnQtyMinus, btnQtyPlus;

    VH(View v) {
        super(v);
        image = v.findViewById(R.id.cartProductImage);
        name = v.findViewById(R.id.cartProductName);
        qty = v.findViewById(R.id.cartProductQty);
        unitPrice = v.findViewById(R.id.cartUnitPrice);
        lineTotal = v.findViewById(R.id.cartLineTotal);
        availability = v.findViewById(R.id.cartProductAvailability);
        btnRemove = v.findViewById(R.id.btnCartRemove);
        btnQtyMinus = v.findViewById(R.id.btnCartQtyMinus);
        btnQtyPlus = v.findViewById(R.id.btnCartQtyPlus);
    }
    }
}
