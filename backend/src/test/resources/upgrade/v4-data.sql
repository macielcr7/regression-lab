INSERT INTO test_cases (id, title, steps, expected_result, status, created_at, updated_at)
VALUES
    ('81111111-8111-4111-8111-111111111111', 'V4 manual case', '["Old step"]', 'Old expectation',
     'ACTIVE', '2026-12-01T12:00:00Z', '2026-12-01T12:00:00Z'),
    ('82222222-8222-4222-8222-222222222222', 'V4 second case', '["Second step"]', 'Second expectation',
     'ACTIVE', '2026-12-01T12:01:00Z', '2026-12-01T12:01:00Z');

INSERT INTO test_runs (id, version, status, opened_at)
VALUES ('83333333-8333-4333-8333-333333333333', 'v4-open', 'OPEN', '2026-12-01T12:15:00Z');

INSERT INTO test_run_items
    (id, run_id, case_id, position, title, steps, expected_result, status, note, recorded_at, attempt_count)
VALUES
    ('85555555-8555-4555-8555-555555555555', '83333333-8333-4333-8333-333333333333',
     '81111111-8111-4111-8111-111111111111', 1, 'V4 manual case', '["Old step"]', 'Old expectation',
     'FAILED', 'V4 failure', '2026-12-01T12:20:00Z', 1),
    ('87777777-8777-4777-8777-777777777777', '83333333-8333-4333-8333-333333333333',
     '82222222-8222-4222-8222-222222222222', 2, 'V4 second case', '["Second step"]', 'Second expectation',
     'PENDING', null, null, 0);

INSERT INTO test_run_attempts (id, run_item_id, number, status, note, recorded_at, origin)
VALUES ('86666666-8666-4666-8666-666666666666', '85555555-8555-4555-8555-555555555555',
        1, 'FAILED', 'V4 failure', '2026-12-01T12:20:00Z', 'RECORDED');

INSERT INTO idempotency_records (method, path, request_key, fingerprint, resource_id)
VALUES ('PUT', '/api/v1/test-runs/83333333-8333-4333-8333-333333333333/items/85555555-8555-4555-8555-555555555555/result',
        '8a111111-1111-4111-8111-111111111111',
        'a12dab99f0fb71d68afcfcae9cc38e79e7e1061246f52bb67b06a08aad57742d',
        '83333333-8333-4333-8333-333333333333');
