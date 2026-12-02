ALTER TABLE workers RENAME COLUMN name TO legacy_name;
ALTER TABLE workers ALTER COLUMN legacy_name DROP NOT NULL;
ALTER TABLE workers DROP COLUMN password_hash;

ALTER TABLE workers
    ADD COLUMN first_names varchar(120),
    ADD COLUMN last_names varchar(120),
    ADD COLUMN dni varchar(8),
    ADD COLUMN active boolean NOT NULL DEFAULT true,
    ADD CONSTRAINT ck_worker_names CHECK (
        (first_names IS NULL AND last_names IS NULL AND legacy_name IS NOT NULL)
        OR (first_names IS NOT NULL AND last_names IS NOT NULL
            AND btrim(first_names) <> '' AND btrim(last_names) <> '')
    ),
    ADD CONSTRAINT ck_worker_dni CHECK (dni IS NULL OR dni ~ '^[0-9]{8}$'),
    ADD CONSTRAINT uq_worker_dni UNIQUE (dni);

CREATE TABLE worker_activity (
    worker_id uuid NOT NULL REFERENCES workers (id),
    effective_from date NOT NULL,
    active boolean NOT NULL,
    PRIMARY KEY (worker_id, effective_from)
);

-- The original registration date is absent. Use the first evidenced mark or the migration date.
INSERT INTO worker_activity (worker_id, effective_from, active)
SELECT w.id, COALESCE(min(a.entry_at)::date, timezone('America/Lima', CURRENT_TIMESTAMP)::date), true
FROM workers w LEFT JOIN attendance_records a ON a.worker_id = w.id
GROUP BY w.id;
