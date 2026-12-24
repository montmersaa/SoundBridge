package com.soundbridge.transfer;

import com.soundbridge.matching.MatchResult;
import com.soundbridge.matching.MatchingService;
import com.soundbridge.matching.NormalizedTrack;
import com.soundbridge.notification.NotificationService;
import com.soundbridge.provider.ProviderRegistry;
import com.soundbridge.provider.StreamingProviderAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.soundbridge.notification.NotificationService.TRANSFERS_QUEUE;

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
    private static final String JOB_401_MESSAGE =
            "The music service rejected the login. Reconnect the account and start the transfer again.";

    private final TransferJobRepository jobs;
    private final TransferTrackRepository tracks;
    private final ProviderRegistry providers;
    private final MatchingService matching;
    private final NotificationService notifications;

    public TransferRunner(TransferJobRepository jobs, TransferTrackRepository tracks,
                          ProviderRegistry providers, MatchingService matching,
                          NotificationService notifications) {
        this.jobs = jobs;
        this.tracks = tracks;
        this.providers = providers;
        this.matching = matching;
        this.notifications = notifications;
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
            push(job);

            List<String> matchedIds = new ArrayList<>();
            List<TransferTrack> pending = new ArrayList<>(FLUSH_EVERY);
            for (int i = 0; i < sourceTracks.size(); i++) {
                MatchResult result = matching.match(userId, sourceTracks.get(i), target);
                job.record(result.status());
                if (result.status() == MatchResult.Status.MATCHED) {
                    matchedIds.add(result.match().providerTrackId());
                }
                pending.add(TransferTrack.from(job.getId(), i, result));
                push(job); // per track: the push is in-memory and cheap; the DB write is batched below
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
            push(jobs.save(job));
        } catch (RuntimeException e) {
            log.error("Transfer {} failed", jobId, e);
            job.fail(failureMessage(e));
            push(jobs.save(job));
        }
    }

    /** Never pass a provider's response body to the user; it's in the log above. */
    static String failureMessage(RuntimeException e) {
        if (e instanceof RestClientResponseException http) {
            return http.getStatusCode().value() == 401
                    ? JOB_401_MESSAGE
                    : "The music service returned an error (" + http.getStatusCode().value() + ").";
        }
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    private void push(TransferJob job) {
        notifications.sendToUser(job.getUserId(), TRANSFERS_QUEUE, TransferDtos.TransferJobResponse.of(job));
    }

    private TransferJob flush(TransferJob job, List<TransferTrack> pending) {
        if (!pending.isEmpty()) {
            tracks.saveAll(pending);
            pending.clear();
        }
        return jobs.save(job);
    }
}
