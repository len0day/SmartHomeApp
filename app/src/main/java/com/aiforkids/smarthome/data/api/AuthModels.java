package com.aiforkids.smarthome.data.api;

import com.google.gson.annotations.SerializedName;

/**
 * Auth request/response models
 */
public class AuthModels {
    public static class LoginRequest {
        @SerializedName("username")
        private String username;
        @SerializedName("password")
        private String password;

        public LoginRequest(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    public static class LoginResponse {
        @SerializedName("token")
        private String token;
        @SerializedName("access_token")
        private String accessToken;

        public String getToken() {
            return token != null ? token : accessToken;
        }
    }

    public static class ErrorResponse {
        @SerializedName("detail")
        private String detail;

        public String getDetail() {
            return detail;
        }
    }
}