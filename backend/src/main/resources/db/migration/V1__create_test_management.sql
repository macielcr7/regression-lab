CREATE TABLE test_cases (
    id uuid PRIMARY KEY,
    title varchar(120) NOT NULL,
    steps jsonb NOT NULL,
    expected_result varchar(1000) NOT NULL,
    status varchar(10) NOT NULL CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CHECK (jsonb_typeof(steps) = 'array' AND jsonb_array_length(steps) BETWEEN 1 AND 20)
);

CREATE INDEX test_cases_by_status_and_date ON test_cases (status, created_at DESC, id DESC);

CREATE TABLE test_runs (
    id uuid PRIMARY KEY,
    version varchar(64) NOT NULL,
    status varchar(10) NOT NULL CHECK (status IN ('OPEN', 'CLOSED')),
    opened_at timestamptz NOT NULL,
    closed_at timestamptz,
    CHECK ((status = 'OPEN' AND closed_at IS NULL) OR (status = 'CLOSED' AND closed_at IS NOT NULL))
);

CREATE INDEX test_runs_by_date ON test_runs (opened_at DESC, id DESC);
CREATE INDEX test_runs_by_status_and_date ON test_runs (status, opened_at DESC, id DESC);

CREATE TABLE test_run_items (
    id uuid PRIMARY KEY,
    run_id uuid NOT NULL REFERENCES test_runs (id),
    case_id uuid NOT NULL REFERENCES test_cases (id),
    position integer NOT NULL CHECK (position BETWEEN 1 AND 50),
    title varchar(120) NOT NULL,
    steps jsonb NOT NULL,
    expected_result varchar(1000) NOT NULL,
    status varchar(10) NOT NULL CHECK (status IN ('PENDING', 'PASSED', 'FAILED', 'BLOCKED')),
    note varchar(1000),
    recorded_at timestamptz,
    UNIQUE (run_id, position),
    UNIQUE (run_id, case_id),
    CHECK (jsonb_typeof(steps) = 'array' AND jsonb_array_length(steps) BETWEEN 1 AND 20),
    CHECK ((status = 'PENDING' AND recorded_at IS NULL AND note IS NULL)
        OR (status <> 'PENDING' AND recorded_at IS NOT NULL)),
    CHECK (status NOT IN ('FAILED', 'BLOCKED') OR (note IS NOT NULL AND length(note) > 0))
);
