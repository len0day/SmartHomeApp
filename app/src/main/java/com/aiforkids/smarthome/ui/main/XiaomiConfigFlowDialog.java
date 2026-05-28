package com.aiforkids.smarthome.ui.main;

import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.aiforkids.smarthome.R;
import com.aiforkids.smarthome.data.api.XiaomiFlowResponse;
import com.aiforkids.smarthome.data.api.XiaomiStatusResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Xiaomi config flow dialog - fully mirrors web implementation.
 */
public class XiaomiConfigFlowDialog extends Dialog {
    private final MainViewModel viewModel;
    private final XiaomiStatusResponse status;
    private Handler handler;
    private Runnable pollRunnable;
    private String currentFlowId;
    private String currentStepId;

    // UI components
    private TextView tvTitle;
    private TextView tvDescription;
    private TextView tvError;
    private LinearLayout layoutError;
    private ScrollView scrollForm;
    private LinearLayout layoutForm;
    private LinearLayout layoutOAuth;
    private TextView tvOAuthMessage;
    private MaterialButton btnOAuth;
    private ProgressBar progressBar;
    private MaterialButton btnPositive;
    private MaterialButton btnNegative;
    private LinearLayout layoutButtons;

    // Form state
    private Map<String, Object> formData = new HashMap<>();
    private List<Map<String, Object>> schemaFields = new ArrayList<>();
    private List<List<Map<String, Object>>> allOptions = new ArrayList<>();

    // Field Chinese labels
    private static final Map<String, String> FIELD_LABELS = new HashMap<>();
    static {
        FIELD_LABELS.put("eula", "我已阅读并同意米家用户协议");
        FIELD_LABELS.put("cloud_server", "服务器区域");
        FIELD_LABELS.put("integration_language", "集成语言");
        FIELD_LABELS.put("oauth_redirect_url", "OAuth 回调地址");
        FIELD_LABELS.put("network_detect_config", "网络诊断（一般无需开启）");
        FIELD_LABELS.put("home_infos", "选择家庭");
        FIELD_LABELS.put("area_name_rule", "房间命名规则");
        FIELD_LABELS.put("advanced_options", "显示高级选项");
        FIELD_LABELS.put("ctrl_mode", "设备控制模式");
        FIELD_LABELS.put("action_debug", "调试日志");
        FIELD_LABELS.put("hide_non_standard_entities", "隐藏非标准设备");
        FIELD_LABELS.put("display_binary_mode", "二进制传感器显示模式");
        FIELD_LABELS.put("display_devices_changed_notify", "设备变更通知");
        FIELD_LABELS.put("devices_filter", "设备过滤");
    }

    // Step titles and descriptions
    private static final Map<String, String[]> STEP_INFO = new HashMap<>();
    static {
        STEP_INFO.put("eula", new String[]{"用户协议", "绑定米家账号后，可以控制已绑定的米家智能设备。请阅读并同意米家用户协议后继续。"});
        STEP_INFO.put("auth_config", new String[]{"账号配置", "选择你的米家账号所在的服务器区域和集成语言。"});
        STEP_INFO.put("network_detect_config", new String[]{"网络诊断（可选）", "检测 Home Assistant 与米家服务器的网络连通性。如果设备控制正常，可以跳过此步骤。"});
        STEP_INFO.put("oauth", new String[]{"登录米家账号", "点击下方按钮，在浏览器中打开米家登录页面完成授权。"});
        STEP_INFO.put("homes_select", new String[]{"选择家庭与房间", "选择要导入的米家家庭，并设置房间命名规则。"});
        STEP_INFO.put("advanced_options", new String[]{"高级选项", "调整设备同步和控制的高级设置，一般无需修改。"});
    }

    public XiaomiConfigFlowDialog(MainActivity activity, MainViewModel viewModel, XiaomiStatusResponse status) {
        super(activity, android.R.style.Theme_Material_Light_Dialog);
        this.viewModel = viewModel;
        this.status = status;
        this.handler = new Handler(Looper.getMainLooper());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dialog_xiaomi_flow);

        if (getWindow() != null) {
            getWindow().setLayout(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        }

        initViews();
        startConfigFlow();
    }

    private void initViews() {
        tvTitle = findViewById(R.id.tvFlowTitle);
        tvDescription = findViewById(R.id.tvFlowDescription);
        progressBar = findViewById(R.id.progressBar);
        scrollForm = findViewById(R.id.scrollForm);
        layoutForm = findViewById(R.id.layoutForm);
        tvError = findViewById(R.id.tvError);
        layoutError = findViewById(R.id.layoutError);
        layoutOAuth = findViewById(R.id.layoutOAuth);
        tvOAuthMessage = findViewById(R.id.tvOAuthMessage);
        btnOAuth = findViewById(R.id.btnOAuth);
        btnPositive = findViewById(R.id.btnPositive);
        btnNegative = findViewById(R.id.btnNegative);
        layoutButtons = findViewById(R.id.layoutButtons);

        btnPositive.setOnClickListener(v -> submitForm());
        btnNegative.setOnClickListener(v -> {
            stopPolling();
            dismiss();
        });
        btnOAuth.setOnClickListener(v -> openOAuthUrl());
    }

    private void startConfigFlow() {
        showLoading(true);
        viewModel.startXiaomiConfigFlow();
    }

    public void showStep(XiaomiFlowResponse step) {
        showLoading(false);

        if (step == null || !step.isSuccess()) {
            String err = step != null ? step.getError() : null;
            showError(err != null && !err.isEmpty() ? err : "启动配置流程失败");
            return;
        }

        // Get flow_id and step_id
        currentFlowId = step.getFlowId();
        currentStepId = step.getStep();

        // Check for errors
        String errorMsg = step.getError();
        Map<String, String> errors = step.getErrors();
        if (errors != null) {
            for (Map.Entry<String, String> entry : errors.entrySet()) {
                if (entry.getValue() != null && !entry.getValue().isEmpty() && !"null".equals(entry.getValue())) {
                    showError(entry.getValue());
                    return;
                }
            }
        }
        if (errorMsg != null && !errorMsg.isEmpty() && !"null".equals(errorMsg)) {
            showError(errorMsg);
            return;
        }

        // Show error if no success indicator and no flowId
        if ((currentFlowId == null || currentFlowId.isEmpty()) && !step.isSuccess()) {
            String msg = step.getMessage();
            // Check abort type for better error messages
            if ("abort".equals(step.getType())) {
                String desc = step.getDescription();
                if (desc != null && !desc.isEmpty()) {
                    showError(desc);
                } else if (msg != null && !msg.isEmpty()) {
                    showError(msg);
                } else {
                    showError("配置流程被终止");
                }
                return;
            }
            // Use the most specific error message available
            if (errorMsg != null && !errorMsg.isEmpty()) {
                showError(errorMsg);
            } else if (msg != null && !msg.isEmpty()) {
                showError(msg);
            } else {
                showError("配置流程启动失败");
            }
            return;
        }

        // Set title
        String[] info = STEP_INFO.get(currentStepId);
        tvTitle.setText(info != null ? info[0] : "绑定米家账号");

        // Set description
        String desc = "";
        if (info != null) desc = info[1];
        if (step.getDescription() != null && !step.getDescription().isEmpty()) {
            desc = step.getDescription();
        }
        tvDescription.setText(desc);
        tvDescription.setVisibility(desc.isEmpty() ? View.GONE : View.VISIBLE);

        // Hide error
        layoutError.setVisibility(View.GONE);

        // Handle step type
        if ("progress".equals(step.getType())) {
            showOAuthStep(step);
        } else {
            buildFormFields(step);
        }

        updateButtons(step);
    }

    private void buildFormFields(XiaomiFlowResponse step) {
        layoutForm.removeAllViews();
        formData.clear();
        schemaFields.clear();
        allOptions.clear();

        List<Map<String, Object>> schema = step.getDataSchema();
        if (schema == null || schema.isEmpty()) {
            scrollForm.setVisibility(View.VISIBLE);
            layoutButtons.setVisibility(View.VISIBLE);
            return;
        }

        schemaFields.addAll(schema);
        scrollForm.setVisibility(View.VISIBLE);
        layoutButtons.setVisibility(View.VISIBLE);

        // For eula step, add link first
        if ("eula".equals(currentStepId)) {
            TextView link = new TextView(getContext());
            link.setText("查看米家用户协议全文");
            link.setTextColor(0xFF1E88E5);
            link.setTextSize(14);
            link.setPadding(0, 0, 0, 16);
            link.setClickable(true);
            link.setOnClickListener(v -> {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://iot.mi.com/new/doc/eula/zh-CN"));
                    getContext().startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(getContext(), "无法打开链接", Toast.LENGTH_SHORT).show();
                }
            });
            layoutForm.addView(link);
        }

        // Build form fields
        for (Map<String, Object> field : schema) {
            String name = (String) field.get("name");
            if (name == null || "base".equals(name)) continue;

            // For network_detect_config step, hide raw fields
            if ("network_detect_config".equals(currentStepId) &&
                ("network_detect_addr".equals(name) || "check_network_deps".equals(name))) {
                continue;
            }

            String type = field.containsKey("type") ? (String) field.get("type") : "string";
            Object defaultVal = field.get("default");
            boolean required = field.containsKey("required") && (Boolean) field.get("required");

            // Set default value
            if (defaultVal != null) {
                formData.put(name, defaultVal);
            } else if ("boolean".equals(type)) {
                formData.put(name, false);
            } else if ("multi_select".equals(type)) {
                formData.put(name, new ArrayList<>());
            } else {
                formData.put(name, "");
            }

            addFieldView(name, type, required, field);
        }

        // For network_detect_config step, add server info
        if ("network_detect_config".equals(currentStepId)) {
            addNetworkDetectInfo(step);
        }
    }

    private void addFieldView(String name, String type, boolean required, Map<String, Object> field) {
        String label = FIELD_LABELS.containsKey(name) ? FIELD_LABELS.get(name) : name;
        if (required) label += " *";

        if ("boolean".equals(type)) {
            // Toggle button for boolean
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, 12, 0, 12);
            row.setTag(name);

            MaterialButton toggle = new MaterialButton(getContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            Boolean val = (Boolean) formData.get(name);
            updateBooleanToggle(toggle, val != null && val);
            toggle.setOnClickListener(v -> {
                Boolean current = (Boolean) formData.get(name);
                formData.put(name, current == null || !current);
                updateBooleanToggle(toggle, current == null || !current);
            });
            row.addView(toggle);

            TextView labelView = new TextView(getContext());
            labelView.setText(label);
            labelView.setTextSize(14);
            labelView.setPadding(16, 0, 0, 0);
            row.addView(labelView);

            layoutForm.addView(row);
        } else if (("select".equals(type) || ("string".equals(type) && field.containsKey("options"))) && !"oauth_redirect_url".equals(name)) {
            // Spinner/dropdown for select - but oauth_redirect_url always show as text input
            TextView labelView = new TextView(getContext());
            labelView.setText(label);
            labelView.setTextSize(14);
            labelView.setPadding(0, 16, 0, 8);
            layoutForm.addView(labelView);

            Spinner spinner = new Spinner(getContext(), Spinner.MODE_DROPDOWN);
            spinner.setTag(name);

            List<String> displays = new ArrayList<>();
            List<Map<String, Object>> optionsList = new ArrayList<>();
            Object options = field.get("options");
            if (options instanceof List) {
                for (Object opt : (List<?>) options) {
                    if (opt instanceof List) {
                        List<?> optList = (List<?>) opt;
                        String val = String.valueOf(optList.get(0));
                        String disp = optList.size() > 1 ? String.valueOf(optList.get(1)) : val;
                        displays.add(disp);
                        Map<String, Object> optMap = new HashMap<>();
                        optMap.put("value", val);
                        optMap.put("display", disp);
                        optionsList.add(optMap);
                    } else {
                        String val = String.valueOf(opt);
                        displays.add(val);
                        Map<String, Object> optMap = new HashMap<>();
                        optMap.put("value", val);
                        optMap.put("display", val);
                        optionsList.add(optMap);
                    }
                }
            }
            allOptions.add(optionsList);

            // Check if default contains homeassistant.local - show warning
            Object defaultVal = formData.get(name);
            if (defaultVal != null && defaultVal.toString().contains("homeassistant.local")) {
                // Add warning message
                TextView warning = new TextView(getContext());
                warning.setText("⚠️ 检测到 homeassistant.local，部分浏览器可能无法访问，请选择或输入 IP 地址");
                warning.setTextColor(0xFFFF9800);
                warning.setTextSize(12);
                warning.setPadding(0, 4, 0, 8);
                layoutForm.addView(warning);
            }

            ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_dropdown_item, displays);
            spinner.setAdapter(adapter);

            // Set current value
            String current = String.valueOf(formData.get(name));
            int idx = 0;
            for (Map<String, Object> opt : optionsList) {
                if (String.valueOf(opt.get("value")).equals(current)) {
                    spinner.setSelection(idx);
                    break;
                }
                idx++;
            }

            final int optionsIdx = allOptions.size() - 1;
            spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    Map<String, Object> opt = allOptions.get(optionsIdx).get(position);
                    formData.put(name, String.valueOf(opt.get("value")));
                }
                @Override
                public void onNothingSelected(AdapterView<?> parent) {}
            });

            layoutForm.addView(spinner);
        } else if ("oauth_redirect_url".equals(name)) {
            // oauth_redirect_url always show as editable text input
            TextView labelView = new TextView(getContext());
            labelView.setText(label);
            labelView.setTextSize(14);
            labelView.setPadding(0, 16, 0, 8);
            layoutForm.addView(labelView);

            TextInputEditText editText = new TextInputEditText(getContext());
            Object defaultVal = formData.get(name);
            if (defaultVal != null) {
                editText.setText(String.valueOf(defaultVal));
            }
            editText.setTag(name);
            layoutForm.addView(editText);

            // Add helper text
            TextView helper = new TextView(getContext());
            helper.setText("提示：如果浏览器无法访问 homeassistant.local，请改成 HA 的 IP 地址，如 http://192.168.1.100:8123");
            helper.setTextColor(0xFFFF9800);
            helper.setTextSize(12);
            helper.setPadding(0, 4, 0, 8);
            layoutForm.addView(helper);
        } else {
            // Text input for other fields
            TextView labelView = new TextView(getContext());
            labelView.setText(label);
            labelView.setTextSize(14);
            labelView.setPadding(0, 16, 0, 8);
            layoutForm.addView(labelView);

            TextInputEditText editText = new TextInputEditText(getContext());
            Object defaultVal2 = formData.get(name);
            if (defaultVal2 != null) {
                editText.setText(String.valueOf(defaultVal2));
            }
            editText.setTag(name);
            layoutForm.addView(editText);
        }
    }

    private void updateBooleanToggle(MaterialButton btn, boolean checked) {
        if (checked) {
            btn.setBackgroundColor(0xFFFF5722);
        } else {
            btn.setBackgroundColor(0xFFFFFFFF);
        }
    }

    private void addNetworkDetectInfo(XiaomiFlowResponse step) {
        LinearLayout infoBox = new LinearLayout(getContext());
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setPadding(0, 16, 0, 0);

        Map<String, Object> placeholders = step.getDescriptionPlaceholders();
        if (placeholders != null) {
            Object brokerHost = placeholders.get("broker_host");
            Object httpHost = placeholders.get("http_host");

            if (brokerHost != null) {
                LinearLayout row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, 4, 0, 4);
                TextView label = new TextView(getContext());
                label.setText("MQTT 服务器: ");
                label.setTextSize(14);
                TextView value = new TextView(getContext());
                value.setText(String.valueOf(brokerHost));
                value.setTextSize(14);
                value.setTextColor(0xFF666666);
                row.addView(label);
                row.addView(value);
                infoBox.addView(row);
            }

            if (httpHost != null) {
                LinearLayout row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, 4, 0, 4);
                TextView label = new TextView(getContext());
                label.setText("API 服务器: ");
                label.setTextSize(14);
                TextView value = new TextView(getContext());
                value.setText(String.valueOf(httpHost));
                value.setTextSize(14);
                value.setTextColor(0xFF666666);
                row.addView(label);
                row.addView(value);
                infoBox.addView(row);
            }
        }

        layoutForm.addView(infoBox);
    }

    private void showOAuthStep(XiaomiFlowResponse step) {
        scrollForm.setVisibility(View.GONE);
        layoutOAuth.setVisibility(View.VISIBLE);
        layoutButtons.setVisibility(View.VISIBLE);

        String oauthUrl = extractOAuthUrl(step);
        if (oauthUrl != null && !oauthUrl.isEmpty()) {
            tvOAuthMessage.setText("点击下方按钮登录米家账号完成授权");
            btnOAuth.setEnabled(true);
            btnOAuth.setTag(oauthUrl);
        } else {
            tvOAuthMessage.setText("等待授权中...");
            btnOAuth.setEnabled(false);
        }
    }

    private String extractOAuthUrl(XiaomiFlowResponse step) {
        if (step == null || step.getDescriptionPlaceholders() == null) return null;
        Object linkLeft = step.getDescriptionPlaceholders().get("link_left");
        if (linkLeft == null) return null;

        String text = linkLeft.toString();
        int idx = text.indexOf("href=\"");
        if (idx < 0) return null;

        int start = idx + 6;
        int end = text.indexOf("\"", start);
        return end > start ? text.substring(start, end) : null;
    }

    private void openOAuthUrl() {
        Object tag = btnOAuth.getTag();
        if (tag == null || !(tag instanceof String)) return;

        String url = (String) tag;
        if (url.isEmpty()) return;

        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            getContext().startActivity(intent);
            startPolling();
        } catch (Exception e) {
            Toast.makeText(getContext(), "无法打开浏览器", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateButtons(XiaomiFlowResponse step) {
        if ("eula".equals(currentStepId)) {
            btnPositive.setText("同意并继续");
        } else if (step.isLastStep()) {
            btnPositive.setText("完成绑定");
        } else {
            btnPositive.setText("下一步");
        }
    }

    private void submitForm() {
        // Collect text input values
        for (int i = 0; i < layoutForm.getChildCount(); i++) {
            View child = layoutForm.getChildAt(i);
            if (child instanceof TextInputEditText) {
                TextInputEditText edit = (TextInputEditText) child;
                String name = (String) edit.getTag();
                if (name != null) {
                    String val = edit.getText() != null ? edit.getText().toString() : "";
                    formData.put(name, val);
                }
            } else if (child instanceof LinearLayout) {
                // Check for boolean toggle in LinearLayout
                LinearLayout row = (LinearLayout) child;
                View firstChild = row.getChildAt(0);
                if (firstChild instanceof MaterialButton) {
                    String name = (String) row.getTag();
                    if (name != null) {
                        // Boolean value already stored from toggle click
                    }
                }
            }
            // Spinner values already stored from OnItemSelectedListener
        }

        // Build user_input - only include schema fields
        Map<String, Object> userInput = new HashMap<>();
        for (Map<String, Object> field : schemaFields) {
            String fieldName = (String) field.get("name");
            if (fieldName != null && !"base".equals(fieldName) && formData.containsKey(fieldName)) {
                userInput.put(fieldName, formData.get(fieldName));
            }
        }

        // Wrap in user_input key
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("user_input", userInput);

        showLoading(true);
        viewModel.submitXiaomiConfigFlow(requestBody);
    }

    private void startPolling() {
        stopPolling();
        if (currentFlowId == null) return;

        pollRunnable = new Runnable() {
            @Override
            public void run() {
                viewModel.getXiaomiConfigFlow(currentFlowId);
                handler.postDelayed(this, 3000);
            }
        };
        handler.postDelayed(pollRunnable, 3000);
    }

    private void stopPolling() {
        if (pollRunnable != null) {
            handler.removeCallbacks(pollRunnable);
            pollRunnable = null;
        }
    }

    private void showLoading(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        scrollForm.setVisibility(show ? View.GONE : View.VISIBLE);
        layoutOAuth.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);
        layoutButtons.setVisibility(show ? View.GONE : View.VISIBLE);
    }

    private void showError(String error) {
        showLoading(false);
        layoutError.setVisibility(View.VISIBLE);
        tvError.setText(error != null ? error : "发生错误");
    }

    @Override
    public void dismiss() {
        stopPolling();
        super.dismiss();
    }
}