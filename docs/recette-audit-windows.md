# Recette Windows, clavier et NVDA — à exécuter sur les postes de classe

## Portée des preuves automatiques

Le test `NavigationFxTest` ouvre une vraie scène JavaFX Windows, mais emploie des vues de test pour isoler le routeur. Il contrôle langue/niveau/étape, clic sur destination active, Retour/Avance et défilement après chargement différé. **Il ne prouve pas la navigation métier complète, l'utilisation physique du clavier ou les annonces NVDA.**

Le test JDBC `qcmStructureBrouillonReprisePublicationEtCopieApprenant` contrôle sur PostgreSQL le brouillon privé structuré, sa relecture sans publication, le refus de deux bonnes réponses, la publication, la confidentialité du corrigé, la sauvegarde/reprise d'un choix apprenant et le refus d'une remise incomplète. Il ne clique pas dans l'éditeur graphique.

## Prérequis de recette humaine

- Windows 11 ; JavaFX/runtime livré avec l'application ; serveur PC1 migré jusqu'à 20.
- Comptes de test distincts, professeur et apprenant, affectation valide ; ne pas utiliser de copies réelles.
- Affichage 1366×768 à 125%, puis 150%, et fenêtre maximisée. NVDA installé et version consignée.
- E-mails de test accessibles, SMTP configuré uniquement dans la configuration privée de PC1.
- Pour chaque ligne ci-dessous : noter machine, versions, date, résultat et preuve. Statut initial : **NON EXÉCUTÉ**.

## Scénarios bloquants

| Scénario | Manipulation | Attendu |
|---|---|---|
| QCM complet | Au clavier, ouvrir un niveau, créer une question multiligne QCM, 3 choix, choisir le 2e comme correct ; ajouter réponse libre/code ; réordonner | Ordre, type, énoncés, barèmes et choix conservés ; contrôles nommés à l'oral |
| Brouillon privé | Enregistrer, fermer, rouvrir et accepter Reprendre ; observer depuis l'apprenant avant publication | Brouillon identique, aucun changement visible par l'apprenant |
| Publication | Prévisualiser et publier avec confirmation du niveau ; ouvrir côté apprenant | Questions/choix publiés dans le bon ordre ; bonne réponse jamais communiquée avant correction |
| Panne publication | Couper PC1 avant publication ; rétablir puis réessayer | Champs conservés ; pas de faux succès ; conflit de version expliqué si une autre fenêtre a publié |
| Reprise apprenant | Répondre au QCM et à une question texte, attendre confirmation de sauvegarde, quitter puis reprendre | Même tentative et mêmes réponses/code ; aucune soumission implicite |
| Retour/Avance | Lire un cours long Python niveau 2, défiler ; changer langue/niveau, puis Retour et Avance après délai réseau | Bonne langue, bon niveau, bonne étape et position ; pas de contexte d'un autre compte |
| Sauvegarde en échec | Modifier une copie, couper réseau puis tenter menu, Retour, langue, déconnexion et fermeture | Sortie protégée, saisies visibles, réessai possible sans perte |
| Soumission | Laisser une réponse vide, demander soumission ; compléter, soumettre | Numéros manquants et focus première réponse ; aucune remise avant complétude ; confirmation nommée |
| Minuterie | Régler durée professeur courte, dépasser | Avertissement uniquement ; saisie et soumission encore possibles |
| Correction | Sélectionner deux copies ; modifier sans note puis sauvegarder ; panne et changement de sélection | Pas de note inventée, pas de commentaire transféré à l'autre élève ; publication nommée |
| Clavier | Sans souris, Tab/Maj+Tab, Espace, Entrée, flèches ; F1/F6/Maj+F6/F8 ; dialogues et retour focus | Aucun piège clavier ; focus visible ; actions essentielles atteignables à chaque échelle |
| NVDA | Lire libellés, types, groupes de choix, question courante, erreurs de saisie et résultat de publication | Contenu réel annoncé une fois, pas seulement un message générique de succès |
| Transfert/archive | Transférer vers professeur vide ; tester conflit même langage ; archiver/restaurer | Aucun écrasement, notes publiées attribuées au correcteur initial ; restauration sans réactivation ; journal consultable en base |
| E-mails | Activation PIN8, connexion code6, récupération code8 ; expiration, renvoi et ancien code | Sujet/purpose distincts, dernier code utilisable uniquement, pas de secret affiché/journalisé |

## MSI

Le workflow Windows en `mode_test=true` utilise une **CA éphémère de CI**. Les MSI ainsi construits servent uniquement à la recette et **ne doivent pas être déployés sur PC1/PC2/PC3/PC4**. La vérification automatique installe, inspecte et désinstalle les trois clients sur le runner Windows jetable ; elle ne désinstalle rien sur les postes de l'utilisateur.

Pour fabriquer les MSI réellement liés à PC1 : lancer le workflow en `mode_test=false` avec **le certificat public et son empreinte vérifiée sur PC1**, jamais une clé privée ni un `.p12`. Vérifier ensuite la connexion au vrai PC1 depuis chaque poste, les empreintes du manifeste et la recette clavier/NVDA ci-dessus. Ne pas annoncer un MSI de production vérifié à partir du seul mode test.

## Livraison du code c6321de — préalables encore nécessaires

- Sauvegarde PC1 vérifiée/restaurable avant toute migration21–24. La CI ne remplace pas cette sauvegarde ; aucune opération n’a été effectuée sur PC1 depuis cette session.
- Pour des MSI connectables au vrai serveur : fournir uniquement le certificat **public** de la CA de PC1 et son empreinte SHA-256 vérifiée sur PC1. Ne jamais transmettre clé privée, magasin P12/PFX ou mot de passe.
- Pour la recette SMTP : utiliser des comptes de test et une boîte dont le destinataire peut confirmer la réception ; conserver les secrets SMTP dans la configuration privée du serveur, jamais dans ce document. Consigner réception, délai, expiration et invalidation de l’ancien code sans consigner les codes eux-mêmes.
- La nouvelle construction Windows en mode test n’exécute ni NVDA, ni le scénario QCM métier complet. Le test JavaFX automatique reste un test de routeur.
