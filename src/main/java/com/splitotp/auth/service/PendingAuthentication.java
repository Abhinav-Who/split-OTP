package com.splitotp.auth.service;

import java.io.Serializable;

public record PendingAuthentication(long userId, String username, String challengeId) implements Serializable {
}
