package com.rent2start.renter.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.common.models.Address;

import java.util.List;

public class AddressAdapter extends RecyclerView.Adapter<AddressAdapter.VH> {
    public interface Listener {
        void onEdit(Address a);
        void onSetDefault(Address a);
        void onDelete(Address a);
        void onSelect(Address a);
    }
    private List<Address> items;
    private Listener listener;
    private boolean selectMode;

    public AddressAdapter(List<Address> items, Listener listener, boolean selectMode) {
        this.items = items;
        this.listener = listener;
        this.selectMode = selectMode;
    }

    public void setItems(List<Address> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_address, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Address a = items.get(position);

        // Address type icon and label
        String type = a.label != null ? a.label : "Other";
        h.typeLabel.setText(type);
        h.typeIcon.setImageResource(getTypeIcon(type));
        h.typeIcon.setColorFilter(h.itemView.getContext().getColor(R.color.text_secondary));

        // Default badge
        h.defaultTag.setVisibility(a.is_default ? View.VISIBLE : View.GONE);

        // Recipient name
        if (a.full_name != null && !a.full_name.isEmpty()) {
            h.recipientName.setText(a.full_name);
            h.recipientName.setVisibility(View.VISIBLE);
        } else {
            h.recipientName.setVisibility(View.GONE);
        }

        // Phone number
        if (a.phone != null && !a.phone.isEmpty()) {
            h.phoneNumber.setText(a.phone);
            h.phoneNumber.setVisibility(View.VISIBLE);
        } else {
            h.phoneNumber.setVisibility(View.GONE);
        }

        // Address line 1
        h.addressLine1.setText(a.line1 != null ? a.line1 : "");

        // Address line 2
        if (a.line2 != null && !a.line2.isEmpty()) {
            h.addressLine2.setText(a.line2);
            h.addressLine2.setVisibility(View.VISIBLE);
        } else {
            h.addressLine2.setVisibility(View.GONE);
        }

        // City, State, PIN
        StringBuilder loc = new StringBuilder();
        if (a.city != null && !a.city.isEmpty()) loc.append(a.city);
        if (a.state != null && !a.state.isEmpty()) {
            if (loc.length() > 0) loc.append(", ");
            loc.append(a.state);
        }
        if (a.pincode != null && !a.pincode.isEmpty()) {
            if (loc.length() > 0) loc.append(" - ");
            loc.append(a.pincode);
        }
        h.addressCityStatePincode.setText(loc.toString());

        // Set Default button: hide entire container when already default (redistributes weight)
        h.actionSetDefaultContainer.setVisibility(a.is_default ? View.GONE : View.VISIBLE);

        // Click listeners
        h.btnEdit.setOnClickListener(v -> {
            if (listener != null) listener.onEdit(a);
        });
        h.btnEditText.setOnClickListener(v -> {
            if (listener != null) listener.onEdit(a);
        });
        h.btnSetDefault.setOnClickListener(v -> {
            if (listener != null) listener.onSetDefault(a);
        });
        h.btnSetDefaultText.setOnClickListener(v -> {
            if (listener != null) listener.onSetDefault(a);
        });
        h.btnDelete.setOnClickListener(v -> {
            if (listener != null) listener.onDelete(a);
        });
        h.btnDeleteText.setOnClickListener(v -> {
            if (listener != null) listener.onDelete(a);
        });
        h.menuMore.setOnClickListener(v -> {
            if (listener != null) listener.onEdit(a);
        });
        h.itemView.setOnClickListener(v -> {
            if (selectMode && listener != null) listener.onSelect(a);
        });
    }

    @Override
    public int getItemCount() {
        return items == null ? 0 : items.size();
    }

    private int getTypeIcon(String type) {
        if (type == null) return R.drawable.ic_location;
        switch (type.toLowerCase()) {
            case "home":
                return R.drawable.ic_home;
            case "work":
                return R.drawable.ic_business;
            case "other":
            default:
                return R.drawable.ic_location;
        }
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView typeIcon, menuMore;
        TextView typeLabel, defaultTag;
        TextView recipientName, phoneNumber;
        TextView addressLine1, addressLine2, addressCityStatePincode;
        LinearLayout actionEditContainer, actionSetDefaultContainer, actionDeleteContainer;
        ImageButton btnEdit, btnSetDefault, btnDelete;
        TextView btnEditText, btnSetDefaultText, btnDeleteText;

        VH(View v) {
            super(v);
            typeIcon = v.findViewById(R.id.type_icon);
            typeLabel = v.findViewById(R.id.type_label);
            defaultTag = v.findViewById(R.id.default_tag);
            menuMore = v.findViewById(R.id.menu_more);
            recipientName = v.findViewById(R.id.recipient_name);
            phoneNumber = v.findViewById(R.id.phone_number);
            addressLine1 = v.findViewById(R.id.address_line1);
            addressLine2 = v.findViewById(R.id.address_line2);
            addressCityStatePincode = v.findViewById(R.id.address_city_state_pincode);
            actionEditContainer = v.findViewById(R.id.action_edit_container);
            actionSetDefaultContainer = v.findViewById(R.id.action_set_default_container);
            actionDeleteContainer = v.findViewById(R.id.action_delete_container);
            btnEdit = v.findViewById(R.id.btn_edit);
            btnEditText = v.findViewById(R.id.btn_edit_text);
            btnSetDefault = v.findViewById(R.id.btn_set_default);
            btnSetDefaultText = v.findViewById(R.id.btn_set_default_text);
            btnDelete = v.findViewById(R.id.btn_delete);
            btnDeleteText = v.findViewById(R.id.btn_delete_text);
        }
    }
}
