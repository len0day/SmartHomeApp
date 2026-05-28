package com.aiforkids.smarthome.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.aiforkids.smarthome.domain.model.HAConfig;

public class ConfigStorage {
    private static final String PREF_NAME = "smart_home_prefs";

    private final Context context;
    private HAConfig cachedConfig;

    public ConfigStorage(Context context) {
        this.context = context.getApplicationContext();
    }

    public void saveConfig(HAConfig config) {
        cachedConfig = config;
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("ha_url", config.getUrl())
                .putString("ha_token", config.getToken())
                .putString("home_name", config.getName())
                .apply();
    }

    public HAConfig getConfig() {
        if (cachedConfig != null) {
            return cachedConfig;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String url = prefs.getString("ha_url", null);
        String token = prefs.getString("ha_token", null);
        String name = prefs.getString("home_name", "我的家");
        if (url != null && token != null) {
            cachedConfig = new HAConfig(url, token, name);
            return cachedConfig;
        }
        return null;
    }

    public boolean isConfigured() {
        HAConfig config = getConfig();
        return config != null && !config.getUrl().isBlank() && !config.getToken().isBlank();
    }

    public void clearConfig() {
        cachedConfig = null;
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("ha_url")
                .remove("ha_token")
                .remove("home_name")
                .apply();
    }
}