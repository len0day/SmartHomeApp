package com.aiforkids.smarthome.domain.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * 设备能力
 */
public class DeviceCapability {
    @SerializedName("entity_id")
    private String entityId;
    private String domain;
    private String name;

    public DeviceCapability() {}

    public DeviceCapability(String entityId, String domain, String name) {
        this.entityId = entityId;
        this.domain = domain;
        this.name = name;
    }

    public String getEntityId() { return entityId; }
    public String getDomain() { return domain; }
    public String getName() { return name; }

    public void setEntityId(String v) { this.entityId = v; }
    public void setDomain(String v) { this.domain = v; }
    public void setName(String v) { this.name = v; }
}