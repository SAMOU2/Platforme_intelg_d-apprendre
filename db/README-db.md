# Base de données — PostgreSQL 16

## Démarrer
```bash
cd db
docker compose up -d          # crée la base, applique 01-schema.sql puis 02-seed.sql
docker compose logs -f postgres
```

## Se connecter
```bash
docker exec -it ihm2026-postgres psql -U ihm2026 -d ihm2026
```
Chaîne de connexion : `jdbc:postgresql://localhost:5433/ihm2026` (utilisateur `ihm2026`, mot de passe `ihm2026`).
Le port hôte par défaut est `5433` pour éviter un conflit avec un PostgreSQL déjà installé sur
Windows. Il peut être remplacé avec la variable `IHM_DB_PORT`.
Pour une base existante, appliquer aussi `08-auth-sessions.sql` puis
`09-inscriptions-et-codes.sql` une fois avec `psql`. Les migrations 10 à 16 s'appliquent de la
même façon, dans l'ordre ; voir [docs/inscription-aux-offres.md](../docs/inscription-aux-offres.md)
pour la migration 16.

## Réinitialiser
```bash
docker compose down -v && docker compose up -d
```

## Contenu
| Fichier | Rôle |
|---|---|
| `01-schema.sql` | tables, énumérations, contraintes, index, trigger de protection des validations |
| `02-seed.sql` | 3 langages, 3 parcours, 15 niveaux, cours du niveau 3 Python, 3 questions, comptes de démonstration (mots de passe hachés) |
| `03-corpus-ia.sql` | corpus de l'agent : cours Java et C++ du niveau 1, table `ia_fragments` (pgvector) |
| `04-ia-index.sql` | fonction `rechercher_fragments()` : HNSW + plein texte français + seuil |
| `05-corpus-v1.sql` | **corpus v1** : 18 cours / 36 blocs (6 notions × 3 langages), retrait des cours de démonstration remplacés, ré-extraction de `ia_fragments` |
| `06-index-v2.sql` | **étape 3** : `ia_fragments_v2` (fragments de 300 à 600 caractères, contexte d'indexation, `CHECK caracteres <= 600`) et `rechercher_fragments_v2()` — HNSW + plein texte + couverture lexicale |
| `07-auth.sql` | Migration idempotente des anciens mots de passe vers bcrypt (pgcrypto) et unicité de l'e-mail sans distinction de casse |
| `08-auth-sessions.sql` | Empreintes de jetons, expiration des sessions et suivi des échecs de connexion |
| `09-inscriptions-et-codes.sql` | Statut d'approbation des comptes et stockage des codes temporaires de connexion |
| `16-offres-et-demandes-inscription.sql` | Offres de formation des enseignants (`offres_enseignants`) et demandes d'inscription des apprenants (`demandes_inscription`) : l'accès aux cours vient de la demande acceptée par l'enseignant ou par son bot, plus d'une affectation par l'administrateur |

Le seed de démonstration utilise le mot de passe `demo` pour les comptes listés, en développement
uniquement. Le mot de passe est stocké sous forme bcrypt ; ne pas conserver ces identifiants en
production. Pour une base déjà créée, appliquer explicitement `07-auth.sql` avec `psql` ; les scripts
d'initialisation Docker ne sont exécutés automatiquement que lors de la création initiale du volume.
La migration refuse de continuer si plusieurs comptes partagent une adresse e-mail après normalisation
de la casse ; résoudre ces doublons avant de la relancer.

Le service serveur lit ses accès PostgreSQL depuis `IHM_DB_URL`, `IHM_DB_USER` et `IHM_DB_PASSWORD`.
Ne pas inscrire le mot de passe dans le dépôt, les arguments du processus ou les journaux.
Les nouveaux mots de passe de compte doivent contenir au moins 12 caractères et ne pas dépasser
72 octets UTF-8 (limite de bcrypt).

## Service d'authentification HTTPS (IHM-004)

Le service d'authentification est un serveur autonome, distinct du client JavaFX et du serveur de
salle. Pour une base déjà créée, appliquer la migration des sessions après `07-auth.sql` :

```powershell
docker exec ihm2026-postgres psql -v ON_ERROR_STOP=1 -U ihm2026 -d ihm2026 `
  -f /docker-entrypoint-initdb.d/08-auth-sessions.sql
docker exec ihm2026-postgres psql -v ON_ERROR_STOP=1 -U ihm2026 -d ihm2026 `
  -f /docker-entrypoint-initdb.d/09-inscriptions-et-codes.sql
```

Le point d'entrée Java est `fr.ihm2026.api.service.ServeurAuthentificationHttps`. Depuis une
configuration d'exécution de l'IDE, renseigner les variables d'environnement suivantes puis lancer
sa méthode `main` :

| Variable | Obligatoire | Valeur par défaut / rôle |
|---|---:|---|
| `IHM_DB_URL` | oui | URL JDBC PostgreSQL, par exemple `jdbc:postgresql://localhost:5433/ihm2026` |
| `IHM_DB_USER` | oui | Utilisateur PostgreSQL |
| `IHM_DB_PASSWORD` | oui | Mot de passe PostgreSQL ; ne pas le placer dans le dépôt |
| `IHM_TLS_KEYSTORE` | oui | Chemin vers le magasin PKCS12 contenant le certificat et la clé privée du serveur |
| `IHM_TLS_PASSWORD` | oui | Mot de passe du magasin ; le fournir par l'environnement d'exécution |
| `IHM_TLS_KEYSTORE_TYPE` | non | `PKCS12` |
| `IHM_AUTH_PORT` | non | `8443` |
| `IHM_BOOTSTRAP_ADMIN_NAME` | si aucun admin n'existe | Nom du premier administrateur |
| `IHM_BOOTSTRAP_ADMIN_EMAIL` | si aucun admin n'existe | E-mail du premier administrateur |
| `IHM_BOOTSTRAP_ADMIN_PASSWORD` | si aucun admin n'existe | Secret initial, fourni uniquement par l'environnement |
| `IHM_SMTP_HOST` | requis pour l'envoi d'e-mails | Hôte SMTP |
| `IHM_SMTP_PORT` | non | `587` (STARTTLS) |
| `IHM_SMTP_FROM` | requis pour l'envoi d'e-mails | Adresse d'expédition |
| `IHM_SMTP_USER` | non | Compte SMTP si authentification requise |
| `IHM_SMTP_PASSWORD` | non | Secret SMTP, fourni par l'environnement |
| `IHM_INSCRIPTION_BOT_MODE` | non | `MANUEL` par défaut ; `DOMAINES` ou `APPRENANTS` pour pré-accepter certains apprenants |
| `IHM_INSCRIPTION_DOMAINES_AUTO` | si mode `DOMAINES` | Domaines apprenants pré-acceptés, séparés par des virgules |
| `IHM_INSCRIPTION_DOMAINES_BLOQUES` | non | Domaines jamais pré-acceptés par le bot |

Au premier démarrage, si aucun compte administrateur n'existe, les trois variables
`IHM_BOOTSTRAP_ADMIN_*` sont obligatoires pour créer un administrateur actif et accepté. Ce compte
est créé une seule fois; supprimer ces variables après l'amorçage. SMTP doit être configuré pour
recevoir les codes de connexion et les notifications de décision.

Utiliser un certificat approuvé par tous les postes clients, dont le nom DNS ou l'adresse IP
correspond à l'adresse utilisée par les postes. Ne pas exposer le service avant d'avoir configuré
ce certificat et protégé ses secrets. Le serveur ne démarre pas si la configuration TLS ou la
connexion PostgreSQL est absente ; il ne bascule jamais vers HTTP. Le handler rejette également
les requêtes reçues sur un échange HTTP avec le statut `426 Upgrade Required`.

Routes disponibles :

| Méthode et route | Accès | Résultat |
|---|---|---|
| `POST /api/auth/inscription` | Public, HTTPS uniquement | Crée une demande inactive ; le bot PC1 peut pré-accepter un apprenant éligible, sans supprimer l'activation par PIN e-mail |
| `POST /api/auth/connexion` | Public, HTTPS uniquement | Vérifie les identifiants ; ouvre directement la session si le poste de confiance est encore dans ses 48 heures, sinon envoie un code à usage unique par e-mail |
| `POST /api/auth/code` | Public, HTTPS uniquement | Vérifie le code et retourne le jeton et l'identité chargés depuis PostgreSQL ; peut créer un appareil de confiance de 48 heures si l'utilisateur l'a demandé |
| `POST /api/auth/appareil-confiance/oublier` | Jeton de confiance présenté, HTTPS uniquement | Révoque l'appareil de confiance correspondant |
| `GET /api/auth/session` | Jeton actif | Vérifie et renouvelle l'expiration d'inactivité |
| `POST /api/auth/deconnexion` | Jeton actif | Révoque la session et retourne `204` |
| `GET /api/admin/comptes` | Administrateur | Liste filtrée et paginée dans PostgreSQL (`recherche`, `domaine`, `statut`, `role`, `actif`, `page`, `taille`) avec avis du bot |
| `PATCH /api/admin/comptes/decision` | Administrateur | Accepte ou refuse une demande et notifie le demandeur par e-mail |
| `PATCH /api/admin/comptes/decisions` | Administrateur | Traite un lot borné de demandes cochées et rapporte chaque e-mail non envoyé |
| `POST /api/admin/invitations` | Administrateur | Génère un PIN individuel et l'envoie à l'adresse e-mail liée |

Une inscription démarre inactive et en attente. Selon la politique PC1, le bot peut
pré-accepter uniquement un apprenant éligible; les enseignants et les exceptions restent soumis
à l'administrateur. Dans tous les cas, le PIN d'activation est valable 48 heures, lié à un seul e-mail et rôle, limité à
cinq essais, à usage unique et stocké uniquement sous forme bcrypt dans `invitations_inscription`.
Il n'est jamais conservé en clair dans un fichier JSON. Un compte refusé ou en attente ne peut pas
se connecter. Le code de connexion par e-mail est également à usage unique, haché en base et expire
après 10 minutes. Après ce code, l'utilisateur peut faire confiance à son poste pendant 48 heures :
le mot de passe reste vérifié, mais aucun nouveau code n'est envoyé avant expiration ou révocation.
L'envoi d'e-mail exige une configuration SMTP valide. La découverte du serveur
local se fait automatiquement en UDP, sans PIN de salle.
Si l'envoi du PIN échoue après sa création, l'interface affiche l'erreur SMTP; une nouvelle
génération invalide l'invitation précédente et envoie un nouveau PIN.

Ordre d'exécution : `01` → `02` → `03` → `05` → `04` → `06`, puis :
```bash
cd ia
python3 indexer.py --mode blocs   # ia_fragments   : un bloc = un fragment (étape 2)
python3 indexer.py                # ia_fragments_v2 : découpage 300-600, recouvrement 15 % (étape 3)
```
Les deux tables coexistent volontairement : sans elles, aucune comparaison avant/après n'est
possible sur le même jeu de questions. Mesure : `python3 evaluer_etape3.py`.
`05-corpus-v1.sql` doit précéder `04` : il réécrit le contenu de `ia_fragments`, et `04` crée la
fonction qui le lit. Le fichier est **idempotent** (relançable sans doublon) et il est **généré** :
ne pas le modifier à la main, relancer `python3 ia/corpus/construire.py`.

## Encodage : la base doit être en UTF8
Le corpus est en français. Sur une base créée en `SQL_ASCII`, `ia/indexer.py` échoue sur
`UnicodeDecodeError` (constaté le 27/10/2026). Vérifier puis recréer si besoin :
```sql
SHOW server_encoding;                                    -- doit renvoyer UTF8
CREATE DATABASE ihm2026 WITH TEMPLATE template0 ENCODING 'UTF8'
       LC_COLLATE 'C.UTF-8' LC_CTYPE 'C.UTF-8';
```
Le conteneur `docker-compose.yml` crée déjà la base en UTF8.

## Vérification effectuée (27/10/2026, corpus v1)
Scripts exécutés sur **PostgreSQL 17.11 + pgvector**, base vide créée en UTF8 :
```
01-schema.sql     → OK (15 tables, 5 énumérations, 1 trigger)
02-seed.sql       → OK (7 comptes, 15 niveaux, 12 propositions, 5 progressions)
03-corpus-ia.sql  → OK (3 cours, 11 fragments de démonstration)
05-corpus-v1.sql  → OK (18 cours, 36 blocs) — rejoué une seconde fois : aucun doublon
04-ia-index.sql   → OK (index HNSW + GIN, fonction de recherche)
ia/indexer.py     → 36 vecteurs écrits (12 par langage)
ia/evaluer.py     → top-1 73 %, top-5 92 %, témoin top-1 77 % (60 questions gelées)
```
Trois anomalies réelles trouvées par ces exécutions et corrigées :
1. `02-seed.sql` référençait `v.rang` dans un `JOIN` antérieur à sa déclaration (invisible pour un
   analyseur statique) — corrigé en v0.2.0 ;
2. une base en `SQL_ASCII` faisait échouer l'indexation sur `UnicodeDecodeError` — l'encodage UTF8
   est désormais une condition écrite ci-dessus ;
3. les cours de démonstration (`Fonctions et modules`, `Méthodes et valeur de retour`,
   `Fonctions, retour et surcharge`) redisaient une partie de la grille et faisaient citer deux
   fois la même notion : ils sont repassés en `BROUILLON` par `05-corpus-v1.sql`, jamais supprimés.

Après `05-corpus-v1.sql` : **6 cours et 12 blocs PUBLIE par langage**, exactement (contrôle SQL
exécuté) ; les 18 sections produites par le corpus sont identiques à celles d'`ia_fragments`.

## Vérification de l'étape 3 (27/10/2026)
```
06-index-v2.sql  → OK (table ia_fragments_v2, CHECK taille, HNSW, GIN, fonction v2)
indexer --mode blocs → 36 fragments (145-437 car.)
indexer             → 25 fragments (305-584 car.), 0 hors bornes
evaluer_etape3.py   → réglage sur 20 questions, mesure sur 40 :
                      top-5 100 % (v1 : 98 %), fuites hors domaine 1/4 (v1 : 4/4)
test_decoupage.py   → 8 tests verts (taille, recouvrement, coupes propres, couverture du corpus)
```
Anomalie réelle trouvée par les tests de propriété : la première règle de recouvrement prenait
« la dernière phrase » du fragment précédent, soit 40 caractères au lieu de 90 sur le cours
*Boucles en C++*. La mesure ne le voyait pas ; le test, si.

## Points de conception portés par le schéma
- **Un seul rôle par compte** : colonne `utilisateurs.role` (énumération), pas de table de jointure — l'invariant du modèle AD1 est impossible à violer.
- **Un niveau validé le reste** : trigger `trg_proteger_validation` — modifier un seuil ne réécrit jamais le passé (décision E2).
- **Une seule bonne réponse par QCM** : index unique partiel `uq_une_bonne_reponse`.
- **Trois toolchains épinglés** : `langages.version` + `langages.image_execution` (Python 3.12, OpenJDK 21 LTS, C++20) — RG-24, BNF-L5.
- **L'IA ne note pas** : aucune colonne de note dans `aides_ia` ; l'agent n'a pas de chemin vers `tentatives`/`progressions` (RG-13).
- **Traçabilité** : `journal_audit` en JSONB + index sur la date (BNF-06).

## Migration 10 — correction humaine

`10-correction-enseignant.sql` ajoute les affectations et métadonnées de copie sans
réinitialiser les tables existantes. Sauvegarder la base, arrêter HTTPS puis appliquer
avec `psql -v ON_ERROR_STOP=1 -f ...` sur les volumes existants. Instructions et recette :
[parcours de correction](../docs/parcours-correction-enseignant.md).

## Migration 11 — entraînements associés aux niveaux

`11-contenus-niveaux.sql` ajoute les énoncés et codes de départ d'entraînement, sans
modifier les comptes ni les copies existantes. Appliquer après 10, sur base sauvegardée.
Voir [les étapes par niveau](../docs/parcours-par-niveau.md).

## Migration 12 — parcours des enseignants

`12-parcours-enseignants.sql` associe un parcours à chaque enseignant/langage. Ne déplace
aucun niveau existant et ne modifie aucune copie. Appliquer après 11 sur base sauvegardée.
La première publication d'un niveau du nouvel enseignant active ce parcours pour ses
apprenants inscrits dans ce langage. Lire [la procédure de bascule](../docs/niveaux-enseignant.md).

## Migration 13 — index de la file des comptes

`13-scalabilite-comptes.sql` ajoute uniquement des index pour filtrer et paginer les comptes
par statut, rôle, date d'arrivée et domaine e-mail. Elle ne supprime ni ne réécrit les comptes.
Sauvegarder la base, arrêter HTTPS, appliquer après 12, puis relancer. Détails et recette :
[scalabilité des inscriptions](../docs/scalabilite-inscriptions.md).

## Migration 14 — appareils de confiance de 48 heures

`14-appareils-confiance-48h.sql` crée la table des empreintes de jetons de poste de confiance.
Elle ne modifie ni les comptes ni les sessions. Sauvegarder la base, arrêter HTTPS, appliquer
après 13, puis relancer. Détails et recette :
[appareil de confiance de 48 heures](../docs/appareil-confiance-48h.md).

## Migration 15 — mot de passe oublié

Avant déploiement, sauvegarder PostgreSQL et arrêter le service HTTPS sur PC1. Appliquer d'abord
les migrations 07 à 14, puis depuis PowerShell à la racine du projet :

```powershell
Get-Content -Raw -Encoding UTF8 .\db\15-reinitialisation-mot-de-passe.sql | docker exec -i ihm2026-postgres psql -v ON_ERROR_STOP=1 -U ihm2026 -d ihm2026
```

Vérifier que la commande réussit, puis relancer le serveur HTTPS avec le nouveau code. Docker
initialise automatiquement les nouveaux volumes, mais ne migre **pas** les volumes existants.
Les clients doivent également être mis à jour (et les MSI reconstruits pour la distribution).
La migration ne stocke pas de mot de passe en clair et ne supprime pas les comptes.
Voir [récupération et suppression des comptes](../docs/recuperation-et-suppression-comptes.md).

## Migration 16 — offres des enseignants et demandes d'inscription

`16-offres-et-demandes-inscription.sql` crée `offres_enseignants` (titre, présentation, ouverture,
acceptation automatique) et `demandes_inscription` (nom saisi par l'apprenant, message, statut,
décideur `BOT`/`ENSEIGNANT`/`APPRENANT`, motif). Elle ne supprime ni ne réécrit aucune donnée :
les affectations déjà enregistrées restent valables. Appliquer après 15, sur base sauvegardée,
service HTTPS arrêté :

```powershell
Get-Content -Raw -Encoding UTF8 .\db\16-offres-et-demandes-inscription.sql | docker exec -i ihm2026-postgres psql -v ON_ERROR_STOP=1 -U ihm2026 -d ihm2026
```

L'administrateur n'affecte plus les apprenants : l'accès aux cours vient de la demande acceptée
par l'enseignant ou par le bot de son offre. Détails, politique du bot
(`IHM_DEMANDE_BOT_MODE`) et recette :
[inscription aux offres](../docs/inscription-aux-offres.md).

## Migration 17 — offres de démonstration (facultative)

`17-offres-demonstration.sql` publie des offres de formation pour les comptes de démonstration
(`sofia.meziane@univ.dz`) en Python, Java et C++, et rattache l'enseignante à son parcours
(migration 12). Sans cette étape, le catalogue de l'apprenant est vide au premier lancement.
Le script est **idempotent** (`ON CONFLICT DO NOTHING`) : il ne réécrit jamais une offre déjà
rédigée sur PC1 et ne supprime rien. Ne pas l'appliquer en production.

## Appliquer les migrations manquantes en une commande

Un volume Docker existant ne rejoue jamais `db/*.sql`. Le message
« Mise à jour de la base nécessaire : sur PC1, lancer postes\appliquer-migrations-PC1.cmd »
signifie que la base est plus ancienne que le code. Sur PC1, Docker Desktop démarré :

```powershell
postes\appliquer-migrations-PC1.cmd -Simulation          # lit l'état, n'écrit rien
postes\appliquer-migrations-PC1.cmd                      # sauvegarde puis applique
postes\appliquer-migrations-PC1.cmd -AvecDemonstration   # + offres de démonstration
```

Le script vérifie chaque migration avec `to_regclass`, affiche celles qui manquent, écrit une
sauvegarde `pg_dump` dans `sauvegardes\`, puis n'applique que les fichiers absents. Il ne
supprime ni table, ni donnée, ni volume. Redémarrer `postes\authentification-PC1.bat` ensuite.

Si le conteneur `ihm2026-postgres` existe mais est arrêté (`container ... is not running`, cas
courant après une extinction du poste), le script le relance avec `docker start` — jamais de
suppression — puis attend jusqu'à 30 secondes que PostgreSQL accepte les connexions.

`postes\authentification-PC1.bat` fait déjà ce contrôle à chaque démarrage, en mode silencieux
(`-Auto`), une fois Docker démarré : la base est ainsi mise à niveau toute seule après un
`git pull`, ce qui supprime le message « Mise à jour de la base nécessaire » dans l'interface.
Ce mode n'applique jamais `17-offres-demonstration.sql`, s'arrête proprement — sans rien modifier —
si la base n'est pas encore joignable (code 2, la vérification est refaite au démarrage suivant),
et laisse le service démarrer si une migration échoue. Pour le désactiver :

```bat
set "IHM_MIGRATIONS_AUTO=0"
```

## Lanceur automatique Docker / PostgreSQL sous Windows (PC1)

Double-cliquer `postes\demarrer-docker-PC1.bat` ou lancer depuis PowerShell :

```powershell
.\postes\demarrer-docker-PC1.bat
```

Le lanceur charge la configuration locale sans afficher ses secrets, démarre Docker Desktop
si nécessaire (installation initiale requise), attend le moteur jusqu'à 120 secondes, puis
exécute `docker compose -f db/docker-compose.yml up -d --wait --wait-timeout 120 postgres`.
Compose v2 avec support `--wait` est requis. Le délai d'attente Docker ne borne pas le temps
d'un téléchargement initial d'image ni tous les blocages possibles du CLI Docker.

`postes\authentification-PC1.bat` appelle automatiquement ce lanceur avant compilation/HTTPS
pour une URL JDBC locale explicite (`localhost`, `127.0.0.1` ou `[::1]`) dont le port correspond
à `IHM_DB_PORT` (5433 par défaut). Les URL externes ou ports différents sont laissés intacts.
Pour une configuration personnalisée, démarrer votre base vous-même ou régler explicitement
le port Compose ; ne pas supposer que ce lanceur gère une autre instance PostgreSQL.
Pour désactiver cet appel automatique, ajouter dans `configuration-PC1.local.cmd` :

```bat
set "IHM_DB_DEMARRAGE_AUTO=0"
```

Aucune suppression de volume ni réexécution automatique des migrations sur une base existante.
Le statut healthy vérifie que PostgreSQL accepte des connexions : il ne valide pas les mots de
passe JDBC, le schéma ni les migrations. Si HTTPS refuse encore la base après ce démarrage,
vérifier ces paramètres. Le lanceur ne démarre pas une seconde instance HTTPS et n'installe
pas de démarrage à l'ouverture de session Windows. Les clients PC2/PC3/PC4 n'utilisent pas Docker.

Vérifications Windows à faire : Docker ouvert/fermé, second lancement avec PostgreSQL déjà
prêt, Docker absent ou WSL indisponible, échec Compose, URL externe, désactivation automatique.
Les contrôles Python du dépôt sont structurels ; Windows/Docker Desktop non exécutés dans
le sandbox. Ne jamais supprimer les volumes pour corriger une erreur de démarrage.

## Migration 18 — brouillons de contenus enseignants

`18-brouillons-contenus.sql` crée une table privée de brouillons par auteur, niveau et type
(cours/entraînement ou sujet de test). Elle ne modifie pas les contenus publiés ni les notes.
Les versions empêchent l'écrasement silencieux d'un brouillon enregistré par un autre éditeur.

Sur une base PC1 existante, sauvegarder la base puis lancer `postes\appliquer-migrations-PC1.cmd`
avant de déployer les éditeurs mis à jour. Ne pas supprimer le volume Docker. Le montage Compose
ne lance cette migration automatiquement que pour une nouvelle base vide. Les tests d'intégration
pédagogiques nécessitent désormais la migration 18.

## Migration 19 — contrôle des publications concurrentes

`19-version-publication-contenus.sql` ajoute la révision d'édition aux niveaux. Appliquer via
`postes\appliquer-migrations-PC1.cmd` après la migration 18, avant de lancer le nouveau serveur.
Un éditeur périmé ne peut plus remplacer une publication plus récente : il doit préserver son
brouillon et recharger. Les anciens clients sans révision ne sont acceptés qu'à la révision zéro ;
après une première publication ils doivent être mis à jour. Tester cette transition en recette.

### Migration 20 — archives de comptes

Appliquer `20-archives-comptes.sql` après 18 et 19 avant de déployer cette version.
L'archivage ajoute date, auteur et motif au compte, sans effacer son historique.
Une contrainte interdit d'activer un compte encore archivé. Restaurer l'archive
ne réactive pas le compte. Le transfert pédagogique intégral est une opération
administrateur séparée, atomique, sans fusion de parcours : un destinataire
ayant déjà un parcours/offre du même langage est refusé. Les copies non publiées
sont reprises ; les copies publiées conservent le correcteur initial. Les
brouillons privés ne sont pas transférés. La reprise de propriété des niveaux
incrémente leur révision pour empêcher une ancienne fenêtre de publier.

### Migration21 — réponses d'entraînement

Appliquer `21-reponses-entrainement.sql` avant le déploiement. Réponses privées
par apprenant et identifiant d'exercice, version optimiste pour éviter les
écrasements entre fenêtres. La publication remplace les exercices en les
retirant de la publication sans effacer les anciennes réponses. Pas de note
ni d'exécution automatique. L'accès au niveau et l'exercice publié sont
revérifiés à chaque écriture.

### Migrations22–24 — cycle, offres privées et reprise

Appliquer22-cycle-niveaux.sql,23-brouillons-offres.sql et24-lectures-reprise.sql
avant de démarrer cette version. Sauvegarder la base au préalable.

- Les archives de niveaux ne suppriment ni contenu, ni copies, ni progressions.
  Le retrait d'un prérequis publié est refusé tant que ses suivants restent publiés.
- Les dates du niveau bornent l'accès aux tests : elles ne déclenchent pas une
  publication automatique et ne masquent pas le cours hors période.
- Les brouillons d'offres sont privés par auteur/langage et versionnés. Leur
  sauvegarde ne publie rien ; la reprise est explicite.
- Les consultations conservent étape et positions de lecture par compte/niveau.
  Elles indiquent une consultation, pas la preuve d'un apprentissage achevé.
  Le bilan est calculé sur les validations publiées du parcours actuellement accessible.

### Migration25 — onglet Exercices

Appliquer `25-catalogue-exercices.sql` avant de démarrer cette version (après sauvegarde).
Ajoute les métadonnées catégorie/thème aux entraînements. Les anciens exercices
restent `NON_CLASSE` : aucun classement pratique/théorique n'est inventé.
Le professeur peut renseigner la catégorie et le thème dans l'éditeur d'exercices,
puis publier. Sans thème, le titre du niveau sert au filtrage.

Le nouvel onglet apprenant agrège seulement les parcours des enseignants auxquels
le compte est effectivement affecté. La liste est paginée côté serveur (25 éléments).
Les niveaux verrouillés restent identifiables, sans exposer leur énoncé, y compris
par la recherche. Les évaluations contenant des QCM apparaissent comme un accès
à leur préparation, sans révéler leurs questions ni corrigés, sans démarrer de copie.
Les QCM ne sont pas convertis en entraînements libres. Le bouton d'un entraînement
ouvre les exercices de son niveau, avec leurs réponses privées existantes.
