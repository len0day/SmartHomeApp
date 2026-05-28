package com.aiforkids.smarthome.data.api;

import com.aiforkids.smarthome.domain.model.HAConfig;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.util.concurrent.TimeUnit;

/**
 * API client for backend communication.
 * Uses BackendConfig for base URL and auth token.
 */
public class ApiClient {
    private Retrofit retrofit;
    private HAService haService;
    private BackendConfig backendConfig;

    public void configure(BackendConfig config) {
        this.backendConfig = config;

        String baseUrl = config.getBackendUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("请先配置后端地址");
        }

        baseUrl = baseUrl.trim();
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            baseUrl = "http://" + baseUrl;
        }
        if (!baseUrl.endsWith("/")) baseUrl += "/";

        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
        loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BODY);

        Interceptor authInterceptor = chain -> {
            Request original = chain.request();
            Request.Builder builder = original.newBuilder()
                    .header("Content-Type", "application/json");

            String authToken = config.getAuthToken();
            if (authToken != null && !authToken.isBlank()) {
                builder.header("Authorization", "Bearer " + authToken);
            }

            return chain.proceed(builder.build());
        };

        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(authInterceptor)
                .addInterceptor(loggingInterceptor)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();

        retrofit = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        haService = retrofit.create(HAService.class);
    }

    public HAService getService() {
        if (haService == null) {
            throw new IllegalStateException("请先配置 API 客户端");
        }
        return haService;
    }

    public BackendConfig getBackendConfig() {
        return backendConfig;
    }

    public boolean isConfigured() {
        return backendConfig != null && backendConfig.isConfigured();
    }
}