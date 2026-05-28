package com.aiforkids.smarthome.data.repository;

import android.util.Log;
import com.aiforkids.smarthome.data.api.*;
import com.aiforkids.smarthome.data.local.BoundDeviceStorage;
import com.aiforkids.smarthome.data.local.ConfigStorage;
import com.aiforkids.smarthome.domain.model.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Response;

/**
 * Smart Home repository - connects directly to Home Assistant (no backend).
 */
public class SmartHomeRepository {
    private final HADirectClient haClient;
    private final ConfigStorage configStorage;
    private final BoundDeviceStorage deviceStorage;

    public SmartHomeRepository(HADirectClient haClient, ConfigStorage configStorage, BoundDeviceStorage deviceStorage) {
        this.haClient = haClient;
        this.configStorage = configStorage;
        this.deviceStorage = deviceStorage;
    }

    private HADirectService getService() {
        return haClient.getService();
    }

    public void saveConfig(HAConfig config) {
        configStorage.saveConfig(config);
        haClient.configure(config);
    }

    public HAConfig getHAConfig() {
        HAConfig config = configStorage.getConfig();
        if (config != null && !haClient.isConfigured()) {
            haClient.configure(config);
        }
        return config;
    }

    public boolean isConfigured() {
        return haClient.isConfigured();
    }

    public void clearConfig() {
        configStorage.clearConfig();
    }

    // ========== HA Status ==========
    public Result<HAStatus> getHAStatus() {
        try {
            Response<List<Map<String, Object>>> response = getService().getStates().execute();
            if (response.isSuccessful()) {
                List<Map<String, Object>> states = response.body();
                return Result.success(new HAStatus(true, haClient.getConfig().getUrl(), states != null ? states.size() : 0, null));
            }
            return Result.error("HA 未响应: " + response.code());
        } catch (Exception e) {
            return Result.error("连接失败: " + e.getMessage());
        }
    }

    public Result<HAStatusResponse> getHAStatusResponse() {
        Result<HAStatus> status = getHAStatus();
        if (status.isSuccess()) {
            HAStatusResponse r = new HAStatusResponse();
            r.setOnline(status.getData().isOnline());
            r.setUrl(status.getData().getUrl());
            r.setEntityCount(status.getData().getEntityCount());
            r.setMessage(status.getData().getMessage());
            return Result.success(r);
        }
        return Result.error(status.getError());
    }

    // ========== Device Discovery (grouped by HA device) ==========
    public Result<List<BoundDevice>> getDevices() {
        List<BoundDevice> devices = deviceStorage.getDevices();
        Log.d("SmartHomeRepo", "getDevices: " + devices.size() + " devices");
        return Result.success(devices);
    }

    public Result<BoundDevice> bindDevice(BindRequest request) {
        BoundDevice device = new BoundDevice();
        device.setId(java.util.UUID.randomUUID().toString());
        device.setDeviceName(request.getDevice_name());
        device.setDeviceType(request.getDevice_type());
        device.setRoom(request.getRoom() != null ? request.getRoom() : "");
        device.setEntityId(request.getEntity_id());
        device.setHaDeviceId(request.getHa_device_id());
        device.setCapabilities(request.getCapabilities());
        device.setManufacturer(request.getManufacturer());
        device.setModel(request.getModel());
        device.setSafetyLevel(request.getSafety_level() != null ? request.getSafety_level() : "safe");
        device.setOnline(true);
        Log.d("SmartHomeRepo", "bindDevice: " + request.getDevice_name());
        deviceStorage.addDevice(device);
        Log.d("SmartHomeRepo", "Device added, total: " + deviceStorage.getDevices().size());
        return Result.success(device);
    }

    public Result<BoundDevice> updateDevice(String id, UpdateDeviceRequest request) {
        deviceStorage.updateDevice(id, request.getDeviceName(), request.getRoom());
        return Result.success(null);
    }

    public Result<Void> unbindDevice(String id) {
        deviceStorage.removeDevice(id);
        return Result.success(null);
    }

    public Result<List<DiscoveredDevice>> discoverDevices() {
        try {
            Log.d("SmartHomeRepo", "=== discoverDevices START ===");
            // Get entities + device registry via WebSocket
            List<Map<String, Object>> entities;
            List<Map<String, Object>> devices;
            try {
                entities = haClient.getEntities();
                Log.d("SmartHomeRepo", "WS entities: " + entities.size());
                devices = haClient.getDevices();
                Log.d("SmartHomeRepo", "WS devices: " + devices.size());
            } catch (Exception e) {
                Log.e("SmartHomeRepo", "WS failed: " + e.getMessage());
                return Result.error("无法获取设备注册表: " + e.getMessage());
            }

            // Get states via REST
            Response<List<Map<String, Object>>> statesResp = getService().getStates().execute();
            if (!statesResp.isSuccessful()) {
                return Result.error("获取设备状态失败: " + statesResp.code());
            }
            List<Map<String, Object>> states = statesResp.body();
            if (states == null) states = new ArrayList<>();

            // Build entity_id -> device_id map from entity registry
            Map<String, String> entityToDeviceId = new HashMap<>();
            Map<String, String> entityToAreaId = new HashMap<>();
            for (Map<String, Object> ent : entities) {
                String eid = (String) ent.get("entity_id");
                if (eid != null) {
                    entityToDeviceId.put(eid, (String) ent.get("device_id"));
                    entityToAreaId.put(eid, (String) ent.get("area_id"));
                }
            }

            // Build device_id -> info map from device registry
            Map<String, Map<String, Object>> deviceRegistry = new HashMap<>();
            for (Map<String, Object> dev : devices) {
                String devId = (String) dev.get("id");
                if (devId != null) {
                    deviceRegistry.put(devId, dev);
                }
            }

            // Build state map for attributes
            Map<String, Map<String, Object>> stateMap = new HashMap<>();
            for (Map<String, Object> s : states) {
                String eid = (String) s.get("entity_id");
                if (eid != null) stateMap.put(eid, s);
            }

            // Get areas via WebSocket
            Map<String, String> areaIdToName = new HashMap<>();
            try {
                List<Map<String, Object>> areas = haClient.getAreas();
                for (Map<String, Object> area : areas) {
                    String aid = (String) area.get("area_id");
                    String name = (String) area.get("name");
                    if (aid != null && name != null) {
                        areaIdToName.put(aid, name);
                    }
                }
            } catch (Exception ignored) {}

            // Group entities by device_id using entity registry
            Map<String, List<String>> deviceEntities = new HashMap<>();
            List<String> standaloneEntities = new ArrayList<>();

            for (String eid : entityToDeviceId.keySet()) {
                String domain = eid.contains(".") ? eid.split("\\.")[0] : eid;
                if (!isControllableDomain(domain)) continue;

                String deviceId = entityToDeviceId.get(eid);
                if (deviceId != null && deviceRegistry.containsKey(deviceId)) {
                    if (!deviceEntities.containsKey(deviceId)) {
                        deviceEntities.put(deviceId, new ArrayList<>());
                    }
                    deviceEntities.get(deviceId).add(eid);
                } else {
                    standaloneEntities.add(eid);
                }
            }

            Log.d("SmartHomeRepo", "grouped devices: " + deviceEntities.size() + " standalone: " + standaloneEntities.size());

            List<DiscoveredDevice> result = new ArrayList<>();

            // Domain priority for picking primary
            String[] domainPriority = {"climate", "light", "switch", "cover", "fan", "humidifier", "media_player", "sensor"};

            // Process grouped devices
            for (Map.Entry<String, List<String>> entry : deviceEntities.entrySet()) {
                String deviceId = entry.getKey();
                List<String> eids = entry.getValue();
                if (eids.isEmpty()) continue;

                // Pick primary domain
                Set<String> domains = new HashSet<>();
                for (String eid : eids) {
                    domains.add(eid.contains(".") ? eid.split("\\.")[0] : eid);
                }
                String primaryDomain = null;
                for (String p : domainPriority) {
                    if (domains.contains(p)) {
                        primaryDomain = p;
                        break;
                    }
                }
                if (primaryDomain == null && !domains.isEmpty()) {
                    primaryDomain = domains.iterator().next();
                }

                Map<String, Object> devInfo = deviceRegistry.get(deviceId);
                String manufacturer = devInfo != null ? (String) devInfo.get("manufacturer") : null;
                String model = devInfo != null ? (String) devInfo.get("model") : null;

                String areaId = entityToAreaId.get(eids.get(0));
                String area = areaId != null ? areaIdToName.get(areaId) : null;

                // Device name
                String deviceName = null;
                if (devInfo != null) {
                    Object nameByUser = devInfo.get("name_by_user");
                    if (nameByUser != null) deviceName = nameByUser.toString();
                    if (deviceName == null) {
                        Object name = devInfo.get("name");
                        if (name != null) deviceName = name.toString();
                    }
                }
                if (deviceName == null) {
                    for (String eid : eids) {
                        if (eid.startsWith(primaryDomain + ".")) {
                            Map<String, Object> s = stateMap.get(eid);
                            if (s != null) {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> attrs = (Map<String, Object>) s.get("attributes");
                                if (attrs != null) {
                                    Object fn = attrs.get("friendly_name");
                                    if (fn != null) deviceName = fn.toString();
                                }
                            }
                            if (deviceName == null) deviceName = eid;
                            break;
                        }
                    }
                }
                if (deviceName == null) deviceName = "设备";

                // Build capabilities
                List<DeviceCapability> capabilities = new ArrayList<>();
                for (String eid : eids) {
                    String domain = eid.contains(".") ? eid.split("\\.")[0] : eid;
                    Map<String, Object> s = stateMap.get(eid);
                    String friendlyName = eid;
                    if (s != null) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> attrs = (Map<String, Object>) s.get("attributes");
                        if (attrs != null) {
                            Object fn = attrs.get("friendly_name");
                            if (fn != null) friendlyName = fn.toString();
                        }
                    }
                    capabilities.add(new DeviceCapability(eid, domain, friendlyName));
                }

                DiscoveredDevice device = new DiscoveredDevice();
                device.setHaDeviceId(deviceId);
                device.setName(deviceName);
                device.setDeviceType(primaryDomain);
                device.setManufacturer(manufacturer);
                device.setModel(model);
                device.setArea(area);
                device.setPrimaryDomain(primaryDomain);
                device.setCapabilities(capabilities);
                device.setEntityId(!capabilities.isEmpty() ? capabilities.get(0).getEntityId() : null);
                result.add(device);
            }

            // Process standalone entities
            for (String eid : standaloneEntities) {
                String domain = eid.contains(".") ? eid.split("\\.")[0] : eid;
                String friendlyName = eid;
                String areaId = entityToAreaId.get(eid);
                String area = areaId != null ? areaIdToName.get(areaId) : null;

                Map<String, Object> s = stateMap.get(eid);
                if (s != null) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> attrs = (Map<String, Object>) s.get("attributes");
                    if (attrs != null) {
                        Object fn = attrs.get("friendly_name");
                        if (fn != null) friendlyName = fn.toString();
                    }
                }

                List<DeviceCapability> caps = new ArrayList<>();
                caps.add(new DeviceCapability(eid, domain, friendlyName));

                DiscoveredDevice device = new DiscoveredDevice();
                device.setEntityId(eid);
                device.setPrimaryDomain(domain);
                device.setDeviceType(domain);
                device.setName(friendlyName);
                device.setArea(area);
                device.setCapabilities(caps);
                result.add(device);
            }

            Log.d("SmartHomeRepo", "returning " + result.size() + " devices");
            return Result.success(result);
        } catch (Exception e) {
            Log.e("SmartHomeRepo", "discoverDevices error: " + e.getMessage());
            return Result.error("发现设备失败: " + e.getMessage());
        }
    }

    private boolean isControllableDomain(String domain) {
        return domain.equals("light") || domain.equals("switch") ||
               domain.equals("climate") || domain.equals("fan") ||
               domain.equals("cover") || domain.equals("humidifier") ||
               domain.equals("sensor") || domain.equals("media_player") ||
               domain.equals("button") || domain.equals("number") ||
               domain.equals("select") || domain.equals("text");
    }

    // ========== Device Control ==========
    public Result<DeviceState> getDeviceState(String entityId) {
        try {
            Response<Map<String, Object>> response = getService().getState(entityId).execute();
            if (response.isSuccessful() && response.body() != null) {
                Map<String, Object> state = response.body();
                DeviceState ds = new DeviceState();
                ds.setEntityId(entityId);
                ds.setState((String) state.get("state"));
                ds.setAttributes((Map<String, Object>) state.get("attributes"));
                return Result.success(ds);
            }
            return Result.error("获取状态失败: " + response.code());
        } catch (Exception e) {
            return Result.error("连接失败: " + e.getMessage());
        }
    }

    public List<Map<String, Object>> getAllStates() {
        try {
            Response<List<Map<String, Object>>> response = getService().getStates().execute();
            if (response.isSuccessful() && response.body() != null) {
                return response.body();
            }
            return new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public Result<ControlResponse> controlDevice(String entityId, ControlRequest request) {
        try {
            Log.d("SmartHomeRepo", "controlDevice: entityId=" + entityId + " action=" + request.getAction() + " params=" + request.getParams());
            String domain = entityId.contains(".") ? entityId.split("\\.")[0] : "switch";
            String service = request.getAction();

            Log.d("SmartHomeRepo", "  -> domain=" + domain + " service=" + service);

            Map<String, Object> data = new HashMap<>();
            data.put("entity_id", entityId);

            if (request.getBrightness() != null) {
                data.put("brightness", request.getBrightness());
            }
            if (request.getTemperature() != null) {
                data.put("temperature", request.getTemperature());
            }
            if (request.getParams() != null) {
                for (Map.Entry<String, Object> e : request.getParams().entrySet()) {
                    if (!e.getKey().equals("capability_domain")) {
                        data.put(e.getKey(), e.getValue());
                    }
                }
            }

            // Map action to correct service for button domain
            if ("button".equals(domain) && "turn_on".equals(service)) {
                service = "press";
            }

            Response<List<Map<String, Object>>> response = getService().callService(domain, service, data).execute();
            Log.d("SmartHomeRepo", "control response: " + response.code());
            if (response.isSuccessful()) {
                ControlResponse r = new ControlResponse();
                r.setSuccess(true);
                return Result.success(r);
            }
            // Log error body for debugging
            String errorBody = "";
            try {
                if (response.errorBody() != null) {
                    errorBody = response.errorBody().string();
                }
            } catch (Exception ignored) {}
            Log.e("SmartHomeRepo", "control failed: " + response.code() + " body=" + errorBody);
            return Result.error("控制失败: " + response.code() + " " + errorBody);
        } catch (Exception e) {
            Log.e("SmartHomeRepo", "control error: " + e.getMessage());
            return Result.error("控制失败: " + e.getMessage());
        }
    }

    // ========== Xiaomi ==========
    public Result<XiaomiStatusResponse> getXiaomiStatus() {
        try {
            Response<List<Map<String, Object>>> response = getService().getConfigEntries().execute();
            XiaomiStatusResponse r = new XiaomiStatusResponse();
            if (response.isSuccessful() && response.body() != null) {
                List<Map<String, Object>> entries = response.body();
                for (Map<String, Object> entry : entries) {
                    if ("xiaomi_home".equals(entry.get("domain"))) {
                        r.setConfigured(true);
                        r.setAccount(entry.get("title") != null ? entry.get("title").toString() : "已绑定");
                        return Result.success(r);
                    }
                }
            }
            r.setConfigured(false);
            return Result.success(r);
        } catch (Exception e) {
            return Result.error("获取状态失败: " + e.getMessage());
        }
    }

    public Result<XiaomiInstallResponse> installXiaomi() {
        return Result.error("请在 HA 网页端安装 Xiaomi Home 集成");
    }

    public Result<XiaomiFlowResponse> startXiaomiConfigFlow() {
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("handler", "xiaomi_home");
            data.put("show_advanced_options", false);

            Response<Map<String, Object>> response = getService().initConfigFlow(data).execute();
            if (response.isSuccessful() && response.body() != null) {
                return Result.success(mapToFlowResponse(response.body()));
            }
            return Result.error("启动失败: " + response.code());
        } catch (Exception e) {
            return Result.error("启动失败: " + e.getMessage());
        }
    }

    public Result<XiaomiFlowResponse> getXiaomiConfigFlow(String flowId) {
        try {
            Response<Map<String, Object>> response = getService().getConfigFlow(flowId).execute();
            if (response.isSuccessful() && response.body() != null) {
                return Result.success(mapToFlowResponse(response.body()));
            }
            return Result.error("获取失败: " + response.code());
        } catch (Exception e) {
            return Result.error("获取失败: " + e.getMessage());
        }
    }

    public Result<XiaomiFlowResponse> submitXiaomiConfigFlow(String flowId, Map<String, Object> userInput) {
        try {
            Response<Map<String, Object>> response = getService().submitConfigFlow(flowId, userInput).execute();
            if (response.isSuccessful() && response.body() != null) {
                return Result.success(mapToFlowResponse(response.body()));
            }
            return Result.error("提交失败: " + response.code());
        } catch (Exception e) {
            return Result.error("提交失败: " + e.getMessage());
        }
    }

    public Result<Void> unbindXiaomi() {
        try {
            // Get all config entries and delete xiaomi_home ones
            Response<List<Map<String, Object>>> entriesResp = getService().getConfigEntries().execute();
            if (!entriesResp.isSuccessful()) {
                return Result.error("获取配置失败: " + entriesResp.code());
            }

            List<Map<String, Object>> entries = entriesResp.body();
            if (entries == null) entries = new ArrayList<>();

            int removed = 0;
            for (Map<String, Object> entry : entries) {
                if ("xiaomi_home".equals(entry.get("domain"))) {
                    String entryId = (String) entry.get("entry_id");
                    if (entryId != null) {
                        getService().deleteConfigEntry(entryId).execute();
                        removed++;
                    }
                }
            }

            if (removed > 0) {
                return Result.success(null);
            }
            return Result.error("未找到米家绑定");
        } catch (Exception e) {
            return Result.error("解绑失败: " + e.getMessage());
        }
    }

    private XiaomiFlowResponse mapToFlowResponse(Map<String, Object> data) {
        XiaomiFlowResponse r = new XiaomiFlowResponse();
        r.setFlowId((String) data.get("flow_id"));
        r.setStepId((String) data.get("step_id"));
        r.setTitle((String) data.get("title"));
        r.setDescription((String) data.get("description"));
        r.setType((String) data.get("type"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> schema = (List<Map<String, Object>>) data.get("data_schema");
        r.setDataSchema(schema);

        @SuppressWarnings("unchecked")
        Map<String, String> errors = (Map<String, String>) data.get("errors");
        r.setErrors(errors);

        r.setLastStep(data.get("last_step") != null && (Boolean) data.get("last_step"));
        return r;
    }

    // ========== Result wrapper ==========
    public static class Result<T> {
        private final T data;
        private final String error;

        private Result(T data, String error) {
            this.data = data;
            this.error = error;
        }

        public static <T> Result<T> success(T data) {
            return new Result<>(data, null);
        }

        public static <T> Result<T> error(String message) {
            return new Result<>(null, message);
        }

        public boolean isSuccess() { return error == null && data != null; }
        public T getData() { return data; }
        public String getError() { return error; }
    }
}