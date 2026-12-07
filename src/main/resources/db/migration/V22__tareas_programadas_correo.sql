CREATE TABLE IF NOT EXISTS email_scheduled_task (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    task_type VARCHAR(30) NOT NULL CHECK (task_type IN ('WARRANTY_NOTICE', 'BRANCH_REPORT', 'CUSTOM_MESSAGE')),
    frequency VARCHAR(20) NOT NULL CHECK (frequency IN ('DAILY', 'WEEKLY', 'MONTHLY')),
    send_time TIME NOT NULL,
    day_of_week INTEGER CHECK (day_of_week BETWEEN 1 AND 7),
    day_of_month INTEGER CHECK (day_of_month BETWEEN 1 AND 31),
    codigo_sede VARCHAR(10) REFERENCES sedes(codigo_sede),
    days_before_warranty INTEGER NOT NULL DEFAULT 7 CHECK (days_before_warranty BETWEEN 1 AND 365),
    subject VARCHAR(200),
    message TEXT,
    recipient_roles TEXT NOT NULL DEFAULT '[]',
    recipient_usernames TEXT NOT NULL DEFAULT '[]',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    last_run_at TIMESTAMP,
    last_run_status VARCHAR(30),
    last_run_message TEXT
);