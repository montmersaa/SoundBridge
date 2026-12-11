package com.soundbridge.auth;

import com.soundbridge.common.dto.Provider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.client.*;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class TokenRefreshScheduler {

    private static final Logger log = LoggerFactory.getLogger(TokenRefreshScheduler.class);

    private final UserProviderCredentialRepository repository;
    private final OAuth2AuthorizedClientManager authorizedClientManager;

    public TokenRefreshScheduler(UserProviderCredentialRepository repository,
                                  OAuth2AuthorizedClientManager authorizedClientManager) {
        this.repository = repository;
        this.authorizedClientManager = authorizedClientManager;
    }

    /** Every 15 minutes, refresh any Spotify/Google token expiring within the next 10 minutes. */
    @Scheduled(fixedRate = 15 * 60 * 1000)
    public void refreshExpiringSoon() {
        Instant threshold = Instant.now().plus(10, ChronoUnit.MINUTES);

        List<UserProviderCredential> expiring = repository.findAll().stream()
                .filter(c -> c.getProvider() != Provider.APPLE_MUSIC)
                .filter(c -> c.getExpiresAt() != null && c.getExpiresAt().isBefore(threshold))
                .toList();

        for (UserProviderCredential cred : expiring) {
            String registrationId = cred.getProvider() == Provider.SPOTIFY ? "spotify" : "google";
            try {
                OAuth2AuthorizeRequest request = OAuth2AuthorizeRequest
                        .withClientRegistrationId(registrationId)
                        .principal(cred.getUserId())
                        .build();
                authorizedClientManager.authorize(request); // triggers refresh + save via our service
                log.info("Refreshed {} token for user {}", cred.getProvider(), cred.getUserId());
            } catch (Exception e) {
                log.warn("Failed to refresh {} token for user {}: {}", cred.getProvider(), cred.getUserId(), e.getMessage());
            }
        }
    }
}