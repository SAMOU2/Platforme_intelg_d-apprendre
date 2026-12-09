# Revue exhaustive des 69 constats de l’audit

Source : `Platform_UI_UX_Audit.pdf` fourni par l’utilisateur, identifiants 01 à 69 conservés.

**Ce document n’est pas une attestation de conformité.** « Corrigé côté code » signifie qu’un correctif ciblé existe et a été relu/testé automatiquement, pas que la recette visuelle, clavier ou NVDA est réussie. « Partiel » comprend une implémentation incomplète ou une preuve insuffisante. Aucun constat n’est déclaré accepté par une recette humaine.

Bilan conservateur : **8 corrigés côté code, 60 partiels, 1 ouvert**. Les mentions de classes servent de localisateurs sous `src/main/java/fr/ihm2026/` ; certaines vues sont imbriquées ou déléguées.

Écart volontaire au PDF : la navigation reste initialement à droite, à la demande explicite de l’utilisateur ; l’assistant n’est pas déplacé avec elle.

| N° | Priorité | Constat original | État | Preuve / limite restante |
|---|---|---|---|---|
| 01 | P1 | Unconfigured workstation | Ouvert | `LoginView` — Aide/reconfiguration sans script non réalisée. |
| 02 | P1 | Find the right platform | Partiel | `VueConnexionServeur` — Détection et retry présents ; choix établissement encore derrière paramètres réseau. |
| 03 | P2 | Sign-in hierarchy | Corrigé côté code | `VueConnexionServeur; tests Python` — Conseils animés supprimés et formulaire recentré ; recette visuelle restante. |
| 04 | P1 | Trust or forget a PC | Corrigé côté code | `VueConnexionServeur; test_audit_ui_ux` — Confiance recalculée à chaque adresse ; essai multi-utilisateur réel restant. |
| 05 | P2 | Read sign-in errors | Partiel | `VueConnexionServeur` — Focus séparé e-mail/mot de passe ; erreurs réseau encore à éprouver. |
| 06 | P1 | Request a platform account | Partiel | `VueConnexionServeur` — Demande de compte et étapes explicites ; suivi du délai d’approbation incomplet. |
| 07 | P1 | Activate an approved account | Partiel | `VueConnexionServeur; PostgresCompteRepository` — PIN/code distingués ; livraison et destination masquée pas uniformes. |
| 08 | P1 | Enter or replace the login code | Partiel | `VueConnexionServeur` — Renvoi, délai et changement adresse ajoutés ; SMTP et interaction réelle non validés. |
| 09 | P1 | Reset a forgotten password | Corrigé côté code | `VueConnexionServeur; tests récupération` — Dialogue maintenu, validation et conservation des champs ; SMTP réel restant. |
| 10 | P2 | Passwords and pending states | Partiel | `ChampSecret; VueConnexionServeur` — Révélation ajoutée ; exigences en direct et attente longue encore partielles. |
| 11 | P1 | Back, Forward and same-page clicks | Partiel | `Router; NavigationFxTest` — Contexte et restauration après chargement ajoutés ; sélection/question courante pas entièrement mémorisées. |
| 12 | P1 | Switch programming language | Partiel | `BarreLaterale; Router` — Retour vers parcours au changement ; filtrage enseignant et contextes multiples à compléter. |
| 13 | P2 | Window controls and width | Partiel | `BarreTitre; Router` — Navigation à droite conservée conformément à la demande utilisateur ; adaptation compacte et commandes système ouvertes. |
| 14 | P2 | Theme and motion | Partiel | `Animations; BarreTitre` — Réduction du mouvement persistée ; écrans publics encore sombres, option système absente. |
| 15 | P1 | Focus, notifications and keyboard | Partiel | `Accessibilite; Dialogue` — Raccourcis préservés, notifications ajustées ; annonces NVDA et retour focus non validés. |
| 16 | P2 | Type, spacing and resize | Partiel | `css/app.css` — Lisibilité améliorée ; recette 125/150% et petites fenêtres ouverte. |
| 17 | P0 | Switching teachers looks like joining a course | Corrigé côté code | `PostgresPedagogieRepository; OffresEnseignantsView` — Accès courant distingué des anciennes acceptations ; scénario multi-professeur humain restant. |
| 18 | P1 | Refresh an unchanged catalogue | Corrigé côté code | `ActualisationVue; OffresEnseignantsView` — Fin de lecture même inchangée ; conservation du focus à éprouver en interface. |
| 19 | P2 | Compare offers and empty states | Partiel | `OffresEnseignantsView` — Disponibilité améliorée ; recherche et comparaison synthétique non complètes. |
| 20 | P1 | Send or withdraw a request | Partiel | `OffresEnseignantsView` — Demande/annulation existantes ; compteur, validation et reprise à vérifier systématiquement. |
| 21 | P2 | History and admission feedback | Partiel | `OffresEnseignantsView` — Statut historique amélioré ; historique daté/action suivante incomplet. |
| 22 | P0 | Dashboard shows demonstration progress | Corrigé côté code | `TableauBordView; PostgresPedagogieRepository` — Tableau connecté sans notes de démonstration ; nouvel utilisateur à recetter. |
| 23 | P1 | Review or retake from a language tab | Corrigé côté code | `TableauBordView` — Actions liées au niveau/langage/copie réelle ; vérification interface restante. |
| 24 | P1 | Choose the next action | Partiel | `TableauBordView; ParcoursServeurView` — Action courante améliorée ; hiérarchie exhaustive des états à recetter. |
| 25 | P1 | Explain a locked level | Partiel | `ParcoursServeurView` — Motifs de verrouillage visibles ; tous les remèdes ne sont pas liés. |
| 26 | P1 | Handle a course with no levels | Corrigé côté code | `PostgresPedagogieRepository; OffresEnseignantsView` — Admission indépendante de la présence de niveaux ; recette vide acceptée restante. |
| 27 | P2 | Grade and progression vocabulary | Partiel | `ResultatView / SuiviPedagogique` — Bilan des niveaux actuellement accessibles ajouté (migration24), sans parcours vide déclaré terminé ; recette graphique et vocabulaire à confirmer. |
| 28 | P1 | Read and resume a lesson | Partiel | `AtelierNiveauView; Router` — Étape et positions cours/exercices persistées par compte/niveau (migration24), reprise depuis le tableau de bord ; objectifs/sections et comportement en panne à recetter. |
| 29 | P1 | Work on several exercises | Partiel | `AtelierNiveauView` — Réponses privées par exercice persistées et versionnées (migration21), réessai/copie ; feedback pédagogique par exercice encore absent. |
| 30 | P1 | Navigate out of a draft | Partiel | `AtelierNiveauView; ContenuNiveauView` — Sauvegarde serveur par exercice, garde de sortie et copie de secours ; recette graphique en panne et remplacement à réaliser. |
| 31 | P2 | Ask for help and follow a citation | Partiel | `PanneauAssistant` — Aide et historique présents ; liens de citation et lecture des réponses à compléter. |
| 32 | P1 | Unlock help during an assessment | Partiel | `PanneauAssistant; TestServeurView` — Récupération d’une tentative bloquante ajoutée ; lien exact et recette réelle à confirmer. |
| 33 | P2 | Wait for assistance | Partiel | `PanneauAssistant` — Réessai amélioré ; repli à la demande et actions par message incomplets. |
| 34 | P1 | Preview versus start | Partiel | `AtelierNiveauView; TestServeurView` — Pré-écran en lecture seule et démarrage explicite ajoutés au test connecté ; recette graphique de tous les accès encore ouverte. |
| 35 | P0 | Leave and resume an attempt | Partiel | `TestServeurView; PostgresPedagogieRepositoryIntegrationTest` — Réponses/choix/code sauvés et repris ; question courante et panne multi-sorties à compléter. |
| 36 | P1 | Questions and missing responses | Partiel | `TestServeurView` — Navigation et première réponse manquante préservées ; revue finale et NVDA à recetter. |
| 37 | P2 | Optional code and timer | Partiel | `TestServeurView` — Durée professeur indicative, sans arrêt automatique ; code facultatif replié et seuils vocaux incomplets. |
| 38 | P1 | Submit, abandon and recover | Partiel | `TestServeurView` — Confirmation nommée et soumission complète ; réponse réseau incertaine sans réconciliation automatique. |
| 39 | P1 | Find an open or pending attempt | Partiel | `ResultatView / SuiviPedagogique` — Reprise des copies réelles ; filtre et ouverture exacte à recetter. |
| 40 | P1 | Read the published decision | Partiel | `ResultatView / SuiviPedagogique` — Notes publiées seulement ; retour niveau suivant/tentatives restantes incomplet. |
| 41 | P2 | Read answers and copy code | Partiel | `ResultatView / SuiviPedagogique` — Code consultable ; granularité feedback et accusé copie à vérifier. |
| 42 | P2 | Refresh, filter and revisit history | Partiel | `ResultatView / SuiviPedagogique` — Pagination et filtres serveur sur tout l’historique, total SQL et sélection par identifiant ajoutés ; recette focus/clavier encore ouverte. |
| 43 | P1 | Teacher landing page | Partiel | `BarreLaterale; ResultatsView` — Accueil corrections ; compteurs cliquables admissions/copies non complets. |
| 44 | P1 | Review or decline a request | Partiel | `DemandesInscriptionView` — Filtre en attente par défaut, détail message/décision, motif conservé lors d’un échec et dialogue maintenu jusqu’à confirmation ; historique limité à200 demandes, recette graphique en panne restante. |
| 45 | P1 | Find learners needing attention | Partiel | `ResultatsView / SuiviPedagogique` — Tableau des inscrits avec dernière consultation de cours (niveau/étape), activité d’évaluation et lien copies ; dernière consultation distincte d’une preuve de maîtrise ; recette multi-langue restante. |
| 46 | P1 | Create or edit the public offer | Partiel | `OffreEnseignantView` — Brouillon privé versionné par langue, reprise explicite et aperçu de contenu ajoutés (migration23) ; aperçu non identique à une carte apprenant avec état individuel, recette restante. |
| 47 | P2 | Automatic admission and closing an offer | Partiel | `OffreEnseignantView` — Confirmation nommée langage/titre avec avant/après ouverture et admission, accès existants préservés et succès distinguant offre fermée ; concurrence et recette graphique restantes. |
| 48 | P1 | Select and create a level | Partiel | `GestionNiveauxView; EditeurStructure` — Éditeurs liés au niveau choisi ; espace persistant après création encore partiel. |
| 49 | P1 | Manage rules over a level’s lifetime | Partiel | `GestionNiveauxView` — Modification/version, dates d’accès au test, archivage/restauration et aperçu d’impact ajoutés (migration22), copies préservées ; recette graphique/concurrence restante, pas de publication automatique. |
| 50 | P0 | Replace a live course or exercise | Partiel | `EditeurStructure; PostgresPedagogieRepository` — Chargement/version/brouillon/conflit protégés ; différences et restauration version publiée non complètes. |
| 51 | P1 | Author a test | Partiel | `EditeurStructure; PostgresPedagogieRepositoryIntegrationTest` — Cartes QCM/libre/code, ordre, barème, aperçu ; recette visuelle sauvegarde/reprise ouverte. |
| 52 | P1 | Publish or replace the pathway | Partiel | `GestionNiveauxView` — Prérequis publication contrôlés ; aperçu apprenant et impact public spécifique incomplets. |
| 53 | P2 | Handle empty and already published levels | Partiel | `GestionNiveauxView; SuiviPedagogique` — Vide expliqué et prérequis ; espace persistant et états exhaustifs à compléter. |
| 54 | P1 | Triage incoming work | Partiel | `SuiviPedagogique` — File SOUMISE par défaut et historique filtrable ajoutés ; copie suivante et indicateurs d’attente à compléter. |
| 55 | P1 | Switch a copy or refresh with edits | Partiel | `SuiviPedagogique; tests JDBC` — Brouillon partiel/autosave/gardes ; conservation défilement correction et recette panne ouvertes. |
| 56 | P1 | Make the progression decision | Partiel | `SuiviPedagogique` — Note nullable et décision explicite ; recommandation seuil et justification override à réaliser. |
| 57 | P1 | Publish the right correction | Partiel | `SuiviPedagogique` — Confirmation nommée et commentaires conservés ; aperçu exact après publication à recetter. |
| 58 | P2 | Read long answers while marking | Partiel | `SuiviPedagogique` — Cartes de réponses et raccourcis question ; écran dédié et panneau responsive incomplets. |
| 59 | P1 | Account directory and filters | Partiel | `ComptesView` — Recherche filtrée/paginée ; chips et filtres avancés repliés incomplets. |
| 60 | P1 | Single account versus checked accounts | Partiel | `ComptesView` — Portée cases/sélection clarifiée ; barre lot conditionnelle et actions de ligne à compléter. |
| 61 | P0 | Delete accounts and associated learning records | Partiel | `ComptesView; PostgresCompteRepository` — Aperçu impact, refus destruction historique, transfert intégral et archive réversible ; fusion/recette concurrence non validées. |
| 62 | P1 | Create an account | Partiel | `ComptesView` — Dialogue maintenu après erreur, validation avant envoi, envoi asynchrone et protection double-clic/fermeture ; secret effacé à la sortie, absence d’e-mail explicite. Recette graphique/concurrence réseau restante. |
| 63 | P1 | Resend a PIN or change account access | Partiel | `ComptesView; PostgresCompteRepository` — Renvoi réservé aux comptes éligibles, archive protégée ; préremplissage sélection/livraison réelle ouverts. |
| 64 | P1 | Audit trail and role management | Partiel | `PostgresCompteRepository; ComptesView` — Journal serveur consultable, recherché et paginé avec acteur/cible/date/action/détails ; politique de changement de rôle et recette humaine encore ouvertes. |
| 65 | P1 | After partial bulk success | Partiel | `ComptesView` — Bilan partiel présenté ; réessayer uniquement les e-mails échoués non finalisé. |
| 66 | P1 | Reconnect or retry | Partiel | `ActualisationVue; vues connectées` — Conservation des données et retry améliorés ; quatre états uniformes et réconciliation à compléter. |
| 67 | P1 | Standalone course, exercise and test routes | Partiel | `Router; ContenuNiveauView; AtelierNiveauView` — Contexte stable amélioré ; démarrage explicite universel et liens périmés à recetter. |
| 68 | P2 | Fallback and demonstration screens | Partiel | `TableauBordView; Config` — Tableau réel connecté ; inventaire exhaustif des replis et démos encore à vérifier. |
| 69 | P2 | Completion and return visits | Partiel | `TableauBordView; AtelierNiveauView` — Bilan des niveaux actuellement accessibles et reprise de dernière consultation cours/exercices persistés (migration24) ; question de test courante et recette de prochaine visite en panne encore ouvertes. |

## Preuves du lot13 et recette de livraison

Code vérifié : `c6321de`. CI Java25/PostgreSQL16 [48313672783](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48313672783) réussie :251 tests Java,0 échec,0 erreur,3 ignorés ;149 tests Python réussis. Les migrations21–24 ont été exécutées sur une base CI jetable, pas sur PC1.

Une nouvelle construction Windows du même code a été lancée : [48315087156](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48315087156). Son statut et ses artefacts sont consignés dans `docs/preuves-validation-audit.md`. Les MSI utilisent une CA éphémère : test uniquement, pas un déploiement PC1. Aucune recette humaine Windows/NVDA/SMTP ni QCM graphique métier complet n’est attestée.

Relance après correction de collision TCP/UDP éphémère : code `52c0419`, CI Windows **48315344855 réussie**, trois MSI de test construits/installés/inspectés/désinstallés sur runner jetable, CI Java/PostgreSQL **48315345897 réussie**. Artefact de test et limites dans `docs/preuves-validation-audit.md`. Aucun constat supplémentaire n’est clôturé par cette construction.
