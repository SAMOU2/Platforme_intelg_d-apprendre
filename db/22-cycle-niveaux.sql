-- Archivage réversible : les contenus, copies et progressions restent conservés.
BEGIN;
ALTER TABLE niveaux ADD COLUMN IF NOT EXISTS archive_le TIMESTAMPTZ;
ALTER TABLE niveaux ADD COLUMN IF NOT EXISTS motif_archive TEXT;
COMMIT;
