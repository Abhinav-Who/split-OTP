package com.splitotp.otp.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record VerificationRequest(JsonNode challengeId, JsonNode mobileOtp, JsonNode emailOtp) {
    public static String text(JsonNode value) {
        return value == null || !value.isTextual() ? null : value.textValue();
    }
}
