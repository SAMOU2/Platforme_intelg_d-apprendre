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

Chaque QCM propose une question, exactement quatre propositions distinctes et une
seule bonne réponse. La vérification nécessite un choix et affiche une explication.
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
