CREATE TABLE work_schedule (
    id smallint NOT NULL,
    start_time time without time zone NOT NULL,
    end_time time without time zone NOT NULL,
    CONSTRAINT pk_work_schedule PRIMARY KEY (id),
    CONSTRAINT ck_work_schedule_singleton CHECK (id = 1),
    CONSTRAINT ck_work_schedule_same_day CHECK (
        start_time < end_time AND end_time < TIME '24:00:00'
    ),
    CONSTRAINT ck_work_schedule_minute_precision CHECK (
        EXTRACT(SECOND FROM start_time) = 0 AND EXTRACT(SECOND FROM end_time) = 0
    )
);
