package com.aiforkids.smarthome.data.api;

import java.util.Map;

public class ControlRequest {
    private String action;
    private Map<String, Object> params;

    public ControlRequest(String action, Map<String, Object> params) {
        this.action = action;
        this.params = params;
    }

    public String getAction() { return action; }
    public Map<String, Object> getParams() { return params; }
    public Integer getBrightness() { return params != null && params.containsKey("brightness") ? (Integer) params.get("brightness") : null; }
    public Integer getTemperature() { return params != null && params.containsKey("temperature") ? (Integer) params.get("temperature") : null; }
}