package com.earrings.authservice.config;

import com.earrings.authservice.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Nightly housekeeping for the `auth` table.
 *
 * Without this, every row ever created would stay forever. The filter only
 * checks whether a session is *live*, so expired rows are harmless -- they
 * just waste space.
 */
@Component
public class AuthCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(AuthCleanupScheduler.class);

    private final AuthService authService;

    public AuthCleanupScheduler(AuthService authService) {
        this.authService = authService;
    }

    @Scheduled(cron = "0 15 3 * * *")   // 03:15 every day, server time
    public void purgeExpired() {
        try {
            authService.purgeExpiredSessions();
        } catch (Exception ex) {
            // A failed cleanup must never kill the scheduler thread.
            log.warn("Session cleanup failed: {}", ex.getMessage());
        }
    }
}
