package com.aiforkids.smarthome.domain.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * 发现设备组
 */
public class DiscoveredDevice {
    private String entityId;
    private String haDeviceId;
    private String name;
    private String deviceType;
    private String manufacturer;
    private String model;
    private String area;
    private String primaryDomain;
    private List<DeviceCapability> capabilities;
    private boolean isBound;

    public String getEntityId() { return entityId; }
    public String getHaDeviceId() { return haDeviceId; }
    public String getName() { return name; }
    public String getDeviceType() { return deviceType != null ? deviceType : primaryDomain; }
    public String getManufacturer() { return manufacturer; }
    public String getModel() { return model; }
    public String getArea() { return area; }
    public String getPrimaryDomain() { return primaryDomain; }
    public List<DeviceCapability> getCapabilities() { return capabilities; }
    public boolean isBound() { return isBound; }
    public boolean isOnline() { return true; }

    public void setEntityId(String v) { this.entityId = v; }
    public void setHaDeviceId(String v) { this.haDeviceId = v; }
    public void setName(String v) { this.name = v; }
    public void setDeviceType(String v) { this.deviceType = v; }
    public void setManufacturer(String v) { this.manufacturer = v; }
    public void setModel(String v) { this.model = v; }
    public void setArea(String v) { this.area = v; }
    public void setPrimaryDomain(String v) { this.primaryDomain = v; }
    public void setCapabilities(List<DeviceCapability> v) { this.capabilities = v; }
    public void setBound(boolean v) { this.isBound = v; }
}