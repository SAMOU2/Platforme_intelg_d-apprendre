-- Métadonnées explicites : ne pas inventer le type des anciens exercices.
BEGIN;
ALTER TABLE entrainements_niveaux ADD COLUMN IF NOT EXISTS categorie TEXT NOT NULL DEFAULT 'NON_CLASSE'
 CHECK(categorie IN ('NON_CLASSE','PRATIQUE','THEORIQUE'));
ALTER TABLE entrainements_niveaux ADD COLUMN IF NOT EXISTS theme TEXT NOT NULL DEFAULT '' CHECK(length(theme)<=120);
COMMIT;
