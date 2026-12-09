# Révision rapide —54 exercices livrés

Accès apprenant : **Exercices → Révision rapide —54 exercices**. L'onglet
**Mes formations** conserve son catalogue d'exercices inscrits et ses évaluations.
La révision rapide est une bibliothèque commune, libre et distincte des évaluations.

| Langue | QCM | Pratique | Théorique | Total |
|---|---:|---:|---:|---:|
| C++ |6|6|6|18|
| Java |6|6|6|18|
| Python |6|6|6|18|
| Total |18|18|18|54|

Chaque QCM propose une question, exactement quatre propositions distinctes et une ou
plusieurs bonnes réponses. La vérification nécessite un choix et affiche une explication.
Pour les réponses pratiques/théoriques, un essai non vide permet de consulter une
proposition de corrigé ; plusieurs solutions peuvent être valides.

Filtres : langue, type et recherche sur thème/titre/énoncé. Durée conseillée3 ou5
minutes, sans minuterie ni expiration. Aucun calcul de note ni modification de
progression. Le code n'est pas exécuté par l'interface. Les brouillons et choix
restent en mémoire dans cette vue pour changer de filtre/exercice, pas après sa
fermeture ; cette limite est annoncée dans l'interface. Aucun envoi au professeur.
Les corrigés sont inclus dans l'application, intentionnellement pour l'auto-révision.

## Vérification

-160 tests Python réussis localement, dont dénombrement6/type/langue, unicité des
identifiants, quatre choix QCM, bornes de la bonne réponse, corrigés Python et
compilation/exécution des six corrigés C++20 avec assertions.
- CI Java/PostgreSQL **48330921256 réussie** sur `7036603` :
  https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/48330921256
- Tests Java : présence du catalogue dans les ressources livrées ; distribution
et format ; compilation des six corrigés Java et vérification de leurs résultats.
- Pas de recette graphique humaine attestée, pas de nouveau MSI généré.

Aucune nouvelle migration requise pour cette bibliothèque embarquée. Le catalogue
**Mes formations** conserve ses prérequis serveur, notamment la migration25.

## Correction QCM à réponses multiples

Les18 QCM de révision sont désormais à cases à cocher et comportent chacun deux
bonnes réponses parmi quatre propositions. La vérification compare l’ensemble
sélectionné à l’ensemble attendu : un sous-ensemble, une réponse supplémentaire
ou l’absence de choix ne sont pas déclarés justes. Le retour indique explicitement
les choix justes, omis ou faux. Chaque bonne réponse cochée reçoit une impulsion
visuelle brève ; mouvement réduit = retour textuel/statique uniquement.

Cette modification concerne la bibliothèque de révision libre. Le moteur des tests
notés professeur reste à choix unique dans cette livraison : pas de modification
silencieuse du format des copies existantes.

La connexion reçoit des personnages vectoriels colorés inspirés de la référence
utilisateur, avec clignements doux, yeux fermés lorsque les champs secrets sont révélés,
pause explicite et retrait du décor sur fenêtre étroite. Aucun caractère saisi
n’est lu par le décor ; arrêt à la sortie et respect du mouvement réduit.

### Variante géométrique de l’accueil

Le décor suit la seconde référence utilisateur : silhouettes violette inclinée,
noire, orange en demi-disque et jaune, à gauche du formulaire existant. Les yeux
suivent le pointeur sans consommer les événements, sauf pause, mouvement réduit
ou mot de passe affiché en clair. Le gestionnaire de mouvement est détaché à la sortie de scène.
Les contrôles inscription, activation PIN, récupération, renvoi du code et
configuration réseau ne sont ni supprimés ni remplacés. Aucun fournisseur de
connexion externe fictif n’est ajouté. Sur petite largeur, seul le décor disparaît.

### Mouvement des personnages

Les corps se balancent légèrement autour d’un pivot au sol et effectuent de petits
rebonds décalés (2–7 pixels), en complément des yeux. Le pied jaune fait désormais
partie du même groupe que son corps pour éviter une séparation pendant le mouvement.
Les cycles reviennent à une position neutre. Révélation d’un secret, retrait de
la scène et fenêtre masquée arrêtent les mouvements et réinitialisent les corps.
Le mode mouvement réduit global arrête aussi les animations suivies.

### Confidentialité : correction de la logique des yeux

Les yeux se ferment lorsque le bouton œil révèle le mot de passe (ou sa
confirmation), y compris après perte de focus. Ils se rouvrent quand tous les
champs secrets sont masqués. Le focus du PasswordField masqué ne les ferme plus.
`ChampSecret` expose seulement une propriété booléenne en lecture seule liée au
bouton Afficher/Masquer ; le décor n’a jamais accès à la valeur du secret.
