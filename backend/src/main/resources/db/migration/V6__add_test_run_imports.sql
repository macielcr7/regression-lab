CREATE TABLE test_run_imports (
    id uuid PRIMARY KEY,
    run_id uuid NOT NULL REFERENCES test_runs (id),
    file_name varchar(255) NOT NULL CHECK (length(file_name) > 0),
    build_url varchar(500),
    fingerprint char(64) NOT NULL,
    report_xml bytea CHECK (octet_length(report_xml) BETWEEN 1 AND 5242880),
    expected_revisions jsonb NOT NULL,
    processing_event_id uuid NOT NULL,
    status varchar(24) NOT NULL CHECK (status IN
        ('QUEUED', 'PROCESSING', 'RETRY_SCHEDULED', 'COMPLETED', 'REJECTED', 'FAILED')),
    processing_attempts smallint NOT NULL CHECK (processing_attempts BETWEEN 0 AND 4),
    submitted_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    next_retry_at timestamptz,
    finished_at timestamptz,
    totals jsonb,
    error_code varchar(40),
    CHECK ((status = 'QUEUED') = (processing_attempts = 0)),
    CHECK ((status = 'RETRY_SCHEDULED') = (next_retry_at IS NOT NULL)),
    CHECK ((status = 'COMPLETED') = (totals IS NOT NULL)),
    CHECK ((status IN ('REJECTED', 'FAILED')) = (error_code IS NOT NULL)),
    CHECK ((status IN ('COMPLETED', 'REJECTED', 'FAILED')) = (finished_at IS NOT NULL)),
    CHECK ((finished_at IS NULL) = (report_xml IS NOT NULL))
);

CREATE INDEX test_run_imports_by_submission ON test_run_imports (run_id, submitted_at DESC, id DESC);

ALTER TABLE test_run_attempts DROP CONSTRAINT test_run_attempts_origin_check;
ALTER TABLE test_run_attempts ADD COLUMN import_id uuid REFERENCES test_run_imports (id);
ALTER TABLE test_run_attempts ADD CONSTRAINT test_run_attempts_origin_check
    CHECK (origin IN ('MIGRATED', 'RECORDED', 'IMPORTED') AND (origin = 'IMPORTED') = (import_id IS NOT NULL));
ALTER TABLE test_run_attempts ADD CONSTRAINT test_run_attempts_unique_import_item UNIQUE (import_id, run_item_id);

CREATE TABLE test_run_import_entries (
    import_id uuid NOT NULL REFERENCES test_run_imports (id),
    position integer NOT NULL CHECK (position BETWEEN 1 AND 2000),
    class_name varchar(256),
    test_name varchar(256),
    source_status varchar(10) NOT NULL CHECK (source_status IN ('PASSED', 'FAILED', 'SKIPPED')),
    disposition varchar(16) NOT NULL CHECK (disposition IN
        ('APPLIED', 'SKIPPED', 'INVALID_IDENTITY', 'AMBIGUOUS', 'UNMATCHED', 'CONFLICT')),
    item_id uuid REFERENCES test_run_items (id),
    attempt_id uuid REFERENCES test_run_attempts (id),
    PRIMARY KEY (import_id, position),
    CHECK ((disposition IN ('APPLIED', 'CONFLICT')) = (item_id IS NOT NULL)),
    CHECK ((disposition = 'APPLIED') = (attempt_id IS NOT NULL))
);

CREATE INDEX test_run_import_entries_by_disposition ON test_run_import_entries (import_id, disposition, position);
