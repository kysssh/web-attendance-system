CREATE TABLE attendance_records (
    id uuid PRIMARY KEY,
    worker_id uuid NOT NULL REFERENCES workers (id),
    worker_type varchar(20) NOT NULL,
    formal_start_time time without time zone NOT NULL,
    formal_end_time time without time zone NOT NULL,
    entry_at timestamp(0) without time zone NOT NULL,
    exit_at timestamp(0) without time zone,
    lunch_deduction_seconds bigint,
    CONSTRAINT ck_attendance_worker_type CHECK (worker_type IN ('ADMINISTRATIVE', 'TEACHER', 'LABORER')),
    CONSTRAINT ck_attendance_formal_shift CHECK (
        formal_start_time < formal_end_time AND formal_end_time < TIME '24:00:00'
        AND EXTRACT(SECOND FROM formal_start_time) = 0 AND EXTRACT(SECOND FROM formal_end_time) = 0
    ),
    CONSTRAINT ck_attendance_exit CHECK (exit_at IS NULL OR exit_at >= entry_at),
    CONSTRAINT ck_attendance_lunch CHECK (
        (exit_at IS NULL AND lunch_deduction_seconds IS NULL)
        OR (exit_at IS NOT NULL AND lunch_deduction_seconds IS NOT NULL
            AND lunch_deduction_seconds BETWEEN 0 AND 2700
            AND lunch_deduction_seconds <= EXTRACT(EPOCH FROM exit_at - entry_at))
    ),
    CONSTRAINT uq_attendance_worker_entry UNIQUE (worker_id, entry_at)
);

CREATE UNIQUE INDEX uq_attendance_open_worker ON attendance_records (worker_id) WHERE exit_at IS NULL;
CREATE INDEX ix_attendance_entry_order ON attendance_records (entry_at DESC, id);
