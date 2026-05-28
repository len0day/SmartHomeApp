package com.aiforkids.smarthome.domain.model;

import com.google.gson.annotations.SerializedName;
import java.util.Map;

/**
 * 设备状态
 */
public class DeviceState {
    @SerializedName("entity_id")
    private String entityId;
    private String state;
    private Map<String, Object> attributes;

    public String getEntityId() { return entityId; }
    public String getState() { return state; }
    public Map<String, Object> getAttributes() { return attributes; }

    public void setEntityId(String entityId) { this.entityId = entityId; }
    public void setState(String state) { this.state = state; }
    public void setAttributes(Map<String, Object> attributes) { this.attributes = attributes; }
}