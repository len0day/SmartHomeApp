package com.aiforkids.smarthome.domain.model;

/**
 * HA 配置
 */
public class HAConfig {
    private final String url;
    private final String token;
    private final String name;

    public HAConfig(String url, String token, String name) {
        this.url = url;
        this.token = token;
        this.name = name;
    }

    public String getUrl() { return url; }
    public String getToken() { return token; }
    public String getName() { return name; }
}