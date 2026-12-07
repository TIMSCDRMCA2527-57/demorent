package com.rent2start.renter.adapters;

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
import com.rent2start.common.models.Category;

import java.util.ArrayList;
import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.VH> {
    private List<Category> items = new ArrayList<>();
    private OnCategoryClickListener listener;

    public interface OnCategoryClickListener {
        void onCategoryClick(Category category);
    }

    public CategoryAdapter(OnCategoryClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<Category> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_category, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Category c = items.get(position);
        h.name.setText(c.name);

        if (c.product_count > 0) {
            h.count.setText(c.product_count + " products");
            h.count.setVisibility(View.VISIBLE);
        } else {
            h.count.setVisibility(View.GONE);
        }

        if (c.image_url != null && !c.image_url.isEmpty()) {
            h.icon.setVisibility(View.GONE);
            h.image.setVisibility(View.VISIBLE);
            Glide.with(h.image.getContext())
                    .load(c.image_url)
                    .apply(new RequestOptions().centerCrop())
                    .into(h.image);
        } else {
            h.image.setVisibility(View.GONE);
            h.icon.setVisibility(View.VISIBLE);
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onCategoryClick(c);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView image;
        ImageView icon;
        TextView name;
        TextView count;

        VH(View v) {
            super(v);
            image = v.findViewById(R.id.categoryImage);
            icon = v.findViewById(R.id.categoryIcon);
            name = v.findViewById(R.id.categoryName);
            count = v.findViewById(R.id.categoryCount);
        }
    }
}