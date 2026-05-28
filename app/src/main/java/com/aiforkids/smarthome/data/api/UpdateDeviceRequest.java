package com.aiforkids.smarthome.data.api;

public class UpdateDeviceRequest {
    private String deviceName;
    private String room;
    private String safetyLevel;

    public UpdateDeviceRequest(String deviceName, String room, String safetyLevel) {
        this.deviceName = deviceName;
        this.room = room;
        this.safetyLevel = safetyLevel;
    }

    public String getDeviceName() { return deviceName; }
    public String getRoom() { return room; }
    public String getSafetyLevel() { return safetyLevel; }
}