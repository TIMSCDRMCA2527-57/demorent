package com.rent2start.network;

import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;

public interface StorageApi {
    @POST("storage/v1/object/{bucket}/{path}")
    Call<Void> uploadPhoto(@Path(value = "bucket", encoded = true) String bucket,
                           @Path(value = "path", encoded = true) String path,
                           @Header("Content-Type") String contentType,
                           @Body RequestBody body);
}