package com.aiforkids.smarthome.data.api;

public class HAStatusResponse {
    private boolean online;
    private String url;
    private int entity_count;
    private String message;

    public boolean isOnline() { return online; }
    public String getUrl() { return url; }
    public int getEntityCount() { return entity_count; }
    public String getMessage() { return message; }
    public void setOnline(boolean v) { this.online = v; }
    public void setUrl(String v) { this.url = v; }
    public void setEntityCount(int v) { this.entity_count = v; }
    public void setMessage(String v) { this.message = v; }
}