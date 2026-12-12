-- 008_refresh_token_absolute_expiry.sql
-- Forward-only non-destructive migration to enforce the 30-day absolute session lifetime
-- on refresh_tokens alongside the 14-day rolling expiry window.
--
-- Compatibility: PostgreSQL / Neon (idempotent, preserves existing rows).

ALTER TABLE refresh_tokens
    ADD COLUMN IF NOT EXISTS absolute_expires_at TIMESTAMPTZ;

-- Preserve existing rows safely by setting absolute_expires_at to at least expires_at
-- (or created_at + 30 days, whichever is later) before enforcing NOT NULL.
UPDATE refresh_tokens
SET absolute_expires_at = GREATEST(expires_at, created_at + INTERVAL '30 days')
WHERE absolute_expires_at IS NULL;

ALTER TABLE refresh_tokens
    ALTER COLUMN absolute_expires_at SET NOT NULL;

-- Track active (unrevoked) family tokens efficiently for family-wide revocation and reuse checks
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_family_revoked
    ON refresh_tokens (token_family_id, revoked_at);
