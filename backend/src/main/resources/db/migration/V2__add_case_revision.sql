ALTER TABLE test_cases
    ADD COLUMN revision bigint NOT NULL DEFAULT 1 CHECK (revision >= 1);
