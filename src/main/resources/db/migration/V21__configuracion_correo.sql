CREATE TABLE IF NOT EXISTS email_configuration (
    id BIGINT PRIMARY KEY CHECK (id = 1),
    host VARCHAR(255) NOT NULL,
    port INTEGER NOT NULL CHECK (port BETWEEN 1 AND 65535),
    username VARCHAR(255),
    encrypted_password TEXT,
    sender_email VARCHAR(255) NOT NULL,
    sender_name VARCHAR(255),
    start_tls BOOLEAN NOT NULL DEFAULT TRUE
);