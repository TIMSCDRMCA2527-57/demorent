package com.rent2start.renter.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.rent2start.R;

public class FilterBottomSheet extends BottomSheetDialogFragment {
    public interface OnApply { void apply(String minPrice, String maxPrice); }
    private OnApply callback;

    public static FilterBottomSheet newInstance(OnApply cb) {
        FilterBottomSheet f = new FilterBottomSheet();
        f.callback = cb;
        return f;
    }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.bottom_sheet_filter, container, false);
        EditText min = v.findViewById(R.id.minPrice);
        EditText max = v.findViewById(R.id.maxPrice);
        v.findViewById(R.id.applyBtn).setOnClickListener(x -> {
            String mn = min.getText().toString().trim();
            String mx = max.getText().toString().trim();
            if (!mn.isEmpty() && !mx.isEmpty()) {
                try { if (Double.parseDouble(mn) > Double.parseDouble(mx)) { min.setError("min <= max"); return; } } catch (Exception ignored) {}
            }
            if (callback != null) callback.apply(mn, mx);
            dismiss();
        });
        v.findViewById(R.id.resetBtn).setOnClickListener(x -> {
            min.setText(""); max.setText("");
            if (callback != null) callback.apply("", "");
            dismiss();
        });
        return v;
    }
}
