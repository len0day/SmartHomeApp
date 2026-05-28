package com.aiforkids.smarthome.ui.main;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.aiforkids.smarthome.data.api.BindRequest;
import com.aiforkids.smarthome.data.api.ControlRequest;
import com.aiforkids.smarthome.data.api.HAStatusResponse;
import com.aiforkids.smarthome.data.api.UpdateDeviceRequest;
import com.aiforkids.smarthome.data.api.XiaomiFlowResponse;
import com.aiforkids.smarthome.data.api.XiaomiInstallResponse;
import com.aiforkids.smarthome.data.api.XiaomiStatusResponse;
import com.aiforkids.smarthome.data.repository.SmartHomeRepository;
import com.aiforkids.smarthome.domain.model.BoundDevice;
import com.aiforkids.smarthome.domain.model.DeviceCapability;
import com.aiforkids.smarthome.domain.model.DeviceState;
import com.aiforkids.smarthome.domain.model.DiscoveredDevice;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainViewModel extends ViewModel {

    private final SmartHomeRepository repository;
    private final MutableLiveData<Boolean> isConfigured = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<List<BoundDevice>> devices = new MutableLiveData<>();
    private final MutableLiveData<List<DiscoveredDevice>> discoveredDevices = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<DeviceStateWithDevice> deviceState = new MutableLiveData<>();
    private final MutableLiveData<Map<String, Map<String, Object>>> allDeviceStates = new MutableLiveData<>();
    private final MutableLiveData<XiaomiStatusResponse> xiaomiStatus = new MutableLiveData<>();
    private final MutableLiveData<XiaomiFlowResponse> xiaomiFlow = new MutableLiveData<>();
    private final MutableLiveData<HAStatusResponse> haStatus = new MutableLiveData<>();

    public MainViewModel(SmartHomeRepository repository) {
        this.repository = repository;
        checkConfig();
    }

    private void checkConfig() {
        isConfigured.setValue(repository.isConfigured());
    }

    public LiveData<Boolean> getIsConfigured() { return isConfigured; }
    public LiveData<Boolean> getIsLoading() { return isLoading; }
    public LiveData<List<BoundDevice>> getDevices() { return devices; }
    public LiveData<List<DiscoveredDevice>> getDiscoveredDevices() { return discoveredDevices; }
    public LiveData<String> getError() { return error; }
    public LiveData<DeviceStateWithDevice> getDeviceState() { return deviceState; }
    public LiveData<Map<String, Map<String, Object>>> getAllDeviceStates() { return allDeviceStates; }
    public LiveData<XiaomiStatusResponse> getXiaomiStatus() { return xiaomiStatus; }
    public LiveData<XiaomiFlowResponse> getXiaomiFlow() { return xiaomiFlow; }
    public LiveData<HAStatusResponse> getHaStatus() { return haStatus; }

    public void saveConfig(String url, String token, String name) {
        repository.saveConfig(new com.aiforkids.smarthome.domain.model.HAConfig(url, token, name));
        isConfigured.setValue(true);
        refresh();
        refreshHAStatus();
    }

    public void refreshHAStatus() {
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<HAStatusResponse> result = repository.getHAStatusResponse();
                if (result.isSuccess()) {
                    haStatus.postValue(result.getData());
                }
            } catch (Exception e) {
                // Ignore
            }
        }).start();
    }

    public void refresh() {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<List<BoundDevice>> result = repository.getDevices();
                if (result.isSuccess()) {
                    devices.postValue(result.getData());
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void discoverDevices() {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<List<DiscoveredDevice>> result = repository.discoverDevices();
                if (result.isSuccess()) {
                    discoveredDevices.postValue(result.getData());
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void bindDevice(DiscoveredDevice device, String name, String room) {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                BindRequest request = new BindRequest(
                    device.getEntityId(), name, device.getDeviceType(), room,
                    "safe", device.getHaDeviceId(), device.getCapabilities(),
                    device.getManufacturer(), device.getModel()
                );
                SmartHomeRepository.Result<BoundDevice> result = repository.bindDevice(request);
                if (result.isSuccess()) {
                    refresh();
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void updateDevice(String id, String name, String room) {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                UpdateDeviceRequest request = new UpdateDeviceRequest(name, room, "safe");
                SmartHomeRepository.Result<BoundDevice> result = repository.updateDevice(id, request);
                if (result.isSuccess()) {
                    refresh();
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void unbindDevice(String id) {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<Void> result = repository.unbindDevice(id);
                if (result.isSuccess()) {
                    refresh();
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void loadDeviceState(String id) {
        BoundDevice foundDevice = null;
        List<BoundDevice> list = devices.getValue();
        if (list != null) {
            for (BoundDevice d : list) {
                if (d.getId().equals(id)) {
                    foundDevice = d;
                    break;
                }
            }
        }
        if (foundDevice == null) return;

        final BoundDevice device = foundDevice;
        // 优先使用 light capability（用于显示灯光状态）
        String entityId = findCapabilityEntity(device, "light");
        if (entityId == null) {
            String deviceType = device.getDeviceType();
            entityId = findCapabilityEntity(device, deviceType);
        }
        if (entityId == null) {
            entityId = device.getEntityId();
        }

        // 同时加载所有设备状态
        loadAllDeviceStates();

        final String finalEntityId = entityId;
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<DeviceState> result = repository.getDeviceState(finalEntityId);
                if (result.isSuccess()) {
                    deviceState.postValue(new DeviceStateWithDevice(device, result.getData()));
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            }
        }).start();
    }

    public void loadAllDeviceStates() {
        new Thread(() -> {
            try {
                List<Map<String, Object>> states = repository.getAllStates();
                Map<String, Map<String, Object>> stateMap = new HashMap<>();
                if (states != null) {
                    for (Map<String, Object> s : states) {
                        String eid = (String) s.get("entity_id");
                        if (eid != null) stateMap.put(eid, s);
                    }
                }
                allDeviceStates.postValue(stateMap);
            } catch (Exception e) {
                // ignore
            }
        }).start();
    }

    public void controlDevice(String id, Map<String, Object> action) {
        BoundDevice foundDevice = null;
        List<BoundDevice> list = devices.getValue();
        if (list != null) {
            for (BoundDevice d : list) {
                if (d.getId().equals(id)) {
                    foundDevice = d;
                    break;
                }
            }
        }
        if (foundDevice == null) return;

        // 优先使用 action 中的 entity_id，否则用设备的
        String entityId = (String) action.get("entity_id");
        if (entityId == null) {
            entityId = foundDevice.getEntityId();
        }

        // 处理 domain 路由：set_preset_mode/set_temperature -> climate, turn_on/off -> light
        String domain = (String) action.get("domain");
        String actionName = (String) action.get("action");
        String targetDomain = null;
        if ("set_preset_mode".equals(actionName) || "set_temperature".equals(actionName) || actionName.startsWith("set_")) {
            targetDomain = "climate";  // 温控/模式用 climate
        } else if ("turn_on".equals(actionName) || "turn_off".equals(actionName)) {
            targetDomain = "light";    // 开灯关灯用 light
        }
        if (targetDomain != null) {
            String targetEntityId = findCapabilityEntity(foundDevice, targetDomain);
            if (targetEntityId != null) {
                entityId = targetEntityId;
            }
        }

        final String finalEntityId = entityId;
        new Thread(() -> {
            try {
                ControlRequest request = new ControlRequest(
                    (String) action.get("action"),
                    (Map<String, Object>) action.get("params")
                );
                SmartHomeRepository.Result<?> result = repository.controlDevice(finalEntityId, request);
                if (!result.isSuccess()) {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            }
        }).start();
    }

    private String findCapabilityEntity(BoundDevice device, String domain) {
        if (device.getCapabilities() == null) return null;
        for (DeviceCapability cap : device.getCapabilities()) {
            if (domain.equals(cap.getDomain())) {
                return cap.getEntityId();
            }
        }
        return null;
    }

    public void refreshXiaomiStatus() {
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<XiaomiStatusResponse> result = repository.getXiaomiStatus();
                if (result.isSuccess()) {
                    xiaomiStatus.postValue(result.getData());
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            }
        }).start();
    }

    public void installXiaomi() {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<XiaomiInstallResponse> result = repository.installXiaomi();
                if (result.isSuccess()) {
                    error.postValue(result.getData().getMessage());
                } else {
                    error.postValue(result.getError());
                }
                refreshXiaomiStatus();
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void startXiaomiConfigFlow() {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<XiaomiFlowResponse> result = repository.startXiaomiConfigFlow();
                if (result.isSuccess()) {
                    xiaomiFlow.postValue(result.getData());
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void getXiaomiConfigFlow(String flowId) {
        // This would need a new repository method
        // For now, just refresh status
        refreshXiaomiStatus();
    }

    public void submitXiaomiConfigFlow(Map<String, Object> userInput) {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<XiaomiFlowResponse> result = repository.submitXiaomiConfigFlow(
                    xiaomiFlow.getValue() != null ? xiaomiFlow.getValue().getFlowId() : "",
                    userInput
                );
                if (result.isSuccess()) {
                    XiaomiFlowResponse flow = result.getData();
                    xiaomiFlow.postValue(flow);
                    // Check if complete
                    if (flow.getData() != null) {
                        Object type = flow.getData().get("type");
                        if ("create_entry".equals(type)) {
                            error.postValue("米家账号绑定成功！");
                            refreshXiaomiStatus();
                            refresh();
                        }
                    }
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void unbindXiaomi() {
        isLoading.postValue(true);
        new Thread(() -> {
            try {
                SmartHomeRepository.Result<Void> result = repository.unbindXiaomi();
                if (result.isSuccess()) {
                    refreshXiaomiStatus();
                    refresh();
                } else {
                    error.postValue(result.getError());
                }
            } catch (Exception e) {
                error.postValue(e.getMessage());
            } finally {
                isLoading.postValue(false);
            }
        }).start();
    }

    public void clearError() {
        error.setValue(null);
    }

    // Inner class to hold device and state together
    public static class DeviceStateWithDevice {
        private final BoundDevice device;
        private final DeviceState state;

        public DeviceStateWithDevice(BoundDevice device, DeviceState state) {
            this.device = device;
            this.state = state;
        }

        public BoundDevice getDevice() { return device; }
        public DeviceState getState() { return state; }
    }
}