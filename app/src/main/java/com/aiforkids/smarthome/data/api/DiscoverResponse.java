package com.aiforkids.smarthome.data.api;

import com.aiforkids.smarthome.domain.model.DiscoveredDevice;
import java.util.List;

public class DiscoverResponse {
    private boolean haOnline;
    private List<DiscoveredDevice> devices;
    public boolean isHaOnline() { return haOnline; }
    public List<DiscoveredDevice> getDevices() { return devices; }
}