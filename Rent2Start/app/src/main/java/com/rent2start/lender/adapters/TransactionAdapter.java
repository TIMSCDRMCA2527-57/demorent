package com.rent2start.lender.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.common.models.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.VH> {
    private List<Transaction> items = new ArrayList<>();

    public void setItems(List<Transaction> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_transaction, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Transaction t = items.get(position);
        h.product.setText(t.product_title != null ? t.product_title : "Product");
        h.amount.setText(String.format(Locale.US, "₹%.0f", t.lender_amount));
        h.renter.setText(t.renter_name != null ? t.renter_name : "Customer");
        h.payout.setText(t.payout_status != null ? t.payout_status : "-");
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView product, amount, renter, payout;
        VH(View v) {
            super(v);
            product = v.findViewById(R.id.txnProduct);
            amount = v.findViewById(R.id.txnAmount);
            renter = v.findViewById(R.id.txnRenter);
            payout = v.findViewById(R.id.txnPayout);
        }
    }
}