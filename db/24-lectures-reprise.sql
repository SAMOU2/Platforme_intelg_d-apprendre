BEGIN;
CREATE TABLE IF NOT EXISTS lectures_niveaux (
 apprenant_id BIGINT NOT NULL REFERENCES utilisateurs(id) ON DELETE CASCADE,
 niveau_id BIGINT NOT NULL REFERENCES niveaux(id) ON DELETE CASCADE,
 etape TEXT NOT NULL CHECK(etape IN ('COURS','EXERCICES')),
 position_cours DOUBLE PRECISION NOT NULL CHECK(position_cours BETWEEN 0 AND 1),
 position_exercices DOUBLE PRECISION NOT NULL CHECK(position_exercices BETWEEN 0 AND 1),
 vu_le TIMESTAMPTZ NOT NULL DEFAULT now(),
 PRIMARY KEY(apprenant_id,niveau_id)
);
COMMIT;
