package com.soundbridge.provider;

import com.soundbridge.common.dto.PlaylistSummary;
import com.soundbridge.common.dto.Provider;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** The user's playlists on one provider, for the "pick a playlist" screen. */
@RestController
@RequestMapping("/api/providers")
public class PlaylistController {

    private final ProviderRegistry providers;

    public PlaylistController(ProviderRegistry providers) {
        this.providers = providers;
    }

    @GetMapping("/{provider}/playlists")
    public List<PlaylistSummary> playlists(Authentication auth, @PathVariable Provider provider) {
        StreamingProviderAdapter adapter = providers.find(provider)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, provider + " is not supported yet"));
        try {
            return adapter.getPlaylists(auth.getName());
        } catch (IllegalStateException e) { // adapters throw this when the account isn't linked
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage());
        }
    }
}
