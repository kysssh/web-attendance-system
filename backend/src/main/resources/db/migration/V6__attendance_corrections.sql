CREATE TABLE attendance_corrections (
    id uuid PRIMARY KEY,
    attendance_id uuid NOT NULL REFERENCES attendance_records (id),
    field varchar(5) NOT NULL CHECK (field IN ('ENTRY', 'EXIT')),
    previous_at timestamp(0) without time zone NOT NULL,
    new_at timestamp(0) without time zone NOT NULL,
    reason varchar(500) NOT NULL CHECK (btrim(reason) <> ''),
    corrected_at timestamp with time zone NOT NULL,
    corrected_by varchar(120) NOT NULL CHECK (btrim(corrected_by) <> ''),
    CONSTRAINT ck_correction_changed_mark CHECK (previous_at <> new_at)
);

CREATE INDEX ix_corrections_attendance ON attendance_corrections (attendance_id, corrected_at, id);
CREATE INDEX ix_attendance_worker_entry ON attendance_records (worker_id, entry_at);
