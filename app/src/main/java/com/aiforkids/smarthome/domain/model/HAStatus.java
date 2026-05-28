package com.aiforkids.smarthome.domain.model;

/**
 * HA 状态
 */
public class HAStatus {
    private final boolean online;
    private final String url;
    private final int entityCount;
    private final String message;

    public HAStatus(boolean online, String url, int entityCount, String message) {
        this.online = online;
        this.url = url;
        this.entityCount = entityCount;
        this.message = message;
    }

    public boolean isOnline() { return online; }
    public String getUrl() { return url; }
    public int getEntityCount() { return entityCount; }
    public String getMessage() { return message; }
}