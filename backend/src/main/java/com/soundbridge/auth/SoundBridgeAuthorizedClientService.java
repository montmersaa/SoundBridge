package com.soundbridge.auth;

import com.soundbridge.common.dto.Provider;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class SoundBridgeAuthorizedClientService implements OAuth2AuthorizedClientService {

    private final UserProviderCredentialRepository repository;
    private final ClientRegistrationRepository clientRegistrationRepository;
    private final TokenVaultService tokenVault;

    public SoundBridgeAuthorizedClientService(UserProviderCredentialRepository repository,
                                               ClientRegistrationRepository clientRegistrationRepository,
                                               TokenVaultService tokenVault) {
        this.repository = repository;
        this.clientRegistrationRepository = clientRegistrationRepository;
        this.tokenVault = tokenVault;
    }

    private Provider toProvider(String registrationId) {
        return switch (registrationId) {
            case "spotify" -> Provider.SPOTIFY;
            case "google" -> Provider.YOUTUBE_MUSIC;
            default -> throw new IllegalArgumentException("Unknown registration: " + registrationId);
        };
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String clientRegistrationId, String principalName) {
        Provider provider = toProvider(clientRegistrationId);
        return repository.findByUserIdAndProvider(principalName, provider)
                .map(cred -> {
                    ClientRegistration registration = clientRegistrationRepository.findByRegistrationId(clientRegistrationId);
                    OAuth2AccessToken accessToken = new OAuth2AccessToken(
                            OAuth2AccessToken.TokenType.BEARER,
                            tokenVault.decrypt(cred.getAccessToken()),
                            cred.getCreatedAt(),
                            cred.getExpiresAt());
                    OAuth2RefreshToken refreshToken = cred.getRefreshToken() != null
                            ? new OAuth2RefreshToken(tokenVault.decrypt(cred.getRefreshToken()), cred.getCreatedAt())
                            : null;
                    return (T) new OAuth2AuthorizedClient(registration, principalName, accessToken, refreshToken);
                })
                .orElse(null);
    }

    @Override
    @Transactional
    public void saveAuthorizedClient(OAuth2AuthorizedClient authorizedClient, Authentication principal) {
        Provider provider = toProvider(authorizedClient.getClientRegistration().getRegistrationId());
        String userId = principal.getName(); // our internal SoundBridge user id

        UserProviderCredential cred = repository.findByUserIdAndProvider(userId, provider)
                .orElse(UserProviderCredential.builder().userId(userId).provider(provider).build());

        OAuth2AccessToken accessToken = authorizedClient.getAccessToken();
        cred.setAccessToken(tokenVault.encrypt(accessToken.getTokenValue()));
        cred.setTokenType(accessToken.getTokenType().getValue());
        cred.setExpiresAt(accessToken.getExpiresAt());
        cred.setScopes(String.join(",", accessToken.getScopes()));

        if (authorizedClient.getRefreshToken() != null) {
            cred.setRefreshToken(tokenVault.encrypt(authorizedClient.getRefreshToken().getTokenValue()));
        }

        repository.save(cred);
    }

    @Override
    @Transactional
    public void removeAuthorizedClient(String clientRegistrationId, String principalName) {
        repository.deleteByUserIdAndProvider(principalName, toProvider(clientRegistrationId));
    }
}