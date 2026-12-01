package com.splitotp.auth.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
public class DashboardController {
    @GetMapping("/api/dashboard")
    Dashboard dashboard(Principal principal) {
        return new Dashboard(principal.getName(), "Authentication successful");
    }

    record Dashboard(String username, String message) {
    }
}
