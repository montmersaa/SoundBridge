package com.soundbridge.auth;

import org.jasypt.encryption.StringEncryptor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
public class TokenVaultService {

    private final StringEncryptor encryptor;

    public TokenVaultService(@Qualifier("jasyptStringEncryptor") StringEncryptor encryptor) {
        this.encryptor = encryptor;
    }

    public String encrypt(String plain) {
        if (plain == null) return null;
        return encryptor.encrypt(plain);
    }

    public String decrypt(String cipher) {
        if (cipher == null) return null;
        return encryptor.decrypt(cipher);
    }
}