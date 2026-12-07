package com.rent2start.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.MaterialToolbar;
import com.rent2start.BuildConfig;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Profile;
import com.rent2start.network.ProfilesApi;
import com.rent2start.network.StorageApi;
import com.rent2start.network.SupabaseClient;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class EditProfileActivity extends AppCompatActivity {
    private static final String TAG = "EditProfile";
    private static final long MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    private EditText nameEdit, emailEdit, mobileEdit;
    private ImageView avatarImage;
    private Button saveBtn, cancelBtn;
    private ProgressBar progress;
    private TextView formError;
    private Uri photoUri = null;

    private final ActivityResultLauncher<String> photoPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                String type = getContentResolver().getType(uri);
                if (type == null || !type.startsWith("image/")) {
                    Toast.makeText(this, R.string.invalid_image, Toast.LENGTH_SHORT).show();
                    return;
                }
                photoUri = uri;
                Glide.with(this).load(uri).circleCrop().into(avatarImage);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        nameEdit = findViewById(R.id.nameEdit);
        emailEdit = findViewById(R.id.emailEdit);
        mobileEdit = findViewById(R.id.mobileEdit);
        avatarImage = findViewById(R.id.avatarImage);
        saveBtn = findViewById(R.id.saveBtn);
        cancelBtn = findViewById(R.id.cancelBtn);
        progress = findViewById(R.id.progress);
        formError = findViewById(R.id.formError);

        emailEdit.setText(SessionManager.getInstance().getEmail());

        findViewById(R.id.cameraIcon).setOnClickListener(v -> photoPicker.launch("image/*"));
        saveBtn.setOnClickListener(v -> save());
        cancelBtn.setOnClickListener(v -> finish());

        loadProfile();
    }

    private void loadProfile() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        ProfilesApi api = SupabaseClient.get().create(ProfilesApi.class);
        api.getMyProfile("eq." + userId, "*").enqueue(new Callback<List<Profile>>() {
            public void onResponse(Call<List<Profile>> c, Response<List<Profile>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    Profile p = r.body().get(0);
                    if (p.full_name != null) nameEdit.setText(p.full_name);
                    String phone = (p.phone != null && !p.phone.isEmpty()) ? p.phone : p.mobile;
                    if (phone != null && !phone.isEmpty()) mobileEdit.setText(phone);
                    if (p.avatar_url != null && !p.avatar_url.isEmpty()) {
                        Glide.with(EditProfileActivity.this).load(normalizeStorageUrl(p.avatar_url)).circleCrop().into(avatarImage);
                    }
                }
            }
            public void onFailure(Call<List<Profile>> c, Throwable t) { }
        });
    }

    private String normalizeStorageUrl(String url) {
        if (url == null) return null;
        if (url.startsWith("http")) {
            int idx = url.indexOf("/storage/v1/object/public/");
            if (idx >= 0) return BuildConfig.SUPABASE_URL + url.substring(idx);
            return url;
        }
        return BuildConfig.SUPABASE_URL + "/storage/v1/object/public/profile-photos/" + url;
    }

    private void save() {
        String name = nameEdit.getText().toString().trim();
        String mobile = mobileEdit.getText().toString().trim();

        if (TextUtils.isEmpty(name)) { showError("Name required"); return; }
        if (mobile.length() != 10) { showError("Mobile must be 10 digits"); return; }

        formError.setVisibility(View.GONE);
        setSaving(true);

        Profile p = new Profile();
        p.id = SessionManager.getInstance().getUserId();
        p.full_name = name;
        p.phone = mobile;

        if (photoUri != null) {
            uploadPhoto(photoUri, p);
        } else {
            patchProfile(p);
        }
    }

    private void uploadPhoto(Uri uri, Profile p) {
        try {
            String mimeType = getContentResolver().getType(uri);
            if (mimeType == null) mimeType = "image/jpeg";

            InputStream is = getContentResolver().openInputStream(uri);
            File f = new File(getCacheDir(), "profile_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(f);
            byte[] buf = new byte[8192];
            int len;
            while ((len = is.read(buf)) > 0) fos.write(buf, 0, len);
            fos.close();
            is.close();

            if (f.length() > MAX_IMAGE_BYTES) {
                Toast.makeText(this, R.string.image_too_large, Toast.LENGTH_SHORT).show();
                setSaving(false);
                return;
            }

            String userId = SessionManager.getInstance().getUserId();
            String path = userId + "/" + f.getName();
            MediaType mediaType = MediaType.parse(mimeType);
            RequestBody rb = RequestBody.create(mediaType, f);

            StorageApi api = SupabaseClient.get().create(StorageApi.class);
            api.uploadPhoto("profile-photos", path, mimeType, rb).enqueue(new Callback<Void>() {
                public void onResponse(Call<Void> c, Response<Void> r) {
                    if (r.isSuccessful()) {
                        p.avatar_url = BuildConfig.SUPABASE_URL + "/storage/v1/object/public/profile-photos/" + path;
                        patchProfile(p);
                    } else {
                        String body = readBody(r);
                        Log.e(TAG, "Photo upload failed: HTTP " + r.code() + " " + body);
                        setSaving(false);
                        showError("Photo upload failed (" + r.code() + ")");
                    }
                }
                public void onFailure(Call<Void> c, Throwable t) {
                    Log.e(TAG, "Photo upload error", t);
                    setSaving(false);
                    showError("Upload failed: " + t.getMessage());
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Photo read error", e);
            setSaving(false);
            showError("Could not read image: " + e.getMessage());
        }
    }

    private void patchProfile(Profile p) {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("p_full_name", p.full_name);
        body.addProperty("p_phone", p.phone);
        if (p.avatar_url != null) {
            body.addProperty("p_avatar_url", p.avatar_url);
        } else {
            body.add("p_avatar_url", com.google.gson.JsonNull.INSTANCE);
        }

        ProfilesApi api = SupabaseClient.get().create(ProfilesApi.class);
        api.updateMyProfile(body).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    Toast.makeText(EditProfileActivity.this, R.string.profile_updated, Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    String body = readBody(r);
                    Log.e(TAG, "Profile update failed: HTTP " + r.code() + " " + body);
                    setSaving(false);
                    showError("Save failed (" + r.code() + ")");
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Log.e(TAG, "Profile update error", t);
                setSaving(false);
                showError("Save failed: " + t.getMessage());
            }
        });
    }

    private String readBody(Response<?> r) {
        try {
            return r.errorBody() != null ? r.errorBody().string() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private void setSaving(boolean saving) {
        saveBtn.setEnabled(!saving);
        progress.setVisibility(saving ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        formError.setText(message);
        formError.setVisibility(View.VISIBLE);
    }
}