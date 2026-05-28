package com.aiforkids.smarthome.data.api;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Stores backend URL, login credentials, and auth token.
 * Token is obtained dynamically via login.
 */
public class BackendConfig {
    private static final String PREF_NAME = "backend_config";
    private static final String KEY_BACKEND_URL = "backend_url";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_PASSWORD = "password";
    private static final String KEY_AUTH_TOKEN = "auth_token";

    private final Context context;
    private String cachedBackendUrl;
    private String cachedUsername;
    private String cachedPassword;
    private String cachedAuthToken;

    public BackendConfig(Context context) {
        this.context = context.getApplicationContext();
    }

    public void saveConfig(String backendUrl, String username, String password) {
        cachedBackendUrl = backendUrl;
        cachedUsername = username;
        cachedPassword = password;
        cachedAuthToken = null; // Clear cached token, will be obtained on login
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_BACKEND_URL, backendUrl)
                .putString(KEY_USERNAME, username)
                .putString(KEY_PASSWORD, password)
                .remove(KEY_AUTH_TOKEN)
                .apply();
    }

    public void saveToken(String token) {
        cachedAuthToken = token;
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_AUTH_TOKEN, token)
                .apply();
    }

    public String getBackendUrl() {
        if (cachedBackendUrl != null) return cachedBackendUrl;
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        cachedBackendUrl = prefs.getString(KEY_BACKEND_URL, null);
        return cachedBackendUrl;
    }

    public String getUsername() {
        if (cachedUsername != null) return cachedUsername;
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        cachedUsername = prefs.getString(KEY_USERNAME, null);
        return cachedUsername;
    }

    public String getPassword() {
        if (cachedPassword != null) return cachedPassword;
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        cachedPassword = prefs.getString(KEY_PASSWORD, null);
        return cachedPassword;
    }

    public String getAuthToken() {
        if (cachedAuthToken != null) return cachedAuthToken;
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        cachedAuthToken = prefs.getString(KEY_AUTH_TOKEN, null);
        return cachedAuthToken;
    }

    public boolean isConfigured() {
        return getBackendUrl() != null && !getBackendUrl().isBlank()
                && getUsername() != null && !getUsername().isBlank()
                && getPassword() != null && !getPassword().isBlank();
    }

    public boolean hasToken() {
        return getAuthToken() != null && !getAuthToken().isBlank();
    }

    public void clearConfig() {
        cachedBackendUrl = null;
        cachedUsername = null;
        cachedPassword = null;
        cachedAuthToken = null;
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_BACKEND_URL)
                .remove(KEY_USERNAME)
                .remove(KEY_PASSWORD)
                .remove(KEY_AUTH_TOKEN)
                .apply();
    }
}