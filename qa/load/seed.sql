-- Runs only on a fresh isolated QA database. The marker is unique per execution.
begin;
do $$
begin
    if exists(select 1 from test_cases) or exists(select 1 from test_runs)
       or not exists(select 1 from installation_access where protected_since is not null) then
        raise exception 'Expected a new OIDC lab';
    end if;
end $$;

insert into test_cases (id,title,steps,expected_result,status,created_at,updated_at,automation_class_name,automation_test_name)
select ('10000000-0000-4000-8000-' || lpad(n::text,12,'0'))::uuid, 'QA case ' || n, '["Check"]','OK',
    'ACTIVE',now(),now(),case when n<=2 then 'CheckoutTest' end,
    case n when 1 then 'appliesValidCoupon' when 2 then 'rejectsExpiredCoupon' end
from generate_series(1,500) n;

insert into test_runs(id,version,status,opened_at,closed_at,gate_revision,gate_decision)
select ('20000000-0000-4000-8000-' || lpad(n::text,12,'0'))::uuid, :'mark' || '-' || n,
    'CLOSED',now()-interval '1 day',now(),null,'NOT_EVALUATED'
from generate_series(1,100) n;

insert into test_run_items(id,run_id,case_id,position,title,steps,expected_result,status,recorded_at,attempt_count)
select gen_random_uuid(),r.id,c.id,c.position,c.title,c.steps,c.expected_result,'PASSED',now(),1
from test_runs r cross join (select *,row_number() over(order by id) as position from test_cases order by id limit 20) c;

insert into test_run_attempts(id,run_item_id,number,status,recorded_at,origin)
select gen_random_uuid(),id,1,status,recorded_at,'MIGRATED' from test_run_items;
commit;
