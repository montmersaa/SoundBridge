package com.soundbridge.auth;

import com.soundbridge.common.dto.Provider;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthStatusController {

    private final UserProviderCredentialRepository repository;

    public AuthStatusController(UserProviderCredentialRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/status")
    public List<Map<String, Object>> status(Authentication authentication) {
        String userId = authentication.getName();
        return repository.findByUserId(userId).stream()
                .map(c -> Map.<String, Object>of(
                        "provider", c.getProvider(),
                        "connected", true,
                        "expiresAt", c.getExpiresAt() == null ? "n/a" : c.getExpiresAt()))
                .toList();
    }

    @DeleteMapping("/{provider}")
    public void disconnect(Authentication authentication, @PathVariable Provider provider) {
        repository.deleteByUserIdAndProvider(authentication.getName(), provider);
    }
}