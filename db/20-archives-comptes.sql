-- Archivage réversible : ni suppression ni anonymisation des données pédagogiques.
BEGIN;
ALTER TABLE utilisateurs ADD COLUMN IF NOT EXISTS archive_le TIMESTAMPTZ;
ALTER TABLE utilisateurs ADD COLUMN IF NOT EXISTS archive_par BIGINT REFERENCES utilisateurs(id) ON DELETE SET NULL;
ALTER TABLE utilisateurs ADD COLUMN IF NOT EXISTS motif_archive TEXT;
DO $$ BEGIN
 IF NOT EXISTS(SELECT 1 FROM pg_constraint WHERE conname='compte_archive_inactif') THEN
  ALTER TABLE utilisateurs ADD CONSTRAINT compte_archive_inactif CHECK (archive_le IS NULL OR NOT actif);
 END IF;
END $$;
COMMIT;
