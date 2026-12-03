-- Nullable metadata only. Existing creation timestamps are not admission dates.
ALTER TABLE public.student_major
    ADD COLUMN admission_year integer,
    ADD COLUMN admission_term varchar(20),
    ADD CONSTRAINT ck_student_major_admission_period CHECK (
        (admission_year IS NULL AND admission_term IS NULL) OR
        (major_type <> 'PRIMARY' AND admission_year IS NOT NULL AND admission_term IS NOT NULL
         AND admission_year BETWEEN 2000 AND 9999 AND admission_term IN ('FIRST', 'SECOND'))
    );
