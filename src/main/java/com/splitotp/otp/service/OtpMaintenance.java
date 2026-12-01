package com.splitotp.otp.service;

import com.splitotp.user.repository.UserRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class OtpMaintenance {
    private final UserRepository users;
    private final OtpTransactions transactions;

    OtpMaintenance(UserRepository users, OtpTransactions transactions) {
        this.users = users;
        this.transactions = transactions;
    }

    @Scheduled(initialDelay = 60_000, fixedDelay = 60_000)
    void expireAndPrune() {
        for (long userId : users.findAllIds()) {
            transactions.maintain(userId);
        }
    }
}
