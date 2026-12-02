CREATE TABLE attendance_justifications (
    id uuid PRIMARY KEY,
    worker_id uuid NOT NULL REFERENCES workers(id),
    incident_date date NOT NULL,
    kind varchar(16) NOT NULL CHECK (kind IN ('LATE_ARRIVAL', 'ABSENCE')),
    reason varchar(1000) NOT NULL CHECK (length(trim(reason)) > 0),
    file_name varchar(130) NOT NULL,
    content_type varchar(20) NOT NULL CHECK (content_type IN ('application/pdf', 'image/jpeg', 'image/png')),
    document_bytes integer NOT NULL CHECK (document_bytes BETWEEN 1 AND 5242880),
    due_date date NOT NULL CHECK (due_date > incident_date),
    status varchar(10) NOT NULL CHECK (status IN ('PENDING', 'LATE', 'APPROVED', 'REJECTED')),
    submitted_by uuid NOT NULL REFERENCES users(id),
    submitted_at timestamptz NOT NULL,
    admitted_by uuid REFERENCES users(id),
    admitted_at timestamptz,
    decided_by uuid REFERENCES users(id),
    decided_at timestamptz,
    decision_comment varchar(1000),
    CHECK ((admitted_at IS NULL) = (admitted_by IS NULL)),
    CHECK (status <> 'LATE' OR admitted_at IS NULL),
    CHECK ((decided_at IS NULL) = (decided_by IS NULL)),
    CHECK ((status IN ('APPROVED', 'REJECTED')) = (decided_at IS NOT NULL)),
    CHECK (status <> 'REJECTED' OR COALESCE(length(trim(decision_comment)), 0) > 0)
);

CREATE TABLE justification_documents (
    justification_id uuid PRIMARY KEY REFERENCES attendance_justifications(id),
    content bytea NOT NULL CHECK (octet_length(content) BETWEEN 1 AND 5242880)
);

CREATE UNIQUE INDEX justification_one_current_incident
    ON attendance_justifications (worker_id, incident_date, kind) WHERE status <> 'REJECTED';

CREATE INDEX justification_by_date ON attendance_justifications (incident_date DESC, worker_id);
CREATE INDEX justification_by_worker ON attendance_justifications (worker_id, incident_date DESC);
