package com.aiforkids.smarthome.data.api;

import com.aiforkids.smarthome.domain.model.BoundDevice;
import java.util.List;

public class RoomListResponse {
    private List<RoomInfo> rooms;
    public List<RoomInfo> getRooms() { return rooms; }
}

class RoomInfo {
    private String name;
    private List<BoundDevice> devices;
    public String getName() { return name; }
    public List<BoundDevice> getDevices() { return devices; }
}