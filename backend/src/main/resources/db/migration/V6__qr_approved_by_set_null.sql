ALTER TABLE qr_challenges
    DROP CONSTRAINT qr_challenges_approved_by_device_fkey,
    ADD CONSTRAINT qr_challenges_approved_by_device_fkey
        FOREIGN KEY (approved_by_device) REFERENCES devices(id) ON DELETE SET NULL;
