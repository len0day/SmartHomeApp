package com.aiforkids.smarthome.data.api;

import com.aiforkids.smarthome.domain.model.BoundDevice;
import java.util.List;

public class DeviceListResponse {
    private List<BoundDevice> devices;
    public List<BoundDevice> getDevices() { return devices; }
}