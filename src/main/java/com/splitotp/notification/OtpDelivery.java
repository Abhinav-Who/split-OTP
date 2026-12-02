package com.splitotp.notification;

import com.splitotp.otp.model.OtpPolicy;

import java.time.Instant;

public record OtpDelivery(String challengeId, String destination, String portion, Instant expiresAt) {
    public static void sendSplit(NotificationSender smsSender, NotificationSender emailSender,
                                 String id, String phone, String email, String otp, Instant expiresAt) throws DeliveryException {
        smsSender.send(new OtpDelivery(id, phone, otp.substring(0, OtpPolicy.PORTION_LENGTH), expiresAt));
        emailSender.send(new OtpDelivery(id, email, otp.substring(OtpPolicy.PORTION_LENGTH), expiresAt));
    }

    @Override
    public String toString() {
        return "OtpDelivery[challengeId=" + challengeId + "]";
    }
}
