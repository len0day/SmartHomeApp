package com.aiforkids.smarthome.data.api;

import com.aiforkids.smarthome.domain.model.*;
import java.util.List;
import java.util.Map;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.*;

/**
 * Direct HA API - connects to Home Assistant without backend.
 */
public interface HADirectService {
    // Auth
    @POST("api/auth/token")
    Call<ResponseBody> login(@Body Map<String, Object> data);

    // States
    @GET("api/states")
    Call<List<Map<String, Object>>> getStates();

    @GET("api/states/{entityId}")
    Call<Map<String, Object>> getState(@Path("entityId") String entityId);

    // Config entries
    @GET("api/config/config_entries/entry")
    Call<List<Map<String, Object>>> getConfigEntries();

    @DELETE("api/config/config_entries/entry/{entryId}")
    Call<ResponseBody> deleteConfigEntry(@Path("entryId") String entryId);

    // Config flows
    @POST("api/config/config_entries/flow")
    Call<Map<String, Object>> initConfigFlow(@Body Map<String, Object> data);

    @GET("api/config/config_entries/flow/{flowId}")
    Call<Map<String, Object>> getConfigFlow(@Path("flowId") String flowId);

    @POST("api/config/config_entries/flow/{flowId}")
    Call<Map<String, Object>> submitConfigFlow(@Path("flowId") String flowId, @Body Map<String, Object> data);

    @DELETE("api/config/config_entries/flow/{flowId}")
    Call<ResponseBody> deleteConfigFlow(@Path("flowId") String flowId);

    // Services
    @POST("api/services/{domain}/{service}")
    Call<List<Map<String, Object>>> callService(@Path("domain") String domain, @Path("service") String service, @Body Map<String, Object> data);

    // Area registry
    @GET("api/config/area_registry/list")
    Call<List<Map<String, Object>>> getAreas();

    // Device registry
    @GET("api/config/device_registry/list")
    Call<List<Map<String, Object>>> getDevices();

    // Entity registry
    @GET("api/config/entity_registry/list")
    Call<List<Map<String, Object>>> getEntities();
}