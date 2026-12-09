-- Brouillons privés de l'auteur, distincts des contenus publiés. Ne supprime aucune donnée.
BEGIN;
CREATE TABLE IF NOT EXISTS brouillons_contenus (
    auteur_id BIGINT NOT NULL REFERENCES utilisateurs(id) ON DELETE CASCADE,
    niveau_id BIGINT NOT NULL REFERENCES niveaux(id) ON DELETE CASCADE,
    type_editeur TEXT NOT NULL CHECK (type_editeur IN ('contenus','test')),
    contenu JSONB NOT NULL CHECK (jsonb_typeof(contenu)='object'),
    version BIGINT NOT NULL DEFAULT 1 CHECK (version > 0),
    modifie_le TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (auteur_id,niveau_id,type_editeur)
);
COMMIT;
