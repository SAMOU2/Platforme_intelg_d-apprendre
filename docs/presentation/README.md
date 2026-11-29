# Soutenance — Plateforme intelligente d’apprentissage

**Langue :** français · **Format :** 16:9 · **Durée cible :** 13 minutes · **14 diapositives**.

## Fichiers à utiliser

- [PowerPoint modifiable](Soutenance-plateforme-apprentissage.pptx) — livrable principal ; textes,
  cartes et schémas sont des objets natifs, pas des images de diapositives.
- [PDF de secours](Soutenance-plateforme-apprentissage.pdf) — version à projeter si Office
  n’est pas disponible, sans les notes privées de présentation.
- [Notes d’orateur et questions du jury](Notes-orateur.md) — également intégrées au mode
  Présentateur de chaque diapositive du PPTX.
- [Planche d’aperçu](Apercu-soutenance.png) et [rendus individuels](apercus/).
- [Contrôles structurels](validation.json).

**Les aperçus et le PDF sont générés depuis le même modèle de mise en page que le PPTX.**
Ce ne sont pas des captures PowerPoint, LibreOffice ou de l’application JavaFX. Le fichier PPTX
est relu avec python-pptx et ses objets sont contrôlés, mais aucun rendu Office/LibreOffice n’a
été exécuté dans cet environnement. Vérifier une fois le PPTX sur le poste de soutenance.

Le texte du PPTX utilise Arial. Les rendus PDF/PNG utilisent DejaVu Sans, avec des retours à la
ligne explicites et des marges conservatrices. De légères différences de métriques sont possibles
avec la police de substitution d’un autre logiciel. Aucun nom de membre, établissement ou encadrant
n’a été inventé ; ajouter ces informations à la couverture si elles sont requises.

## Déroulé et chronométrage

| Diapositive | Sujet | Durée | Fin cumulée |
| --- | --- | ---: | ---: |
| 01 | Ouverture et promesse | 35 s | 00:35 |
| 02 | Problématique | 45 s | 01:20 |
| 03 | Objectifs et rôles | 45 s | 02:05 |
| 04 | Architecture centralisée | 70 s | 03:15 |
| 05 | Parcours apprenant | 55 s | 04:10 |
| 06 | Fonctionnalités enseignant | 60 s | 05:10 |
| 07 | Fonctionnement et limites de l’IA | 70 s | 06:20 |
| 08 | Sécurité | 60 s | 07:20 |
| 09 | Interface et accessibilité | 55 s | 08:15 |
| 10 | Tests et preuves | 50 s | 09:05 |
| 11 | Fiabilité : récupération du mot de passe | 60 s | 10:05 |
| 12 | Démonstration guidée | 100 s | 11:45 |
| 13 | Limites et perspectives | 45 s | 12:30 |
| 14 | Conclusion et questions | 30 s | 13:00 |

Les questions du jury sont hors chronométrage. Pour une version **10 minutes**, condenser les
rôles, l’interface et le retour d’expérience SMTP ; ne pas accélérer toutes les diapositives.
Pour **15 minutes**, développer le schéma d’architecture et les choix de sécurité, puis la démo.

## Recette avant de présenter

1. Ouvrir le PPTX dans PowerPoint ; vérifier accents, retour des titres et flèches du schéma.
2. Activer le mode Présentateur ; les notes donnent les transitions et les précisions techniques.
3. Ajouter, si nécessaire, les noms de l’équipe, de l’encadrant et de l’établissement sur la couverture.
4. Démarrer PC1, migrer/sauvegarder la base et préparer les sessions apprenant/enseignant de test.
5. Préparer une offre, une inscription acceptée, un niveau et une copie de démonstration.
6. Vérifier SMTP et NVIDIA avant la séance ; ne pas afficher les clés, mots de passe, PIN, OTP
   ou fichiers privés. N’utiliser que des données de démonstration.
7. Répéter la séquence de la diapositive 12 en 100 secondes. L’appel NVIDIA peut durer davantage
   que la fenêtre prévue : en cas d’attente, montrer l’état et passer à la suite sans inventer de réponse.
8. Garder le PDF disponible hors ligne. Il présente le projet, mais ne remplace pas une preuve
   de fonctionnement réel. Sans réseau, montrer le refus expliqué et poursuivre sur le parcours.

## Sources et prudence sur les preuves

Référence analysée : **`7cbbc30`**, dernière version de `main` synchronisée lors de la création.
Les notes de chaque diapositive citent les fichiers du dépôt pertinents. Le code actuel prévaut sur
les anciens documents : la route IA contrôle notamment les copies ouvertes dans PostgreSQL.

Le résultat « 26 tests réussis » provient de l’exécution réelle
[45379029009](https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/45379029009)
sur le commit **`b638f8d`**. Ce n’est ni une relance de toute la suite sur `7cbbc30`, ni une garantie
de déploiement. Le retour utilisateur a confirmé la réception du message de diagnostic SMTP.
Aucune mesure de performance, enquête utilisateur, conformité RGAA ou disponibilité fournisseur
n’a été inventée.

La diapositive IA décrit la sélection **lexicale d’extraits du corpus embarqué** dans le runtime
NVIDIA actuel. La présence de pgvector dans PostgreSQL n’est pas présentée comme la preuve d’un
raccordement automatique des cours enseignants à cet assistant.

## Régénérer les livrables

Depuis la racine du dépôt, avec Python 3.11 ou ultérieur :

```bash
python -m venv .venv
# Linux/macOS :
.venv/bin/python -m pip install -r outils/presentation/requirements.txt
.venv/bin/python outils/presentation/generer_soutenance.py
```

Sous Windows, utiliser `.venv\Scripts\python.exe` à la place de `.venv/bin/python`.
Installer les polices DejaVu Sans et définir `PRESENTATION_FONT_DIR` vers le dossier contenant
`DejaVuSans.ttf` et `DejaVuSans-Bold.ttf` si ce n’est pas `/usr/share/fonts/truetype/dejavu`.

Le générateur ne lit aucun secret, ne contacte aucun service et ne dépend pas de Java/Office.
Les contenus, schémas et notes sont dans `outils/presentation/generer_soutenance.py`.
Les contrôles vérifient le nombre de diapositives, le timing, les notes, les sources, les dimensions,
la largeur des mots et la hauteur allouée aux textes. Une inspection visuelle des rendus et une
vérification finale dans le logiciel de projection restent nécessaires.
