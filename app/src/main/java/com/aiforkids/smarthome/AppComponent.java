package com.aiforkids.smarthome;

import android.content.Context;
import com.aiforkids.smarthome.data.api.HADirectClient;
import com.aiforkids.smarthome.data.local.BoundDeviceStorage;
import com.aiforkids.smarthome.data.local.ConfigStorage;
import com.aiforkids.smarthome.data.repository.SmartHomeRepository;
import com.aiforkids.smarthome.domain.model.HAConfig;

public class AppComponent {

    private final SmartHomeRepository repository;
    private final HADirectClient haClient;
    private final ConfigStorage configStorage;
    private final BoundDeviceStorage deviceStorage;

    public AppComponent(Context context) {
        this.configStorage = new ConfigStorage(context);
        this.deviceStorage = new BoundDeviceStorage(context);
        this.haClient = new HADirectClient();
        this.repository = new SmartHomeRepository(haClient, configStorage, deviceStorage);

        // Restore saved config on startup
        HAConfig savedConfig = configStorage.getConfig();
        if (savedConfig != null) {
            haClient.configure(savedConfig);
        }
    }

    public SmartHomeRepository getRepository() {
        return repository;
    }

    public HADirectClient getHAClient() {
        return haClient;
    }
}