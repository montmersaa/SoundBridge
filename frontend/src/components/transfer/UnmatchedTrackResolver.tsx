import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { resolveTrack } from '../../services/transferService';
import { errorMessage } from '../../services/api';
import type { TrackLine } from '../../types/track';
import type { ResolveTrackRequest } from '../../types/transfer';
import { formatDuration, formatScore } from '../../utils/formatters';

/** One review item: pick a candidate, paste a track id found by hand, or skip it. */
export function UnmatchedTrackResolver({ jobId, track }: { jobId: string; track: TrackLine }) {
  const queryClient = useQueryClient();
  const [choice, setChoice] = useState<string>(track.candidates[0]?.trackId ?? '');
  const [manualId, setManualId] = useState('');

  const mutation = useMutation({
    mutationFn: (req: ResolveTrackRequest) => resolveTrack(jobId, track.id, req),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['report', jobId] }),
  });

  const pickedId = manualId.trim() || choice;

  return (
    <li className="card resolver">
      <div className="source">
        <strong>{track.sourceTitle}</strong>
        <span className="muted">
          {track.sourceArtists} · {formatDuration(track.sourceDurationMs)}
        </span>
      </div>

      {track.candidates.length > 0 ? (
        <fieldset>
          <legend className="muted small">Closest matches</legend>
          {track.candidates.map((c) => (
            <label key={c.trackId} className="candidate">
              <input
                type="radio"
                name={`cand-${track.id}`}
                value={c.trackId}
                checked={!manualId && choice === c.trackId}
                onChange={() => {
                  setChoice(c.trackId);
                  setManualId('');
                }}
              />
              <span>
                {c.title} <span className="muted">— {c.artists} · {formatDuration(c.durationMs)}</span>
              </span>
              <span className="score">{formatScore(c.score)}</span>
            </label>
          ))}
        </fieldset>
      ) : (
        <p className="muted small">No close matches found.</p>
      )}

      <label className="manual">
        <span className="muted small">Or paste a track id from the target service</span>
        <input value={manualId} onChange={(e) => setManualId(e.target.value)} placeholder="Track id" />
      </label>

      <div className="actions">
        <button
          type="button"
          disabled={!pickedId || mutation.isPending}
          onClick={() => mutation.mutate({ targetTrackId: pickedId, skip: false })}
        >
          {mutation.isPending ? 'Adding…' : 'Add to playlist'}
        </button>
        <button
          type="button"
          className="secondary"
          disabled={mutation.isPending}
          onClick={() => mutation.mutate({ targetTrackId: null, skip: true })}
        >
          Skip
        </button>
      </div>
      {mutation.error && <p className="error-text">{errorMessage(mutation.error)}</p>}
    </li>
  );
}
