# Notes de soutenance — 13 minutes


Référence technique : `7cbbc30` (main synchronisé le 24 novembre 2026).


Les notes sont aussi intégrées dans le mode Présentateur du PPTX. Les durées sont des repères de répétition, pas des transitions automatiques.


## 01. Plateforme intelligente d’apprentissage

**00:00–00:35 · 35 s**

Bonjour. Notre projet est une application de bureau consacrée à l’apprentissage
de Java, Python et C++. L’idée centrale est simple : accompagner l’apprenant pendant
l’entraînement sans remplacer le jugement de l’enseignant pendant l’évaluation.
Nous allons présenter le besoin, les choix d’architecture, l’assistant IA et les
garanties de sécurité, puis illustrer le parcours par une courte démonstration.
Transition : pourquoi réunir ces outils dans une seule plateforme ?

**Sources**
- README.md §1–2


## 02. Relier apprendre, pratiquer et évaluer

**00:35–01:20 · 45 s**

Nous partons d’un besoin de conception, pas d’une enquête chiffrée : rendre lisible
un parcours d’apprentissage de la programmation. Un support de cours ne suffit pas
à organiser l’entraînement, la correction et l’ouverture du niveau suivant.
L’apprenant a besoin d’une aide compréhensible ; l’enseignant doit garder la maîtrise
de ses contenus et de ses décisions. Une IA disponible sans distinction de contexte
poserait aussi un problème pendant les tests. Notre réponse est donc un parcours
continu, avec une séparation explicite entre entraînement et évaluation.

**Sources**
- README.md §1
- docs/sources-v2/analyse-des-besoins-v2.md


## 03. Trois rôles, des responsabilités distinctes

**01:20–02:05 · 45 s**

Les objectifs se déclinent autour de trois acteurs. L’administrateur contrôle les
comptes et les rôles, sans intervenir dans la publication pédagogique. L’enseignant
construit une offre et ses niveaux, accepte les demandes d’inscription et corrige
les copies. L’apprenant choisit son enseignant, pratique et consulte ses résultats.
Le système doit relier ces actions sans mélanger les droits. Un point important du
fonctionnement actuel : l’administrateur n’affecte plus les apprenants ; le choix
part du catalogue et passe par une demande acceptée côté enseignant.

**Sources**
- README.md §1
- docs/inscription-aux-offres.md


## 04. PC1 centralise les services et la confiance

**02:05–03:15 · 70 s**

L’architecture repose sur un serveur central, PC1. Les trois interfaces JavaFX
découvrent le serveur sur le réseau local puis utilisent l’API HTTPS pour les comptes
et les données pédagogiques. Le serveur de salle assure l’annonce et la découverte ;
il ne remplace pas l’authentification. PostgreSQL 16 fonctionne dans Docker sur PC1
avec pgvector. Les clients n’ont ni accès direct à la base ni secrets du serveur.
PC1 communique aussi avec le fournisseur SMTP pour les codes et avec NVIDIA pour
l’assistance. Ces postes sont des rôles logiques : une démonstration peut tout ouvrir
sur une seule machine. La contrepartie du choix centralisé est une dépendance à PC1.
Précision : pgvector est présent dans le projet, mais l’aide NVIDIA actuelle utilise
des extraits embarqués classés lexicalement, pas un index vectoriel de cours enseignants.

**Sources**
- README.md §2
- db/docker-compose.yml
- docs/ia/nvidia-nemotron.md


## 05. Un niveau = apprendre, pratiquer, démontrer

**03:15–04:10 · 55 s**

Après connexion, l’apprenant choisit un enseignant et demande une inscription.
Dès qu’elle est acceptée, il accède aux niveaux disponibles. À l’intérieur d’un niveau,
cours, entraînement et test sont réunis dans la même fenêtre pour limiter les ruptures.
L’IA accompagne uniquement l’entraînement. Le test final ouvre une copie à soumettre,
ensuite corrigée et publiée par l’enseignant. C’est cette validation pédagogique qui
commande la progression. Une réponse de l’IA ne peut donc ni attribuer une note ni
ouvrir le niveau suivant. Nous séparons bien activation du compte, inscription à
l’offre et validation d’un niveau : ce sont trois décisions différentes.

**Sources**
- README.md §1
- docs/parcours-par-niveau.md
- docs/parcours-correction-enseignant.md


## 06. L’enseignant garde la maîtrise du parcours

**04:10–05:10 · 60 s**

Du côté enseignant, le premier objet est l’offre : elle rend visible un enseignement
dans le catalogue. L’enseignant organise ensuite les niveaux, avec les cours, les
exercices et les tests associés. Il gère les demandes d’inscription, directement ou
via le bot prévu pour ce traitement. Ce bot d’inscription ne doit pas être confondu
avec l’assistant pédagogique. Enfin, l’enseignant consulte la copie, décide de la
correction et publie le résultat. Le serveur persiste ces objets dans PostgreSQL.
L’intérêt n’est pas seulement de disposer de plusieurs écrans : c’est de relier
inscription, contenu et validation avec des responsabilités cohérentes.

**Sources**
- docs/niveaux-enseignant.md
- docs/inscription-aux-offres.md
- docs/parcours-correction-enseignant.md


## 07. Une aide contextualisée, pas un correcteur

**05:10–06:20 · 70 s**

L’assistant passe exclusivement par PC1 : la clé fournisseur reste côté serveur.
Pour une question pédagogique, PC1 transmet la question, éventuellement le code saisi,
et jusqu’à quatre extraits pertinents du corpus standard embarqué. Ces extraits sont
classés lexicalement selon la question. La réponse NVIDIA est ensuite contrôlée :
format JSON attendu, citations appartenant aux extraits transmis et garde-fous contre
les demandes de note, validation ou solution complète. Les derniers échanges peuvent
servir de contexte, dans une limite de trois tours. Les simples salutations peuvent
recevoir une réponse locale sans appel au fournisseur. Il ne faut pas confondre
contrôle de structure et garantie de vérité : une réponse citée peut rester imparfaite.
Limite actuelle importante : les cours personnalisés des enseignants dans PostgreSQL
ne constituent pas automatiquement le corpus de cet assistant.

**Sources**
- src/main/java/fr/ihm2026/api/ia/ModeleNvidia.java
- docs/assistant-conversation.md
- docs/ia/nvidia-nemotron.md


## 08. La confiance se vérifie sur le serveur

**06:20–07:20 · 60 s**

Le rôle configuré dans un lanceur sert à choisir une interface, pas à prouver une
autorisation. PC1 valide les sessions et les droits sur les opérations exposées.
Les échanges utilisent HTTPS avec un certificat approuvé ; la base reste locale à
PC1. Les mots de passe sont hachés avec bcrypt via pgcrypto. Les codes par e-mail
interviennent dans les parcours d’activation, de connexion et de récupération.
Un code de récupération a huit chiffres et une durée de dix minutes. Les secrets
SMTP, PostgreSQL et NVIDIA sont exclus du dépôt. Pendant une copie de test ouverte,
la route IA vérifie aussi l’état de l’apprenant dans la base avant d’appeler le modèle.
Cela constitue un contrôle applicatif, pas une certification de sécurité ni un
dispositif d’examen surveillé contre toute aide extérieure.

**Sources**
- src/main/java/fr/ihm2026/api/service/AuthentificationApiHttps.java : aideIa
- src/main/java/fr/ihm2026/api/persistence/PostgresAuthentificationService.java
- db/docker-compose.yml
- .gitignore


## 09. Rendre l’état du système compréhensible

**07:20–08:15 · 55 s**

L’interface doit répondre à deux questions : où suis-je, et que puis-je faire ensuite ?
La navigation et les cartes de niveaux portent des libellés explicites. Les états
d’attente, de succès ou d’erreur combinent texte et repères visuels. Les opérations
réseau sont exécutées hors du fil d’affichage pour préserver la réactivité.
L’accessibilité commence par des contrôles natifs, des noms accessibles, un focus
visible et des raccourcis : Tab pour les commandes, F6 pour les régions, F1 pour l’aide,
F8 pour relire une notification. Pendant un test, l’assistant reste visible mais
verrouillé, avec la raison affichée. Ce sont des mesures implémentées ; la compatibilité
réelle avec NVDA et une éventuelle conformité RGAA nécessitent une recette dédiée.

**Sources**
- docs/accessibilite.md
- docs/assistant-conversation.md
- src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java


## 10. Des résultats ciblés, pas une validation totale

**08:15–09:05 · 50 s**

Pour illustrer notre stratégie de validation, nous présentons un résultat précis :
vingt-six tests ciblés réussis dans GitHub Actions, avec Java 25 et PostgreSQL 16.
Neuf vérifient le traitement d’envoi de récupération, sept la configuration SMTP,
six les diagnostics du serveur et quatre la gestion des comptes en base.
Ces tests couvrent notamment un refus SMTP local réel, les délais, les erreurs SQL
et la récupération avec révocation des sessions. Le périmètre est important :
ce résultat porte sur le commit b638f8d, pas sur une exécution exhaustive de toutes
les évolutions plus récentes. Le diagnostic SMTP a aussi été confirmé par réception
d’un courriel sur PC1. Ni l’un ni l’autre ne prouve à lui seul toute l’application.

**Sources**
- docs/preuves/reinitialisation-tests.md
- https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/45379029009
- Retour utilisateur : message de test SMTP reçu sur PC1


## 11. Mot de passe oublié : sortir du faux succès

**09:05–10:05 · 60 s**

Le parcours mot de passe oublié nous a donné un cas concret de fiabilité.
Initialement, le serveur répondait immédiatement que la demande était acceptée,
puis tentait l’envoi dans un fil séparé. Une panne SMTP ou une migration absente
restait uniquement dans la console, alors que l’utilisateur voyait la saisie du code.
La correction attend maintenant le résultat DB et SMTP dans une file bornée.
Les échecs et délais non confirmés donnent une erreur exploitable ; les détails du
fournisseur restent sur PC1. Le client attend plus longtemps que le serveur.
On conserve une réponse neutre pour les comptes inconnus ou inactifs. Enfin, un
message accepté par SMTP n’est pas encore une preuve de livraison : le diagnostic
réel et la réception en boîte restent deux observations différentes.

**Sources**
- src/main/java/fr/ihm2026/api/service/EnvoiReinitialisation.java
- docs/recuperation-et-suppression-comptes.md
- Retour utilisateur : diagnostic Gmail SMTP réussi


## 12. Un scénario court, une règle visible

**10:05–11:45 · 100 s**

DÉMONSTRATION EN DIRECT — durée cible 1 minute 40, à répéter avant la soutenance.
Préparation hors chronomètre : PC1 démarré, base migrée et sauvegardée, comptes de test
actifs, offre publiée, inscription acceptée, contenu de démonstration prêt.
Ouvrir à l’avance les sessions apprenant et enseignant ; ne pas montrer les codes.
0–20 s : dans le catalogue apprenant, montrer l’offre et le niveau déjà accessible.
Expliquer en une phrase que l’accès dépend d’une inscription acceptée.
20–45 s : ouvrir le cours et l’entraînement. Poser une question courte préparée,
par exemple « Pourquoi utiliser une boucle en Python ? ». Montrer une citation si
l’API répond. Ne pas promettre une réponse en moins de 25 secondes : le délai
fournisseur peut être supérieur. Si l’appel attend, expliquer le circuit et avancer.
45–70 s : ouvrir une copie de test avec des données de démonstration. Montrer le
verrouillage explicite de l’IA puis soumettre la copie. Ne pas utiliser de vrai examen.
70–100 s : côté enseignant, ouvrir la copie, corriger/publier et revenir au résultat
apprenant. Utiliser une copie préparée si la manipulation est trop longue.
Plan B : si réseau ou NVIDIA indisponible, montrer le message de refus, puis reprendre
la correction ; ne jamais présenter une réponse fictive comme un appel réel.

**Sources**
- README.md §1–4
- docs/parcours-par-niveau.md
- docs/assistant-conversation.md


## 13. Consolider avant d’élargir

**11:45–12:30 · 45 s**

Trois axes restent prioritaires. D’abord, enrichir l’assistant à partir des contenus
réellement publiés par les enseignants : ce raccordement n’est pas automatique
aujourd’hui. Il faudra gérer version, droits et pertinence des extraits. Ensuite,
objectiver la qualité pédagogique, avec des questions représentatives et une
évaluation humaine des réponses et refus. Enfin, renforcer la recette du produit :
installation Windows, réseau multi-postes, accessibilité avec NVDA, sauvegarde et
restauration. PC1 reste un point de dépendance ; SMTP et NVIDIA sont des services
externes. Ces limites définissent une feuille de route, pas des fonctionnalités
déjà livrées. Aucun test de charge global ni certification d’accessibilité n’est revendiqué.

**Sources**
- docs/assistant-conversation.md
- docs/accessibilite.md
- docs/installateurs-windows.md
- README.md §2


## 14. Accompagner l’apprentissage. Préserver la décision pédagogique.

**12:30–13:00 · 30 s**

Pour conclure, la plateforme relie trois dimensions : un parcours par niveaux,
une architecture centralisée qui vérifie les accès et une assistance IA limitée à
l’entraînement. L’enseignant reste responsable des contenus, de la correction et de
la validation. Les tests et le retour d’expérience sur les e-mails montrent aussi
l’importance de distinguer comportement attendu et preuve réelle de fonctionnement.
La prochaine étape est de consolider la recette et de rapprocher le corpus IA des
contenus enseignants. Merci pour votre attention ; nous sommes prêts pour vos questions.

**Sources**
- README.md
- docs/preuves/reinitialisation-tests.md


## Questions possibles du jury

- **Pourquoi centraliser ?** Simplifier données et autorisations ; contrepartie : dépendance à PC1.
- **Pourquoi pas noter avec l’IA ?** Séparer accompagnement et décision pédagogique humaine.
- **Est-ce un RAG vectoriel ?** Le runtime NVIDIA actuel sélectionne lexicalement des extraits embarqués ; pgvector présent ne signifie pas que les cours enseignants alimentent ce runtime.
- **Les citations prouvent-elles la vérité ?** Non : elles sont contrôlées par rapport aux extraits transmis, mais la justesse demande une évaluation humaine.
- **Les 26 tests valident-ils toute la plateforme ?** Non : résultat ciblé sur b638f8d ; une nouvelle recette complète reste nécessaire.
- **Une IA externe voit-elle mes données ?** Question, code et contexte envoyés au fournisseur ; aucune identité ajoutée, mais le texte libre peut contenir des données saisies par l’utilisateur.
- **Fonctionnement hors ligne ?** Pas de connexion aux services sans PC1 ; SMTP et NVIDIA demandent leur connectivité.
