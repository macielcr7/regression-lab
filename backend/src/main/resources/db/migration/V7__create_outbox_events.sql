create table outbox_events (
    event_id uuid primary key,
    import_id uuid not null references test_run_imports(id),
    schema_version smallint not null default 1 check (schema_version > 0),
    type varchar(16) not null,
    processing_attempt integer not null check (processing_attempt between 1 and 4),
    failure_code varchar(64),
    available_at timestamptz not null,
    created_at timestamptz not null default current_timestamp,
    next_publish_at timestamptz,
    publish_attempts integer not null default 0 check (publish_attempts >= 0),
    lease_token uuid,
    lease_until timestamptz,
    published_at timestamptz,
    unique (import_id, type, processing_attempt),
    check ((lease_token is null) = (lease_until is null)),
    check (next_publish_at is null or next_publish_at >= available_at),
    check (published_at is null or (lease_token is null and next_publish_at is null)),
    check ((type = 'PROCESS' and failure_code is null)
           or (type = 'FAILED' and processing_attempt = 4 and failure_code is not null
               and failure_code ~ '^[A-Z][A-Z0-9_]{0,63}$'))
);

create index outbox_events_pending_idx
    on outbox_events (coalesce(next_publish_at, available_at), event_id)
    where published_at is null;
