-- Complement reproductible (ddl-auto=update ne cree pas ces contraintes). Idempotent.
--   psql -U tp_api -d tp_rest -f scripts/02-schema-complement.sql
-- A executer apres le premier demarrage du profil tp (les tables doivent exister).
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_products_price_positive') THEN
    ALTER TABLE products ADD CONSTRAINT ck_products_price_positive CHECK (price > 0);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_users_email_lower') THEN
    ALTER TABLE users ADD CONSTRAINT ck_users_email_lower CHECK (email = lower(email));
  END IF;
END $$;
