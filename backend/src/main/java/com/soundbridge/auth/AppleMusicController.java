package com.soundbridge.auth;

import com.soundbridge.common.dto.Provider;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/apple")
public class AppleMusicController {

    private final AppleDeveloperTokenService developerTokenService;
    private final UserProviderCredentialRepository repository;
    private final TokenVaultService tokenVault;

    public AppleMusicController(AppleDeveloperTokenService developerTokenService,
                                 UserProviderCredentialRepository repository,
                                 TokenVaultService tokenVault) {
        this.developerTokenService = developerTokenService;
        this.repository = repository;
        this.tokenVault = tokenVault;
    }

    /** Frontend calls this to get the token it hands to MusicKit.configure(). */
    @GetMapping("/developer-token")
    public Map<String, String> getDeveloperToken() {
        return Map.of("developerToken", developerTokenService.getDeveloperToken());
    }

    public record MusicUserTokenRequest(@NotBlank String musicUserToken) {}

    /** Frontend calls this after MusicKit.authorize() succeeds. */
    @PostMapping("/music-user-token")
    public void storeMusicUserToken(Authentication authentication, @RequestBody MusicUserTokenRequest req) {
        String userId = authentication.getName();

        UserProviderCredential cred = repository
                .findByUserIdAndProvider(userId, Provider.APPLE_MUSIC)
                .orElse(UserProviderCredential.builder()
                        .userId(userId)
                        .provider(Provider.APPLE_MUSIC)
                        .build());

        cred.setAccessToken(tokenVault.encrypt(req.musicUserToken()));
        cred.setTokenType("MusicUserToken");
        cred.setExpiresAt(null); // Apple tokens don't have a fixed server-communicated expiry
        repository.save(cred);
    }
}