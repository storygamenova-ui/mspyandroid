package com.mspy.collector.api;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSink;
import okio.Okio;
import okio.Source;

public class ApiClient {
    private static final String TAG = "MSPY";
    private static final String DEFAULT_BASE_URL = "http://192.168.0.162:3001/api";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient client;
    private final Gson gson;
    private final SharedPreferences prefs;
    private final String deviceUid;
    private final String deviceModel;
    private final String deviceOs;

    public ApiClient(Context context) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        this.prefs = getSecurePreferences(context);
        this.deviceUid = resolveDeviceUid(context, this.prefs);
        String manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER.trim() : "";
        String model = Build.MODEL != null ? Build.MODEL.trim() : "Android Device";
        this.deviceModel = model.toLowerCase().startsWith(manufacturer.toLowerCase())
                ? model
                : (manufacturer + " " + model).trim();
        this.deviceOs = Build.VERSION.RELEASE != null ? Build.VERSION.RELEASE : "Unknown";
    }

    private static String resolveDeviceUid(Context context, SharedPreferences prefs) {
        try {
            String androidId = Settings.Secure.getString(
                    context.getContentResolver(),
                    Settings.Secure.ANDROID_ID
            );
            if (androidId != null && !androidId.trim().isEmpty() && !"9774d56d682e549c".equals(androidId)) {
                return androidId.trim();
            }
        } catch (Exception ignored) {
        }
        String saved = prefs.getString("device_uid", "");
        if (saved != null && !saved.isEmpty()) return saved;
        String generated = UUID.randomUUID().toString();
        prefs.edit().putString("device_uid", generated).apply();
        return generated;
    }

    public String getDeviceUid() {
        return deviceUid;
    }

    private void attachDeviceHeaders(Request.Builder builder) {
        if (deviceUid != null && !deviceUid.isEmpty()) {
            builder.addHeader("X-Device-UID", deviceUid);
        }
        if (deviceModel != null && !deviceModel.isEmpty()) {
            builder.addHeader("X-Device-Model", deviceModel);
        }
        if (deviceOs != null && !deviceOs.isEmpty()) {
            builder.addHeader("X-Device-OS", deviceOs);
        }
        int explicitId = prefs.getInt("device_id", -1);
        if (explicitId > 0) {
            builder.addHeader("X-Device-ID", String.valueOf(explicitId));
        }
    }

    private static SharedPreferences getSecurePreferences(Context context) {
        try {
            MasterKey masterKey = new MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            return EncryptedSharedPreferences.create(
                    context,
                    "mspy_prefs_encrypted",
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (Exception e) {
            Log.w(TAG, "EncryptedSharedPreferences indisponível, usando SharedPreferences padrão: " + e.getMessage());
            return context.getSharedPreferences("mspy_prefs", Context.MODE_PRIVATE);
        }
    }

    public String getBaseUrl() {
        return prefs.getString("custom_server_url", DEFAULT_BASE_URL);
    }

    public void setBaseUrl(String url) {
        if (url != null && !url.trim().isEmpty()) {
            String formatted = url.trim();
            if (!formatted.endsWith("/api")) {
                formatted = formatted.replaceAll("/+$", "") + "/api";
            }
            prefs.edit().putString("custom_server_url", formatted).apply();
        }
    }

    private String getToken() {
        return prefs.getString("auth_token", "");
    }

    public boolean register(String email, String password) {
        String body = gson.toJson(new RegisterRequest(email, password));
        try (Response response = executePost("/auth/register", body, false)) {
            String respBody = response.body() != null ? response.body().string() : "";
            if (response.isSuccessful() && !respBody.isEmpty()) {
                AuthResponse auth = gson.fromJson(respBody, AuthResponse.class);
                if (auth != null && auth.token != null) {
                    prefs.edit().putString("auth_token", auth.token).apply();
                    return true;
                }
            } else {
                Log.w(TAG, "POST /auth/register falhou: HTTP " + response.code() + " " + respBody);
            }
        } catch (IOException e) {
            Log.e(TAG, "Erro de rede em /auth/register: " + e.getMessage(), e);
        }
        return false;
    }

    public boolean sendData(String endpoint, Object data) {
        if (endpoint == null || data == null) return false;
        String body = gson.toJson(data);
        try (Response response = executePost(endpoint, body, true)) {
            if (response.isSuccessful()) {
                return true;
            }
            String errBody = "";
            if (response.body() != null) {
                try {
                    errBody = response.body().string();
                    if (errBody.length() > 300) {
                        errBody = errBody.substring(0, 300);
                    }
                } catch (IOException ignored) {
                }
            }
            Log.w(TAG, "POST " + endpoint + " falhou: HTTP " + response.code() + (errBody.isEmpty() ? "" : " - " + errBody));
            return false;
        } catch (IOException e) {
            Log.e(TAG, "Erro de rede em POST " + endpoint + ": " + e.getMessage(), e);
            return false;
        }
    }

    public boolean sendMultipartStream(String endpoint, String fieldName, String filename, String mimeType, InputStream inputStream, long timestamp) {
        if (endpoint == null || inputStream == null) return false;
        try {
            MediaType mediaType = MediaType.parse(mimeType != null ? mimeType : "application/octet-stream");
            RequestBody fileBody = createStreamingRequestBody(mediaType, inputStream);

            MultipartBody.Builder builder = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
            .addFormDataPart(fieldName != null ? fieldName : "file", filename != null ? filename : "file.bin", fileBody)
            .addFormDataPart("filename", filename != null ? filename : "file.bin")
            .addFormDataPart("timestamp", String.valueOf(timestamp));

            Request.Builder reqBuilder = new Request.Builder()
                    .url(getBaseUrl() + endpoint)
                    .post(builder.build());

            attachDeviceHeaders(reqBuilder);
            String token = getToken();
            if (!token.isEmpty()) {
                reqBuilder.addHeader("Authorization", "Bearer " + token);
            }

            try (Response response = client.newCall(reqBuilder.build()).execute()) {
                if (response.isSuccessful()) {
                    return true;
                }
                Log.w(TAG, "POST (multipart) " + endpoint + " falhou: HTTP " + response.code());
                return false;
            }
        } catch (Exception e) {
            Log.e(TAG, "Erro de rede em POST multipart " + endpoint + ": " + e.getMessage(), e);
            return false;
        }
    }

    private static RequestBody createStreamingRequestBody(final MediaType contentType, final InputStream inputStream) {
        return new RequestBody() {
            @Override
            public MediaType contentType() {
                return contentType;
            }

            @Override
            public void writeTo(BufferedSink sink) throws IOException {
                try (Source source = Okio.source(inputStream)) {
                    sink.writeAll(source);
                }
            }
        };
    }

    public String getJson(String endpoint) {
        if (endpoint == null) return null;
        try {
            Request.Builder builder = new Request.Builder()
                    .url(getBaseUrl() + endpoint)
                    .get();
            attachDeviceHeaders(builder);
            String token = getToken();
            if (!token.isEmpty()) {
                builder.addHeader("Authorization", "Bearer " + token);
            }
            try (Response response = client.newCall(builder.build()).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    return response.body().string();
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "GET " + endpoint + " falhou: " + e.getMessage());
        }
        return null;
    }

    private Response executePost(String path, String body, boolean authenticated) throws IOException {
        Request.Builder builder = new Request.Builder()
                .url(getBaseUrl() + path)
                .post(RequestBody.create(body, JSON));

        attachDeviceHeaders(builder);
        String token = getToken();
        if (authenticated && !token.isEmpty()) {
            builder.addHeader("Authorization", "Bearer " + token);
        }

        return client.newCall(builder.build()).execute();
    }

    static class RegisterRequest {
        String email, password;

        RegisterRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    static class AuthResponse {
        String token;
    }
}
