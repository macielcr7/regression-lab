CREATE TABLE idempotency_records (
    method varchar(8) NOT NULL,
    path varchar(300) NOT NULL,
    request_key uuid NOT NULL,
    fingerprint char(64) NOT NULL,
    resource_id uuid,
    PRIMARY KEY (method, path, request_key)
);
