-- Majuste : appareils et défis QR
CREATE TABLE devices (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    brand        VARCHAR(100),
    model        VARCHAR(100),
    os_version   VARCHAR(50),
    last_ip      VARCHAR(45),
    trusted      BOOLEAN NOT NULL DEFAULT FALSE,
    last_seen_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE qr_challenges (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id              UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    requesting_device_id UUID NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
    nonce                VARCHAR(255) NOT NULL UNIQUE,
    status               VARCHAR(20) NOT NULL DEFAULT 'PENDING',  -- PENDING, APPROVED, DENIED, USED, EXPIRED
    approved_by_device   UUID REFERENCES devices(id),
    expires_at           TIMESTAMPTZ NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);
