package com.splitotp.notification.email;

import com.splitotp.notification.DeliveryException;
import com.splitotp.notification.NotificationSender;
import com.splitotp.notification.OtpDelivery;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

public class SmtpSender implements NotificationSender {
    private final JavaMailSender mail;
    private final String from;

    public SmtpSender(JavaMailSender mail, String from) {
        this.mail = mail;
        this.from = from;
    }

    @Override
    public void send(OtpDelivery delivery) throws DeliveryException {
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(delivery.destination());
        message.setSubject("Your Split OTP email code");
        message.setText("Email code: " + delivery.portion() + "\nEnter this code only on the Split OTP verification screen.");
        try {
            mail.send(message);
        } catch (MailException failure) {
            throw new DeliveryException("SMTP did not accept the message.");
        }
    }
}
