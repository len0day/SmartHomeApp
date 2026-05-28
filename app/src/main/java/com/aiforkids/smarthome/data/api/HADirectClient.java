package com.aiforkids.smarthome.data.api;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.aiforkids.smarthome.domain.model.HAConfig;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Direct HA API client - connects to Home Assistant without backend.
 */
public class HADirectClient {
    private HADirectService service;
    private HAConfig config;

    public void configure(HAConfig config) {
        this.config = config;

        String baseUrl = config.getUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("请先配置 HA 地址");
        }

        baseUrl = baseUrl.trim();
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            baseUrl = "http://" + baseUrl;
        }
        if (!baseUrl.endsWith("/")) baseUrl += "/";

        Interceptor authInterceptor = chain -> {
            Request original = chain.request();
            Request.Builder builder = original.newBuilder()
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + config.getToken());
            return chain.proceed(builder.build());
        };

        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(authInterceptor)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        service = retrofit.create(HADirectService.class);
    }

    public HADirectService getService() {
        if (service == null) {
            throw new IllegalStateException("请先配置 HA 客户端");
        }
        return service;
    }

    public HAConfig getConfig() {
        return config;
    }

    public boolean isConfigured() {
        return config != null &&
               config.getUrl() != null && !config.getUrl().isBlank() &&
               config.getToken() != null && !config.getToken().isBlank();
    }

    // ===== WebSocket for registry access =====
    private static final String TAG = "HAWebSocket";
    private WebSocket ws;
    private final Gson gson = new Gson();
    private int msgId = 1;

    public List<Map<String, Object>> wsCall(String type, Map<String, Object> params) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        List<Map<String, Object>> result = new ArrayList<>();
        Exception[] error = new Exception[1];

        String wsUrl = config.getUrl().trim();
        if (!wsUrl.startsWith("http://") && !wsUrl.startsWith("https://")) {
            wsUrl = "http://" + wsUrl;
        }
        wsUrl = wsUrl.replace("http://", "ws://").replace("https://", "wss://");
        if (wsUrl.endsWith("/")) wsUrl = wsUrl.substring(0, wsUrl.length() - 1);
        wsUrl += "/api/websocket";

        OkHttpClient wsClient = new OkHttpClient.Builder().build();
        Request request = new Request.Builder().url(wsUrl).build();

        ws = wsClient.newWebSocket(request, new WebSocketListener() {
            int state = 0; // 0=connecting, 1=auth, 2=sent, 3=got_result

            @Override
            public void onOpen(WebSocket webSocket, Response response) {
                Log.d(TAG, "WS opened");
            }

            @Override
            public void onMessage(WebSocket webSocket, String text) {
                Log.d(TAG, "WS msg: " + text.substring(0, Math.min(text.length(), 200)));
                try {
                    JsonElement elem = JsonParser.parseString(text);
                    JsonObject obj = elem.getAsJsonObject();

                    if (state == 0) {
                        // auth_required -> send auth
                        JsonObject authMsg = new JsonObject();
                        authMsg.addProperty("type", "auth");
                        authMsg.addProperty("access_token", config.getToken());
                        webSocket.send(gson.toJson(authMsg));
                        state = 1;
                    } else if (state == 1) {
                        if (text.contains("auth_ok")) {
                            // Send the actual request
                            JsonObject req = new JsonObject();
                            req.addProperty("type", type);
                            req.addProperty("id", msgId++);
                            if (params != null) {
                                for (Map.Entry<String, Object> e : params.entrySet()) {
                                    if (e.getValue() instanceof String) {
                                        req.addProperty(e.getKey(), (String) e.getValue());
                                    } else if (e.getValue() instanceof Boolean) {
                                        req.addProperty(e.getKey(), (Boolean) e.getValue());
                                    } else if (e.getValue() instanceof Number) {
                                        req.addProperty(e.getKey(), (Number) e.getValue());
                                    }
                                }
                            }
                            webSocket.send(gson.toJson(req));
                            state = 2;
                        } else {
                            error[0] = new Exception("WS auth failed: " + text);
                            latch.countDown();
                            webSocket.close(1000, null);
                        }
                    } else if (state == 2) {
                        state = 3;
                        if (obj.has("success") && obj.get("success").getAsBoolean()) {
                            JsonElement resultElem = obj.get("result");
                            if (resultElem != null && resultElem.isJsonArray()) {
                                for (JsonElement item : resultElem.getAsJsonArray()) {
                                    result.add(gson.fromJson(item, Map.class));
                                }
                            }
                        } else {
                            String err = obj.has("error") ? obj.get("error").toString() : text;
                            error[0] = new Exception("WS call failed: " + err);
                        }
                        latch.countDown();
                        webSocket.close(1000, null);
                    }
                } catch (Exception e) {
                    error[0] = e;
                    latch.countDown();
                    webSocket.close(1000, null);
                }
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                Log.e(TAG, "WS error: " + t.getMessage());
                if (error[0] == null) error[0] = new Exception(t.getMessage());
                latch.countDown();
            }
        });

        if (!latch.await(30, TimeUnit.SECONDS)) {
            ws.close(1000, "timeout");
            throw new Exception("WebSocket 超时");
        }
        if (error[0] != null) throw error[0];
        return result;
    }

    public List<Map<String, Object>> getEntities() throws Exception {
        return wsCall("config/entity_registry/list", null);
    }

    public List<Map<String, Object>> getDevices() throws Exception {
        return wsCall("config/device_registry/list", null);
    }

    public List<Map<String, Object>> getAreas() throws Exception {
        return wsCall("config/area_registry/list", null);
    }
}