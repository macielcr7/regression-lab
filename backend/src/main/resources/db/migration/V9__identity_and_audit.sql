create table installation_access (
    id boolean primary key default true check (id),
    protected_since timestamptz
);
insert into installation_access default values;

alter table idempotency_records add column actor_ref varchar(64);
alter table test_run_imports add column requested_by varchar(64);

create table audit_effects (
    id bigint generated always as identity primary key,
    actor_ref varchar(64) not null,
    operation text not null,
    resource_id text not null,
    request_id text,
    occurred_at timestamptz not null default clock_timestamp()
);
create index audit_expiry on audit_effects(occurred_at);

-- Transaction-local settings cannot escape pooled connections. Seeds and legacy rows have no actor.
create function record_effect() returns trigger language plpgsql as $$
declare actor text := nullif(current_setting('lab.actor', true), '');
begin
    if actor is not null then
        insert into audit_effects(actor_ref, operation, resource_id, request_id)
        values (actor, tg_table_name || '.' || tg_op, to_jsonb(new) ->> tg_argv[0],
                nullif(current_setting('lab.request', true), ''));
    end if;
    return new;
end $$;

create trigger case_audit after insert or update on test_cases
    for each row execute function record_effect('id');
create trigger run_open_audit after insert on test_runs
    for each row execute function record_effect('id');
create trigger run_close_audit after update of status on test_runs
    for each row when (old.status is distinct from new.status) execute function record_effect('id');
create trigger attempt_audit after insert on test_run_attempts
    for each row execute function record_effect('id');
create trigger import_audit after insert on test_run_imports
    for each row execute function record_effect('id');
create trigger outcome_audit after update of status on test_run_imports
    for each row when (old.status is distinct from new.status and new.finished_at is not null)
    execute function record_effect('id');
