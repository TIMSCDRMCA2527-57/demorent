package com.rent2start.admin.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.rent2start.R;

public class AdminUsersFragment extends Fragment {
    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(android.R.layout.simple_list_item_1, container, false);
        TextView tv = v.findViewById(android.R.id.text1);
        tv.setText("User Management - Role assignment and revocation for all users");
        tv.setPadding(24, 24, 24, 24);
        return v;
    }
}
