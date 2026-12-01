package com.splitotp.otp.controller;

import com.splitotp.auth.dto.AuthStatus;
import com.splitotp.auth.service.OtpSessionFlow;
import com.splitotp.otp.dto.VerificationRequest;
import com.splitotp.otp.dto.VerificationResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/otp")
public class OtpController {
    private final OtpSessionFlow flow;

    public OtpController(OtpSessionFlow flow) {
        this.flow = flow;
    }

    @PostMapping("/verify")
    VerificationResponse verify(@RequestBody VerificationRequest submission, HttpServletRequest request,
                                HttpServletResponse response) {
        flow.verify(request, response, VerificationRequest.text(submission.challengeId()),
                VerificationRequest.text(submission.mobileOtp()), VerificationRequest.text(submission.emailOtp()));
        return new VerificationResponse("AUTHENTICATED", "Authentication successful");
    }

    @PostMapping("/resend")
    AuthStatus resend(HttpServletRequest request) {
        return flow.resend(request);
    }
}
