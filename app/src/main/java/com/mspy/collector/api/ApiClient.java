package com.mspy.collector.api;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.gson.Gson;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ApiClient {
    private static final String DEFAULT_BASE_URL = "http://192.168.0.162:3001/api";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    
    private final OkHttpClient client;
    private final Gson gson;
    private final SharedPreferences prefs;
    
    public ApiClient(Context context) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        this.prefs = context.getSharedPreferences("mspy_prefs", Context.MODE_PRIVATE);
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
        try {
            String body = gson.toJson(new RegisterRequest(email, password));
            Response response = post("/auth/register", body, false);
            if (response.isSuccessful() && response.body() != null) {
                AuthResponse auth = gson.fromJson(response.body().string(), AuthResponse.class);
                prefs.edit().putString("auth_token", auth.token).apply();
                return true;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return false;
    }
    
    public boolean sendData(String endpoint, Object data) {
        try {
            String body = gson.toJson(data);
            Response response = post(endpoint, body, true);
            return response.isSuccessful();
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    private Response post(String path, String body, boolean authenticated) throws IOException {
        Request.Builder builder = new Request.Builder()
                .url(getBaseUrl() + path)
                .post(RequestBody.create(body, JSON));
        
        if (authenticated) {
            builder.addHeader("Authorization", "Bearer " + getToken());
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
