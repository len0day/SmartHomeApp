package com.aiforkids.smarthome.data.api;

import java.util.Map;

public class DeviceStateResponse {
    private String entityId;
    private String state;
    private Map<String, Object> attributes;
    public String getEntityId() { return entityId; }
    public String getState() { return state; }
    public Map<String, Object> getAttributes() { return attributes; }
}