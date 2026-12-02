CREATE TABLE workers (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL CHECK (btrim(name) <> ''),
    type VARCHAR(20) NOT NULL CHECK (type IN ('ADMINISTRATIVE', 'TEACHER', 'LABORER')),
    password_hash VARCHAR(60) NOT NULL CHECK (char_length(password_hash) = 60)
);
