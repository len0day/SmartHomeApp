package com.aiforkids.smarthome.data.api;

import com.aiforkids.smarthome.domain.model.*;
import java.util.List;
import java.util.Map;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.*;

public interface HAService {
    // Auth API - login returns wrapped response {success, data: {token}}
    @POST("v1/auth/login")
    Call<ApiResponse<Map<String, Object>>> login(@Body LoginRequest request);

    // Smart Home API (backend routes at /v1/smart-home/...)
    @GET("v1/smart-home/status")
    Call<HAStatusResponse> getHAStatus();

    @GET("v1/smart-home/discover")
    Call<DiscoverResponse> discoverDevices();

    @GET("v1/smart-home/devices")
    Call<DeviceListResponse> getDevices();

    @POST("v1/smart-home/devices")
    Call<ApiResponse<Map<String, Object>>> bindDevice(@Body BindRequest request);

    @PUT("v1/smart-home/devices/{id}")
    Call<ApiResponse<BoundDevice>> updateDevice(@Path("id") String id, @Body UpdateDeviceRequest request);

    @DELETE("v1/smart-home/devices/{id}")
    Call<ApiResponse<Void>> unbindDevice(@Path("id") String id);

    @GET("v1/smart-home/devices/{id}/state")
    Call<DeviceStateResponse> getDeviceState(@Path("id") String id);

    @POST("v1/smart-home/devices/{id}/control")
    Call<ControlResponse> controlDevice(@Path("id") String id, @Body ControlRequest request);

    @GET("v1/smart-home/rooms")
    Call<RoomListResponse> getRooms();

    // Xiaomi API
    @GET("v1/smart-home/xiaomi/status")
    Call<XiaomiStatusResponse> getXiaomiStatus();

    @POST("v1/smart-home/xiaomi/install")
    Call<XiaomiInstallResponse> installXiaomi();

    @POST("v1/smart-home/xiaomi/config-flow")
    Call<XiaomiFlowResponse> startXiaomiConfigFlow();

    @GET("v1/smart-home/xiaomi/config-flow/{flowId}")
    Call<XiaomiFlowResponse> getXiaomiConfigFlow(@Path("flowId") String flowId);

    @POST("v1/smart-home/xiaomi/config-flow/{flowId}")
    Call<XiaomiFlowResponse> submitXiaomiConfigFlow(@Path("flowId") String flowId, @Body Map<String, Object> userInput);

    @DELETE("v1/smart-home/xiaomi/config-flow/{flowId}")
    Call<ApiResponse<Void>> deleteXiaomiConfigFlow(@Path("flowId") String flowId);

    @DELETE("v1/smart-home/xiaomi/unbind")
    Call<ApiResponse<Void>> unbindXiaomi();
}