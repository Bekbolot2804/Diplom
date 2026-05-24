-- ИАФ.2, ИАФ.4 (ФСТЭК): поля для блокировки учётной записи после N неудачных попыток
ALTER TABLE users
    ADD COLUMN failed_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN locked_until TIMESTAMPTZ;
