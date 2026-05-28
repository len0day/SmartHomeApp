package com.aiforkids.smarthome.data.api;

import java.util.Map;

public class XiaomiInstallResponse {
    private boolean success;
    private String message;
    private String version;

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public String getVersion() { return version; }
}