package com.aiforkids.smarthome.data.api;

import java.util.List;
import java.util.Map;

public class XiaomiStatusResponse {
    private boolean installed;
    private boolean configured;
    private String version;
    private List<Map<String, Object>> config_entries;
    private String message;
    private String account;

    public boolean isInstalled() { return installed; }
    public boolean isConfigured() { return configured; }
    public String getVersion() { return version; }
    public List<Map<String, Object>> getConfigEntries() { return config_entries; }
    public String getMessage() { return message; }
    public String getAccount() { return account; }

    public void setInstalled(boolean v) { this.installed = v; }
    public void setConfigured(boolean v) { this.configured = v; }
    public void setVersion(String v) { this.version = v; }
    public void setConfigEntries(List<Map<String, Object>> v) { this.config_entries = v; }
    public void setMessage(String v) { this.message = v; }
    public void setAccount(String v) { this.account = v; }

    // Helper for UI - get account info from config_entries
    public String getAccountFromEntries() {
        if (config_entries != null && !config_entries.isEmpty()) {
            Map<String, Object> entry = config_entries.get(0);
            Object title = entry.get("title");
            return title != null ? title.toString() : "已绑定";
        }
        return null;
    }
}