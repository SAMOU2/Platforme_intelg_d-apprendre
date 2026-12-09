-- Réponses privées par compte et exercice, y compris après remplacement du contenu.
BEGIN;
CREATE TABLE IF NOT EXISTS reponses_entrainement (
 apprenant_id BIGINT NOT NULL REFERENCES utilisateurs(id) ON DELETE CASCADE,
 exercice_id BIGINT NOT NULL REFERENCES entrainements_niveaux(id) ON DELETE CASCADE,
 reponse TEXT NOT NULL CHECK(length(reponse)<=16000),
 version BIGINT NOT NULL DEFAULT 1 CHECK(version>0),
 modifie_le TIMESTAMPTZ NOT NULL DEFAULT now(),
 PRIMARY KEY(apprenant_id,exercice_id)
);
COMMIT;
