-- The expanded architecture review intake (requirements, solution details, tags, AI use,
-- data flow and encryption), stored as one JSON document. Nullable, so requests created
-- before this change stay readable as they are.
alter table review_request add column intake jsonb;
