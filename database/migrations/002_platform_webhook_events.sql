-- LC DataSentry AI migration 002
-- Stores Stripe webhook IDs so repeated delivery cannot process one payment twice.
CREATE TABLE IF NOT EXISTS platform_webhook_events (
    event_id VARCHAR(255) NOT NULL PRIMARY KEY,
    event_type VARCHAR(120) NOT NULL,
    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;
