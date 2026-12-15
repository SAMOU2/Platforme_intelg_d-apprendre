# Portail téléphone — espace mobile

## Ce qui est implémenté

PC1 sert `/mobile/` sur **le même serveur HTTPS et le même port que les API**.
Aucun second serveur, aucune base locale et aucun service tiers de QR ne sont nécessaires.
Dans chaque login desktop, « Continuer sur téléphone · QR code » ouvre un QR et son adresse à copier.
Le QR contient uniquement l’adresse HTTPS et le rôle attendu, **jamais un mot de passe ni une session**.

Le téléphone doit se connecter avec son propre compte et le code envoyé par e-mail.
Le rôle réel vient de PC1. Un rôle différent de celui du QR est refusé par l’interface et sa session est révoquée.
Modifier le QR ne permet pas d’augmenter les permissions : les API continuent de contrôler chaque action.

| Rôle | Fonctions mobiles implémentées |
|---|---|
| Apprenant | Parcours et recherche de niveaux, offres des enseignants et demandes d’accès, cours, exercices, évaluations avec reprise/sauvegarde/soumission, copies et notes publiées |
| Enseignant | Consultation de ses apprenants et copies, acceptation/refus des demandes d’accès à ses cours |
| Administrateur | Consultation paginée des comptes, acceptation/refus des comptes en attente, consultation du catalogue pédagogique |

Les comptes existants peuvent se connecter, activer leur accès par PIN et récupérer leur mot de passe sur téléphone. La création de compte n’est plus proposée dans le portail mobile.
L’option « Faire confiance à ce téléphone pendant 2 jours » est décochée par défaut. Elle conserve seulement un jeton opaque dans un cookie Secure, HttpOnly, SameSite=Strict limité à 48 h ; le mot de passe reste nécessaire. « Oublier ce téléphone » révoque ce jeton sur PC1 et supprime le cookie. Si les cookies sont bloqués, un code sera de nouveau demandé.

**Ce n’est pas encore une parité complète avec JavaFX.** La correction/publication des notes,
les éditeurs de cours, l’IA et la gestion avancée des comptes restent sur desktop.
Le style est adapté au tactile, et non une reproduction pixel à pixel de la fenêtre JavaFX.
Le manifeste permet l’ajout à l’écran d’accueil selon le navigateur ; pas de promesse d’installation sur tous les navigateurs.

## Réseau local

1. Démarrer PC1 avec sa base et son service d’authentification HTTPS à jour.
2. Connecter le téléphone au même réseau.
3. Sur le desktop, attendre la détection de PC1 puis ouvrir le QR.
4. Le téléphone doit pouvoir joindre l’adresse réseau et le port HTTPS de PC1.
5. Le certificat TLS doit être reconnu par le téléphone et correspondre au nom/adresse utilisés.
   Installer la CA de l’établissement via une procédure administrateur approuvée, ou utiliser un certificat reconnu.
   **Ne pas désactiver la validation TLS et ne jamais distribuer la clé privée de PC1.**

Si le serveur est détecté comme localhost sur PC1, configurer une origine réseau explicite :

```text
IHM_MOBILE_URL=https://pc1.exemple.etablissement:8443
```

Cette variable est à définir **sur chacun des postes desktop affichant le QR**.
Alternative Java : `-Dihm.mobile.url=https://pc1.exemple.etablissement:8443`.
L’origine doit être sans chemin, identifiant, query string ni fragment. Sans configuration,
le QR utilise l’hôte et le port détectés ; il faudra le rouvrir après un changement de port.

## Depuis l’extérieur

Le code ne publie pas PC1 sur Internet et n’ouvre aucun port du routeur automatiquement.
Recommandation : VPN administré donnant accès au réseau de PC1, avec DNS et certificat adaptés.
Autre possibilité : reverse proxy HTTPS administré, nom de domaine et certificat reconnu,
acheminant **`/mobile/` et `/api/` vers le même PC1**. Définir cette origine publique dans `IHM_MOBILE_URL` sur les desktops.
Le navigateur n’utilise jamais localhost pour atteindre PC1 ; toutes ses API sont relatives à l’origine du portail.
Ne pas exposer PostgreSQL. PC1 doit rester allumé, hors veille, connecté et supervisé.
La mise en production publique exige une revue de sécurité, des limites de trafic et la validation du proxy.

## Sessions, synchronisation et limites

- Le jeton mobile est gardé uniquement en mémoire, sans stockage navigateur ni cookie de session ; actualiser la page demande une reconnexion.
- Déconnexion : suppression locale immédiate et tentative de révocation sur PC1. Échec réseau signalé.
- Pas de service worker ni cache de données privées. Les réponses HTTP du portail sont `no-store`.
- Sauvegarde d’exercice explicite : le message de succès n’apparaît qu’après réponse de PC1.
- Le numéro de version existant est envoyé : une modification concurrente desktop/mobile n’est pas écrasée silencieusement.
- Les réponses non enregistrées sont protégées par un avertissement lors de la navigation et de la fermeture (selon le navigateur).
  Elles ne survivent pas à une fermeture forcée, au rechargement ou à la perte du processus navigateur : enregistrer avant de quitter.
- Le point de reprise mémorise le niveau, pas encore la position exacte de lecture sur téléphone.
- Une sauvegarde interrompue peut avoir atteint PC1 : copier sa saisie et recharger pour vérifier avant de réessayer.

## Validation

- Tests Python structurels : `python3 -m unittest discover -s outils/tests`.
- Tests comportementaux JavaScript (Node 22, sans installation npm) : `node --test outils/tests/mobile/portail.test.cjs`.
- Tests Java : `AccesMobileTest`, `PortailMobileHttpsTest`, via Maven/CI Java 25.
- La recette réelle QR/caméra, iOS/Android, certificat de PC1, e-mail et VPN reste à exécuter sur l’installation cible.
- Aucun nouveau MSI ni déploiement sur PC1 n’est produit par la seule modification des sources.

### Résultats de cette itération

- 193 tests Python réussis localement.
- 9 tests JavaScript comportementaux réussis (DOM simulé : pas une recette navigateur réel).
- Compilation/tests Java et PostgreSQL réussis en CI sur le commit `7813455` :
  https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49178399832
- Le premier essai CI a été bloqué par un HTTP 429 du dépôt Maven ; la relance a réussi.
- Aucune recette téléphone, caméra QR, JavaFX Windows, VPN ou installation PC1 effectuée pour cette fonctionnalité.

## Refonte de l’interface mobile

- Écran de connexion à deux volets sur tablette/ordinateur, compact sur téléphone ; formulaire explicite de vérification e-mail.
- Accueil personnalisé selon le rôle, compteurs calculés depuis les réponses réelles de PC1, sans jeu de données de démonstration dans l’application.
- Apprenant : cartes Java/Python/C++ et indicateurs de progression accessibles, reprise directe du niveau.
- Enseignant : synthèse des apprenants, copies à corriger et demandes en attente.
- Administrateur : synthèse des comptes et inscriptions en attente.
- Navigation avec icônes vectorielles locales, onglet actif, barre fixe en bas sur mobile et prise en compte de la zone de sécurité du téléphone.
- Profil (apprenant/admin), badges de statut, erreurs et chargement différenciés, focus clavier, réduction des mouvements.
- Les limites fonctionnelles de la première version restent celles indiquées plus haut : la refonte ne crée pas de parité complète avec JavaFX.

### Recette navigateur reproductible (Linux, données synthétiques seulement)

```sh
npm install --prefix .local/mobile-review --no-audit --no-fund playwright-core@1.66.0 @sparticuz/chromium@158.0.1
NODE_PATH="$PWD/.local/mobile-review/node_modules" node --test outils/tests/mobile/recette-navigateur.cjs
```

Ce test démarre Chromium headless et intercepte les requêtes vers `https://pc1.test`.
Il ne contacte ni PC1, ni un compte réel, ni un service SMTP.
Il vérifie le login à 320/390/768/1280 px sans débordement horizontal, la connexion avec code,
les accueils des trois rôles à 390 px, les quatre onglets et leur position en bas,
la reprise d’un cours et une sauvegarde d’exercice avec réponses API simulées.
Les captures optionnelles (`IHM_MOBILE_CAPTURES`) sont des preuves de recette sur données fictives, pas une installation réelle.
Les dépendances de navigateur restent dans `.local/`, hors Git et hors application distribuée.

Résultats locaux de la refonte : **195 tests Python**, **12 tests JavaScript sur DOM simulé**
et **1 scénario Chromium couvrant les trois rôles** réussis.
L’ergonomie sur appareil iOS/Android réel, l’installation à l’écran d’accueil et l’accès réseau à PC1 restent à valider.

Validation CI de la refonte (`baee8e4`) :
https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49180355605 — réussie.
Les contrôles Python, Node et Chromium ainsi que les tests Java/PostgreSQL ont réussi.
Surefire : 263 tests recensés, 0 échec, 0 erreur, 5 ignorés (ne pas les compter comme exécutés).


## Extension du parcours apprenant

### Compte et formations

- Création d’une demande de compte apprenant/enseignant, après validation du nom, e-mail et mot de passe par PC1.
- Mot de passe : confirmation, minimum 12 caractères et maximum 72 octets UTF-8 ; aucun secret persisté dans le navigateur.
- Activation avec le PIN à **8 chiffres** reçu après acceptation (distinct du code de connexion à **6 chiffres**).
- Récupération via code à **8 chiffres**, réponse neutre à la demande, confirmation du nouveau mot de passe et retour à la connexion.
- Liste des formations du langage, demande d’accès nominative, consultation des décisions et retrait d’une demande en attente.
- Recherche locale dans les niveaux du parcours sélectionné.

### Évaluations sur téléphone

- « Consulter les consignes du test » ne démarre pas de tentative. Démarrage explicite avec confirmation ; reprise de la tentative en cours via PC1.
- Une seule question active, compteur, boutons précédent/suivant et accès numéroté ; réponse courte/code et QCM à choix unique conformément au contrat actuel des évaluations notées.
- Durée et temps restant fournis par PC1 ; l’expiration ne fait qu’afficher un avertissement. Aucun arrêt ni envoi automatique.
- Sauvegarde automatique après 1,2 seconde d’inactivité et bouton d’enregistrement immédiat. Une saisie plus récente pendant une sauvegarde reste marquée non enregistrée et déclenche une nouvelle sauvegarde après succès.
- Envoi bloqué si une question est vide, numéros manquants annoncés et retour avec focus à la première question manquante.
- Confirmation explicite, attente des sauvegardes en cours et verrouillage des champs pendant l’envoi final ; pas de note calculée sur le téléphone.
- Perte réseau : conserver la page, copier les réponses si nécessaire et réessayer. Une fermeture forcée peut toujours perdre les saisies non confirmées par PC1.
- Les horloges et sauvegardes différées sont arrêtées à la sortie de la vue. Les réponses non enregistrées déclenchent l’avertissement existant avant navigation/fermeture.

### Concurrence desktop/téléphone et déploiement

Le serveur renvoie une empreinte de révision du contenu courant de la tentative. Desktop et mobile la renvoient
lors des sauvegardes et soumissions. La comparaison se fait sous le verrou PostgreSQL de la tentative :
une copie modifiée sur un autre appareil est refusée sans écrasement ; les saisies restent sur l’appareil.
« Reprendre la version de PC1 » recharge explicitement après l’avertissement de perte des modifications locales.
L’empreinte est un contrôle de concurrence, **pas** un jeton d’authentification ou un mécanisme cryptographique de permission.

Mettre à jour PC1 **et les postes desktop** pour bénéficier de la protection dans les deux sens.
Les requêtes des anciens clients dépourvues de révision restent compatibles et ne bénéficient pas de ce contrôle.
Le mobile refuse d’ouvrir un sujet sans révision : il faut d’abord mettre à jour PC1.
Aucune nouvelle migration SQL n’est nécessaire pour ce contrôle ; les migrations pédagogiques existantes restent requises.

### Vérifications de cette extension

- Les tests de navigateur sur données synthétiques couvrent désormais option de confiance, activation, récupération,
  reprise de sujet, expiration sans envoi automatique, retour à une réponse manquante, sauvegarde puis soumission.
- Le test PostgreSQL existant couvre aussi le refus d’une sauvegarde/soumission obsolète et la conservation de la réponse mobile.
- La recette réelle téléphone/PC1, les courriels SMTP, les pertes réseau et JavaFX Windows restent à effectuer sur l’installation cible.

Résultats vérifiés de l’extension (`a5ea1e5`) : **198 tests Python**, **18 tests JavaScript**
et scénario Chromium étendu réussis localement et en CI.
Compilation et tests Java/PostgreSQL réussis :
https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49182417239
Surefire : 263 tests recensés, 0 échec, 0 erreur, 5 ignorés.
Aucun déploiement PC1, nouveau MSI ou essai sur téléphone réel n’est inclus dans ce résultat.

### Mise à jour mobile : confiance et palette
La palette mobile utilise maintenant le prune et des tons chauds, y compris la navigation, les cartes, le focus, le manifeste et l’icône. Les API historiques d’inscription restent disponibles pour les autres clients ; aucune inscription n’est proposée sur mobile. Le cookie de confiance n’est ni un mot de passe ni un jeton de session et n’est jamais lu par le JavaScript. Déconnexion et oubli du téléphone sont distincts.

### Chargement squelette des écrans mobiles
Chaque transition de contenu (accueil, parcours, cours, évaluations, copies, listes et profil, selon les droits) passe par le même squelette prune : en-tête, indicateurs et lignes de contenu. Il apparaît pendant la préparation de la vue, sans durée minimale artificielle, puis disparaît dès que celle-ci est prête. Les formulaires de connexion restent utilisables avec leur indicateur de requête habituel ; leur structure locale n’attend pas les données PC1.

Le squelette est décoratif (`aria-hidden`) ; le message de chargement existant reste annoncé et la zone de lecture est marquée occupée. L’ancienne vue est masquée, pas détruite : un échec restaure ses champs et brouillons. Un chargement périmé ne masque pas celui d’une navigation plus récente. Déconnexion/annulation nettoient cet état. L’animation respecte la préférence système de réduction des mouvements.

Vérifications locales : 198 tests Python, 22 tests Node, scénario Chromium sur données synthétiques incluant chargement réseau retenu pour les trois rôles, visibilité du squelette et réduction des mouvements. Pas de test sur téléphone réel ni de déploiement PC1.

### Présentation inspirée d’iOS
Police système (`-apple-system` sur iPhone, sans téléchargement), grands titres, fond chaud à cartes blanches arrondies, barre d’onglets flottante translucide avec repli opaque si le flou n’est pas disponible, sélecteur de langue segmenté et interrupteur de confiance natif sémantiquement (case à cocher accessible au clavier). La palette prune est conservée, sans réintroduire le bleu. Les marges respectent les zones de sécurité du téléphone ; les champs utilisent une police de 16 px pour limiter le zoom automatique à la saisie sur iOS. Il n’y a pas de fausse barre d’état ni de faux bouton système.

Recette Chromium réussie : largeurs de connexion 320/390/768/1280 px, navigation des trois rôles, clavier de l’interrupteur, champs 16 px, squelette et réduction des mouvements. Captures locales synthétiques contrôlées visuellement. Cela ne remplace pas une validation Safari sur iPhone réel, qui reste à faire.

### Couleur personnalisable
Le panneau « Apparence », accessible avant et après connexion pour les trois rôles, propose un sélecteur de couleur libre et « Rétablir le prune ». La couleur est prévisualisée immédiatement ; une palette cohérente est dérivée pour les boutons, textes, fonds, cartes de bienvenue, sélecteurs et squelettes. La luminosité de l’accent est plafonnée pour conserver la lisibilité des libellés blancs, y compris avec un jaune ou un blanc choisi. Les états d’erreur, de succès et d’avertissement gardent leurs couleurs sémantiques.

Seule la valeur hexadécimale validée (`#RRGGBB`) est enregistrée dans `localStorage`, clé `ihm.mobile.couleur.v1`. Ni mot de passe ni jeton de session n’y sont stockés. La préférence est commune à ce navigateur, non synchronisée au compte PC1 ; le panneau le précise. Un stockage indisponible ne bloque pas l’interface et un message précise que la couleur ne sera pas mémorisée. Le rétablissement supprime la préférence et restaure les valeurs CSS d’origine. L’icône et le manifeste restent ceux de l’application, sans modification par utilisateur.

Validation locale de cette évolution : 198 tests Python, 23 tests Node, recette Chromium des trois rôles (choix jaune, rechargement, restauration, navigation, squelette et évaluations). Pas de validation sur Safari/iPhone réel.
