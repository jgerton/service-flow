package com.jon.serviceflow.auth.api;

public record AccessTokenResponse(String accessToken, String tokenType, long expiresIn) {

    public AccessTokenResponse(String accessToken, long expiresIn) {
        this(accessToken, "Bearer", expiresIn);
    }
}
