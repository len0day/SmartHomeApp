package com.aiforkids.smarthome.ui.main;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.aiforkids.smarthome.R;
import com.aiforkids.smarthome.SmartHomeApplication;
import com.aiforkids.smarthome.data.repository.SmartHomeRepository;
import com.aiforkids.smarthome.databinding.ActivityHaApiTesterBinding;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

public class HAApiTesterActivity extends AppCompatActivity {

    private ActivityHaApiTesterBinding binding;
    private String haUrl;
    private String haToken;
    private String currentMethod = "GET";
    private OkHttpClient httpClient;
    private OkHttpClient wsClient;
    private String lastResponse = "";

    // REST API 列表
    private static final String[] REST_API_LIST = {
            "/api/states",
            "/api/states/{entity_id}",
            "/api/services",
            "/api/services/{domain}",
            "/api/config/config_entries/entry",
            "POST /api/services/{domain}/{service}"
    };

    private static final String[] REST_API_HELP = {
            "获取所有实体的当前状态",
            "获取单个实体的状态（替换 {entity_id}）",
            "获取所有可用的服务",
            "获取特定 domain 的服务（替换 {domain}）",
            "获取集成配置列表",
            "调用服务（需在 Body 中提供 entity_id 等参数）"
    };

    // WebSocket API 列表
    private static final String[] WS_API_LIST = {
            "config/device_registry/list",
            "config/entity_registry/list",
            "config/area_registry/list",
            "subscribe_events"
    };

    private static final String[] WS_API_HELP = {
            "设备注册表（按物理设备分组）",
            "实体注册表（含 entity_id → device_id 映射）",
            "区域注册表",
            "订阅状态变化事件"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHaApiTesterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        SmartHomeRepository repository = ((SmartHomeApplication) getApplication())
                .getAppComponent().getRepository();

        if (repository.getHAConfig() != null) {
            haUrl = repository.getHAConfig().getUrl();
            haToken = repository.getHAConfig().getToken();
            binding.tvHaUrl.setText(haUrl);
        }

        httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();

        wsClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .build();

        setupToolbar();
        setupDropdown();
        setupChips();
        setupButtons();
    }

    private void setupToolbar() {
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_help) {
                showHelpDialog();
                return true;
            }
            return false;
        });
    }

    private void setupDropdown() {
        // 合并所有 API 到一个列表
        String[] allApis = new String[REST_API_LIST.length + WS_API_LIST.length];
        System.arraycopy(REST_API_LIST, 0, allApis, 0, REST_API_LIST.length);
        System.arraycopy(WS_API_LIST, 0, allApis, REST_API_LIST.length, WS_API_LIST.length);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, allApis);
        binding.dropdownApi.setAdapter(adapter);

        binding.dropdownApi.setOnItemClickListener((parent, view, position, id) -> {
            String endpoint;
            if (position < REST_API_LIST.length) {
                // REST API
                String api = REST_API_LIST[position];
                endpoint = api.startsWith("POST") ? api.substring(5).trim() : api;
                if (api.startsWith("POST")) {
                    currentMethod = "POST";
                    binding.btnMethod.setText("POST");
                    binding.layoutBody.setVisibility(View.VISIBLE);
                } else {
                    currentMethod = "GET";
                    binding.btnMethod.setText("GET");
                    binding.layoutBody.setVisibility(View.GONE);
                }
                binding.etBody.setText("");
            } else {
                // WebSocket API
                String wsType = WS_API_LIST[position - REST_API_LIST.length];
                endpoint = wsType;
                currentMethod = "WS";
                binding.btnMethod.setText("WS");
                binding.layoutBody.setVisibility(View.VISIBLE);
                binding.etBody.setText("{\"type\": \"" + wsType + "\"}");
            }
            binding.etCustomEndpoint.setText(endpoint);
        });
    }

    private void setupChips() {
        binding.chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;

            int checkedId = checkedIds.get(0);

            if (checkedId == R.id.chipStates) {
                selectApiAndSend(0, null);
            } else if (checkedId == R.id.chipServices) {
                selectApiAndSend(2, null);
            } else if (checkedId == R.id.chipDeviceReg) {
                selectApiAndSend(REST_API_LIST.length, null);
            } else if (checkedId == R.id.chipEntityReg) {
                selectApiAndSend(REST_API_LIST.length + 1, null);
            } else if (checkedId == R.id.chipAreas) {
                selectApiAndSend(REST_API_LIST.length + 2, null);
            }
        });
    }

    private void selectApiAndSend(int position, String customEndpoint) {
        String endpoint;
        if (customEndpoint != null && !customEndpoint.isEmpty()) {
            endpoint = customEndpoint;
        } else if (position < REST_API_LIST.length) {
            String api = REST_API_LIST[position];
            endpoint = api.startsWith("POST") ? api.substring(5).trim() : api;
        } else {
            endpoint = WS_API_LIST[position - REST_API_LIST.length];
        }

        if (position < REST_API_LIST.length) {
            // REST API
            String api = REST_API_LIST[position];
            if (api.startsWith("POST")) {
                currentMethod = "POST";
                binding.btnMethod.setText("POST");
                binding.layoutBody.setVisibility(View.VISIBLE);
            } else {
                currentMethod = "GET";
                binding.btnMethod.setText("GET");
                binding.layoutBody.setVisibility(View.GONE);
            }
            binding.dropdownApi.setText(endpoint, false);
            binding.etCustomEndpoint.setText(endpoint);
            binding.etBody.setText("");
        } else {
            // WebSocket
            currentMethod = "WS";
            binding.btnMethod.setText("WS");
            binding.layoutBody.setVisibility(View.VISIBLE);
            binding.dropdownApi.setText(endpoint, false);
            binding.etCustomEndpoint.setText(endpoint);
            binding.etBody.setText("{\"type\": \"" + endpoint + "\"}");
        }

        sendRequest();
    }

    private void setupButtons() {
        binding.btnMethod.setOnClickListener(v -> {
            if ("GET".equals(currentMethod)) {
                currentMethod = "POST";
                binding.btnMethod.setText("POST");
                binding.layoutBody.setVisibility(View.VISIBLE);
            } else if ("POST".equals(currentMethod)) {
                currentMethod = "GET";
                binding.btnMethod.setText("GET");
                binding.layoutBody.setVisibility(View.GONE);
                binding.etBody.setText("");
            } else {
                currentMethod = "POST";
                binding.btnMethod.setText("POST");
                binding.layoutBody.setVisibility(View.VISIBLE);
            }
        });

        binding.btnSend.setOnClickListener(v -> {
            String customEndpoint = binding.etCustomEndpoint.getText() != null ?
                    binding.etCustomEndpoint.getText().toString().trim() : "";

            if (!customEndpoint.isEmpty()) {
                // 使用自定义 endpoint
                binding.dropdownApi.setText(customEndpoint, false);
                if ("GET".equals(currentMethod)) {
                    binding.etBody.setText("");
                    binding.layoutBody.setVisibility(View.GONE);
                }
                sendRequest();
            } else {
                sendRequest();
            }
        });

        binding.btnCopyResponse.setOnClickListener(v -> {
            if (!lastResponse.isEmpty()) {
                copyToClipboard("Response", lastResponse);
            }
        });

        // PDF 按钮
        binding.btnPdfHA.setOnClickListener(v -> openPdf("ha-capability-discovery.pdf"));
        binding.btnPdfAgent.setOnClickListener(v -> openPdf("ai-agent-architecture.pdf"));
    }

    private void openPdf(String filename) {
        try {
            File file = new File(getCacheDir(), filename);
            if (!file.exists()) {
                // 从 assets 复制
                InputStream is = getAssets().open(filename);
                int size = is.available();
                byte[] buffer = new byte[size];
                is.read(buffer);
                is.close();
                FileOutputStream os = new FileOutputStream(file);
                os.write(buffer);
                os.close();
            }

            Uri uri = FileProvider.getUriForFile(this,
                    getPackageName() + ".fileprovider", file);

            // 分享给其他应用（支持多种应用打开）
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("application/pdf");
            shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            Intent chooser = Intent.createChooser(shareIntent, "选择应用打开 PDF");
            if (shareIntent.resolveActivity(getPackageManager()) != null) {
                startActivity(chooser);
            } else {
                Toast.makeText(this, "没有可以打开 PDF 的应用", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "打开失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void sendRequest() {
        String endpoint = binding.dropdownApi.getText() != null ?
                binding.dropdownApi.getText().toString().trim() : "";

        if (endpoint.isEmpty()) {
            Toast.makeText(this, "请选择或输入 API", Toast.LENGTH_SHORT).show();
            return;
        }

        String customEndpoint = binding.etCustomEndpoint.getText() != null ?
                binding.etCustomEndpoint.getText().toString().trim() : "";
        if (!customEndpoint.isEmpty()) {
            endpoint = customEndpoint;
        }

        // 检查是否是 WebSocket API
        for (String wsApi : WS_API_LIST) {
            if (endpoint.equals(wsApi)) {
                sendWebSocket(endpoint);
                return;
            }
        }

        // REST API
        String body = binding.etBody.getText() != null ?
                binding.etBody.getText().toString().trim() : "";

        String normalizedHaUrl = normalizeUrl(haUrl);
        if (normalizedHaUrl == null || normalizedHaUrl.equals("http://")) {
            showError("请先配置 HA 地址");
            return;
        }

        showLoading(true);
        binding.etResponse.setText("");

        final String finalEndpoint = endpoint;
        final String normalizedUrl = normalizedHaUrl;
        final String requestBody = body;
        final String method = currentMethod;

        new Thread(() -> {
            try {
                String url = finalEndpoint.startsWith("/") ?
                        normalizedUrl + finalEndpoint : normalizedUrl + "/" + finalEndpoint;

                Request.Builder requestBuilder = new Request.Builder()
                        .url(url)
                        .addHeader("Authorization", "Bearer " + haToken)
                        .addHeader("Content-Type", "application/json");

                Request request;
                if ("POST".equals(method)) {
                    MediaType mediaType = MediaType.parse("application/json; charset=utf-8");
                    RequestBody reqBody = RequestBody.create(
                            requestBody.isEmpty() ? "{}" : requestBody, mediaType);
                    request = requestBuilder.post(reqBody).build();
                } else {
                    request = requestBuilder.get().build();
                }

                try (Response response = httpClient.newCall(request).execute()) {
                    String responseBody = response.body() != null ?
                            response.body().string() : "";
                    int statusCode = response.code();
                    lastResponse = responseBody;

                    runOnUiThread(() -> {
                        binding.tvStatusCode.setText(String.valueOf(statusCode));
                        binding.tvStatusCode.setTextColor(getStatusColor(statusCode));
                        binding.etResponse.setText(formatJson(responseBody));
                        showLoading(false);
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> showError("Error: " + e.getMessage()));
            }
        }).start();
    }

    private void sendWebSocket(String apiType) {
        String normalizedHaUrl = normalizeUrl(haUrl);
        if (normalizedHaUrl == null || normalizedHaUrl.equals("http://")) {
            showError("请先配置 HA 地址");
            return;
        }

        showLoading(true);
        binding.etResponse.setText("正在连接 WebSocket...\n");
        binding.tvStatusCode.setText("WS");
        binding.tvStatusCode.setTextColor(getColor(R.color.info));

        String wsUrl = normalizedHaUrl.replace("http://", "ws://").replace("https://", "wss://")
                + "/api/websocket";

        Request request = new Request.Builder().url(wsUrl).build();

        final int[] messageId = {1};
        final boolean[] authenticated = {false};

        wsClient.newWebSocket(request, new WebSocketListener() {
            private final StringBuilder responseBuilder = new StringBuilder();

            @Override
            public void onOpen(WebSocket webSocket, Response response) {
                runOnUiThread(() -> {
                    binding.etResponse.setText("连接成功，正在认证...\n");
                });
                // 发送认证消息
                String authMsg = String.format("{\"type\": \"auth\", \"access_token\": \"%s\"}", haToken);
                webSocket.send(authMsg);
            }

            @Override
            public void onMessage(WebSocket webSocket, String text) {
                runOnUiThread(() -> {
                    try {
                        JSONObject json = new JSONObject(text);
                        String type = json.optString("type", "");

                        if ("auth_ok".equals(type)) {
                            authenticated[0] = true;
                            responseBuilder.append("✓ 认证成功\n\n");
                            // 构建带 id 的请求
                            String msg = String.format("{\"id\": %d, \"type\": \"%s\"}",
                                    messageId[0]++, apiType);
                            binding.etResponse.setText(responseBuilder.toString() + "发送请求: " + msg + "\n\n");
                            webSocket.send(msg);
                        } else if ("auth_required".equals(type)) {
                            responseBuilder.append("需要认证...\n");
                            binding.etResponse.setText(responseBuilder.toString());
                        } else if ("auth_invalid".equals(type)) {
                            responseBuilder.append("✗ 认证失败! Token 无效\n");
                            binding.etResponse.setText(responseBuilder.toString());
                            showLoading(false);
                        } else if ("result".equals(type)) {
                            // 检查 id 是否匹配
                            int respId = json.optInt("id", 0);
                            if (respId > 0 && respId < messageId[0]) {
                                responseBuilder.append("✓ 请求 #").append(respId).append(" 成功\n\n");
                            } else {
                                responseBuilder.append("✓ 请求成功\n\n");
                            }
                            lastResponse = text;
                            responseBuilder.append(formatJson(text));
                            binding.etResponse.setText(responseBuilder.toString());
                            showLoading(false);
                        } else if ("event".equals(type)) {
                            lastResponse = text;
                            responseBuilder.append("📢 事件\n\n");
                            responseBuilder.append(formatJson(text));
                            binding.etResponse.setText(responseBuilder.toString());
                        } else if ("invalid_format".equals(type)) {
                            responseBuilder.append("✗ 无效格式: ").append(json.optString("message", "")).append("\n");
                            binding.etResponse.setText(responseBuilder.toString());
                            showLoading(false);
                        } else {
                            lastResponse = text;
                            responseBuilder.append("[").append(type).append("]\n");
                            responseBuilder.append(formatJson(text));
                            binding.etResponse.setText(responseBuilder.toString());
                        }
                    } catch (Exception e) {
                        lastResponse = text;
                        responseBuilder.append(text);
                        binding.etResponse.setText(responseBuilder.toString());
                    }
                });
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                runOnUiThread(() -> {
                    binding.tvStatusCode.setText("Error");
                    binding.tvStatusCode.setTextColor(getColor(R.color.error));
                    binding.etResponse.setText("连接失败: " + t.getMessage());
                    showLoading(false);
                });
            }

            @Override
            public void onClosed(WebSocket webSocket, int code, String reason) {
                runOnUiThread(() -> {
                    responseBuilder.append("\n连接已关闭 (code: ").append(code).append(")");
                    binding.etResponse.setText(responseBuilder.toString());
                    showLoading(false);
                });
            }
        });
    }

    private void showHelpDialog() {
        StringBuilder sb = new StringBuilder();
        sb.append("【REST API】\n\n");

        for (int i = 0; i < REST_API_LIST.length; i++) {
            sb.append(REST_API_LIST[i]).append("\n");
            sb.append("  → ").append(REST_API_HELP[i]).append("\n\n");
        }

        sb.append("\n【WebSocket API】\n\n");
        for (int i = 0; i < WS_API_LIST.length; i++) {
            sb.append(WS_API_LIST[i]).append("\n");
            sb.append("  → ").append(WS_API_HELP[i]).append("\n\n");
        }

        new AlertDialog.Builder(this)
                .setTitle("可用 API")
                .setMessage(sb.toString())
                .setPositiveButton("复制", (d, w) -> copyToClipboard("API List", sb.toString()))
                .setNegativeButton("关闭", null)
                .show();
    }

    private void showError(String msg) {
        binding.tvStatusCode.setText("Error");
        binding.tvStatusCode.setTextColor(getColor(R.color.error));
        binding.etResponse.setText(msg);
        showLoading(false);
    }

    private String formatJson(String json) {
        if (json == null || json.isEmpty()) return "";
        try {
            Object parsed = new JsonParser().parse(json);
            return new GsonBuilder().setPrettyPrinting().create().toJson(parsed);
        } catch (JsonSyntaxException e) {
            return json;
        }
    }

    private String normalizeUrl(String url) {
        if (url == null) return null;
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return "http://" + url;
        }
        return url;
    }

    private int getStatusColor(int statusCode) {
        if (statusCode >= 200 && statusCode < 300) return getColor(R.color.success);
        if (statusCode >= 400 && statusCode < 500) return getColor(R.color.warning);
        if (statusCode >= 500) return getColor(R.color.error);
        return getColor(R.color.text_secondary);
    }

    private void copyToClipboard(String label, String text) {
        ClipboardManager clipboard = (ClipboardManager)
                getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText(label, text);
        clipboard.setPrimaryClip(clip);
        Toast.makeText(this, "已复制 " + label, Toast.LENGTH_SHORT).show();
    }

    private void showLoading(boolean show) {
        binding.loadingView.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.btnSend.setEnabled(!show);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        httpClient.dispatcher().cancelAll();
    }
}