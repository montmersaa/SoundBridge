package com.soundbridge.transfer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferJobRepository extends JpaRepository<TransferJob, UUID> {

    Optional<TransferJob> findByIdAndUserId(UUID id, String userId);

    /** Backed by ix_transfer_job_user_created. */
    List<TransferJob> findTop50ByUserIdOrderByCreatedAtDesc(String userId);
}
