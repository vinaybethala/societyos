-- Allow walk-in visitors in PENDING_APPROVAL state before a resident approves them
ALTER TABLE visitors MODIFY COLUMN approved_by_user_id BIGINT NULL;
