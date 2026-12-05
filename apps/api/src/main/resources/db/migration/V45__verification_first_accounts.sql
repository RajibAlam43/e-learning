ALTER TABLE users ADD COLUMN onboarding_pending boolean NOT NULL DEFAULT false;
ALTER TABLE users DROP CONSTRAINT chk_users_authentication_method;
ALTER TABLE users ADD CONSTRAINT chk_users_authentication_method
  CHECK (
    (password_hash IS NOT NULL AND btrim(password_hash) <> '')
    OR (google_subject IS NOT NULL AND btrim(google_subject) <> '')
    OR onboarding_pending
  );
