INSERT INTO test_cases (id, title, steps, expected_result, status, created_at, updated_at)
VALUES
    ('91111111-1111-4111-8111-111111111111', 'Legacy' || chr(7) || ' case',
     '["Legacy step"]', 'Legacy result', 'ACTIVE', '2026-01-15T12:00:00Z', '2026-01-15T12:00:00Z'),
    ('92222222-2222-4222-8222-222222222222', 'Archived case',
     '["Archived step"]', 'Archived result', 'ARCHIVED', '2026-01-15T12:00:00Z', '2026-01-15T14:00:00Z');

INSERT INTO test_runs (id, version, status, opened_at, closed_at)
VALUES
    ('93333333-3333-4333-8333-333333333333', 'v1-open', 'OPEN', '2026-01-15T12:15:00Z', null),
    ('94444444-4444-4444-8444-444444444444', 'v1-closed', 'CLOSED', '2026-01-15T12:30:00Z', '2026-01-15T13:00:00Z');

INSERT INTO test_run_items (id, run_id, case_id, position, title, steps, expected_result, status, note, recorded_at)
VALUES
    ('95555555-5555-4555-8555-555555555555', '93333333-3333-4333-8333-333333333333',
     '91111111-1111-4111-8111-111111111111', 1, 'Legacy' || chr(7) || ' case',
     '["Legacy step"]', 'Legacy result', 'PENDING', null, null),
    ('96666666-6666-4666-8666-666666666666', '93333333-3333-4333-8333-333333333333',
     '92222222-2222-4222-8222-222222222222', 2, 'Archived case',
     '["Archived step"]', 'Archived result', 'BLOCKED', 'Waiting', '2026-01-15T12:20:00Z'),
    ('97777777-7777-4777-8777-777777777777', '94444444-4444-4444-8444-444444444444',
     '91111111-1111-4111-8111-111111111111', 1, 'Legacy' || chr(7) || ' case',
     '["Legacy step"]', 'Legacy result', 'FAILED', 'Original failure', '2026-01-15T12:45:00Z'),
    ('98888888-8888-4888-8888-888888888888', '94444444-4444-4444-8444-444444444444',
     '92222222-2222-4222-8222-222222222222', 2, 'Archived case',
     '["Archived step"]', 'Archived result', 'PASSED', null, '2026-01-15T12:55:00Z');
