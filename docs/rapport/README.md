# Rapport de projet — état récent de main

## Livrable principal

**[Télécharger le rapport Word (.docx)](Rapport-projet-main-277b7be.docx)**

- [PDF de référence — 28 pages vérifiées](Rapport-projet-main-277b7be.pdf)
- [Texte intégral consultable dans le dépôt](Rapport-source.md)
- [Aperçus de pages](apercu/)
- [Contrôles du document](validation.json)

Référence : **`277b7bea0cd2cf3e9145555e2e83023dfa5404ed`**, dernière version de `main`
récupérée et revérifiée avant livraison ; version Maven **0.15.1**.
La branche de session a intégré cette version en conservant la présentation existante.
Ce rapport ne constitue pas une actualisation du PPTX précédent, qui garde sa propre référence.

## Autre édition : version courte avec diagrammes

Une [version synthétique de 15 pages avec les diagrammes v2](../rapport-synthetique/README.md)
est disponible en DOCX et PDF. Le présent rapport complet de 28 pages reste inchangé.

## Contenu

Rapport en français, environ **6 900 mots**, organisé en **28 pages logiques** : contexte,
méthode, rôles, évolutions, architecture, modèle de données, authentification, administration,
offres, éditeurs structurés, parcours, sauvegardes, bibliothèque de 54 exercices, évaluations,
correction humaine, IA, mobile, interface/accessibilité, sécurité, déploiement, tests, traçabilité,
limites, conclusion et références.

Les ajouts récents sont explicitement pris en compte : migrations 18–25, archivage/transfert,
réponses persistantes, sauvegarde des tentatives, éditeurs et QCM, révision libre, portail mobile,
confiance du téléphone, personnalisation de couleur et bouton QR desktop réservé à l’apprenant.
Les affirmations anciennes dépassées ne sont pas reprises comme description de la version actuelle.

## Images et limites de validation

Le DOCX incorpore **8 illustrations** :

- **4 schémas originaux** (architecture, données, états d’une copie, chaîne IA), clairement légendés ;
- **4 véritables captures Chromium du portail** : connexion, accueil, préparation d’évaluation et
  tentative. Les API sont interceptées par la recette et renvoient des données synthétiques.
  Aucun serveur PC1 réel, compte utilisateur privé ou secret n’a été utilisé.

Les originaux pleine hauteur, les extraits recadrés et les coordonnées/empreintes sont dans
[`figures/mobile/`](figures/mobile/). Ce sont des rendus de l’interface actuelle, pas une validation
TLS/JDBC ni des captures Safari, Android ou JavaFX. La capture de connexion est un extrait central
pour montrer les commandes ; les autres utilisent le haut de la capture. Les légendes l’indiquent.

**Pas de rendu Microsoft Word/LibreOffice dans cet environnement.** Le DOCX est vérifié comme
archive OOXML et relu par python-docx (27 sauts de page, 8 illustrations). Le PDF est composé
séparément depuis le même contenu ; ses 28 pages et leurs titres sont contrôlés avec PDFium.
Il n’est pas présenté comme une conversion du DOCX. Les styles Word utilisent Arial ; le PDF
utilise DejaVu Sans. Une légère variation de pagination est possible dans Word : ouvrir le document,
mettre à jour les champs (Ctrl+A puis F9 selon le logiciel) et vérifier le sommaire indicatif.

Aucun nom d’auteur, université, encadrant ou diplôme n’a été inventé. Ajouter les informations
académiques officielles à la couverture avant remise si nécessaire.

## Résultats de tests conservés

Les journaux sont dans [`preuves/`](preuves/) :

- **198 tests Python** réussis ;
- **23 tests JavaScript** réussis ;
- **1 scénario Chromium multi-rôles** réussi, sur fixtures ;
- captures étendues produites lors d’une seconde exécution du même scénario ;
- résultats GitHub Actions consultés directement : Java/PostgreSQL et Windows réussis sur
  `78d3e9b`, inclus dans main ; Surefire **266 recensés, 261 exécutés, 5 ignorés, 0 échec/erreur**.

Ces résultats n’attestent ni une recette humaine Windows/NVDA, ni un déploiement PC1, ni un appel
NVIDIA réel dans cet environnement. Le rapport sépare les différents niveaux de preuve.

## Régénération

Python 3.11+ et les polices DejaVu Sans sont nécessaires :

```bash
python -m venv .venv
.venv/bin/python -m pip install -r outils/rapport/requirements.txt
.venv/bin/python outils/rapport/generer_rapport.py
```

Sous Windows, remplacer `.venv/bin/python` par `.venv\Scripts\python.exe` et définir
`RAPPORT_FONT_DIR` vers le dossier contenant `DejaVuSans.ttf` et `DejaVuSans-Bold.ttf`.
Le générateur réutilise les captures présentes, sans accès réseau. Le contenu éditable se trouve
également dans `outils/rapport/contenu.json`.

Pour **refaire les captures Linux**, installer les dépendances navigateur dans un dossier de travail
non versionné puis lancer le script de recette :

```bash
npm install --prefix .arena/rapport/browser --no-audit --no-fund playwright-core@1.66.0 @sparticuz/chromium@158.0.1
NODE_PATH="$PWD/.arena/rapport/browser/node_modules" .venv/bin/python outils/rapport/capturer_mobile.py
.venv/bin/python outils/rapport/generer_rapport.py
```

Le script étend temporairement le test existant dans `.arena/` sans modifier son fichier source.
Les dépendances npm ne font pas partie de l’application ni des fichiers livrés dans Git.
Les chiffres de validation du rapport concernent cette référence figée : lors d’une mise à jour
future, relancer les tests et actualiser la référence, les preuves, le texte et les résultats.
