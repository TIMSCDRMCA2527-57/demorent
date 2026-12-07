package com.rent2start.lender.adapters;

import android.content.Context;
import android.content.Intent;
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
import com.rent2start.common.models.RentalRequest;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RentalRequestAdapter extends RecyclerView.Adapter<RentalRequestAdapter.VH> {
    private List<RentalRequest> items = new ArrayList<>();
    private Context context;
    private OnRequestActionListener listener;

    public interface OnRequestActionListener {
        void onAccept(RentalRequest request);
        void onReject(RentalRequest request);
        void onViewDetails(RentalRequest request);
    }

    public RentalRequestAdapter(Context context, OnRequestActionListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<RentalRequest> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_rental_request, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        RentalRequest request = items.get(position);
        
        h.productNameText.setText(request.product_title != null ? request.product_title : "Unknown Product");
        h.renterNameText.setText("Renter: " + (request.renter_name != null ? request.renter_name : "Unknown"));
        
        // Format dates
        String dateStr = formatDateRange(request.start_at, request.end_at);
        h.datesText.setText(dateStr);
        
        // Amount
        h.amountText.setText(String.format("₹%.0f", request.unit_price));
        
        // Duration
        String duration = calculateDuration(request.start_at, request.end_at);
        h.durationText.setText(duration);
        
        // Status
        h.statusText.setText(getStatusDisplay(request.status));
        h.statusText.setTextColor(getStatusColor(request.status));
        
        // Show/hide action buttons for pending requests
        boolean isPending = "PENDING".equalsIgnoreCase(request.status);
        h.actionButtonsContainer.setVisibility(isPending ? View.VISIBLE : View.GONE);
        
        // Load product image
        if (request.product_image_url != null && !request.product_image_url.isEmpty()) {
            Glide.with(h.itemView.getContext())
                    .load(request.product_image_url)
                    .apply(RequestOptions.centerCropTransform())
                    .placeholder(R.drawable.ic_category_placeholder)
                    .into(h.productImage);
        } else {
            h.productImage.setImageResource(R.drawable.ic_category_placeholder);
        }
        
        // Button listeners
        h.acceptButton.setOnClickListener(v -> {
            if (listener != null) listener.onAccept(request);
        });
        
        h.rejectButton.setOnClickListener(v -> {
            if (listener != null) listener.onReject(request);
        });
        
        h.viewDetailsButton.setOnClickListener(v -> {
            if (listener != null) listener.onViewDetails(request);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String formatDateRange(String start, String end) {
        if (start == null || end == null) return "Dates not specified";
        try {
            SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
            SimpleDateFormat displayFormat = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault());
            Date startDate = isoFormat.parse(start);
            Date endDate = isoFormat.parse(end);
            if (startDate != null && endDate != null) {
                return displayFormat.format(startDate) + " - " + displayFormat.format(endDate);
            }
        } catch (Exception e) {
            // Try alternative format
            try {
                SimpleDateFormat altFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                SimpleDateFormat displayFormat = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault());
                Date startDate = altFormat.parse(start);
                Date endDate = altFormat.parse(end);
                if (startDate != null && endDate != null) {
                    return displayFormat.format(startDate) + " - " + displayFormat.format(endDate);
                }
            } catch (Exception ignored) {}
        }
        return start + " to " + end;
    }

    private String calculateDuration(String start, String end) {
        if (start == null || end == null) return "N/A";
        try {
            SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
            Date startDate = isoFormat.parse(start);
            Date endDate = isoFormat.parse(end);
            if (startDate != null && endDate != null) {
                long diff = endDate.getTime() - startDate.getTime();
                long days = diff / (1000 * 60 * 60 * 24);
                if (days > 0) return days + " day" + (days > 1 ? "s" : "");
                long hours = diff / (1000 * 60 * 60);
                if (hours > 0) return hours + " hour" + (hours > 1 ? "s" : "");
                return "Less than 1 hour";
            }
        } catch (Exception e) {
            // Try alternative format
            try {
                SimpleDateFormat altFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                Date startDate = altFormat.parse(start);
                Date endDate = altFormat.parse(end);
                if (startDate != null && endDate != null) {
                    long diff = endDate.getTime() - startDate.getTime();
                    long days = diff / (1000 * 60 * 60 * 24);
                    if (days > 0) return days + " day" + (days > 1 ? "s" : "");
                }
            } catch (Exception ignored) {}
        }
        return "N/A";
    }

    private String getStatusDisplay(String status) {
        if (status == null) return "Unknown";
        switch (status.toUpperCase()) {
            case "PENDING": return "Pending";
            case "ACCEPTED": return "Accepted";
            case "REJECTED": return "Rejected";
            case "CANCELLED": return "Cancelled";
            case "COMPLETED": return "Completed";
            default: return status;
        }
    }

    private int getStatusColor(String status) {
        if (status == null) return 0xFF6B7280; // text_secondary
        switch (status.toUpperCase()) {
            case "PENDING": return 0xFFF59E0B; // warning
            case "ACCEPTED": return 0xFF16A34A; // success
            case "REJECTED": return 0xFFDC2626; // error
            case "CANCELLED": return 0xFF6B7280; // text_secondary
            case "COMPLETED": return 0xFF1E3A8A; // primary
            default: return 0xFF6B7280;
        }
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView productImage;
        TextView productNameText;
        TextView renterNameText;
        TextView datesText;
        TextView amountText;
        TextView durationText;
        TextView statusText;
        View actionButtonsContainer;
        Button acceptButton;
        Button rejectButton;
        Button viewDetailsButton;

        VH(View v) {
            super(v);
            productImage = v.findViewById(R.id.requestProductImage);
            productNameText = v.findViewById(R.id.requestProductName);
            renterNameText = v.findViewById(R.id.requestRenterName);
            datesText = v.findViewById(R.id.requestDates);
            amountText = v.findViewById(R.id.requestAmount);
            durationText = v.findViewById(R.id.requestDuration);
            statusText = v.findViewById(R.id.requestStatus);
            actionButtonsContainer = v.findViewById(R.id.actionButtonsContainer);
            acceptButton = v.findViewById(R.id.acceptButton);
            rejectButton = v.findViewById(R.id.rejectButton);
            viewDetailsButton = v.findViewById(R.id.viewDetailsButton);
        }
    }
}