ALTER TABLE order_items ADD COLUMN checkout_position integer;
ALTER TABLE order_items ADD CONSTRAINT chk_checkout_position
  CHECK (checkout_position IS NULL OR checkout_position >= 0);
