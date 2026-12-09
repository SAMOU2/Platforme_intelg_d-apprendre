BEGIN;
CREATE TABLE IF NOT EXISTS brouillons_offres (
 auteur_id BIGINT NOT NULL REFERENCES utilisateurs(id) ON DELETE CASCADE,
 langage TEXT NOT NULL CHECK(langage IN ('java','python','cpp')),
 contenu JSONB NOT NULL CHECK(jsonb_typeof(contenu)='object'),
 version BIGINT NOT NULL CHECK(version>0),
 modifie_le TIMESTAMPTZ NOT NULL DEFAULT now(),
 PRIMARY KEY(auteur_id,langage)
);
COMMIT;
