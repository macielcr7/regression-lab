create table quality_policies (
    revision bigint primary key check (revision > 0),
    min_pass_percent integer not null check (min_pass_percent between 1 and 100),
    max_blocked integer not null check (max_blocked between 0 and 50),
    max_regressions integer not null check (max_regressions between 0 and 50),
    require_baseline boolean not null,
    published_at timestamptz not null default clock_timestamp(),
    published_by varchar(64)
);
insert into quality_policies (revision,min_pass_percent,max_blocked,max_regressions,require_baseline)
    values (1,95,0,0,false);
create table active_quality_policy (
    id boolean primary key default true check (id),
    revision bigint not null references quality_policies
);
insert into active_quality_policy (revision) values (1);
create trigger policy_audit after insert on quality_policies
    for each row execute function record_effect('revision');

alter table test_runs
    add column gate_revision bigint default 1 references quality_policies,
    add column gate_baseline_id uuid references test_runs,
    add column gate_decision varchar(20) not null default 'PENDING'
        check (gate_decision in ('PENDING','PASSED','FAILED','NOT_EVALUATED')),
    add column gate_report jsonb,
    add column closed_by varchar(64);
update test_runs set gate_decision='NOT_EVALUATED',gate_revision=null where status='CLOSED';
create index active_imports_by_run on test_run_imports(run_id)
    where status in ('QUEUED','PROCESSING','RETRY_SCHEDULED');
