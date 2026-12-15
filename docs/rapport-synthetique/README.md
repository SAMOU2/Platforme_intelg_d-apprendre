# Rapport synthétique avec diagrammes

## Page de garde personnalisée et modifications manuelles

Le DOCX inclut les modifications manuelles du commit `83a74f4`, puis une page de garde
« Université Abderrahmane Mira de Béjaïa », le titre du projet et quatre emplacements
`Membre 1` à `Membre 4 : [Nom et prénom]` à compléter. Seul le contenu avant le premier
saut de page a été remplacé ; le reste du document et ses autres composants sont conservés.

**Attention :** le PDF, les aperçus, la source JSON et `validation.json` ci-dessous concernent
l’édition générée initialement, pas cette révision manuelle du DOCX. La pagination Word de
cette révision n’a pas été rendue ni vérifiée. Ne pas relancer le générateur sur ce DOCX sans
sauvegarde : cela écraserait les modifications manuelles. Exporter le DOCX final depuis Word
pour obtenir le PDF et les captures conformes.

## Livrables

- **[Rapport Word modifiable (.docx)](Rapport-synthetique-avec-diagrammes.docx)**
- [PDF de référence — 15 pages vérifiées](Rapport-synthetique-avec-diagrammes.pdf)
- [Aperçu des 15 pages](Apercu-rapport-synthetique.png)
- [Texte et références consultables](Rapport-synthetique-source.md)
- [Contrôles et empreintes des diagrammes incorporés](validation.json)

Cette seconde édition **réduit le rapport de 28 à 15 pages logiques**, avec environ 2 800 mots
hors textes des diagrammes. Elle conserve la référence fonctionnelle **main `277b7be`**, version
0.15.1, migrations 01 à 25. Le [rapport complet](../rapport/README.md), ses preuves et ses
captures sont conservés sans modification.

## Diagrammes intégrés

Les images suivantes sont **incorporées dans le DOCX**, pas simplement mentionnées par un lien.
Elles viennent de [`docs/preuves/diagrammes-v2`](../preuves/diagrammes-v2/) et sont reproduites
sans modification :

| Page | Type | Fichier original |
| --- | --- | --- |
| 4 | Cas d’utilisation | `01-cas-utilisation.png` |
| 5 | Structure métier / identité | `02-donnees-identite.png` |
| 6 | Structure métier / pédagogie | `03-donnees-pedagogie.png` |
| 7 | États-transitions | `04-etats-transitions.png` |
| 8 | Séquence inscription/activation | `05-sequence-inscription-activation.png` |
| 9 | Séquence connexion/confiance | `06-sequence-connexion-confiance.png` |
| 10 | Séquence test/correction | `07-sequence-test-correction.png` |
| 11 | Séquence assistance IA | `10-sequence-ia-entrainement.png` |

**Précision sur « classes » :** les fichiers 02 et 03 sont des modèles de données avec entités,
attributs et liens PK/FK. Ils servent de vues structurelles des classes métier persistées ;
ce ne sont pas des diagrammes des classes Java avec méthodes et héritages. Le rapport l’indique
explicitement plutôt que de leur attribuer une nature qu’ils n’ont pas.

Le référentiel v2 est historique : les annotations du rapport expliquent notamment que
l’administrateur n’affecte plus directement les apprenants, que les offres/demandes et les
migrations 18–25 complètent les modèles, et que les sauvegardes/révisions enrichissent les
séquences. Les PNG originaux n’ont pas été réécrits ou présentés comme à jour sur tous ces points.

Un schéma d’architecture et deux captures du portail mobile du rapport complet portent le total
à **11 illustrations**. Les captures Chromium utilisent un compte et des API synthétiques,
**pas** le PC1 réel. Les résultats de tests sont repris des preuves identifiées du rapport complet,
sans être présentés comme une nouvelle exécution de l’application.

## Contrôles et limites de pagination

- Archive DOCX valide, relue avec python-docx ; 14 sauts de page et 11 illustrations.
- Empreinte SHA-256 de chacun des 8 PNG vérifiée dans les fichiers réellement incorporés au DOCX.
- PDF : 15 pages et présence des titres vérifiées avec PDFium ; plusieurs pages inspectées visuellement.
- Le PDF est une composition du même contenu, **pas une conversion Word**.
- Aucun rendu Microsoft Word/LibreOffice exécuté ici. La pagination DOCX peut varier selon les
  polices et le logiciel ; vérifier avant impression et actualiser les champs de pagination.
- Diagrammes conservés en haute résolution, un par page : zoom possible pour les attributs fins.

Aucun nom d’équipe, établissement ou encadrant n’a été inventé. Les ajouter sur la couverture
si le modèle académique l’exige.

## Régénération

```bash
.venv/bin/python -m pip install -r outils/rapport/requirements.txt
.venv/bin/python outils/rapport/generer_synthese.py
```

Sous Windows, remplacer `.venv/bin/python` par `.venv\Scripts\python.exe`. Les polices DejaVu
Sans sont nécessaires au PDF ; utiliser `RAPPORT_FONT_DIR` si leur dossier n’est pas celui du
système Linux. Les contenus modifiables sont dans `outils/rapport/contenu-synthetique.json`.

Le générateur réutilise les fonctions de composition du rapport complet avec un dossier de
sortie distinct. Il ne régénère ni n’écrase les livrables de 28 pages et n’utilise aucun accès réseau.
