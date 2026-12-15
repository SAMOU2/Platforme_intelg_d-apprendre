# Rapport synthétique avec diagrammes

Référence : main `277b7be` · version 0.15.1.


## Page logique 1 — Plateforme intelligente d’apprentissage de la programmation

Référence fonctionnelle : main 277b7be, application 0.15.1 et migrations PostgreSQL 01 à 25. Cette édition résume le rapport complet sans le remplacer et conserve le même périmètre logiciel.

La plateforme relie comptes, offres d’enseignants, cours, exercices, évaluations et progression. PC1 centralise les autorisations et les données ; JavaFX et le portail mobile donnent accès aux services selon le rôle. L’IA aide l’entraînement sans noter ni valider les niveaux.

Les huit diagrammes demandés proviennent du dossier docs/preuves/diagrammes-v2 : cas d’utilisation, deux vues de données/classes métier, états-transitions et quatre séquences. Ils sont reproduits sans modification ; leur périmètre historique est précisé lorsqu’il diffère de la version récente.

| Pages | Lecture du rapport |
| --- | --- |
| 2–3 | Problématique, fonctionnalités et architecture |
| 4–7 | Cas d’utilisation, structure métier et transitions |
| 8–11 | Séquences : inscription, connexion, test et IA |
| 12–13 | Évolutions récentes et interface mobile |
| 14–15 | Sécurité, validation, bilan et sources |

> Les PNG v2 sont des schémas de conception, pas des captures d’exécution. Les deux captures mobiles sont des rendus Chromium sur données simulées.

Sources : S01, S02


## Page logique 2 — 1. Problématique et fonctionnalités essentielles

Le projet vise un parcours continu : choisir une formation, comprendre le cours, s’entraîner, soumettre une copie et consulter la décision de l’enseignant. L’objectif est d’accompagner sans confondre aide automatisée et évaluation pédagogique. Aucun gain chiffré de réussite scolaire n’est revendiqué.

L’activation d’un compte et l’admission aux cours sont séparées. Après activation et connexion, l’apprenant demande l’accès à une offre ; l’enseignant ou le bot de l’offre décide. Les droits réels sont vérifiés sur PC1, indépendamment du rôle configuré dans le lanceur.

| Rôle | Principales fonctions actuelles |
| --- | --- |
| Administrateur | Créer et filtrer les comptes ; accepter/refuser ; activer/désactiver ; archiver/restaurer ; transférer un enseignant ; consulter le journal. |
| Enseignant | Publier son offre ; traiter les demandes ; créer les niveaux ; éditer et prévisualiser cours/exercices/tests ; corriger et publier les décisions. |
| Apprenant | Choisir une offre ; suivre son parcours ; enregistrer ses réponses ; réviser ; passer/reprendre un test ; consulter ses copies et sa progression. |
| Assistant et bots | IA : expliquer pendant l’entraînement. Bots à règles : trier les comptes ou accepter des demandes, sans noter les apprenants. |

Le parcours principal rassemble Cours, Exercices et Test dans un atelier de niveau. La bibliothèque libre de 54 exercices est distincte des activités des formations : elle propose de l’auto-révision sans note officielle ni déblocage.

L’administrateur n’affecte plus directement l’apprenant à un enseignant et ne publie pas les contenus de cet enseignant. Une validation humaine publiée, et non une réponse du modèle IA, commande la progression.

Sources : S01, S05, S08, S14


## Page logique 3 — 2. Architecture et choix techniques

PC1 héberge le service de salle/découverte, l’API HTTPS et l’accès PostgreSQL 16 dans Docker. PC2, PC3 et PC4 désignent des rôles clients JavaFX ; ils n’accèdent pas directement à la base. Le portail /mobile/ est servi par le même service HTTPS et utilise les mêmes API.

Java 25, JavaFX, Maven Wrapper, Jackson, Angus/Jakarta Mail et ZXing constituent les principaux outils applicatifs. SMTP et NVIDIA sont appelés depuis PC1, sans distribuer les secrets aux clients. pgvector est présent dans PostgreSQL, mais le runtime NVIDIA actuel sélectionne lexicalement des extraits embarqués.

![Figure 1 — Architecture actuelle, reprise du rapport complet. Schéma explicatif ; pas une capture d’application.](../rapport/figures/architecture.png)

La centralisation facilite la cohérence des droits, des sauvegardes et des décisions. Elle crée aussi une dépendance : PC1 doit être accessible ; SMTP et l’assistance distante exigent leurs services externes. Un téléphone doit joindre PC1 avec un certificat reconnu.

Sources : S01, S07, S09, S10


## Page logique 4 — 3. Diagramme de cas d’utilisation

Cette vue présente les trois acteurs humains et les services externes. L’apprenant apprend et soumet ; l’enseignant publie et corrige ; l’administrateur gère les accès et l’exploitation. L’authentification serveur conditionne les opérations.

### Précision pour la version actuelle

Le libellé historique « Gérer comptes, PIN et affectations » ne signifie plus que l’administrateur affecte les apprenants : l’accès aux cours passe désormais par une demande acceptée à l’offre. Le portail mobile, la révision libre, l’archivage et la sauvegarde ne sont pas détaillés dans cette vue ancienne.

![Figure 2 — Diagramme d’origine : 01-cas-utilisation.png, dossier diagrammes-v2, reproduit sans modification.](../preuves/diagrammes-v2/01-cas-utilisation.png)

Sources : S01, S05, D01


## Page logique 5 — 4. Structure métier — identité et comptes

Le dossier v2 fournit un modèle de données avec entités, attributs et liens : il sert ici de vue structurelle des classes métier persistées. Ce n’est pas un diagramme exhaustif des classes Java avec méthodes, héritages et interfaces.

![Figure 3 — Modèle d’identité d’origine : 02-donnees-identite.png. Les PK/FK décrivent la persistance relationnelle, non des signatures Java.](../preuves/diagrammes-v2/02-donnees-identite.png)

L’utilisateur est relié aux sessions, aux codes de connexion et aux appareils de confiance. Les enregistrements de limitation et d’audit complètent la gestion des accès. Session active, preuve e-mail et confiance de 48 heures sont des objets distincts.

La vue s’arrête aux migrations indiquées dans son en-tête. Les tables de récupération du mot de passe et les attributs d’archivage ajoutés plus tard ne sont pas représentés. L’archivage conserve les données et laisse le compte inactif ; restaurer n’équivaut pas à réactiver.

Sources : S04, S06, S07, D01


## Page logique 6 — 5. Structure métier — pédagogie et progression

Le second modèle relie langage, parcours, niveau, contenus, test, copie et progression. Un parcours contient des niveaux ; les copies conservent le sujet et le seuil utilisés. La décision publiée par l’enseignant permet d’actualiser la progression.

![Figure 4 — Modèle pédagogique d’origine : 03-donnees-pedagogie.png, reproduit sans modification.](../preuves/diagrammes-v2/03-donnees-pedagogie.png)

Compléments de la version 0.15.1 : offres et demandes d’inscription, brouillons privés de contenus et d’offres, révisions de publication, réponses privées d’entraînement, archives de niveaux, points de lecture et catégories/thèmes d’exercices.

Les migrations 16 puis 18 à 25 précisent ces évolutions. Les tables SQL font autorité ; cette image historique ne doit pas être présentée comme un modèle complet de la base récente.

Sources : S07, S11, S14, D01


## Page logique 7 — 6. Diagramme d’états-transitions

Les transitions différencient compte, copie, contenu et session. Une demande de compte acceptée reste inactive avant activation ; une copie soumise ne devient corrigée qu’à la publication humaine. Un brouillon pédagogique reste invisible aux apprenants.

![Figure 5 — États-transitions d’origine : 04-etats-transitions.png. Vue de conception, pas journal d’une exécution.](../preuves/diagrammes-v2/04-etats-transitions.png)

La version récente complète ces cycles par l’archivage/restauration des comptes et des niveaux. Une sauvegarde de réponses est une opération interne à EN_COURS ; elle ne transmet pas la copie à l’enseignant. L’horloge est indicative et ne provoque pas de soumission automatique.

Le compte, le jeton de session et le périphérique de confiance ne partagent pas la même durée de vie. La révocation d’un accès et la conservation de son historique sont également des décisions distinctes.

Sources : S04, S06, S07, S14, D01


## Page logique 8 — 7. Séquence — inscription et activation

Le client transmet une demande ; PC1 contrôle et stocke le dossier. Après acceptation humaine ou bot autorisé, le PIN est envoyé par SMTP. L’activation est confirmée côté serveur après validation de ce PIN.

![Figure 6 — Séquence d’origine : 05-sequence-inscription-activation.png.](../preuves/diagrammes-v2/05-sequence-inscription-activation.png)

Le bot de tri est un moteur de règles explicables : aucune pré-acceptation automatique d’un rôle enseignant. L’activation du compte ne remplace pas l’admission dans une offre de formation.

Cette séquence concerne l’inscription de compte, disponible sur desktop. Le portail mobile récent ne propose plus de création de compte, mais conserve l’activation par PIN des comptes existants. Un envoi SMTP accepté et une réception effective sont deux observations différentes.

Sources : S04, S05, S09, D01


## Page logique 9 — 8. Séquence — connexion et poste de confiance

Le mot de passe est vérifié par PC1. Une connexion complète demande ensuite le code reçu par e-mail ; un périphérique déjà reconnu pendant 48 heures peut éviter ce nouvel OTP, mais pas la saisie du mot de passe.

![Figure 7 — Séquence d’origine : 06-sequence-connexion-confiance.png.](../preuves/diagrammes-v2/06-sequence-connexion-confiance.png)

La session et le jeton de confiance sont distincts. Déconnexion et oubli de l’appareil n’ont donc pas la même conséquence. Les contrôles de rôle, d’état actif et d’expiration restent exécutés sur PC1.

Sur mobile, le jeton de session reste en mémoire. Le jeton de confiance utilise un cookie Secure, HttpOnly, SameSite=Strict limité à 48 heures. La couleur personnalisée peut être stockée localement, mais jamais comme substitut d’un mot de passe ou d’une session.

Sources : S04, S06, S09, D01


## Page logique 10 — 9. Séquence — test et correction humaine

PC1 vérifie l’accès et la progression avant de commencer une tentative. L’apprenant soumet sa copie ; l’enseignant prépare puis publie note, commentaire et décision. Le niveau suivant se débloque après validation autorisée.

![Figure 8 — Séquence d’origine : 07-sequence-test-correction.png.](../preuves/diagrammes-v2/07-sequence-test-correction.png)

La version récente intercale un pré-écran sans création automatique de tentative et des sauvegardes/reprises de réponses. Les clients à jour transmettent une révision pour refuser les écritures concurrentes obsolètes.

La copie conserve son sujet photographié ; une publication ultérieure du cours ou du test ne réécrit pas son histoire. L’IA est refusée pendant une copie ouverte ; elle ne produit ni note ni décision pédagogique.

Sources : S11, S12, S14, D01


## Page logique 11 — 10. Séquence — assistance IA à l’entraînement

La question et le code éventuel passent par PC1. Après contrôles de session, de tentative et de quota, le service joint des extraits au fournisseur NVIDIA et vérifie la réponse structurée avant affichage. La clé reste sur le serveur.

![Figure 9 — Séquence d’origine : 10-sequence-ia-entrainement.png.](../preuves/diagrammes-v2/10-sequence-ia-entrainement.png)

Le runtime actuel classe lexicalement jusqu’à quatre extraits du corpus embarqué et peut utiliser trois échanges récents. Les cours personnalisés en PostgreSQL n’alimentent pas automatiquement cet assistant. Les salutations simples peuvent être traitées localement.

Les citations doivent correspondre aux extraits transmis ; cela ne garantit pas toute la justesse pédagogique. Les garde-fous cherchent à refuser les solutions complètes, les notes et la validation de niveau. Le texte libre ne doit contenir aucune donnée privée.

Sources : S06, S10, S14, D01


## Page logique 12 — 11. Fonctionnalités récentes à retenir

Les figures v2 expliquent les mécanismes fondamentaux, mais ne suffisent pas à décrire le produit récent. Les fonctions suivantes complètent le périmètre sans modifier le principe de correction humaine.

| Domaine | Apports de la version étudiée |
| --- | --- |
| Contenus et offres | Éditeurs structurés, prévisualisation, brouillons privés, publication versionnée ; modification et archivage/restauration des niveaux. |
| Travail de l’apprenant | Réponses privées d’exercices enregistrées sur PC1, autosauvegarde et reprise des copies ; bilan et points de lecture. |
| Catalogue d’exercices | Recherche et filtres dans les formations inscrites ; confidentialité des contenus verrouillés. |
| Révision libre | 54 exercices : 18 par langage, répartis en QCM, pratique et théorie. Les 18 QCM ont quatre choix et deux bonnes réponses. |
| Administration | Archivage/restauration, transfert d’enseignant, journal paginé ; protection des suppressions sensibles. |
| Interface | Lecture et édition agrandies, question par question, clavier et mouvement réduit ; décor sans accès aux valeurs des secrets. |

Les QCM de révision à réponses multiples ne changent pas le format des tests notés, qui restent à choix unique pour leurs questions QCM. La révision ne publie aucune note et ne fait pas progresser le parcours.

La sauvegarde durable concerne les activités reliées au serveur. Les brouillons de révision libre restent en mémoire dans leur vue. Le code saisi n’est pas exécuté par ce parcours connecté.

Sources : S07, S08, S12, S14


## Page logique 13 — 12. Portail mobile et illustrations d’interface

Le QR desktop est réservé à l’écran apprenant dans 277b7be. Il contient une adresse, jamais une session. Le portail permet aux apprenants de consulter cours et offres, enregistrer exercices et tests, reprendre et consulter leurs copies. Les fonctions mobiles enseignant/administrateur restent limitées ; l’édition avancée, la correction et l’IA restent sur desktop.

![Capture Chromium sur données synthétiques](../rapport/figures/mobile/connexion-extrait.png)

![Capture Chromium sur données synthétiques](../rapport/figures/mobile/tableau-de-bord-extrait.png)

Figures 10–11 — Vrais rendus Chromium sur API et compte synthétiques : connexion (extrait y=400–1244) et accueil (y=0–844), largeur 390 px. Ce ne sont pas des captures du PC1 réel.

Un certificat reconnu et un accès réseau à PC1 sont nécessaires. Les captures réutilisent les preuves du rapport complet ; aucun nouvel essai de téléphone physique, SMTP ou serveur réel n’est revendiqué.

Sources : S02, S09, S17


## Page logique 14 — 13. Sécurité, déploiement et validation

Les contrôles d’accès reposent sur les sessions et la propriété des objets côté serveur, avec HTTPS et mots de passe hachés. Les secrets SMTP, base et NVIDIA ne sont pas distribués aux clients. Les versions et révisions réduisent les écrasements concurrents ; les clients anciens doivent être mis à jour.

Le déploiement exige sauvegarde, migrations jusqu’à 25 et redémarrage coordonné. Les MSI de classe doivent être liés à l’autorité publique PC1 vérifiée ; les MSI de CI à CA éphémère ne sont pas distribuables sur l’installation réelle.

| Preuve déjà consignée | Résultat et portée |
| --- | --- |
| Python local | 198 tests réussis ; contrats structurels, pas une recette JavaFX. |
| JavaScript local | 23 tests réussis sur la logique du portail. |
| Chromium local | 1 scénario multi-rôles réussi sur fixtures ; source des captures. |
| CI Java/PostgreSQL | 266 recensés, 261 exécutés, 5 ignorés, 0 échec/erreur ; run 49187266415 sur 78d3e9b, inclus dans main. |
| CI Windows | Workflow 49187266343 réussi ; pas une recette du poste PC1 de l’utilisateur. |

Ces résultats sont repris du dossier de preuves du rapport complet, pas annoncés comme une nouvelle exécution pour cette mise en forme. Aucun rendu Microsoft Word/LibreOffice n’est disponible ici ; le PDF compagnon est composé et contrôlé séparément.

L’audit UI/UX conserve 8 constats corrigés côté code, 60 partiels et 1 ouvert. NVDA, appareils physiques, restauration de sauvegarde et pertes réseau métier demandent une recette humaine dédiée.

Sources : S03, S07, S13, S15, S16, S17, S18


## Page logique 15 — 14. Bilan, limites et références

La plateforme relie accès, publication pédagogique, travail sauvegardé et décisions humaines dans un environnement centralisé. L’IA reste une aide ; ni une révision réussie, ni une sauvegarde, ni une réponse du modèle ne remplacent la publication de l’enseignant.

Les priorités sont la recette réelle multi-postes/téléphone, la restauration des sauvegardes, l’accessibilité et l’évaluation pédagogique de l’IA. Le raccordement des cours enseignants au corpus reste un chantier. Ce rapport ne revendique ni conformité globale, ni performance mesurée, ni validation d’examen à enjeu.

### Références principales

[S01–S02] README.md, pom.xml et code à la référence main 277b7be.
[D01] docs/sources-v2/diagrammes-du-projet-v2.md et docs/preuves/diagrammes-v2/*.png : référentiel v2 historique, images reproduites sans modification.
[S04–S07, S11, S14] Services HTTPS, dépôts PostgreSQL, classes d’interface et migrations 01–25.
[S08–S10] docs/revision-rapide.md, docs/portail-mobile.md, docs/assistant-conversation.md et docs/ia/nvidia-nemotron.md.
[S03, S12–S13] Matrice d’audit, suivi UI/UX, preuves de validation et protocole de recette humaine.
[S17–S18] docs/rapport/preuves/ et docs/installateurs-windows.md.

### Exécutions CI citées

[S15] github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49187266415
[S16] github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49187266343

### Registre des illustrations

Figure 1 : architecture du rapport complet. Figures 2–9 : huit PNG originaux de diagrammes-v2 (cas d’utilisation, deux modèles de données, transitions, quatre séquences). Figures 10–11 : extraits Chromium déjà documentés, sur données simulées. Les modèles de données sont des vues structurelles métier, pas une extraction des classes Java.

> Bilan : une progression structurée, une assistance encadrée et une décision pédagogique qui reste humaine.


## Références détaillées

[S01] Vue d’ensemble et lancement — README.md

[S02] Version et dernier changement QR — pom.xml ; VueConnexionServeur.java, bloc role APPRENANT ; commit 78d3e9b

[S03] État de l’audit — docs/matrice-audit-69.md

[S04] Authentification et stockage des comptes — api/service/AuthentificationApiHttps.java ; api/persistence/PostgresAuthentificationService.java

[S05] Offres et bots à règles — docs/inscription-aux-offres.md ; BotInscription.java ; BotDemandes.java

[S06] Récupération et confiance — docs/recuperation-et-suppression-comptes.md ; docs/appareil-confiance-48h.md

[S07] Migrations et configuration PostgreSQL — db/README-db.md ; db/01 à 25-*.sql ; db/docker-compose.yml

[S08] Révision libre et catalogue — docs/revision-rapide.md ; resources/fr/ihm2026/revision/exercices.json

[S09] Portail mobile et confiance navigateur — docs/portail-mobile.md ; PortailMobileHttps.java ; ConfianceNavigateur.java ; AccesMobile.java

[S10] Assistance générative — docs/assistant-conversation.md ; docs/ia/nvidia-nemotron.md ; api/ia/ModeleNvidia.java

[S11] Stockage pédagogique — api/persistence/PostgresPedagogieRepository.java

[S12] Évolutions de l’audit — docs/suivi-audit-ui-ux.md ; docs/preuves-validation-audit.md

[S13] Recette humaine et accessibilité — docs/accessibilite.md ; docs/recette-audit-windows.md

[S14] Composants actuels — ui/commun/EditeurStructure.java ; ui/apprenant/TestServeurView.java ; ExerciceSauvegarde.java ; RevisionRapideView.java ; mobile/app.js

[S15] CI Java/PostgreSQL réussie — https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49187266415

[S16] CI Windows réussie — https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49187266343

[S17] Tests locaux et captures du rapport — outils/tests/*.py ; outils/tests/mobile/portail.test.cjs ; recette-navigateur.cjs ; docs/rapport/preuves/

[S18] Distribution Windows — docs/installateurs-windows.md ; outils/installateur/

[D01] docs/sources-v2/diagrammes-du-projet-v2.md ; docs/preuves/diagrammes-v2/.
