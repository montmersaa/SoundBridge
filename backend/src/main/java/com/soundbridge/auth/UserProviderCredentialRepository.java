package com.soundbridge.auth;

import com.soundbridge.common.dto.Provider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserProviderCredentialRepository extends JpaRepository<UserProviderCredential, UUID> {
    Optional<UserProviderCredential> findByUserIdAndProvider(String userId, Provider provider);
    List<UserProviderCredential> findByUserId(String userId);
    void deleteByUserIdAndProvider(String userId, Provider provider);
}