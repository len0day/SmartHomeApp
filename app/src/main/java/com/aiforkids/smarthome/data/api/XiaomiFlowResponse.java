package com.aiforkids.smarthome.data.api;

import com.google.gson.annotations.SerializedName;

import java.util.List;
import java.util.Map;

public class XiaomiFlowResponse {
    @SerializedName("flow_id")
    private String flowId;

    @SerializedName("step_id")
    private String stepId;

    private String handler;
    private String title;
    private String description;

    @SerializedName("data_schema")
    private List<Map<String, Object>> dataSchema;

    private Map<String, String> errors;

    @SerializedName("description_placeholders")
    private Map<String, Object> descriptionPlaceholders;

    @SerializedName("last_step")
    private boolean lastStep;

    private String message;
    private String type;  // form, create_entry, abort, progress
    private Map<String, Object> data;
    private String error;
    private boolean success = true;

    // Getters
    public String getFlowId() { return flowId; }
    public String getStep() { return stepId; }
    public String getHandler() { return handler; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public List<Map<String, Object>> getDataSchema() { return dataSchema; }
    public Map<String, String> getErrors() { return errors; }
    public Map<String, Object> getDescriptionPlaceholders() { return descriptionPlaceholders; }
    public boolean isLastStep() { return lastStep; }
    public String getMessage() { return message; }
    public String getType() { return type; }
    public Map<String, Object> getData() { return data; }
    public String getError() { return error; }
    public void setFlowId(String v) { this.flowId = v; }
    public void setStepId(String v) { this.stepId = v; }
    public void setTitle(String v) { this.title = v; }
    public void setDescription(String v) { this.description = v; }
    public void setType(String v) { this.type = v; }
    public void setDataSchema(List<Map<String, Object>> v) { this.dataSchema = v; }
    public void setErrors(Map<String, String> v) { this.errors = v; }
    public void setLastStep(boolean v) { this.lastStep = v; }
    public void setSuccess(boolean s) { this.success = s; }

    // Convenience getters
    public boolean isSuccess() {
        // success is false if error field has content
        if (error != null && !error.isEmpty() && !"null".equals(error)) {
            return false;
        }
        // success is false if data has success=false
        if (data != null) {
            Object s = data.get("success");
            if (s != null && !"true".equals(String.valueOf(s))) {
                return false;
            }
        }
        // success is false if type is "abort"
        if ("abort".equals(type)) {
            return false;
        }
        // success is false if message contains "失败" or "错误"
        if (message != null && (message.contains("失败") || message.contains("错误") || message.contains("422"))) {
            return false;
        }
        return success;
    }
}