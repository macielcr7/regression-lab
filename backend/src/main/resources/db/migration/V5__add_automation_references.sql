ALTER TABLE test_cases
    ADD COLUMN automation_class_name varchar(256),
    ADD COLUMN automation_test_name varchar(256),
    ADD CONSTRAINT test_cases_automation_reference_pair CHECK (
        (automation_class_name IS NULL AND automation_test_name IS NULL)
        OR (automation_class_name IS NOT NULL AND automation_test_name IS NOT NULL
            AND length(automation_class_name) > 0 AND length(automation_test_name) > 0)
    );

ALTER TABLE test_run_items
    ADD COLUMN automation_class_name varchar(256),
    ADD COLUMN automation_test_name varchar(256),
    ADD CONSTRAINT test_run_items_automation_reference_pair CHECK (
        (automation_class_name IS NULL AND automation_test_name IS NULL)
        OR (automation_class_name IS NOT NULL AND automation_test_name IS NOT NULL
            AND length(automation_class_name) > 0 AND length(automation_test_name) > 0)
    );
