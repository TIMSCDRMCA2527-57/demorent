package com.rent2start.renter.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;

import java.util.ArrayList;
import java.util.List;

public class ProfileMenuAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface Listener { void onClick(String key); }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROW = 1;

    public static class Item {
        public boolean header;
        public String title;
        public int iconRes;
        public String key;
        public static Item header(String title) {
            Item i = new Item(); i.header = true; i.title = title; return i;
        }
        public static Item row(String title, int iconRes, String key) {
            Item i = new Item(); i.header = false; i.title = title; i.iconRes = iconRes; i.key = key; return i;
        }
    }

    private final List<Item> items = new ArrayList<>();
    private final Listener listener;

    public ProfileMenuAdapter(Listener listener) { this.listener = listener; }

    public void setItems(List<Item> items) {
        this.items.clear();
        this.items.addAll(items);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).header ? TYPE_HEADER : TYPE_ROW;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            TextView tv = new TextView(parent.getContext());
            tv.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(parent, 44)));
            tv.setPadding(dp(parent, 16), dp(parent, 12), dp(parent, 16), dp(parent, 6));
            tv.setTextColor(parent.getResources().getColor(R.color.text_secondary));
            tv.setTextSize(12);
            tv.setTypeface(null, android.graphics.Typeface.BOLD);
            return new HeaderVH(tv);
        }
        View v = inflater.inflate(R.layout.item_profile_menu, parent, false);
        return new RowVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Item item = items.get(position);
        if (holder instanceof HeaderVH) {
            ((HeaderVH) holder).title.setText(item.title);
        } else {
            RowVH h = (RowVH) holder;
            h.title.setText(item.title);
            h.icon.setImageResource(item.iconRes);
            h.itemView.setOnClickListener(v -> { if (listener != null) listener.onClick(item.key); });
        }
    }

    @Override
    public int getItemCount() { return items.size(); }

    private int dp(ViewGroup parent, int value) {
        return (int) (value * parent.getResources().getDisplayMetrics().density);
    }

    static class HeaderVH extends RecyclerView.ViewHolder {
        TextView title;
        HeaderVH(View v) { super(v); title = (TextView) v; }
    }

    static class RowVH extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView title;
        RowVH(View v) {
            super(v);
            icon = v.findViewById(R.id.menuIcon);
            title = v.findViewById(R.id.menuTitle);
        }
    }
}