-- Spike-level tables for S3. System design replaces these with the real schema.
CREATE TABLE payment_attempt (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  paid_at TIMESTAMPTZ
);

-- Every callback ever received. The UNIQUE key is what makes "exactly once" a database guarantee.
CREATE TABLE gateway_event (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  gateway_event_id VARCHAR(100) NOT NULL UNIQUE,
  payment_attempt_id BIGINT NOT NULL REFERENCES payment_attempt(id),
  event_type VARCHAR(40) NOT NULL,
  amount_paise BIGINT NOT NULL,
  received_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- UNIQUE on payment_attempt_id: even a different event ID can't post the same payment twice.
CREATE TABLE posting (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  payment_attempt_id BIGINT NOT NULL UNIQUE REFERENCES payment_attempt(id),
  amount_paise BIGINT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
