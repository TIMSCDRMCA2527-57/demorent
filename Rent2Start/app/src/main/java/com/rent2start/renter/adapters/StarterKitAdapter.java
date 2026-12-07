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
import com.bumptech.glide.request.RequestOptions;
import com.rent2start.R;
import com.rent2start.common.models.StarterKit;

import java.util.ArrayList;
import java.util.List;

public class StarterKitAdapter extends RecyclerView.Adapter<StarterKitAdapter.VH> {
    private List<StarterKit> items = new ArrayList<>();
    private OnKitClickListener listener;

    public interface OnKitClickListener {
        void onKitClick(StarterKit kit);
    }

    public StarterKitAdapter(OnKitClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<StarterKit> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_starter_kit, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        StarterKit kit = items.get(position);
        h.name.setText(kit.name);
        h.description.setText(kit.description);

        String priceText = "₹" + String.format("%.0f", kit.price) + "/" + kit.price_unit;
        h.price.setText(priceText);

        if (kit.image_url != null && !kit.image_url.isEmpty()) {
            Glide.with(h.image.getContext())
                    .load(kit.image_url)
                    .apply(new RequestOptions().centerCrop())
                    .into(h.image);
        }

        h.exploreButton.setOnClickListener(v -> {
            if (listener != null) listener.onKitClick(kit);
        });

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onKitClick(kit);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView image;
        TextView name;
        TextView description;
        TextView price;
        Button exploreButton;

        VH(View v) {
            super(v);
            image = v.findViewById(R.id.kitImage);
            name = v.findViewById(R.id.kitName);
            description = v.findViewById(R.id.kitDescription);
            price = v.findViewById(R.id.kitPrice);
            exploreButton = v.findViewById(R.id.exploreKitButton);
        }
    }
}