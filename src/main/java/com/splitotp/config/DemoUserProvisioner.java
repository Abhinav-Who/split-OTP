package com.splitotp.config;

import com.splitotp.user.entity.User;
import com.splitotp.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class DemoUserProvisioner implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String username;
    private final String password;
    private final String email;
    private final String phone;

    public DemoUserProvisioner(UserRepository users, PasswordEncoder passwords,
                               @Value("${splitotp.demo.username}") String username,
                               @Value("${splitotp.demo.password}") String password,
                               @Value("${splitotp.demo.email}") String email,
                               @Value("${splitotp.demo.phone}") String phone) {
        this.users = users;
        this.passwords = passwords;
        this.username = username;
        this.password = password;
        this.email = email;
        this.phone = phone;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.isEmpty() && email.isEmpty() && phone.isEmpty()) {
            return;
        }
        if (username.isBlank() || username.length() > 100 || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72
                || email.length() > 255 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || !phone.matches("\\+[1-9][0-9]{7,14}")) {
            throw new IllegalStateException("Provide a valid demo username, password, email and E.164 phone number.");
        }
        if (users.findByUsername(username).isEmpty()) {
            users.save(new User(username, passwords.encode(password), email, phone));
        }
    }
}
