UPDATE outbox_events AS event
   SET published_at = NULL, lease_token = NULL, lease_until = NULL,
       next_publish_at = NULL, publish_attempts = 0
  FROM test_run_imports AS job
 WHERE job.id = event.import_id
   AND job.processing_event_id = event.event_id
   AND event.type = 'PROCESS'
   AND job.status IN ('QUEUED', 'PROCESSING', 'RETRY_SCHEDULED');
