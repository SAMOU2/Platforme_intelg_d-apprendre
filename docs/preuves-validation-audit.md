# État vérifié de la validation de l’audit

## Résultats effectivement exécutés

| Vérification | Résultat | Preuve |
|---|---|---|
| Suite Python complète | **143 tests réussis**, aucun échec | Exécution locale et workflow Java/PostgreSQL |
| Compilation Java 25 | **Réussie** sur Linux et Windows | Workflows ci-dessous |
| Suite Maven avec PostgreSQL serveur 16/pgvector | **251 tests recensés : 248 exécutés, 3 ignorés, 0 échec, 0 erreur** | [CI Java/PostgreSQL](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48307977663), commit `429bab7` |
| Migrations PostgreSQL | **01 à 20 appliquées sur base jetable réelle** | Étape « Migrer la base de test jetable » du workflow ci-dessus |
| QCM/brouillon/reprise/publication/apprenant, côté dépôt JDBC | **Réussi** | `PostgresPedagogieRepositoryIntegrationTest` : 2 tests, aucun ignoré ; notice « QCM … REUSSI » |
| Archives/transfert/récupération des comptes, côté dépôt JDBC | **Réussi** | `GestionComptesIntegrationTest` : 6 tests, aucun ignoré |
| Filtrage/pagination des comptes, côté dépôt JDBC | **Réussi** | `PostgresCompteRepositoryIntegrationTest` : 7 tests, aucun ignoré |
| Navigation en vraie scène JavaFX Windows | **1 test réussi, aucun ignoré** | [CI Windows](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48307566916), code applicatif `50be727` |
| Trois MSI de recette | **Construction + installation + inspection + désinstallation réussies** | Même CI Windows ; artefact ci-dessous |
| Recette humaine QCM, clavier, NVDA, échelles Windows | **NON EXÉCUTÉE** | [Protocole à exécuter](recette-audit-windows.md) |
| Réception réelle des e-mails | **NON EXÉCUTÉE** | Aucun SMTP configuré ici |

Les trois tests ignorés de la suite Linux ne sont pas comptés comme réussis. Le test JavaFX conditionnel est exécuté séparément sous Windows. Les envois d'e-mails simulés par les tests ne prouvent pas la livraison par le SMTP de PC1.

## MSI disponibles — attention à la CA

[Artefact `installateurs-windows-TEST-NON-DISTRIBUABLES`](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48307566916/artifacts/16287860170) — trois MSI et manifeste SHA-256, environ 163 Mo, conservation CI limitée à 7 jours.

**CA éphémère de CI : ne pas déployer sur les postes de classe.** Les étapes de contrôle ont installé puis désinstallé uniquement dans le runner Windows jetable. Aucune désinstallation sur les postes de l'utilisateur.

Le code applicatif testé par ces MSI est le même que dans la CI Java finale ; le commit suivant `429bab7` ajoute uniquement documentation et résumé de résultats CI. Les changements ultérieurs de documentation ne modifient pas ces binaires.

Pour des MSI réellement liés à PC1, relancer le workflow en `mode_test=false` avec le certificat **public** et son empreinte vérifiée sur PC1. Aucune clé privée ni aucun `.p12` ne doit être fourni. La connexion effective au PC1 de classe reste ensuite à recetter.

## Corrections découvertes pendant les tests

- Les 12 anciens échecs Python vérifiaient des éléments de l'ancienne interface : position gauche du menu, fond animé, anciens formulaires et libellés. Assertions remplacées par les contrats actuels, sans suppression des tests ni `skip` ajouté pour les masquer.
- Deux séparateurs SQL manquants avant `GROUP BY` et `ORDER BY` dans le répertoire administrateur provoquaient des erreurs avec filtres : corrigés et couverts par le vrai PostgreSQL.
- Le code complémentaire facultatif était refusé s'il était omis dans une requête de sauvegarde : corrigé et vérifié dans le scénario QCM.
- La restauration de défilement arrivait avant le contenu asynchrone : différée à la notification de première lecture réussie ; test JavaFX Windows couvrant Retour/Avance, langue, niveau, étape et position.
- Le test WiX de refus d'un cache corrompu propageait son code d'échec attendu et arrêtait la fabrication : code de sortie remis à zéro **uniquement après vérification du refus attendu**.

## Limites de couverture

Le test de navigation utilise des vues de test pour isoler le routeur. Il n'ouvre pas le cours réel d'un utilisateur ni un véritable dialogue d'édition QCM. Le scénario QCM JDBC couvre les contrats de stockage/lecture/publication et de copie apprenant, pas tous les clics, les dimensions des cartes, le focus ni la lecture d'écran. Les erreurs de réseau après écriture et les scénarios de concurrence exhaustive ne sont pas entièrement couverts.

## Bilan PDF

[Matrice exhaustive des 69 constats](matrice-audit-69.md) : **8 corrigés côté code, 50 partiels, 11 ouverts**. Aucun constat n'est déclaré accepté par recette humaine. Ce bilan remplace toute impression antérieure que l'ensemble du PDF était terminé.

## Mise à jour — lot11

[CI du commit31eb6d2](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48309348802) réussie après ajout des réponses privées par exercice, de la préparation explicite et des filtres de copies. **145 tests Python réussis**. Le scénario JDBC QCM vérifie aussi la lecture préparatoire sans création de tentative et la sauvegarde/relecture/conflit d'une réponse d'exercice. Migration21 requise. Recette graphique et nouveau MSI non réalisés pour ce lot ; les artefacts MSI ci-dessus correspondent au code antérieur.

La matrice actuelle passe à **8 corrigés côté code, 51 partiels, 10 ouverts** : le pré-écran test est maintenant partiellement traité. Cela ne clôt pas les autres chantiers.

## Mise à jour — lot12 : historique, suivi et journal

[CI du commit1af893a](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48311676795) réussie : compilation Java et intégration sur vrai PostgreSQL. **147 tests Python réussis**. Le scénario pédagogique crée251 copies : total, pages25, dernière page, filtre statut/langage, recherche vide et bornes de taille vérifiés. Le journal est lu/recherché avec un administrateur de test, et refusé aux autres rôles testés.

Interface ajoutée : pagination de l'historique côté serveur, tableau de suivi d'activité d'évaluation des inscrits et journal administrateur paginé. Tests de recette graphique, clavier/NVDA et MSI non rejoués pour ce lot. Gestion complète des niveaux, brouillons/prévisualisation des offres et bilan/reprise restent non réalisés. Matrice actualisée : 8 corrigés côté code,54 partiels,7 ouverts.

## Lot13 — nouvelle livraison en cours de vérification

- Code `c6321de` : CI Java25/PostgreSQL16 **48313672783 réussie**,251 tests Java/0 échec/0 erreur/3 ignorés ;149 tests Python réussis. Migrations21–24 appliquées sur une base CI jetable uniquement.
- Premier lancement Windows **48315087156 échoué** : `NavigationFxTest` rencontre `Address already in use: bind`, aucune construction MSI exécutée. Correction du choix de port éphémère commun TCP/UDP et libération du serveur TCP lors d'un échec UDP ; une nouvelle exécution sera consignée ci-dessous.
- Aucune sauvegarde/migration de PC1 ni réception SMTP réelle n'a été effectuée. Recette graphique QCM complète, coupures réseau métier, clavier physique/NVDA125/150 : **NON EXÉCUTÉS**. Ne pas confondre le test du routeur JavaFX avec ces scénarios.
- Matrice revue :8 corrigés côté code /56 partiels /5 ouverts. Les constats46 et49 passent d'ouverts à partiels grâce au lot13, pas à acceptés.

### Résultat de la relance Windows

- Correctif `52c0419` : [CI Windows48315344855](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48315344855) **réussie**. Test de navigation JavaFX réussi ; les trois MSI ont été construits, installés, inspectés puis désinstallés sur le runner Windows jetable. Aucun logiciel du poste utilisateur n’a été désinstallé.
- [Artefact MSI de test16292515023](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48315344855/artifacts/16292515023) :162850004 octets, nom `installateurs-windows-TEST-NON-DISTRIBUABLES`, CA éphémère. Les fichiers restent sur GitHub ; téléchargement local non attesté. Ne pas utiliser pour PC1 réel.
- [CI Java/PostgreSQL48315345897](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48315345897) **réussie** sur le même correctif.
- Ces résultats ne clôturent ni la recette QCM métier graphique ni NVDA/clavier humain ni SMTP réel. Le déploiement PC1 et sa sauvegarde restent non effectués, faute d’accès au serveur.

## Lot14 — admissions

Code `e28483b` : [CI Java/PostgreSQL48317237048](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48317237048) **réussie**,151 tests structurels Python réussis localement. Premier lancement sur d532c79 bloqué par l'ancien contrat textuel de confirmation ; contrat mis à jour puis CI relancée avec succès. Filtre en attente, détail sélectionné et conservation du motif de refus lors d'un échec implémentés ; confirmation de publication d'offre précisant contexte/règles/accès existants. Pas de recette humaine attestée et pas de nouveaux MSI pour ce lot.

## Lot15 — création de compte administrateur

Code `5cb1809` : [CI Java/PostgreSQL48317976964](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48317976964) **réussie** ;152 tests structurels Python réussis localement. Le formulaire de création est maintenu jusqu’à confirmation serveur, validation effectuée avant envoi, envoi hors du thread graphique ; erreurs conservant les champs, secret nettoyé à la fermeture. La réception d'un courriel n'est pas une conséquence de cette création directe et n'a pas été testée. Aucune recette physique Windows/NVDA attestée et aucun MSI reconstruit pour ce lot.

## Onglet Exercices — catalogue des formations inscrites

Code `42493a6` : [CI Java/PostgreSQL48326795296](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48326795296) **réussie** ;154 tests Python réussis localement. Tests JDBC : filtrage langue/type/thème, refus rôle enseignant, exclusion après retrait d'affectation, confidentialité des énoncés verrouillés y compris par la recherche et pagination au-delà de25 éléments. Migration25 requise.

L'onglet regroupe les entraînements publiés des formations affectées au compte apprenant et les accès aux évaluations contenant un QCM. Les sujets/corrigés de test ne figurent pas dans le catalogue ; ouvrir un QCM mène à l'étape de préparation. Les exercices pratiques/théoriques sont classés explicitement par l'enseignant dans l'éditeur ; anciens exercices non classés conservés sans supposition. Le thème vide utilise le titre de niveau. Un entraînement ouvre les exercices de son niveau, pas un nouvel essai noté.

Pas de recette graphique humaine attestée, pas de nouvel MSI construit et pas de déploiement sur PC1. Ne pas confondre les QCM d'évaluation avec un nouveau moteur de QCM d'entraînement libre.

## Révisions QCM multiples et mascottes de connexion

Code `242e647` : [CI Java/PostgreSQL48335615052](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48335615052) **réussie** ;161 tests Python réussis localement. Les18 QCM de révision ont chacun quatre propositions et deux bonnes réponses. Cases à cocher et comparaison exacte des ensembles ; retours textuels par choix, animation brève par bonne réponse cochée, mouvement réduit respecté. Les tests notés professeur ne sont pas convertis au multichoix par ce lot.

Mascottes de connexion vectorielles : clignements, pause, fermeture des yeux au focus des champs secrets, décor masqué sur fenêtre étroite, arrêt lors du retrait de la vue/fenêtre. Aucun accès aux valeurs des identifiants. Les styles utilisent des jetons symétriques clair/sombre. Recette graphique Windows et NVDA non exécutée ; aucun nouvel installateur généré.

### Accueil inspiré de la seconde référence

Code `06d5fc8` : [CI Java/PostgreSQL48336474973](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48336474973) **réussie** ;162 tests Python réussis localement. Silhouettes géométriques, suivi borné du pointeur et nettoyage des événements ajoutés sans modification des parcours d’authentification. Rendu visuel Windows non vérifié humainement ; aucun MSI reconstruit.

### Corps des mascottes en mouvement

Code `ac2cc64` : [CI Java/PostgreSQL48338566458](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48338566458) **réussie** ;163 tests Python réussis localement. Balancement/rebonds décalés ajoutés, corps jaune regroupé avec son pied. Cycles finis revenant à zéro, animations suivies par le registre global et arrêt/réinitialisation sur pause, sortie et saisie secrète. La CI ne constitue pas une validation visuelle de la fluidité sous Windows ; aucun nouveau MSI généré.

### Correction révélation du mot de passe / yeux des mascottes

Code `95829f5` : [CI Java/PostgreSQL48340740903](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48340740903) **réussie** ;164 tests Python réussis localement. Les yeux suivent désormais l’état Afficher/Masquer des champs mot de passe et confirmation, pas leur focus. Fermés tant qu’au moins un secret reste révélé, même en cliquant ailleurs ; ouverts si tous sont masqués. ChampSecret expose seulement un booléen en lecture seule. Les tests structurels couvrent le branchement et les réinitialisations existantes sur désactivation/masquage/détachement. Recette graphique Windows non effectuée ; pas de nouveau MSI.

### Régression réelle : liaison de révélation conservée par les mascottes

Le binding booléen temporaire précédent pouvait être collecté : les dépendances JavaFX ne le retenaient que faiblement. `MascottesConnexion` possède désormais une propriété liée qui conserve cette dépendance ; la fermeture des yeux ne dépend plus d'une variable locale.

- Code9573368 : [CI Java/PostgreSQL48343513133](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48343513133) **réussie**,164 tests Python réussis localement.
- Code9aaf885 (sélecteur Maven cité pour PowerShell) : [CI Windows48343725735](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48343725735) **réussie**. Nouveau test JavaFX `MascottesConnexionFxTest` exécuté : huit yeux ouverts à l'état masqué, fermés à la révélation, fermeture maintenue lors du changement de focus et lorsque seule la confirmation est révélée, réouverture après masquage de tous les secrets. Test également exécuté sans animations.
- Premier lancement Windows48343526959 échoué avant tests à cause du sélecteur PowerShell non cité ; relance corrigée réussie.
- Trois MSI construits/installés/inspectés/désinstallés sur runner jetable. [Artefact16304333040](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48343725735/artifacts/16304333040) : CA éphémère, TEST NON DISTRIBUABLES sur PC1 réel. Aucun téléchargement local ni déploiement utilisateur attesté.
- Ce test ciblé n'est pas une recette NVDA ni la validation complète de l'écran de connexion en situation réelle.

### Réactions au résultat de connexion

Code `d51b691` : [CI Java/PostgreSQL48346097880](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48346097880) **réussie** ;165 tests Python réussis localement. Les réponses HTTP401 lors de connexion/validation de code déclenchent un mouvement horizontal « non ». Les identifiants acceptés (challenge e-mail ou session directe) et le code confirmé déclenchent un mouvement vertical « oui ». Une erreur réseau/TLS/HTTP503 ne déclenche pas le rejet d’identifiants. Le statut HTTP est conservé dans l’exception sans dépendre du libellé serveur.

Réaction280ms, état neutre final, respect du mouvement réduit, fermeture des yeux inchangée si un secret est révélé. La navigation après succès n’attend pas le décor : une session directe peut quitter la scène avant que le hochement soit visible entièrement. La réaction ne remplace jamais les messages ni la validation du code e-mail. Test JavaFX étendu pour vérifier que ces réactions ne rouvrent pas les yeux en mode mouvement réduit ; cette extension n’a pas été exécutée sous Windows dans ce lot. Aucun nouvel installateur généré.

## Copies lisibles après retour sur capture utilisateur

Code `d46e708` : [CI Java/PostgreSQL48383070829](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48383070829) **réussie** ;171 tests Python réussis localement.

La capture montrait huit colonnes comprimées en volet latéral. Elles sont remplacées par trois colonnes adaptées au rôle, libellés lisibles et largeurs minimales ; défilement horizontal possible plutôt que réduction forcée. Détails complets disponibles en infobulle et dans la copie. Une seule carte question est visible/gérée à la fois, navigation précédente/suivante persistante et indicateur de position. L'énoncé est ouvert initialement ; état « copie corrigée » distingué de « correction en attente », sans attribuer une note par question inexistante. Les séparateurs ne se réinitialisent plus à chaque petite variation de largeur.

Ces preuves ne constituent pas une recette graphique Windows : rendu réel et NVDA restent à contrôler. Aucune nouvelle construction MSI dans ce lot.
