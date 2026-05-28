package com.aiforkids.smarthome.data.api;

import com.aiforkids.smarthome.domain.model.DeviceCapability;
import java.util.List;

public class BindRequest {
    private String entity_id;
    private String device_name;
    private String device_type;
    private String room;
    private String safety_level;
    private String icon;
    private String ha_device_id;
    private List<DeviceCapability> capabilities;
    private String manufacturer;
    private String model;

    public BindRequest(String entityId, String deviceName, String deviceType, String room,
                      String safetyLevel, String haDeviceId, List<DeviceCapability> capabilities,
                      String manufacturer, String model) {
        this.entity_id = entityId;
        this.device_name = deviceName;
        this.device_type = deviceType;
        this.room = room;
        this.safety_level = safetyLevel;
        this.ha_device_id = haDeviceId;
        this.capabilities = capabilities;
        this.manufacturer = manufacturer;
        this.model = model;
    }

    public String getEntity_id() { return entity_id; }
    public String getDevice_name() { return device_name; }
    public String getDevice_type() { return device_type; }
    public String getRoom() { return room; }
    public String getSafety_level() { return safety_level; }
    public String getHa_device_id() { return ha_device_id; }
    public List<DeviceCapability> getCapabilities() { return capabilities; }
    public String getManufacturer() { return manufacturer; }
    public String getModel() { return model; }
}