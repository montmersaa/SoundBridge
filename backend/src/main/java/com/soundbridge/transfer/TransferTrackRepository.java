package com.soundbridge.transfer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferTrackRepository extends JpaRepository<TransferTrack, UUID> {

    /** Backed by uk_transfer_track_job_position. */
    List<TransferTrack> findByJobIdOrderByPosition(UUID jobId);

    /** Primary-key lookup; job_id is checked so a track can't be reached through someone else's job. */
    Optional<TransferTrack> findByIdAndJobId(UUID id, UUID jobId);
}
