# Suivi de l’audit UI/UX fourni par l’utilisateur

Référence : `Platform_UI_UX_Audit.pdf`, 19 pages, 69 constats. Ce suivi distingue les changements de code des validations réellement effectuées. L’audit complet n’est **pas** clos.

## Premier lot implémenté

| Constat | Modification | Limite / recette restante |
|---|---|---|
| 04 — confiance du poste | Le changement d’adresse remet explicitement la case à l’état de confiance de cette identité. | Tester deux comptes successifs sur un poste partagé. |
| 11 — clic sur destination active | Les entrées de navigation ne reconstruisent plus la destination déjà active. | Historique contextuel complet et protection de toutes les sorties restent à développer. |
| 12 — changement de langage | Retour au parcours apprenant ou à la gestion enseignant, au lieu de recharger un atelier sans niveau. | Protection des brouillons et filtrage des listes enseignant restent ouverts. |
| 17 — ancienne acceptation | Seule l’affectation actuelle donne le bouton d’ouverture ; une ancienne acceptation est indiquée comme historique. | Confirmation nominative du changement d’enseignant et ciblage serveur de l’offre à renforcer. |
| 18 — actualisation identique | Callback de fin de lecture indépendant du changement des données ; libération du bouton et date mise à jour sans reconstruire les cartes identiques. | Tester trois actualisations successives et le focus clavier. |
| 22 — données personnelles | Le tableau de bord connecté lit `niveaux` sur PC1, comme le parcours ; aucune donnée de démonstration n’est utilisée. Absence de note distincte de zéro. | Comparer avec les résultats publiés de vrais comptes de test. |
| 23 — cibles du tableau de bord | L’ouverture définit langage, identifiant, rang et étape du niveau affiché. Aucun raccourci connecté ne lance directement un test. | Reprise d’une tentative précise à ajouter avec la sauvegarde serveur. |
| 25, 27 — vocabulaire | Niveau verrouillé accompagné du prérequis ; absence de note affichée comme « Pas encore évalué ». | Tentatives épuisées, copie en attente et dates détaillées restent à traiter. |
| 26 — parcours vide | Ne déduit plus une absence d’inscription d’une liste vide. | Lecture indépendante de l’admission encore nécessaire pour distinguer exactement chaque état. |
| 57 — confirmation de correction | Récapitulatif nominatif : copie, langage, niveau, note, seuil, décision et commentaire publié. | Conservation de la sélection après publication et reçu restent à faire. |
| 64 — diagnostic honnête | Le bouton montrant l’activité IA est renommé « Diagnostic IA », au lieu de prétendre afficher le journal des comptes. | Véritable historique des actions administratives à implémenter. |
| 68 — démonstration | Les données locales du tableau de bord sont explicitement marquées fictives. | Vérifier et marquer les autres variantes locales. |

## Bloquants P0 encore ouverts

- **17 (partiel)** : confirmer le changement d’enseignant avec son impact ; vérifier l’offre exacte à l’ouverture.
- **22 (code corrigé, recette requise)** : prouver l’égalité tableau de bord / parcours / notes publiées sur les postes réels.
- **Récupération des réponses de test** : stockage durable côté serveur, restauration, état de sauvegarde et gestion réseau. Ne pas annoncer d’autosauvegarde avant cette livraison.
- **Publication de contenus enseignant** : édition préremplie, brouillons récupérables, publication atomique avec conservation du travail après échec.
- **61 — suppression définitive** : aperçu concret de l’impact, archivage/transfert, séparation des actions courantes. Le flux destructif existant n’est pas sécurisé par ce premier lot.

## Autres travaux de l’audit restant à planifier

- Pages 3–4 : découverte, inscription, activation, renvoi de code et validation des formulaires sans fermer le dialogue.
- Page 5 : historique contextuel, protection des sorties, navigation compacte, préférences persistantes, réduction des animations et tests NVDA.
- Pages 6–7 : confirmation de changement d’enseignant, historique daté, admission indépendante, action principale de reprise.
- Pages 8–10 : lecture de cours et code, brouillons d’entraînement, assistant à la demande, démarrage explicite du test, sauvegarde durable, revue finale et remédiation.
- Pages 11–12 : admissions et création/publication dans un espace de niveau stable avec prévisualisation et versions.
- Page 13 : file de correction, brouillons partiels persistants par copie, panneau de correction dédié, reçu de publication.
- Pages 14–15 : portée des sélections, suppression isolée avec impact, journal réel, reprise des envois échoués, unification des routes et états réseau.
- Pages 16–19 : appliquer les exemples d’interaction après les corrections de fiabilité ; recette par rôle et variantes de démonstration.

## Validation

`python3 -m unittest discover -s outils/tests -p test_audit_ui_ux.py` vérifie la structure du premier lot uniquement.

Restent obligatoires avant acceptation : compilation Java 25, tests PostgreSQL, scénarios apprenant/enseignant/administrateur, coupures réseau, Windows à 125 % et 150 %, deux thèmes, clavier seul et NVDA. Aucune validation visuelle ou utilisateur n’est revendiquée dans ce lot.

## Deuxième lot — réponses de test récupérables

- Action serveur `sauvegarder-tentative` : enregistre les réponses partielles et le code, sans soumission ni note. Contrôle du propriétaire, état EN_COURS sous verrou, identifiants de questions et propositions QCM validés. Les limites de taille restent appliquées.
- La reprise renvoie les réponses et le code déjà enregistrés. Le client restaure champs texte et choix QCM.
- Sauvegarde différée après saisie, une requête à la fois ; nouvelle sauvegarde si la saisie évolue pendant la requête. État explicite et bouton de nouvelle tentative après échec.
- « Enregistrer et reprendre plus tard » attend la confirmation serveur. Navigation, changement de langue, déconnexion et fermeture normale sont bloqués tant que le travail du test n’est pas enregistré ou qu’une opération est en cours.
- Les copies en cours ne sont plus présentées à l’enseignant : les brouillons de l’apprenant ne sont pas des soumissions.
- Aucune nouvelle migration : utilisation de `reponses_snapshot` et `code_source` existants.

Limites : une fermeture forcée du processus ou une panne avant confirmation serveur peut toujours perdre la dernière saisie ; pas de cache local hors ligne. L’édition simultanée de la même tentative sur deux postes n’est pas couverte par un verrou de version. La protection des brouillons enseignants reste à faire. Les tests PostgreSQL et le scénario réel de coupure/reconnexion restent à exécuter avant de clore ce P0.

## Troisième lot — brouillons de correction du professeur (constats 55 et 57)

- Le serveur accepte un brouillon partiel de correction : note nulle, commentaire vide ou en cours. La publication exige toujours une note valide, un commentaire non vide et une décision compatible avec le seuil.
- Enregistrement automatique après deux secondes sans modification, ciblé sur l'identifiant de copie et le client authentifié capturés. Le formulaire est temporairement neutralisé pendant la requête.
- Les changements de copie, actualisations et sorties normales sont protégés si le brouillon n’est pas enregistré ; les champs restent en place après échec.
- Après confirmation serveur, la ligne sélectionnée est mise à jour sans recharger toute la table : la sélection et la position de lecture restent conservées.
- Le statut indique le numéro de copie et l'heure de confirmation locale. La note et le commentaire du brouillon restent invisibles à l'apprenant avant publication.

Ce lot concerne les **corrections de copies**, pas encore les éditeurs de cours/exercices/tests. Les brouillons de contenus enseignants, le versionnement et la publication atomique restent ouverts. Recette obligatoire : commentaire partiel sur A, attendre confirmation, ouvrir B, revenir à A ; couper le réseau pendant la sauvegarde et vérifier qu'aucune saisie n'est perdue ni appliquée à B.

## Quatrième lot — édition des contenus sans fermeture sur échec

- Les actions de gestion des niveaux ouvrent le niveau sélectionné (langage, rang, titre affichés en permanence), sans demander une seconde sélection.
- Nouvelle lecture serveur `edition-niveau` réservée à l'auteur autorisé : préremplissage avec cours, entraînement, code, questions actives et durée existants.
- Les formulaires restent ouverts pendant la validation et les erreurs réseau/serveur ; les saisies ne sont pas effacées. Publication confirmée explicitement avant d'afficher le succès.
- Prévisualisation avant publication et confirmation de la cible. Fermeture protégée contre les modifications non publiées et les requêtes en cours.
- Pour éviter une perte de structure, l'éditeur simple refuse de transformer les QCM, énoncés multilignes, cours multiblocs ou niveaux avec plusieurs entraînements. Leurs contenus restent intacts ; un éditeur structuré reste à développer.

**Non livré :** les saisies de cet éditeur ne sont pas encore des brouillons persistants serveur. La fermeture confirmée ou forcée peut les perdre. Pas encore de versions concurrentes ni restauration après redémarrage. Ce lot améliore la récupération après échec de publication mais ne clôt pas le P0 « brouillons de contenus durables ». Aucun nouveau schéma SQL nécessaire pour ce lot.

Recette : sélectionner le niveau 2, ouvrir son cours existant, modifier puis prévisualiser, couper le réseau avant publication, vérifier que les champs restent remplis ; reconnecter et republier sur le même niveau. Tester les refus d'accès d'un autre professeur et d'un apprenant.

## Cinquième lot — brouillons de contenus persistants (migration 18)

- Bouton explicite « Enregistrer le brouillon privé » : stockage PostgreSQL, distinct de la publication, autorisé seulement à l'éditeur du niveau. Les champs incomplets restent sauvegardables dans les limites de taille.
- Réouverture : proposition datée de reprendre le brouillon ou de conserver les contenus publiés comme point de départ. Le brouillon n'est jamais présenté comme publié.
- Version du brouillon vérifiée sous verrou du niveau ; un enregistrement concurrent avec une ancienne version est refusé sans effacer les champs locaux.
- Les brouillons de cours/entraînement et de test sont séparés par auteur et par niveau. Ils ne sont pas accessibles aux apprenants.
- La publication conserve séparément le dernier brouillon privé ; à la réouverture, son éventuelle ancienneté est annoncée et sa restauration reste volontaire.

Déploiement : appliquer `db/18-brouillons-contenus.sql` via le script de migrations PC1, avant le nouveau serveur et les clients. Montage initial Compose et sonde de migration ajoutés. Aucun volume ni contenu existant à supprimer.

Limites restantes : sauvegarde des contenus manuelle (pas d'autosauvegarde), absence de verrou de version sur la publication elle-même, édition structurée QCM/multiblocs non couverte. Test réel fermeture/réouverture, isolation entre comptes, conflit entre deux éditeurs et erreur de sauvegarde encore requis. Les protections de suppression administrative et les autres constats de l'audit restent ouverts.

## Sixième lot — suppression protégée, publications concurrentes et mouvement réduit

### Suppression administrative (61, protection conservatoire)

- Retrait de la suppression de la barre d'actions courantes ; zone sensible repliée et saisie explicite `SUPPRIMER` avec les emails cochés affichés.
- Refus serveur atomique du lot si un compte possède des copies, niveaux, progressions, affectations ou parcours : le message donne les comptes d'objets liés et invite à désactiver plutôt que détruire.
- Le scénario d'intégration ancien qui attendait la destruction du parcours d'un enseignant vérifie maintenant le refus sans perte.
- Reste ouvert : aperçu d'impact avant validation, transfert/archivage des contenus et historique administratif consultable. Il ne s'agit pas d'un outil de transfert livré.

### Publications concurrentes

- Migration **19** : `niveaux.revision_edition`. Lecture dans l'éditeur, comparaison sous verrou du niveau et incrément dans la même transaction que la publication du cours/entraînement ou du test.
- Un éditeur périmé reçoit un refus, sans changement des contenus et sans fermeture du formulaire. Une sauvegarde privée puis une réouverture permettent de comparer/reprendre le travail.
- Transition : un appel ancien sans révision n'est accepté qu'avant la première publication versionnée (révision zéro). Ensuite il est refusé avec demande de mise à jour/rechargement.
- La révision commune couvre cours et test : elle privilégie un refus explicite plutôt qu'un écrasement concurrent silencieux.

### Connexion et accessibilité (03, 14 partiels)

- Retrait des conseils flottants autour du formulaire de connexion.
- Case « Réduire les animations » dans les commandes de fenêtre, préférence conservée par utilisateur Windows ; arrêt des animations suivies et application aux prochaines transitions.
- À valider : animations non suivies, rétro, rotation de l'icône thème déjà lancée, lecteurs d'écran et petit écran. Les préférences système/clair/sombre complètes et les autres flux de connexion restent ouverts.

### Encore non livré dans les quatre chantiers demandés

L'édition complète des **QCM et contenus structurés** reste à implémenter : les garde-fous refusent toujours leur conversion en texte simple. Ces travaux ne doivent pas être annoncés terminés. Les tests d'intégration PostgreSQL et la compilation Java sont ajoutés/ajustés mais non exécutés dans cet environnement.

## Septième lot — récupération du mot de passe (05, 06, 09, 10)

- Le dialogue de réinitialisation valide les champs sans se fermer : huit chiffres, longueur du mot de passe et confirmation identique. Focus placé sur le champ à corriger.
- Saisie et mots de passe conservés durant la tentative après un échec réseau/code expiré ; ils sont effacés à la fermeture du dialogue. Aucune persistance locale des secrets.
- Révélation/masquage cohérents avec la connexion, exigences affichées pendant la saisie et destination e-mail masquée.
- Nouveau code demandé depuis le dialogue, sans perdre les mots de passe saisis ; délai client visible de 60 secondes après succès, en complément des contrôles serveur existants. Arrêt du compte à rebours à la fermeture.
- Le dialogue ne peut pas être fermé pendant une requête de réinitialisation. Après succès confirmé, retour à la connexion avec l'e-mail conservé et la confiance locale oubliée.
- Inscription intitulée « Demander un compte [rôle] » avec les étapes acceptation/activation/inscription pédagogique, et erreurs de connexion distinguant e-mail manquant et mot de passe manquant.

Restent ouverts : renvoi du **code de connexion** (distinct du code de réinitialisation), parcours complet d'activation, validation des autres formulaires, contexte de navigation complet, QCM et éditeur structuré. La recette e-mail réelle (expiration, code invalide, nouvel envoi) n'a pas été exécutée ici.

## Lot 8 — édition structurée, contexte et suppression (en cours)

- Remplacement de l'éditeur texte par `EditeurStructure` : blocs ordonnés texte/code/URL image, plusieurs exercices, questions QCM/réponse courte/code, barème, ordre et propositions avec réponse correcte unique contrôlée côté serveur. Aperçu de lecture, brouillon privé structuré et garde de fermeture. Les anciennes copies restent versionnées. L'aperçu IMAGE montre l'URL : le rendu illustré complet reste à vérifier.
- Historique Router avec langue/niveau/étape et positions de défilement. Restauration après chargements asynchrones encore à valider en situation réelle.
- Renvoi du code de connexion après confirmation du mot de passe, délai client de 60 secondes, nouveau challenge et distinction code/PIN. Envoi SMTP réel et ergonomie du parcours d'activation non validés.
- Aperçu serveur de suppression : copies, niveaux, progressions, affectations, parcours et jusqu'à 50 apprenants concernés. Suppression toujours revérifiée et refusée si historique. Alternative explicite de désactivation conservant les données, bilan par compte. **Ce n'est ni un transfert pédagogique ni un archivage formel**, qui restent à réaliser.

### Vérifications effectivement exécutées

- 18 tests structurels ciblés audit : réussis. Analyse syntaxique de tous les fichiers Java par tree-sitter : aucune erreur (ne vérifie pas les types).
- Suite Python complète : **140 tests, 12 échecs**. Échecs structurels sur connexion, navigation latérale, déploiement et texte administrateur ; ils ne sont pas déclarés résolus ni masqués.
- Runtime Java 25 récupéré via jdk4py, mais sans compilateur `javac`/module `jdk.compiler`. Compilation Maven et tests Java/JDBC **non exécutés** ; téléchargement du JDK complet GitHub bloqué.
- Moteur PostgreSQL embarqué PGlite, base jetable : migrations 01,02,07 à 19 exécutées avec pgcrypto, puis 18 et 19 rejouées sans erreur. Migrations corpus/vector 03–06 non exécutées. Cela **ne remplace pas** PostgreSQL serveur + tests JDBC d'intégration/concurrence.
- Aucun test Windows, clavier réel, lecteur NVDA ou MSI exécuté dans ce conteneur. Audit complet non terminé.

## Lot 9 — transfert, archives et activation (implémentation non compilée)

- Administration : panneau « Transfert et archives », exactement un compte coché visible. Transfert intégral professeur→professeur actif, aperçu chiffré puis confirmation nommant les deux comptes. Affectations, parcours, offres, demandes et copies non publiées transférés ; notes publiées laissées au correcteur initial. Pas de fusion : conflits de langage/demandes refusés, transaction sérialisable avec rollback. Propriété des niveaux transférée et révision incrémentée. Source reste active ; archives et transfert sont deux décisions distinctes. Brouillons privés non transférés.
- Archivage réel réversible (migration20) : date/auteur/motif, compte inactif, révocation appareils, sessions et codes de connexion. Journal des motifs conservé après restauration. Dernier administrateur actif protégé. Réactivation et PIN d'activation interdits tant que l'archive existe ; restauration ne réactive pas. Suppression d'un compte archivé refusée côté serveur.
- Connexion/activation : guidage PIN8/code6, destination normalisée, focus sur champ invalide, PIN conservé lors d'un échec pour éviter la ressaisie après panne réseau. Renvoi PIN réservé à l'administrateur (action existante), refus pour un compte archivé.
- Vérifié : 21 tests structurels ciblés passés ; syntaxe Java sans erreur tree-sitter. PGlite : migration20 appliquée puis rejouée, contrainte refusant une archive active et restauration laissant le compte inactif testées. Tests JDBC rédigés pour aperçu/transfert d'affectation et archivage/révocation/restauration, **non exécutés**.
- Aucun SMTP configuré dans l'environnement ; aucun mail réel envoyé. Réseau sortant ne permet pas l'accès à un serveur SMTP. Réception activation/connexion/récupération à valider sur PC1 configuré, sans exposer les secrets dans le dépôt ou le chat.
- Compilation Java, scénarios concurrents JDBC, Windows et NVDA toujours non validés. Cette section décrit des changements à vérifier, pas une recette terminée.

## Lot 10 — validation réelle Java/PostgreSQL/Windows et inventaire exhaustif

**Cette section actualise les limites des lots précédents.** Compilation et intégration ne sont plus simplement rédigées : elles ont été exécutées dans GitHub Actions.

- Suite Python : 143 réussis ; 12 anciennes assertions adaptées aux changements demandés, sans tests désactivés pour masquer un échec.
- Java25 + vrai PostgreSQL16/pgvector : 251 recensés, 248 exécutés, 3 ignorés, aucun échec/erreur. Migrations01–20 appliquées ; nouveaux scénarios QCM et archives/transfert exécutés.
- JavaFX Windows : test de navigation différée réussi (vues de test isolant le routeur).
- Trois MSI **de recette avec CA éphémère** construits, installés, inspectés et désinstallés sur runner Windows. Non distribuables aux postes PC1. Aucun poste utilisateur modifié.
- Correction de deux concaténations SQL des filtres, du code complémentaire omis, du défilement restauré trop tôt et du code de sortie du contrôle WiX.
- Matrice69 produite : 8 corrigés côté code, 50 partiels, 11 ouverts. Ni QCM graphique complet, ni clavier humain, ni NVDA, ni SMTP réel ne sont déclarés validés.

Voir [preuves et liens CI](preuves-validation-audit.md), [matrice69](matrice-audit-69.md) et [protocole Windows/clavier/NVDA](recette-audit-windows.md).

## Lot 11 — demandes de continuation : premier lot fonctionnel

- Réponses d'entraînement privées par exercice, versionnées côté serveur (migration21). Chaque carte affiche son propre code de départ, sa réponse restaurée et son état ; sauvegarde temporisée, réessai et copie de secours. Une réponse non enregistrée bloque les sorties et le changement d'étape. Une actualisation ne remplace pas un éditeur sale.
- Préparation du test en lecture seule : durée indicative, quota, méthode de correction, réponses requises et suspension de l'IA. Seul « Commencer ma tentative » ou « Reprendre ma tentative » appelle commencer. Identité niveau/langue/rang capturée avant les requêtes asynchrones.
- Test JDBC étendu : consultation préparation sans tentative créée, sauvegarde/relecture exercice et conflit de version.
- Les cinq autres chantiers demandés (historique filtrable des copies, cycle complet des niveaux, offres privées/prévisualisées, files/suivi/journal consultable, bilan/reprise) **ne sont pas déclarés réalisés dans ce lot**.

### Complément lot11 — historique et file des copies

Filtres statut/langage/recherche dans l'historique chargé, dates de remise/publication, nombre de résultats, sélection restaurée par identifiant après actualisation. La file professeur démarre sur SOUMISE ; « Toutes » permet de retrouver les copies publiées et annulées. Les filtres sont bloqués pendant une correction non enregistrée ou une opération. Cela ne constitue pas encore une pagination serveur complète de l'historique ni un tableau d'activité des apprenants.

Validation lot11 : 145 tests Python réussis. [CI Java/PostgreSQL du commit31eb6d2](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48309348802) réussie : compilation et suite complète sur migrations01–21. Aucun nouveau MSI ni essai humain Windows/NVDA dans ce lot. Les MSI de recette du lot10 ne contiennent pas ces nouveaux changements.

## Lot12 — historique serveur, suivi et journal consultable

- Nouvelle action autorisée `copies-page` : filtre et total SQL sur l'ensemble des copies accessibles, pages de25, ordre stable par id, taille bornée et page hors limite ramenée à la dernière. Ancienne action copies conservée pour compatibilité. Les détails non publiés restent réservés au professeur.
- Interface copies : pagination serveur explicite, filtres appliqués sur demande, page conservée à l'actualisation, sélection restaurée si présente sur la nouvelle page. Aucune pagination pendant une correction non enregistrée.
- Suivi enseignant : apprenants inscrits même sans tentative, dernière activité d'évaluation, dernière copie, nombre à corriger et validations historiques ; bouton de consultation filtrant par identifiant apprenant (pas seulement son nom).
- Journal administrateur : lecture serveur paginée et recherchable, acteur/cible/action/date/détails ; contrôlé côté serveur par rôle administrateur. Distinct du diagnostic IA. Un événement ne constitue pas une preuve de réception d'un e-mail.
- Gestion complète des niveaux, brouillons/aperçu des offres et bilan/reprise de parcours non réalisés par ce lot. Recette graphique non exécutée.

Validation lot12 : **147 tests Python réussis**, [compilation et suite Java/PostgreSQL réussies](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48311676795) (251 recensés,3 ignorés,0 échec/erreur). Couverture ajoutée :251 copies paginées, filtres, bornes, recherche journal positive/vide et autorisations. Aucun nouveau test graphique ou MSI dans ce lot.

## Lot13 — cycle des niveaux et brouillons d'offres (en validation)

- Migration22 : archivage réversible des niveaux, conservation des contenus/copies/progressions. Retrait des niveaux archivés des parcours et compteurs publics ; archivage d'un prérequis refusé tant qu'un niveau suivant reste publié. Restauration dans l'ordre des prérequis.
- Modification du titre, seuil, quota et dates de disponibilité du test, sans publication automatique. Aperçu du nombre d'inscrits/copies et refus si copie en cours/en correction. Verrous, contrôle de révision et journal des changements. Fenêtre conservée en cas d'erreur, sélection conservée à l'actualisation.
- Migration23 : brouillons privés d'offres par professeur/langage avec version optimiste. Enregistrement, reprise explicite, aperçu de contenu (pas une simulation de demande individuelle), protection sortie/changement de langue, champs figés pendant l'envoi.
- Tests JDBC étendus pour dates invalides, révision obsolète, archivage/restauration et confidentialité/conflits des brouillons d'offres.
- Bilan/reprise de parcours et suivi des lectures de cours non réalisés par ces changements. Recette graphique, NVDA, SMTP réel non exécutés.

### Complément lot13 — bilan, reprise et consultations

Migration24 : dernière consultation et positions cours/exercices enregistrées par compte/niveau. Bouton de reprise dans le tableau de bord de chaque langage ; reprise proposée seulement si le niveau est encore autorisé et déverrouillé. Bilan de fin basé sur les validations publiées de tous les niveaux actuellement visibles, sans déclarer terminé un parcours vide. Le suivi professeur distingue consultation et activité d'évaluation. Une consultation n'est pas une preuve de maîtrise ni une durée de travail mesurée.

Les positions de lecture sont sauvegardées après2 secondes d'inactivité et à la sortie si possible ; une panne peut empêcher le dernier point de reprise d'être confirmé. Pas de garantie de reprise d'une question de test par ce mécanisme. Les tests JDBC vérifient positions, étape, bilan avant/après validation humaine.

## Lot14 — décisions d’admission et règles publiques

- File des demandes en attente par défaut, filtres de statut et détail sélectionnable message/décision/motif. Le rafraîchissement conserve l’identifiant sélectionné et ne débloque plus les boutons pendant un envoi. Limite serveur de200 demandes explicitement affichée : la pagination complète reste à réaliser.
- Refus : dialogue maintenu pendant l’envoi, motif conservé lors d’une erreur et dans la vue après annulation, validation600 caractères. Réponse incertaine signalée : vérifier le statut après actualisation avant de réessayer. Cette conservation est en mémoire de la vue, pas une sauvegarde après fermeture de l’application.
- Publication d’offre : confirmation ciblée langage/titre et avant/après ouverture/admission ; explication des accès existants et demandes en attente ; succès correct pour une offre fermée même si le bot reste configuré.
- Matrice :8 corrigés côté code /58 partiels /3 ouverts. Constats44/47 désormais partiels, pas acceptés.
- Pas de nouvelle preuve de recette QCM métier, NVDA, SMTP ou déploiement PC1. Les MSI de test52c0419 ne contiennent pas ce lot14.

## Lot15 — création de compte persistante

Le dialogue administrateur reste ouvert pendant la validation et l'envoi asynchrone. Validation nom/e-mail/rôle et mot de passe12 points de code minimum/72 octets UTF-8 maximum, sans fermer le formulaire. Une erreur conserve les saisies dans la fenêtre et invite à vérifier l'annuaire en cas de réponse réseau incertaine ; pas de promesse de réconciliation automatique. Double-clic/fermeture bloqués pendant l'envoi. Copie du secret effacée après traitement et champ secret effacé à la sortie. La création directe n'envoie pas d'e-mail : précisé dans l'en-tête et après succès.

Le constat62 passe à partiel. Le69 est rectifié à partiel pour tenir compte du bilan/reprise du lot13, sans nouvelle attestation humaine. Bilan :8 corrigés côté code /60 partiels /1 ouvert ; les partiels comprennent encore des fonctionnalités incomplètes et des preuves manquantes. Aucun nouveau MSI ne contient encore les lots14–15.

## Lisibilité des réponses — espace de lecture/rédaction dédié

- Vue enseignant connectée : admissions et suivi des apprenants repliés initialement ; suppression du ScrollPane externe qui repoussait la correction sous toute la liste. Zone copies/réponses/correction en panneaux redimensionnables, orientation adaptée à la largeur.
- Lecture des réponses en grand : espace redimensionnable pour toute la copie ou une réponse, identité de copie conservée. L'énoncé est repliable et la réponse apparaît avant lui. La zone de lecture déplacée dans un dialogue est réattachée à la fermeture, sans modifier les données de correction.
- Apprenant : champs agrandis (10–12 lignes), police16px et accès « Agrandir ma réponse » dans entraînement, test et révision rapide. Le grand éditeur est lié au champ d'origine, donc conserve sa logique d'autosauvegarde et ses gardes ; fermer ne soumet rien. Le lien est retiré à la fermeture.
- Pas de promesse d'absence totale de défilement pour des réponses arbitrairement longues : l'objectif est de supprimer les petites zones imbriquées et d'offrir une grande surface de lecture.
-170 tests Python réussis localement, dont contrats de disposition et conservation du champ source. Compilation Java/recette visuelle Windows/NVDA non exécutées pour cette modification. Aucun MSI généré.
