package com.aiforkids.smarthome.domain.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * 已绑定设备
 */
public class BoundDevice {
    private String id;
    @SerializedName("entity_id")
    private String entityId;
    @SerializedName("device_name")
    private String deviceName;
    @SerializedName("device_type")
    private String deviceType;
    private String room;
    @SerializedName("safety_level")
    private String safetyLevel;
    private String icon;
    @SerializedName("ha_device_id")
    private String haDeviceId;
    private List<DeviceCapability> capabilities;
    private String manufacturer;
    private String model;
    @SerializedName("is_online")
    private boolean isOnline;
    private String state;

    public String getId() { return id; }
    public String getEntityId() { return entityId; }
    public String getDeviceName() { return deviceName; }
    public String getDeviceType() { return deviceType; }
    public String getRoom() { return room; }
    public String getSafetyLevel() { return safetyLevel; }
    public String getIcon() { return icon; }
    public String getHaDeviceId() { return haDeviceId; }
    public List<DeviceCapability> getCapabilities() { return capabilities; }
    public String getManufacturer() { return manufacturer; }
    public String getModel() { return model; }
    public boolean isOnline() { return isOnline; }
    public String getState() { return state; }

    public void setId(String id) { this.id = id; }
    public void setEntityId(String entityId) { this.entityId = entityId; }
    public void setDeviceName(String deviceName) { this.deviceName = deviceName; }
    public void setDeviceType(String deviceType) { this.deviceType = deviceType; }
    public void setRoom(String room) { this.room = room; }
    public void setSafetyLevel(String safetyLevel) { this.safetyLevel = safetyLevel; }
    public void setIcon(String icon) { this.icon = icon; }
    public void setHaDeviceId(String haDeviceId) { this.haDeviceId = haDeviceId; }
    public void setCapabilities(List<DeviceCapability> capabilities) { this.capabilities = capabilities; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
    public void setModel(String model) { this.model = model; }
    public void setOnline(boolean online) { this.isOnline = online; }
    public void setState(String state) { this.state = state; }
}