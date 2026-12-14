-- One row per checkout version. Positions refer to the cases in creation order, newest first.
WITH plan(version, days_ago, failed, blocked, pending) AS (
    VALUES
        ('v2.1.0', 14, ARRAY[2,4,5], ARRAY[6], ARRAY[]::integer[]),
        ('v2.2.0', 12, ARRAY[2,4],   ARRAY[]::integer[], ARRAY[]::integer[]),
        ('v2.3.0', 10, ARRAY[1,2,4,5], ARRAY[6], ARRAY[]::integer[]),
        ('v2.4.0',  8, ARRAY[2,5],   ARRAY[6], ARRAY[]::integer[]),
        ('v2.5.0',  6, ARRAY[4],     ARRAY[]::integer[], ARRAY[]::integer[]),
        ('v2.6.0',  4, ARRAY[2,4,5], ARRAY[]::integer[], ARRAY[]::integer[]),
        ('v2.7.0',  2, ARRAY[4],     ARRAY[6], ARRAY[]::integer[]),
        ('v2.8.0',  0, ARRAY[2],     ARRAY[6], ARRAY[9,10])
), runs AS (
    INSERT INTO test_runs (id, version, status, opened_at, closed_at, gate_revision, gate_decision)
    SELECT gen_random_uuid(), version, CASE WHEN cardinality(pending) > 0 THEN 'OPEN' ELSE 'CLOSED' END,
           now() - days_ago * interval '1 day' - interval '2 hours',
           CASE WHEN cardinality(pending) = 0 THEN now() - days_ago * interval '1 day' END,
           CASE WHEN cardinality(pending) > 0 THEN 1 END,
           CASE WHEN cardinality(pending) > 0 THEN 'PENDING' ELSE 'NOT_EVALUATED' END
    FROM plan
    RETURNING id, version, opened_at
), cases AS (
    SELECT c.*, row_number() OVER (ORDER BY created_at DESC, id DESC) AS position
    FROM test_cases c
), results AS (
    SELECT r.id AS run_id, r.opened_at, c.*,
           CASE WHEN position = ANY(pending) THEN 'PENDING'
                WHEN position = ANY(blocked) THEN 'BLOCKED'
                WHEN position = ANY(failed) THEN 'FAILED'
                ELSE 'PASSED' END AS result
    FROM runs r JOIN plan USING (version) CROSS JOIN cases c
), items AS (
    INSERT INTO test_run_items (id, run_id, case_id, position, title, steps, expected_result,
                                automation_class_name, automation_test_name, status, note, recorded_at, attempt_count)
    SELECT gen_random_uuid(), run_id, id, position, title, steps, expected_result,
           automation_class_name, automation_test_name, result,
           CASE WHEN result = 'BLOCKED' THEN 'O simulador de pagamentos está indisponível.'
                WHEN result = 'FAILED' THEN
                    CASE position
                        WHEN 1 THEN 'O desconto não aparece no total.'
                        WHEN 2 THEN 'O checkout aceitou um cupom vencido.'
                        WHEN 4 THEN 'A entrega expressa tem o mesmo preço da entrega padrão.'
                        WHEN 5 THEN 'O carrinho aceitou um item esgotado.'
                    END
           END,
           CASE WHEN result <> 'PENDING' THEN opened_at + position * interval '7 minutes' END,
           CASE WHEN result = 'PENDING' THEN 0 ELSE 1 END
    FROM results
    RETURNING id, status, note, recorded_at
)
INSERT INTO test_run_attempts (id, run_item_id, number, status, note, recorded_at, origin)
SELECT gen_random_uuid(), id, 1, status, note, recorded_at, 'RECORDED'
FROM items
WHERE status <> 'PENDING';
