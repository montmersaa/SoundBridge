package com.soundbridge.auth;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.FileReader;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Service
public class AppleDeveloperTokenService {

    private final String teamId;
    private final String keyId;
    private final PrivateKey privateKey;

    private volatile String cachedToken;
    private volatile Instant cachedExpiry = Instant.EPOCH;

    public AppleDeveloperTokenService(
            @Value("${soundbridge.apple.team-id}") String teamId,
            @Value("${soundbridge.apple.key-id}") String keyId,
            @Value("${soundbridge.apple.private-key-path}") String privateKeyPath) throws Exception {
        this.teamId = teamId;
        this.keyId = keyId;
        this.privateKey = loadPrivateKey(privateKeyPath);
    }

    private ECPrivateKey loadPrivateKey(String path) throws Exception {
        String pem;
        try (FileReader reader = new FileReader(path)) {
            StringBuilder sb = new StringBuilder();
            int c;
            while ((c = reader.read()) != -1) sb.append((char) c);
            pem = sb.toString();
        }
        String cleaned = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        byte[] decoded = Base64.getDecoder().decode(cleaned);
        KeyFactory kf = KeyFactory.getInstance("EC");
        return (ECPrivateKey) kf.generatePrivate(new PKCS8EncodedKeySpec(decoded));
    }

    /** Apple allows up to 6 months; cache and reissue a day early for safety. */
    public synchronized String getDeveloperToken() {
        if (cachedToken != null && Instant.now().isBefore(cachedExpiry)) {
            return cachedToken;
        }

        Instant now = Instant.now();
        Instant expiry = now.plus(Duration.ofDays(179)); // just under 6 months

        Map<String, Object> header = new HashMap<>();
        header.put("alg", "ES256");
        header.put("kid", keyId);

        cachedToken = Jwts.builder()
                .setHeaderParams(header)
                .setIssuer(teamId)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(expiry))
                .signWith(privateKey, SignatureAlgorithm.ES256)
                .compact();
        cachedExpiry = expiry.minus(Duration.ofDays(1));

        return cachedToken;
    }
}