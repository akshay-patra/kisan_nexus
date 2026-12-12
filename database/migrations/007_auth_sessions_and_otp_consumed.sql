-- 007_auth_sessions_and_otp_consumed.sql
-- Non-destructive migration for:
--   1. Identity-level email and email_verified on users (with conflict checks and safe backfill)
--   2. consumed_at tracking on otp_verifications to prevent verified-OTP replay
--   3. refresh_tokens persistence for opaque SHA-256 refresh tokens (role-account bound)
--
-- Compatibility: PostgreSQL / Neon (safe & idempotent; stops on unresolved email conflicts).

-- 1. Add identity-level email fields to users (kept nullable at DDL level if legacy null rows exist;
--    enforced as mandatory at API/application layer for all new registrations).
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email VARCHAR(255);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Inspect, validate, and unambiguously backfill identity-level email from role_accounts
--    (and normalize any pre-existing users.email if 006_drop_legacy_columns.sql has not run).
DO $$
DECLARE
    v_conflict_user_id BIGINT;
    v_conflict_email TEXT;
BEGIN
    -- Normalize blank strings to NULL in role_accounts.email before conflict detection
    UPDATE role_accounts
    SET email = NULL
    WHERE email IS NOT NULL AND TRIM(email) = '';

    -- Normalize blank strings to NULL in users.email if any exist
    UPDATE users
    SET email = NULL
    WHERE email IS NOT NULL AND TRIM(email) = '';

    -- Conflict Check A: Single user with conflicting distinct non-null emails across role_accounts or users.email
    SELECT candidate.user_id
    INTO v_conflict_user_id
    FROM (
        SELECT ra.user_id, LOWER(TRIM(ra.email)) AS norm_email
        FROM role_accounts ra
        WHERE ra.email IS NOT NULL
        UNION
        SELECT u.id AS user_id, LOWER(TRIM(u.email)) AS norm_email
        FROM users u
        WHERE u.email IS NOT NULL
    ) candidate
    GROUP BY candidate.user_id
    HAVING COUNT(DISTINCT candidate.norm_email) > 1
    LIMIT 1;

    IF v_conflict_user_id IS NOT NULL THEN
        RAISE EXCEPTION 'Unresolved migration conflict: user_id % has multiple distinct non-null emails across users/role_accounts. Resolve manually before enforcing ux_users_email_lower.', v_conflict_user_id;
    END IF;

    -- Conflict Check B: Different users sharing the same normalized email
    SELECT candidate.norm_email
    INTO v_conflict_email
    FROM (
        SELECT ra.user_id, LOWER(TRIM(ra.email)) AS norm_email
        FROM role_accounts ra
        WHERE ra.email IS NOT NULL
        UNION
        SELECT u.id AS user_id, LOWER(TRIM(u.email)) AS norm_email
        FROM users u
        WHERE u.email IS NOT NULL
    ) candidate
    GROUP BY candidate.norm_email
    HAVING COUNT(DISTINCT candidate.user_id) > 1
    LIMIT 1;

    IF v_conflict_email IS NOT NULL THEN
        RAISE EXCEPTION 'Unresolved migration conflict: email % belongs to multiple distinct user_id records. Resolve manually before enforcing ux_users_email_lower.', v_conflict_email;
    END IF;

    -- Unambiguous Backfill:
    --   - Lowercase/trim existing users.email if present
    --   - Backfill users.email from role_accounts where users.email is NULL and role_accounts has a single unambiguous email
    --   - Reconcile email_verified = users.email_verified OR BOOL_OR(role_accounts.email_verified) for matching email
    --   - Preserve role_accounts.email and role_accounts.email_verified intact
    UPDATE users u
    SET email = COALESCE(
            CASE WHEN u.email IS NOT NULL THEN LOWER(TRIM(u.email)) ELSE NULL END,
            agg.norm_email
        ),
        email_verified = COALESCE(u.email_verified, FALSE) OR COALESCE(agg.any_verified, FALSE),
        updated_at = NOW()
    FROM (
        SELECT
            ra.user_id,
            MAX(LOWER(TRIM(ra.email))) AS norm_email,
            BOOL_OR(COALESCE(ra.email_verified, FALSE)) AS any_verified
        FROM role_accounts ra
        WHERE ra.email IS NOT NULL
        GROUP BY ra.user_id
    ) agg
    WHERE u.id = agg.user_id
      AND (
          u.email IS NULL
          OR u.email <> LOWER(TRIM(u.email))
          OR (agg.any_verified AND u.email_verified = FALSE)
      );

    -- Ensure any remaining users.email values without role_account rows are lowercase/trimmed
    UPDATE users
    SET email = LOWER(TRIM(email)),
        updated_at = NOW()
    WHERE email IS NOT NULL AND email <> LOWER(TRIM(email));
END $$;

-- Enforce case-insensitive uniqueness on non-null primary emails
CREATE UNIQUE INDEX IF NOT EXISTS ux_users_email_lower
    ON users (LOWER(email))
    WHERE email IS NOT NULL;

-- 3. Add consumed_at to otp_verifications to prevent replay of verified OTPs
ALTER TABLE otp_verifications
    ADD COLUMN IF NOT EXISTS consumed_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_otp_dest_purpose_verified_consumed
    ON otp_verifications (destination, purpose, used, verified_at, consumed_at);

-- 4. Create refresh_tokens table (opaque SHA-256 hashes only, bound to user_id and role_account_id)
CREATE TABLE IF NOT EXISTS refresh_tokens (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    role_account_id BIGINT NOT NULL REFERENCES role_accounts(id) ON DELETE RESTRICT,
    token_family_id UUID NOT NULL,
    token_hash VARCHAR(128) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    revocation_reason VARCHAR(50),
    replaced_by_id BIGINT REFERENCES refresh_tokens(id) ON DELETE SET NULL,
    user_agent VARCHAR(500),
    ip_address VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_used_at TIMESTAMPTZ,
    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash)
);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user_revoked
    ON refresh_tokens (user_id, revoked_at);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_role_account_id
    ON refresh_tokens (role_account_id);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_family_id
    ON refresh_tokens (token_family_id);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_expires_at
    ON refresh_tokens (expires_at);
