-- Révision serveur commune aux contenus et au sujet d'un niveau.
BEGIN;
ALTER TABLE niveaux ADD COLUMN IF NOT EXISTS revision_edition BIGINT NOT NULL DEFAULT 0;
COMMIT;
