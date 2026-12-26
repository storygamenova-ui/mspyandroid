package com.mspy.collector.api;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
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

    public ApiClient(Context context) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        this.prefs = getSecurePreferences(context);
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

    private Response executePost(String path, String body, boolean authenticated) throws IOException {
        Request.Builder builder = new Request.Builder()
                .url(getBaseUrl() + path)
                .post(RequestBody.create(body, JSON));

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
