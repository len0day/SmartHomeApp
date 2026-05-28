package com.aiforkids.smarthome.data.api;

public class ControlResponse {
    private boolean success;
    private String message;
    private DeviceStateResponse newState;
    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public DeviceStateResponse getNewState() { return newState; }
    public void setSuccess(boolean v) { this.success = v; }
    public void setMessage(String v) { this.message = v; }
    public void setNewState(DeviceStateResponse v) { this.newState = v; }
}