# Livrables de conception

## Rapport actualisé de la version récente

Le [rapport Word et son PDF de référence](rapport/README.md) décrivent **main `277b7be`**, version
0.15.1, migrations **01 à 25**, avec sauvegardes, éditeurs structurés, révision rapide et portail
mobile. Il comprend 28 pages logiques et 8 illustrations, dont 4 captures Chromium sur données
synthétiques. Les documents historiques ci-dessous conservent leur périmètre d’origine ; ne pas
les considérer comme une description exhaustive des fonctions ajoutées depuis.

Une [édition synthétique de 15 pages](rapport-synthetique/README.md) est également disponible,
avec les diagrammes de cas d’utilisation, de structure métier/données, d’états-transitions et
de séquence du dossier `preuves/diagrammes-v2`, accompagnés des précisions sur leur portée historique.

## Documents historiques de conception

Référence logicielle : application **0.15.1**, migrations PostgreSQL 01 à 16.

| Fichier | Version | Contenu |
|---|---|---|
| `analyse-besoins-IHM.pdf` | v2.0 | Analyse des besoins alignée sur la version livrée : 57 BF, 18 BNF, 20 exigences IHM, 24 règles de gestion et 14 cas d’utilisation |
| `canvas-document-analyse-besoins.pdf` | v2.0 | Copie du même PDF d’analyse v2.0, pour conserver l’ancien nom de remise sans garder une version divergente |
| `Diagrammes-du-projet.pdf` | v2.0 | 11 vues : cas d’utilisation, données, états-transitions, 4 séquences, activité, composants et déploiement |
| `Modeles-de-taches-du-projet-IHM.pdf` | v2.0 | 11 modèles HTA (A0 à UX1) pour découverte/connexion, apprentissage, tests, correction, administration, IA et accessibilité |
| `Cahier-des-charges.pdf` | v1.0 | Périmètre, exigences fonctionnelles et non fonctionnelles, règles métier, architecture, livrables, risques et scénarios de recette |
| `Architecture-des-fichiers.pdf` | v1.0 | Document d’architecture de fichiers non régénéré dans ce lot ; en cas de contradiction, les documents v2.0 et le cahier des charges v1.0 priment |

## Sources et régénération

Les sources modifiables des quatre documents sont dans `docs/sources-v2/` :

- `analyse-des-besoins-v2.md`
- `diagrammes-du-projet-v2.md`
- `modeles-de-taches-v2.md`
- `cahier-des-charges-v1.md`

Les 12 schémas PNG utilisés par ces documents sont générés dans `docs/preuves/diagrammes-v2/`. Ce sont des schémas de conception, **pas des captures de l’application JavaFX**.

Avec Python, Pillow et ReportLab installés dans l’environnement de génération :

```bash
python3 outils/generer_documents_v2.py
```

Le script régénère les PNG puis les PDF ci-dessus. Les éléments marqués « recette Windows » dans les documents ne doivent pas être présentés comme prouvés sans exécution réelle sous Windows (Maven/JUnit, JavaFX, Docker/PostgreSQL, réseau, SMTP/NVIDIA ou NVDA selon le scénario).

### Validation de l’audit UI/UX

- [Preuves exécutées : Java, PostgreSQL et MSI Windows](preuves-validation-audit.md)
- [Matrice des 69 constats : corrigé côté code / partiel / ouvert](matrice-audit-69.md)
- [Recette humaine Windows, clavier et NVDA restant à exécuter](recette-audit-windows.md)
