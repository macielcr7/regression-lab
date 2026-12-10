ALTER TABLE test_run_items ADD COLUMN attempt_count integer NOT NULL DEFAULT 0;

CREATE TABLE test_run_attempts (
    id uuid PRIMARY KEY,
    run_item_id uuid NOT NULL REFERENCES test_run_items (id),
    number integer NOT NULL CHECK (number > 0),
    status varchar(10) NOT NULL CHECK (status IN ('PASSED', 'FAILED', 'BLOCKED')),
    note varchar(1000),
    defect_url varchar(500),
    recorded_at timestamptz NOT NULL,
    origin varchar(10) NOT NULL CHECK (origin IN ('MIGRATED', 'RECORDED')),
    UNIQUE (run_item_id, number),
    CHECK (status NOT IN ('FAILED', 'BLOCKED') OR (note IS NOT NULL AND length(note) > 0))
);

INSERT INTO test_run_attempts (id, run_item_id, number, status, note, recorded_at, origin)
SELECT gen_random_uuid(), id, 1, status, note, recorded_at, 'MIGRATED'
FROM test_run_items
WHERE status <> 'PENDING';

UPDATE test_run_items SET attempt_count = 1 WHERE status <> 'PENDING';

ALTER TABLE test_run_items ADD CONSTRAINT test_run_items_have_attempts_when_resolved
    CHECK ((status = 'PENDING' AND attempt_count = 0) OR (status <> 'PENDING' AND attempt_count > 0));
