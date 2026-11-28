-- Majuste : identités sociales, codes de secours, journal d'audit
CREATE TABLE social_identities (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider    VARCHAR(20) NOT NULL,        -- GOOGLE, GITHUB, MICROSOFT, META
    provider_id VARCHAR(255) NOT NULL,
    UNIQUE (provider, provider_id)
);

CREATE TABLE backup_codes (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code_hash   VARCHAR(255) NOT NULL,
    used        BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE audit_log (
    id          BIGSERIAL PRIMARY KEY,
    user_id     UUID REFERENCES users(id) ON DELETE SET NULL,
    device_id   UUID REFERENCES devices(id) ON DELETE SET NULL,
    event       VARCHAR(50) NOT NULL,        -- LOGIN_OK, LOGIN_FAIL, OTP_OK, QR_APPROVED, PASSWORD_CHANGED...
    ip          VARCHAR(45),
    details     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_user ON audit_log(user_id, created_at DESC);
