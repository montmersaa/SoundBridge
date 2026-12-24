-- One row per playlist transfer, and one row per source track with its match outcome.
-- New tables only: nothing reads them yet, so no expand/contract staging is needed.
CREATE TABLE transfer_job (
    id                   uuid         PRIMARY KEY,
    user_id              varchar(255) NOT NULL,
    source_provider      varchar(32)  NOT NULL,
    source_playlist_id   varchar(255) NOT NULL,
    source_playlist_name varchar(512),
    target_provider      varchar(32)  NOT NULL,
    target_playlist_id   varchar(255),
    target_playlist_name varchar(512) NOT NULL,
    status               varchar(32)  NOT NULL,
    total_tracks         integer      NOT NULL DEFAULT 0,
    processed_tracks     integer      NOT NULL DEFAULT 0,
    matched_count        integer      NOT NULL DEFAULT 0,
    review_count         integer      NOT NULL DEFAULT 0,
    unmatched_count      integer      NOT NULL DEFAULT 0,
    error_message        text,
    created_at           timestamptz  NOT NULL,
    started_at           timestamptz,
    finished_at          timestamptz
);

-- "My transfers, newest first"
CREATE INDEX ix_transfer_job_user_created ON transfer_job (user_id, created_at DESC);

CREATE TABLE transfer_track (
    id                 uuid             PRIMARY KEY,
    job_id             uuid             NOT NULL REFERENCES transfer_job (id) ON DELETE CASCADE,
    position           integer          NOT NULL,
    source_track_id    varchar(255),
    source_title       varchar(1024),
    source_artists     varchar(1024),
    source_album       varchar(1024),
    source_duration_ms bigint           NOT NULL DEFAULT 0,
    source_isrc        varchar(32),
    status             varchar(32)      NOT NULL,
    method             varchar(16)      NOT NULL,
    score              double precision NOT NULL DEFAULT 0,
    target_track_id    varchar(255),
    target_title       varchar(1024),
    target_artists     varchar(1024),
    candidates         jsonb,
    CONSTRAINT uk_transfer_track_job_position UNIQUE (job_id, position)
);

-- Report and review queue: "tracks of job X with status Y". The unique index above covers job-only reads.
CREATE INDEX ix_transfer_track_job_status ON transfer_track (job_id, status);
