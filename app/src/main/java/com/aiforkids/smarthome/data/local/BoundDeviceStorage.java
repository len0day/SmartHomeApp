package com.aiforkids.smarthome.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import com.aiforkids.smarthome.domain.model.BoundDevice;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * 本地存储已绑定设备
 */
public class BoundDeviceStorage {
    private static final String PREF_NAME = "bound_devices_prefs";
    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public BoundDeviceStorage(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public List<BoundDevice> getDevices() {
        String json = prefs.getString("devices", null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<BoundDevice>>(){}.getType();
        List<BoundDevice> devices = gson.fromJson(json, type);
        return devices != null ? devices : new ArrayList<>();
    }

    public void saveDevices(List<BoundDevice> devices) {
        String json = gson.toJson(devices);
        prefs.edit().putString("devices", json).apply();
    }

    public void addDevice(BoundDevice device) {
        List<BoundDevice> devices = getDevices();
        // Check duplicate by entity_id
        for (int i = 0; i < devices.size(); i++) {
            if (devices.get(i).getEntityId() != null && devices.get(i).getEntityId().equals(device.getEntityId())) {
                devices.set(i, device);
                saveDevices(devices);
                return;
            }
        }
        // Also check by ha_device_id
        if (device.getHaDeviceId() != null) {
            for (int i = 0; i < devices.size(); i++) {
                if (devices.get(i).getHaDeviceId() != null && devices.get(i).getHaDeviceId().equals(device.getHaDeviceId())) {
                    devices.set(i, device);
                    saveDevices(devices);
                    return;
                }
            }
        }
        devices.add(device);
        saveDevices(devices);
    }

    public void updateDevice(String id, String name, String room) {
        List<BoundDevice> devices = getDevices();
        for (BoundDevice d : devices) {
            if (d.getId().equals(id)) {
                d.setDeviceName(name);
                d.setRoom(room);
                break;
            }
        }
        saveDevices(devices);
    }

    public void removeDevice(String id) {
        List<BoundDevice> devices = getDevices();
        devices.removeIf(d -> d.getId().equals(id));
        saveDevices(devices);
    }

    public void clear() {
        prefs.edit().remove("devices").apply();
    }
}