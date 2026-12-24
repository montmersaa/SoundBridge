package com.soundbridge.transfer;

import com.soundbridge.provider.ProviderRegistry;
import com.soundbridge.transfer.TransferDtos.CreateTransferRequest;
import com.soundbridge.transfer.TransferDtos.ResolveTrackRequest;
import com.soundbridge.transfer.TransferDtos.TrackLine;
import com.soundbridge.transfer.TransferDtos.TransferJobResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class TransferJobService {

    private static final String DEFAULT_PLAYLIST_NAME = "SoundBridge transfer";

    private final TransferJobRepository jobs;
    private final TransferTrackRepository tracks;
    private final ProviderRegistry providers;
    private final TransferRunner runner;

    public TransferJobService(TransferJobRepository jobs, TransferTrackRepository tracks,
                              ProviderRegistry providers, TransferRunner runner) {
        this.jobs = jobs;
        this.tracks = tracks;
        this.providers = providers;
        this.runner = runner;
    }

    /**
     * Saves the job, then hands it to the background runner. Not @Transactional on purpose:
     * the save must commit before the runner (another thread) looks the job up.
     */
    public TransferJobResponse create(String userId, CreateTransferRequest request) {
        requireSupported(request.sourceProvider());
        requireSupported(request.targetProvider());

        TransferJob job = new TransferJob();
        job.setUserId(userId);
        job.setSourceProvider(request.sourceProvider());
        job.setSourcePlaylistId(request.sourcePlaylistId());
        job.setSourcePlaylistName(request.sourcePlaylistName());
        job.setTargetProvider(request.targetProvider());
        job.setTargetPlaylistName(firstNonBlank(request.targetPlaylistName(), request.sourcePlaylistName(),
                DEFAULT_PLAYLIST_NAME));
        job = jobs.save(job);

        runner.runAsync(job.getId());
        return TransferJobResponse.of(job);
    }

    @Transactional(readOnly = true)
    public List<TransferJobResponse> list(String userId) {
        return jobs.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream().map(TransferJobResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public TransferJobResponse get(String userId, UUID jobId) {
        return TransferJobResponse.of(owned(userId, jobId));
    }

    @Transactional(readOnly = true)
    public TransferReport report(String userId, UUID jobId) {
        TransferJob job = owned(userId, jobId);
        return TransferReport.of(job, tracks.findByJobIdOrderByPosition(jobId));
    }

    /**
     * Manual resolution of a review or unmatched track. Not @Transactional: adding to the target
     * playlist is a remote call, and it must succeed before the row is marked resolved.
     */
    public TrackLine resolve(String userId, UUID jobId, UUID trackId, ResolveTrackRequest request) {
        TransferJob job = owned(userId, jobId);
        TransferTrack track = tracks.findByIdAndJobId(trackId, jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Track " + trackId + " not found"));
        if (!track.awaitsUser()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Track is already " + track.getStatus());
        }

        if (request.skip()) {
            track.skip();
        } else {
            if (request.targetTrackId() == null || request.targetTrackId().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Give targetTrackId or skip=true");
            }
            if (job.getTargetPlaylistId() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Target playlist does not exist yet");
            }
            providers.get(job.getTargetProvider())
                    .addTracks(userId, job.getTargetPlaylistId(), List.of(request.targetTrackId()));
            track.resolve(request.targetTrackId());
        }
        return TrackLine.of(tracks.save(track));
    }

    private TransferJob owned(String userId, UUID jobId) {
        // Someone else's job is reported as not found, so job ids can't be probed.
        return jobs.findByIdAndUserId(jobId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transfer " + jobId + " not found"));
    }

    private void requireSupported(com.soundbridge.common.dto.Provider provider) {
        if (providers.find(provider).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, provider + " is not supported yet");
        }
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }
}
