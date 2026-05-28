package com.aiforkids.smarthome.ui.main;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.aiforkids.smarthome.R;
import com.aiforkids.smarthome.domain.model.BoundDevice;
import com.aiforkids.smarthome.domain.model.DeviceCapability;
import com.aiforkids.smarthome.domain.model.DeviceIcons;
import com.aiforkids.smarthome.domain.model.DeviceState;
import com.google.android.material.button.MaterialButton;

import java.util.HashMap;
import java.util.Map;

public class DeviceControlDialog extends DialogFragment {

    private MainViewModel.DeviceStateWithDevice deviceStateWithDevice;
    private OnControlListener listener;
    private String currentEntityId;
    private String currentDomain;
    private Map<String, Map<String, Object>> allStates = new HashMap<>();

    public interface OnControlListener {
        void onControl(Map<String, Object> action);
    }

    public static DeviceControlDialog newInstance(MainViewModel.DeviceStateWithDevice state, Map<String, Map<String, Object>> allStates) {
        DeviceControlDialog dialog = new DeviceControlDialog();
        Bundle args = new Bundle();
        args.putString("deviceId", state.getDevice().getId());
        args.putString("deviceName", state.getDevice().getDeviceName());
        args.putString("deviceType", state.getDevice().getDeviceType());
        args.putString("state", state.getState().getState());
        dialog.setArguments(args);
        dialog.deviceStateWithDevice = state;
        dialog.allStates = allStates != null ? allStates : new HashMap<>();
        return dialog;
    }

    public void setOnControlListener(OnControlListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        dialog.getWindow().requestFeature(Window.FEATURE_NO_TITLE);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_device_control, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() == null || deviceStateWithDevice == null) return;

        BoundDevice device = deviceStateWithDevice.getDevice();
        DeviceState state = deviceStateWithDevice.getState();

        // Header
        TextView tvIcon = view.findViewById(R.id.tvIcon);
        TextView tvDeviceName = view.findViewById(R.id.tvDeviceName);
        TextView tvRoom = view.findViewById(R.id.tvRoom);
        TextView tvStatus = view.findViewById(R.id.tvStatus);
        ImageButton btnClose = view.findViewById(R.id.btnClose);

        tvIcon.setText(DeviceIcons.getIcon(device.getDeviceType()));
        tvDeviceName.setText(device.getDeviceName());
        tvRoom.setText(device.getRoom());
        tvStatus.setText("当前状态: " + state.getState());
        btnClose.setOnClickListener(v -> dismiss());

        // 确定当前 domain 和 entity_id (从 state 获取)
        String stateEntityId = state.getEntityId();
        currentEntityId = stateEntityId != null ? stateEntityId : device.getEntityId();
        currentDomain = currentEntityId.contains(".") ? currentEntityId.split("\\.")[0] : currentEntityId;

        // Light control
        LinearLayout layoutLightControl = view.findViewById(R.id.layoutLightControl);
        MaterialButton btnLightOn = view.findViewById(R.id.btnLightOn);
        MaterialButton btnLightOff = view.findViewById(R.id.btnLightOff);
        SeekBar seekBrightness = view.findViewById(R.id.seekBrightness);
        TextView tvBrightnessValue = view.findViewById(R.id.tvBrightnessValue);

        boolean hasLight = hasCapability(device, "light");
        boolean hasClimate = hasCapability(device, "climate");
        layoutLightControl.setVisibility(hasLight ? View.VISIBLE : View.GONE);

        if (hasLight) {
            // 直接使用 state（loadDeviceState 已经加载 light entity 的状态）
            String currentState = state.getState();
            if (currentState == null) currentState = "off";

            if (currentState.equalsIgnoreCase("on")) {
                btnLightOn.setAlpha(1f);
                btnLightOff.setAlpha(0.5f);
            } else {
                btnLightOn.setAlpha(0.5f);
                btnLightOff.setAlpha(1f);
            }

            btnLightOn.setOnClickListener(v -> sendAction("turn_on", null));
            btnLightOff.setOnClickListener(v -> sendAction("turn_off", null));

            // 从 state 获取 brightness
            int brightness = 100;
            Map<String, Object> attrs = state.getAttributes();
            if (attrs != null && attrs.containsKey("brightness")) {
                Object b = attrs.get("brightness");
                if (b instanceof Number) {
                    brightness = ((Number) b).intValue() * 100 / 255;
                }
            }
            seekBrightness.setProgress(brightness);
            tvBrightnessValue.setText(brightness + "%");

            seekBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    tvBrightnessValue.setText(progress + "%");
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    Map<String, Object> params = new HashMap<>();
                    params.put("brightness", seekBar.getProgress() * 255 / 100);
                    sendAction("turn_on", params);
                }
            });
        }

        // Temperature control
        LinearLayout layoutTempControl = view.findViewById(R.id.layoutTempControl);
        SeekBar seekTemp = view.findViewById(R.id.seekTemp);
        TextView tvTempValue = view.findViewById(R.id.tvTempValue);

        layoutTempControl.setVisibility(hasClimate ? View.VISIBLE : View.GONE);

        if (hasClimate) {
            seekTemp.setMax(50);
            seekTemp.setMin(30);

            Map<String, Object> attrs = state.getAttributes();
            int temp = 30;
            if (attrs != null && attrs.containsKey("temperature")) {
                Object t = attrs.get("temperature");
                if (t instanceof Number) {
                    temp = ((Number) t).intValue();
                }
            }
            seekTemp.setProgress(Math.min(50, Math.max(30, temp)));
            tvTempValue.setText(temp + "°C");

            seekTemp.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    tvTempValue.setText(progress + "°C");
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    Map<String, Object> params = new HashMap<>();
                    params.put("temperature", seekBar.getProgress());
                    sendAction("set_temperature", params);
                }
            });
        }

        // Mode control
        LinearLayout layoutModeControl = view.findViewById(R.id.layoutModeControl);
        layoutModeControl.setVisibility(hasClimate ? View.VISIBLE : View.GONE);

        if (hasClimate) {
            setupModeButtons(view, state);
        }
    }

    private void setupModeButtons(View view, DeviceState state) {
        MaterialButton btnStandby = view.findViewById(R.id.btnModeStandby);
        MaterialButton btnVent = view.findViewById(R.id.btnModeVent);
        MaterialButton btnAirflow = view.findViewById(R.id.btnModeAirflow);
        MaterialButton btnDry = view.findViewById(R.id.btnModeDry);
        MaterialButton btnHeat = view.findViewById(R.id.btnModeHeat);
        MaterialButton btnDeodorize = view.findViewById(R.id.btnModeDeodorize);

        String currentMode = "off";
        Map<String, Object> attrs = state.getAttributes();
        if (attrs != null && attrs.containsKey("preset_mode")) {
            currentMode = (String) attrs.get("preset_mode");
        }

        highlightActiveMode(view, currentMode);

        btnStandby.setOnClickListener(v -> setMode("off"));
        btnVent.setOnClickListener(v -> setMode("vent"));
        btnAirflow.setOnClickListener(v -> setMode("airflow"));
        btnDry.setOnClickListener(v -> setMode("dry"));
        btnHeat.setOnClickListener(v -> setMode("heat"));
        btnDeodorize.setOnClickListener(v -> setMode("deodorize"));
    }

    private void highlightActiveMode(View view, String mode) {
        MaterialButton[] buttons = {
            view.findViewById(R.id.btnModeStandby),
            view.findViewById(R.id.btnModeVent),
            view.findViewById(R.id.btnModeAirflow),
            view.findViewById(R.id.btnModeDry),
            view.findViewById(R.id.btnModeHeat),
            view.findViewById(R.id.btnModeDeodorize)
        };
        String[] modes = {"off", "vent", "airflow", "dry", "heat", "deodorize"};

        for (int i = 0; i < buttons.length; i++) {
            if (buttons[i] != null) {
                buttons[i].setAlpha(modes[i].equals(mode) ? 1f : 0.5f);
            }
        }
    }

    private void setMode(String mode) {
        // 转换为 HA 期望的中文 preset_mode 值
        String haPreset = MODE_MAP.get(mode);
        Map<String, Object> params = new HashMap<>();
        params.put("preset_mode", haPreset != null ? haPreset : mode);
        sendAction("set_preset_mode", params);
        highlightActiveMode(requireView(), mode);
    }

    private static final Map<String, String> MODE_MAP = new HashMap<>();
    static {
        MODE_MAP.put("off", "待机");
        MODE_MAP.put("vent", "换气");
        MODE_MAP.put("airflow", "吹风");
        MODE_MAP.put("dry", "干燥");
        MODE_MAP.put("heat", "暖风");
        MODE_MAP.put("deodorize", "除臭");
    }

    private boolean hasCapability(BoundDevice device, String domain) {
        if (device.getCapabilities() == null) return false;
        for (DeviceCapability cap : device.getCapabilities()) {
            if (domain.equals(cap.getDomain())) return true;
        }
        return false;
    }

    private void sendAction(String action, Map<String, Object> params) {
        if (listener != null) {
            Map<String, Object> actionMap = new HashMap<>();
            actionMap.put("action", action);
            actionMap.put("entity_id", currentEntityId);
            // 根据 action 确定正确的 domain
            String domain = currentDomain;
            if ("set_preset_mode".equals(action) || "set_temperature".equals(action)) {
                domain = "climate";  // 模式/温度用 climate
            } else if ("turn_on".equals(action) || "turn_off".equals(action)) {
                domain = "light";   // 开灯关灯用 light
            }
            actionMap.put("domain", domain);
            actionMap.put("params", params != null ? params : new HashMap<>());
            listener.onControl(actionMap);
        }
    }
}