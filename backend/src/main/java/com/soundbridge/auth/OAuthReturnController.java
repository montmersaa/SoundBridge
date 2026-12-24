package com.soundbridge.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/**
 * Where the browser ends up after linking a provider. Spring's OAuth2AuthorizationCodeGrantFilter
 * handles the callback (code + state), stores the tokens, then redirects to the same callback path
 * without those parameters (with ?error=... if the user declined). Nothing served that path, so the
 * user saw a 404; this sends them back to the app instead.
 */
@RestController
public class OAuthReturnController {

    private final String frontendUrl;

    public OAuthReturnController(@Value("${soundbridge.frontend-url:http://127.0.0.1:5173}") String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    @GetMapping("/login/oauth2/code/{registrationId}")
    public ResponseEntity<Void> backToApp(@PathVariable String registrationId,
                                          @RequestParam(required = false) String error) {
        UriComponentsBuilder target = UriComponentsBuilder.fromUriString(frontendUrl).path("/");
        if (error != null) {
            target.queryParam("link_error", error).queryParam("provider", registrationId);
        } else {
            target.queryParam("linked", registrationId);
        }
        URI location = target.encode().build().toUri();
        return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, location.toString()).build();
    }
}
