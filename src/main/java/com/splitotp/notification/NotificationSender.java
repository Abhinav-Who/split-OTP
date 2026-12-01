package com.splitotp.notification;

@FunctionalInterface
public interface NotificationSender {
    void send(OtpDelivery delivery) throws DeliveryException;
}
