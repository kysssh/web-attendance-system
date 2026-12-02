CREATE TABLE work_schedules (
    id uuid PRIMARY KEY,
    worker_id uuid NOT NULL REFERENCES workers (id),
    start_time time without time zone NOT NULL,
    end_time time without time zone NOT NULL,
    tolerance_minutes integer NOT NULL,
    effective_from date NOT NULL,
    superseded boolean NOT NULL DEFAULT false,
    CONSTRAINT uq_schedule_worker_pair UNIQUE (id, worker_id),
    CONSTRAINT ck_individual_schedule_hours CHECK (
        start_time < end_time AND end_time < TIME '24:00:00'
        AND EXTRACT(SECOND FROM start_time) = 0 AND EXTRACT(SECOND FROM end_time) = 0
    ),
    CONSTRAINT ck_individual_schedule_tolerance CHECK (tolerance_minutes BETWEEN 0 AND 1439)
);

CREATE UNIQUE INDEX uq_schedule_active_effective_date
    ON work_schedules (worker_id, effective_from DESC) WHERE NOT superseded;
CREATE INDEX ix_schedule_history ON work_schedules (worker_id, effective_from DESC);

-- The legacy configuration had no start date. Do not create retroactive assignments.
INSERT INTO work_schedules (id, worker_id, start_time, end_time, tolerance_minutes, effective_from)
SELECT gen_random_uuid(), w.id, s.start_time, s.end_time, 0, timezone('America/Lima', CURRENT_TIMESTAMP)::date
FROM workers w CROSS JOIN work_schedule s;

ALTER TABLE work_schedule RENAME TO legacy_work_schedule;

ALTER TABLE attendance_records
    ADD COLUMN schedule_id uuid,
    ADD COLUMN tolerance_minutes integer NOT NULL DEFAULT 0,
    ADD COLUMN early_departure_authorized boolean NOT NULL DEFAULT false,
    ADD COLUMN overtime_requested boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT fk_attendance_schedule_worker FOREIGN KEY (schedule_id, worker_id)
        REFERENCES work_schedules (id, worker_id),
    ADD CONSTRAINT ck_attendance_tolerance CHECK (tolerance_minutes BETWEEN 0 AND 1439),
    ADD CONSTRAINT ck_attendance_same_day CHECK (
        schedule_id IS NULL OR exit_at IS NULL OR exit_at::date = entry_at::date
    ),
    ADD CONSTRAINT ck_attendance_open_authorizations CHECK (
        exit_at IS NOT NULL OR (NOT early_departure_authorized AND NOT overtime_requested)
    );

-- The service serializes marks on each worker and also checks migrated rows before inserting.
CREATE UNIQUE INDEX uq_attendance_new_worker_day
    ON attendance_records (worker_id, (entry_at::date)) WHERE schedule_id IS NOT NULL;
