package com.soundbridge.transfer;

import com.soundbridge.matching.MatchResult;
import com.soundbridge.matching.MatchingService;
import com.soundbridge.matching.NormalizedTrack;
import com.soundbridge.provider.ProviderRegistry;
import com.soundbridge.provider.StreamingProviderAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runs a transfer in the background: read source tracks, match each one, create the target
 * playlist and add the matches. Deliberately not @Transactional: almost all the time is spent in
 * provider HTTP calls, so each save commits on its own and progress is visible while it runs.
 */
@Component
public class TransferRunner {

    private static final Logger log = LoggerFactory.getLogger(TransferRunner.class);
    /** Track rows are batch-inserted this many at a time, and job progress is saved with them. */
    static final int FLUSH_EVERY = 25;

    private final TransferJobRepository jobs;
    private final TransferTrackRepository tracks;
    private final ProviderRegistry providers;
    private final MatchingService matching;

    public TransferRunner(TransferJobRepository jobs, TransferTrackRepository tracks,
                          ProviderRegistry providers, MatchingService matching) {
        this.jobs = jobs;
        this.tracks = tracks;
        this.providers = providers;
        this.matching = matching;
    }

    @Async
    public void runAsync(UUID jobId) {
        run(jobId);
    }

    void run(UUID jobId) {
        TransferJob job = jobs.findById(jobId).orElse(null);
        if (job == null || job.getStatus() != TransferJob.Status.PENDING) {
            log.warn("Transfer {} not found or already started; skipping", jobId);
            return;
        }
        String userId = job.getUserId();
        try {
            StreamingProviderAdapter source = providers.get(job.getSourceProvider());
            StreamingProviderAdapter target = providers.get(job.getTargetProvider());

            List<NormalizedTrack> sourceTracks = source.getPlaylistTracks(userId, job.getSourcePlaylistId());
            job.start(sourceTracks.size());
            job = jobs.save(job);

            List<String> matchedIds = new ArrayList<>();
            List<TransferTrack> pending = new ArrayList<>(FLUSH_EVERY);
            for (int i = 0; i < sourceTracks.size(); i++) {
                MatchResult result = matching.match(userId, sourceTracks.get(i), target);
                job.record(result.status());
                if (result.status() == MatchResult.Status.MATCHED) {
                    matchedIds.add(result.match().providerTrackId());
                }
                pending.add(TransferTrack.from(job.getId(), i, result));
                if (pending.size() == FLUSH_EVERY) {
                    job = flush(job, pending);
                }
            }
            job = flush(job, pending);

            if (!sourceTracks.isEmpty()) {
                String playlistId = target.createPlaylist(userId, job.getTargetPlaylistName(),
                        "Transferred from " + job.getSourceProvider() + " by SoundBridge");
                job.setTargetPlaylistId(playlistId);
                job = jobs.save(job); // saved before adding, so a failed add still leaves a resolvable playlist id
                if (!matchedIds.isEmpty()) {
                    target.addTracks(userId, playlistId, matchedIds);
                }
            }
            job.complete();
            jobs.save(job);
        } catch (RuntimeException e) {
            log.error("Transfer {} failed", jobId, e);
            job.fail(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            jobs.save(job);
        }
    }

    private TransferJob flush(TransferJob job, List<TransferTrack> pending) {
        if (!pending.isEmpty()) {
            tracks.saveAll(pending);
            pending.clear();
        }
        return jobs.save(job);
    }
}
