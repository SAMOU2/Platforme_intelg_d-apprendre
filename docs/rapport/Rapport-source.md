# Rapport de projet — référence 277b7be


## Page logique 01 — Plateforme intelligente d’apprentissage de la programmation

Analyse fonctionnelle, conception, réalisation et validation de la version 0.15.1.

Référence étudiée : dernier commit de main récupéré pour ce rapport, 277b7bea0cd2cf3e9145555e2e83023dfa5404ed (fusion de la PR nº134).

Ce rapport décrit un état précis du code. Les changements futurs du dépôt ne sont pas implicitement couverts. Les auteurs, l’établissement et l’encadrant ne sont pas renseignés afin de ne pas inventer d’informations académiques.

> Fil conducteur : accompagner l’entraînement, conserver la décision pédagogique humaine et rendre explicite l’état des données.

Sources : S01, S02


## Page logique 02 — Résumé et méthode de travail

Le projet organise l’apprentissage de Java, Python et C++ dans une application à trois rôles : administrateur, enseignant et apprenant. Un poste central, PC1, assure les services réseau, les contrôles d’accès et le stockage PostgreSQL. Les clients JavaFX et le portail mobile utilisent les mêmes API HTTPS. L’assistant génératif fournit une aide contextualisée pendant l’entraînement ; les résultats des évaluations restent corrigés et publiés par un enseignant.

Le présent rapport a été reconstruit à partir du code de main, et non par simple reprise de la présentation précédente. La branche de travail a intégré main sans supprimer le PowerPoint existant. Les composants d’authentification, de pédagogie, d’édition, de révision et de portail mobile ont été confrontés aux migrations 01 à 25 et à la documentation technique.

La méthode distingue quatre niveaux de preuve : présence d’une fonction dans le code, test automatisé exécuté, essai réel avec données simulées et recette sur installation cible. Cette distinction évite de présenter une capture de navigateur simulé comme une preuve d’accès au véritable serveur de classe.

- Exécuté pour ce rapport : 198 tests Python, 23 tests JavaScript et un scénario Chromium multi-rôles sur données synthétiques.

- Vérifié sur GitHub : workflows Java/PostgreSQL et Windows réussis sur le code 78d3e9b, inclus dans la référence main.

- Non exécuté ici : application JavaFX réelle, PostgreSQL local, appel NVIDIA réel et recette sur téléphone physique.

> Les quatre captures sont de vrais rendus Chromium du portail actuel ; leurs réponses API sont simulées. Les schémas sont des illustrations de conception.

Sources : S02, S15, S16, S17


## Page logique 03 — Sommaire du rapport

Le rapport est structuré en 28 pages logiques A4, avec des sauts de page explicites. Le PDF compagnon permet de contrôler ce découpage. La pagination finale du DOCX peut varier légèrement selon la version de Word, les polices disponibles et les paramètres d’impression ; le numéro affiché en pied de page est un champ automatique.

Les références [S01] à [S18] renvoient aux sources regroupées en fin de rapport. Les classes sont des points d’entrée de lecture du code, pas des garanties isolées de conformité ou de bon fonctionnement sur tous les postes.

| Pages prévues | Partie |
| --- | --- |
| 4–6 | Besoin, rôles et évolutions de la version |
| 7–8 | Architecture et modèle de données |
| 9–12 | Comptes, administration, offres et édition pédagogique |
| 13–16 | Parcours, exercices, évaluations et correction |
| 17–18 | Assistance IA et portail mobile |
| 19–20 | Captures commentées du portail mobile |
| 21–23 | IHM, sécurité et déploiement |
| 24–26 | Tests, traçabilité, limites et feuille de route |
| 27 | Conclusion et scénario de démonstration |
| 28 | Références et registre des illustrations |

> Lecture rapide : architecture p.7, nouveautés p.6, captures p.19–20 et état des preuves p.24.

Sources : S01, S02


## Page logique 04 — 1. Problématique et objectifs

Apprendre un langage suppose de relier plusieurs activités : comprendre une notion, s’exercer, demander une explication et montrer ses acquis. Une succession de supports isolés ne fournit pas nécessairement une progression lisible ni un suivi cohérent des copies. Le projet répond à ce besoin de continuité par des parcours découpés en niveaux.

La question directrice est la suivante : comment proposer une aide utile sans déléguer à un modèle génératif l’évaluation et la décision de progression ? La réponse combine des contenus publiés par l’enseignant, une assistance réservée à l’entraînement et une correction humaine des tests finaux. Aucune enquête chiffrée ni amélioration mesurée de réussite scolaire n’est revendiquée dans ce rapport.

La version actuelle ajoute une seconde exigence : retrouver son travail d’un écran ou d’un appareil à l’autre sans confondre saisie locale et sauvegarde confirmée. Les réponses privées d’entraînement, les tentatives et les points de reprise sont désormais des objets persistants, avec des protections de concurrence.

### Objectifs fonctionnels

Gérer les identités, publier des offres, accepter les inscriptions, préparer les contenus, accompagner la pratique, recueillir les copies et publier des décisions de validation.

### Objectifs de qualité

Vérifier les droits sur PC1 ; expliquer les attentes et erreurs ; préserver les données ; rendre l’interface utilisable au clavier ; documenter les limites de l’IA et des services externes.

> Le succès du projet ne se résume pas au nombre d’écrans : il dépend de la cohérence entre accès, contenu, sauvegarde et décision pédagogique.

Sources : S01, S03, S13


## Page logique 05 — 2. Acteurs, responsabilités et règles

La création d’un compte et l’inscription à une offre ne sont pas le même processus. Un compte peut être actif et accepté sans disposer de l’accès aux contenus d’un enseignant. L’accès pédagogique est ouvert après décision sur une demande d’inscription à l’offre.

L’interface dépend du rôle du poste, mais cette configuration n’est pas une preuve d’autorisation. L’identité, le rôle réel et la propriété des objets sont vérifiés à partir de la session HTTPS et des données serveur. Les contraintes de progression, de copies ouvertes et de conservation des historiques s’appliquent aux opérations sensibles.

| Acteur | Responsabilités actuelles | Limites de pouvoir |
| --- | --- | --- |
| Administrateur | Comptes, admissions, états, archivage, transfert enseignant et journal | Ne publie pas les cours d’un enseignant et n’affecte plus directement les apprenants |
| Enseignant | Offres, admissions à ses cours, niveaux, contenus, sujets et correction | N’édite pas les contenus d’un autre auteur sans opération de transfert autorisée |
| Apprenant | Choix d’offre, cours, exercices, révision, évaluations et consultation des résultats | Ne publie ni notes ni progression et ne choisit pas son rôle serveur |
| Bots à règles | Tri des inscriptions de comptes et acceptation d’accès aux offres | Pas de notation ni de décision pédagogique |
| Assistant NVIDIA | Explications et pistes avec extraits de référence | Ni correction finale, ni note, ni validation de niveau |

> Le bot de tri des comptes, le bot d’admission aux offres et l’assistant pédagogique sont trois mécanismes distincts.

Sources : S01, S04, S05, S06


## Page logique 06 — 3. Ce qui a changé dans la version récente

La présentation précédente se fondait sur 7cbbc30. L’état étudié ici, 277b7be, ajoute des fonctions qui rendent plusieurs anciens constats obsolètes. Les anciennes pages expliquant qu’aucune réponse n’était sauvegardée ou que l’édition restait un simple champ texte ne doivent plus être utilisées seules pour décrire le produit.

| Domaine | Évolution visible dans le code actuel |
| --- | --- |
| Édition | Blocs structurés, questions QCM/texte/code, prévisualisation, brouillons privés et révisions |
| Conservation | Réponses d’entraînement privées, autosauvegarde des copies et reprise |
| Administration | Archivage/restauration, transfert d’enseignant et journal paginé |
| Niveaux et offres | Modification, archivage/restauration des niveaux et brouillons d’offres |
| Suivi apprenant | Tableau de bord, bilan, reprise de lecture et catalogue d’exercices |
| Révision libre | 54 exercices embarqués, dont 18 QCM à réponses multiples |
| Mobile | Portail HTTPS, accès QR, évaluations sauvegardées et préférence de couleur |
| IHM | Réponses agrandies, lecture question par question et mascottes respectant la révélation du secret |

Le dernier changement de main réserve le bouton desktop « Continuer sur téléphone · QR code » à l’écran de connexion apprenant. Le portail conserve néanmoins des fonctions limitées pour les trois rôles. Dire que ce bouton existe encore sur chaque écran de rôle serait inexact.

La présence de nouvelles fonctions ne signifie pas que tous les points de l’audit UI/UX sont clôturés. La matrice de référence conserve 8 constats corrigés côté code, 60 partiels et 1 ouvert, sans acceptation humaine globale.

Sources : S02, S03, S07, S08, S13


## Page logique 07 — 4. Architecture globale

PC1 constitue le point de centralisation : service de salle et découverte, service HTTPS d’authentification et de pédagogie, accès PostgreSQL dans Docker. PC2, PC3 et PC4 désignent des clients logiques administrateur, enseignant et apprenant ; plusieurs rôles peuvent être ouverts sur une machine de démonstration.

Le navigateur mobile reçoit ses ressources depuis /mobile/ sur le même service HTTPS que les API. Il ne possède pas de base autonome et utilise des URL d’API relatives à l’origine du portail. Les clients n’accèdent jamais directement à PostgreSQL.

![Figure 1 — Schéma de conception de l’architecture actuelle ; il ne s’agit pas d’une capture de l’application.](figures/architecture.png)

Les e-mails sont envoyés par SMTP depuis PC1. L’aide générative sort également depuis PC1 vers NVIDIA. La clé fournisseur et les secrets de base ne sont pas distribués aux interfaces. Cette organisation simplifie les contrôles, mais rend les clients dépendants de la disponibilité de PC1 et de son réseau.

Sources : S01, S09, S10


## Page logique 08 — 5. Organisation des données et migrations

PostgreSQL porte les identités, les droits pédagogiques, les contenus et les résultats. Les mots de passe sont hachés ; les codes temporaires et les jetons disposent de leurs propres mécanismes de durée et d’invalidation. Les transactions regroupent les transitions qui doivent rester cohérentes, notamment publication, soumission et progression.

![Figure 2 — Vue conceptuelle simplifiée des familles de tables ; les cardinalités complètes et colonnes sont définies par les migrations SQL.](figures/donnees.png)

| Migrations récentes | Objet |
| --- | --- |
| 18–19 | Brouillons de contenus et révision commune de publication |
| 20–21 | Archives de comptes et réponses privées d’entraînement |
| 22–23 | Cycle d’archivage des niveaux et brouillons d’offres |
| 24–25 | Lecture/reprise par apprenant et classification des exercices |

Les scripts d’initialisation Docker ne rejouent pas toutes les migrations sur un volume existant. Une mise à jour exige donc le protocole d’application des migrations, précédé d’une sauvegarde, sans suppression du volume.

Sources : S07, S11


## Page logique 09 — 6. Authentification et récupération d’accès

L’inscription desktop permet de demander un compte apprenant ou enseignant. Après décision, le PIN d’activation à huit chiffres confirme l’accès à l’adresse e-mail. Une connexion complète utilise ensuite e-mail, mot de passe et code de connexion à six chiffres. Le serveur relit l’état du compte et le rôle autorisé.

Le poste de confiance remplace uniquement la vérification e-mail récente pendant une fenêtre absolue de 48 heures. Le mot de passe reste obligatoire. Sur desktop, le jeton opaque est enregistré dans le profil utilisateur ; sur mobile, il est porté par un cookie Secure, HttpOnly, SameSite=Strict. La déconnexion de session et l’oubli du périphérique sont deux actions différentes.

Le parcours de mot de passe oublié utilise un code de huit chiffres expirant après dix minutes. Pour un compte éligible, la création du challenge et l’envoi SMTP sont attendus avant la réponse de succès. Le délai est borné ; un échec de stockage ou un envoi non confirmé est signalé. La réponse reste neutre pour les comptes inconnus ou inactifs afin de limiter leur énumération.

| Mécanisme | But | Règle importante |
| --- | --- | --- |
| PIN d’activation | Activer un compte accepté | Ne remplace pas la connexion |
| Code de connexion | Vérifier la possession récente de l’e-mail | Distinct du PIN d’activation |
| Code de récupération | Changer un mot de passe oublié | Huit chiffres, dix minutes, usage limité |
| Jeton de confiance | Éviter un nouveau code pendant 48 h | Ne remplace ni mot de passe ni rôle |

La réinitialisation révoque les éléments d’accès prévus par le service, dont sessions et appareils de confiance. Un e-mail accepté par le serveur SMTP n’est pas encore une garantie de livraison dans la boîte de réception.

Sources : S04, S06, S09


## Page logique 10 — 7. Administration et conservation des comptes

L’administration regroupe création de comptes, traitement des inscriptions, renvoi du PIN et activation/désactivation. Les listes sont filtrées et paginées côté PostgreSQL : nom/e-mail, domaine, rôle et statut. Les actions par lot évitent de traiter chaque dossier isolément. Le bot de tri utilise une politique explicable ; il ne transmet pas les dossiers à NVIDIA.

La version actuelle privilégie la conservation. L’archivage rend un compte inactif sans supprimer son histoire pédagogique. La restauration ne réactive pas implicitement le compte : la remise en service est une décision séparée. Le transfert d’un enseignant vers un autre est une opération administrateur dédiée, avec aperçu avant exécution selon le flux implémenté.

La suppression est déplacée dans une zone sensible, avec confirmation explicite. Le serveur refuse les destructions non autorisées et les lots incompatibles avec la protection des objets liés. La pratique recommandée est de désactiver ou archiver avant d’envisager une suppression irréversible ; le compte courant et le dernier administrateur actif sont protégés.

- Consultation du journal administratif paginé et recherche d’événements.

- Conservation des données pédagogiques lors d’un archivage réversible.

- Filtres et compteurs permettant de distinguer file en attente, comptes acceptés et archives.

- Retours d’état indiquant chargement, résultat périmé et erreur d’actualisation.

- Formulaire de création conservé en cas d’échec ; nettoyage du secret à sa fermeture.

> Les anciennes descriptions d’une suppression systématiquement en cascade ne décrivent plus correctement les protections actuelles.

Sources : S02, S07, S12, S13


## Page logique 11 — 8. Offres et admissions pédagogiques

L’apprenant choisit une offre d’enseignement dans le langage souhaité, au lieu d’être affecté directement par l’administrateur. Le catalogue expose les informations réellement publiées : identité de l’enseignant, titre, présentation, niveaux disponibles et état de la demande. Le formulaire demande un nom et accepte un message facultatif.

L’enseignant peut accepter ou refuser une demande, en motivant le refus. Le bot d’offre peut accepter selon la politique choisie. Il s’agit d’un moteur de règles, distinct du bot de tri des comptes et de l’assistant génératif. La décision et son auteur sont tracés. Les listes se rafraîchissent sans imposer une action manuelle permanente.

Une acceptation ouvre l’accès pédagogique aux contenus autorisés. Un changement de responsable est encadré pour ne pas abandonner une copie encore ouverte ou soumise. Les historiques déjà publiés sont conservés ; l’accès futur et la propriété des anciennes copies ne sont pas confondus.

### Gestion de l’offre par l’enseignant

Titre, présentation, ouverture aux nouvelles demandes et acceptation automatique sont configurables. Des brouillons d’offre privés sont conservés séparément de la publication. Prévisualiser, enregistrer et publier sont des actions distinctes.

### Invariants côté serveur

L’identité de l’apprenant ne résulte pas du seul nom saisi ; elle est liée à la session. Les offres fermées et demandes incompatibles restent soumises aux contrôles de PC1. Masquer un bouton ne suffit pas à autoriser une inscription.

> Deux portes d’entrée : être accepté sur la plateforme, puis être accepté dans l’offre de formation.

Sources : S05, S07, S12


## Page logique 12 — 9. Édition structurée et cycle des niveaux

L’enseignant crée un niveau dans son parcours de langage, avec titre, seuil et nombre de tentatives. Le niveau démarre en brouillon et reste invisible aux apprenants. Le cycle actuel permet également modification, archivage et restauration avec contrôles d’impact et conservation des copies.

L’éditeur ne se limite plus à un cours en texte brut. Il manipule une liste ordonnée de blocs de type TEXTE, CODE ou IMAGE, ainsi que plusieurs exercices. Les exercices disposent d’un énoncé, d’un code de départ facultatif, d’une catégorie explicite et d’un thème. Un bloc IMAGE référence une adresse HTTPS ; ce mécanisme ne doit pas être présenté comme une médiathèque complète avec dépôt de fichiers.

Les sujets de test contiennent des questions QCM, à réponse courte ou de code, avec barèmes. Le QCM d’évaluation reste à réponse unique, de deux à huit propositions, contrairement aux QCM multiples de révision. Les éléments peuvent être ajoutés, réordonnés ou retirés avant publication.

- Brouillon privé conservé côté serveur et proposition de reprise à la réouverture.

- Prévisualisation de lecture avant publication, sans exposer la réponse correcte du QCM dans l’aperçu apprenant.

- Publication explicite avec confirmation de la cible et du nombre d’éléments.

- Révision d’édition vérifiée sous verrou : un éditeur périmé ne remplace pas silencieusement une publication plus récente.

- Conservation des champs après erreur ; avertissement avant fermeture avec modifications non enregistrées.

> Brouillon privé, contenu publié et sujet photographié d’une ancienne copie sont des versions différentes du travail pédagogique.

Sources : S07, S12, S14


## Page logique 13 — 10. Parcours, reprise et exercices inscrits

Le tableau de bord devient un point d’entrée vers les parcours et le travail à reprendre. Le bilan de progression s’appuie sur les niveaux, les décisions publiées et les lectures mémorisées, plutôt que sur un chiffre arbitraire de démonstration. Un niveau accessible ouvre l’atelier commun Cours, Exercices et Test.

La lecture peut mémoriser l’étape et la position dans les contenus sur desktop. Le changement de langage ou de niveau conserve un contexte de navigation explicite. Sur mobile, le point de reprise identifie le niveau ; la position fine de défilement n’est pas entièrement reproduite. La lecture d’un cours n’est pas une preuve automatique d’assimilation.

Les réponses d’entraînement sont privées, enregistrées par compte et exercice. Sur desktop, une modification déclenche une sauvegarde différée ; le bouton Enregistrer / Réessayer et la copie du texte restent disponibles. Les messages distinguent modification locale, requête en cours, confirmation de PC1 et échec. La version empêche un écrasement silencieux entre éditeurs concurrents.

L’onglet Exercices distingue les contenus des formations inscrites et la révision libre. Le catalogue serveur permet recherche, filtres de langue/type/thème et pagination. Les contenus verrouillés ne doivent pas être révélés par une recherche. Une entrée de type évaluation mène au pré-écran du test, pas à une nouvelle tentative créée sans confirmation.

> La limite ancienne « aucun brouillon sauvegardé » est dépassée pour les exercices des formations. Elle reste pertinente pour la révision libre, limitée à la mémoire de sa vue.

Sources : S07, S08, S12, S14


## Page logique 14 — 11. Révision rapide : 54 exercices

La révision rapide est une bibliothèque commune livrée avec l’application. Elle ne dépend pas de l’inscription à un cours particulier et ne remplace pas les exercices publiés par un enseignant. Son catalogue JSON contient exactement 54 éléments, répartis équitablement entre Java, Python et C++ et trois types d’activités.

| Langage | QCM | Pratiques | Théoriques | Total |
| --- | --- | --- | --- | --- |
| Java | 6 | 6 | 6 | 18 |
| Python | 6 | 6 | 6 | 18 |
| C++ | 6 | 6 | 6 | 18 |
| Total | 18 | 18 | 18 | 54 |

Les 18 QCM proposent quatre choix et deux bonnes réponses. L’utilisateur coche un ensemble de réponses ; la vérification compare l’ensemble sélectionné à celui attendu. Un sous-ensemble, une case en trop ou l’absence de choix ne sont pas considérés comme justes. Le retour explique les choix et respecte la réduction des mouvements.

Pour les exercices pratiques et théoriques, une tentative de réponse non vide permet de consulter une proposition de corrigé. Plusieurs solutions peuvent être valides. Les corrigés sont volontairement embarqués : il s’agit d’auto-révision, pas de sujets secrets d’examen.

Des filtres par langage, type et texte facilitent la recherche. Les durées de trois ou cinq minutes sont conseillées, sans expiration imposée. Les choix et brouillons sont maintenus en mémoire dans la vue, pas après sa fermeture ; aucune note ni progression n’est publiée et aucun envoi automatique n’est fait à l’enseignant. Le code n’est pas exécuté par cette interface.

Sources : S08, S14


## Page logique 15 — 12. Évaluations : préparation et sauvegarde

Un pré-écran présente les consignes, le contexte, les règles et l’historique avant de commencer ou reprendre une copie. La consultation de cette préparation ne crée pas une tentative. Le test permet de naviguer question par question, de repérer les réponses manquantes et d’agrandir sa zone de rédaction.

Les réponses sont désormais sauvegardées côté serveur, avec autosauvegarde desktop et possibilité explicite de réessayer. La reprise restitue la dernière version confirmée. Les clients récents transmettent une révision comparée sous verrou pour éviter un remplacement concurrent depuis un autre appareil. Les anciens clients sans révision ne bénéficient pas de la même protection : la mise à jour coordonnée est nécessaire.

![Figure 3 — États métier d’une copie. Enregistrer conserve l’état EN_COURS ; ce n’est pas une soumission.](figures/cycle-copie.png)

L’horloge utilise une durée indicative et signale le temps écoulé sans soumission automatique. L’apprenant peut terminer ses réponses avant de confirmer. Une sauvegarde refusée préserve le texte local, mais une fermeture forcée peut perdre les modifications non confirmées. Le sujet de la copie est conservé indépendamment des publications ultérieures.

Sources : S09, S12, S14


## Page logique 16 — 13. Correction humaine et progression

L’enseignant consulte ses apprenants, leurs copies et l’activité d’évaluation. Le suivi peut être filtré et paginé ; il évite de charger indéfiniment un historique complet. Les vues actuelles privilégient les informations utiles au rôle et donnent accès à une grande surface de lecture des réponses.

Une copie permet de relire l’énoncé photographié, les choix QCM, les réponses libres et le code soumis. Ce code n’est pas exécuté par le correcteur intégré. Les informations de réponse correcte et de barème restent des éléments d’édition/correction autorisés et ne deviennent pas un service automatique de notation pour l’apprenant.

La correction passe par un brouillon, puis une publication explicite. La note sur 20, le commentaire et la décision de validation doivent rester cohérents avec le seuil conservé dans la tentative. Une copie seulement soumise n’expose pas de note provisoire à l’apprenant. La publication rend la décision visible et met à jour la progression dans la même logique transactionnelle.

Le niveau suivant s’ouvre à la suite d’une validation humaine autorisée ; ni une réponse IA ni une réussite en révision libre n’exécutent cette transition. La conservation de l’historique permet de distinguer les anciennes copies et le parcours actuellement suivi.

- Brouillons de correction réservés au correcteur autorisé.

- Consultation des décisions publiées dans l’espace apprenant.

- Conservation des anciennes copies après évolution d’un sujet.

- Affichage agrandi des réponses et navigation explicite entre questions.

- Absence de correction générative ou d’exécution arbitraire du code soumis.

Sources : S12, S14


## Page logique 17 — 14. Assistant IA : circuit et garde-fous

Le fournisseur courant est NVIDIA Nemotron, appelé exclusivement depuis PC1. Pour une demande pédagogique, le contexte comprend question, langage, niveau, code éventuellement saisi et jusqu’à trois échanges récents. Aucun nom, e-mail ou jeton utilisateur n’est ajouté volontairement au prompt ; le texte libre peut toutefois contenir des données introduites par l’utilisateur.

Le runtime sélectionne lexicalement jusqu’à quatre extraits du corpus standard embarqué. La présence de pgvector dans la base ne signifie pas que les cours personnalisés des enseignants alimentent automatiquement ce runtime. Des salutations simples peuvent recevoir une réponse locale sans appel fournisseur.

![Figure 4 — Chaîne d’assistance actuelle, avec contrôles applicatifs et validation de sortie.](figures/chaine-ia.png)

Les sorties sont validées selon le format JSON attendu et les citations doivent correspondre aux extraits envoyés. Les règles d’entrée/sortie cherchent à refuser note, validation de niveau et solution complète. PC1 contrôle l’existence d’une copie EN_COURS avant d’autoriser l’aide à un apprenant.

Quotas, concurrence limitée, délais et disjoncteur bornent les appels. Une réponse bien formée et citée n’est pas une garantie de vérité ni de qualité pédagogique. Une recette humaine du contenu et des refus reste nécessaire.

Sources : S06, S10, S14


## Page logique 18 — 15. Portail mobile et continuité desktop

PC1 sert le portail sous /mobile/ sur le même port HTTPS que les API. Le dernier commit réserve le bouton QR dans la connexion JavaFX aux apprenants. Le QR est construit localement avec ZXing et contient seulement une adresse et le rôle attendu, jamais un mot de passe ou une session. Le téléphone doit s’authentifier séparément.

Le portail est responsive et propose une navigation adaptée au tactile. Il permet l’activation par PIN et la récupération d’accès pour les comptes existants ; la création de compte n’y est plus proposée. Les fonctions disponibles diffèrent selon le rôle et ne reproduisent pas toute l’application desktop.

| Rôle mobile | Périmètre implémenté |
| --- | --- |
| Apprenant | Accueil, parcours, offres et demandes, cours, exercices sauvegardés, tests avec reprise et copies publiées |
| Enseignant | Consultation des apprenants/copies et décisions sur les demandes d’accès |
| Administrateur | Liste paginée des comptes, décisions d’inscription et consultation pédagogique |
| Desktop uniquement | Édition pédagogique avancée, correction/publication des notes, IA et administration avancée |

Le jeton de session reste en mémoire ; recharger la page demande une reconnexion. Seul le jeton d’appareil de confiance utilise un cookie sécurisé. Une préférence de couleur hexadécimale peut être stockée dans localStorage, sans mot de passe ni session. Le portail n’implémente pas un mode hors ligne avec cache des données privées.

Le certificat doit être reconnu par le téléphone. Un accès extérieur suppose un VPN ou un reverse proxy administré, pas une exposition automatique. La recette Chromium ne remplace pas Safari/iPhone ou un téléphone Android réel.

Sources : S02, S09, S14


## Page logique 19 — 16. Captures : connexion et accueil mobile

À gauche, l’entrée mobile expose la connexion, la confiance de l’appareil et les actions de récupération. À droite, l’accueil apprenant présente des indicateurs et des accès aux parcours. Le compte « Camille Test » est une donnée de recette, pas un utilisateur de l’installation cible.

Les nombres visibles sur l’accueil illustrent les réponses simulées du scénario : ils ne mesurent ni le nombre réel d’apprenants ni les résultats du projet. La navigation flottante et les champs ont été vérifiés dans Chromium, pas sur Safari physique.

![Capture Chromium sur fixtures](figures/mobile/connexion-extrait.png)

![Capture Chromium sur fixtures](figures/mobile/tableau-de-bord-extrait.png)

Figures 5–6 — Captures Chromium, largeur 390 px. Connexion : extrait vertical y=400–1244 ; accueil : y=0–844. Interface réelle du portail 277b7be ; comptes, compteurs, réponses API et serveur pc1.test synthétiques.

Sources : S09, S17


## Page logique 20 — 17. Captures : préparation et évaluation

La préparation rend visible la décision de commencer ou reprendre sans créer une tentative à la simple lecture. L’évaluation distingue réponse restaurée, modification locale, enregistrement et envoi à l’enseignant. Le temps indiqué est un repère ; le scénario vérifie qu’il ne provoque pas d’envoi automatique.

Le test complète aussi une réponse manquante, attend la confirmation de sauvegarde et confirme la soumission. Ces observations valident la logique du navigateur face aux réponses de test ; elles ne prouvent pas la persistance sur PC1 ni la réception d’une copie par un enseignant réel.

![Capture Chromium sur fixtures](figures/mobile/preparation-test-extrait.png)

![Capture Chromium sur fixtures](figures/mobile/evaluation-extrait.png)

Figures 7–8 — Captures Chromium du pré-écran et de la tentative, recadrées à 844 px. Sujet, réponses, durée écoulée et confirmations produits par les fixtures de test, sans PostgreSQL réel.

Sources : S09, S17


## Page logique 21 — 18. Ergonomie, lisibilité et accessibilité

Les interfaces visent à rendre lisibles contexte, cible et état d’enregistrement. Les formulaires conservent la saisie en cas d’échec, les opérations sensibles demandent confirmation et les transitions réseau indiquent leur attente. Les réponses longues peuvent être agrandies ; la lecture question par question évite une accumulation de petites zones imbriquées.

La connexion desktop utilise des mascottes vectorielles et un décor adaptatif. Les mouvements sont arrêtés ou réduits selon les préférences, la pause, le retrait de scène ou le masquage de fenêtre. Les yeux se ferment quand un champ secret est révélé ; le décor reçoit un état booléen, pas la valeur du mot de passe. Les réactions visuelles de succès/refus ne remplacent jamais le message d’authentification.

Les thèmes et styles, la barre latérale réductible et l’historique de navigation facilitent l’orientation. La navigation initialement placée à droite est un choix explicite consigné dans l’audit ; la décrire systématiquement à gauche serait inexact dans la version étudiée.

| Dispositif | Apport et réserve |
| --- | --- |
| Tab / Maj+Tab | Parcours des commandes natives, à recetter dans chaque dialogue |
| F6 / Maj+F6 | Changement de région ; contexte et focus à vérifier en usage |
| F1 et F8 | Aide clavier et relecture d’une notification |
| Libellés et focus | Noms accessibles et repères non fondés uniquement sur la couleur |
| Réduction des mouvements | Arrêt des animations concernées ; ne prouve pas une conformité globale |

> Aucune certification RGAA/WCAG ni compatibilité NVDA complète n’est revendiquée. L’audit conserve des points partiels et une recette humaine à faire.

Sources : S03, S13, S14


## Page logique 22 — 19. Sécurité et confidentialité

Le principe central est de ne pas faire confiance au poste client pour déterminer le rôle, le propriétaire d’une copie ou le droit de publier. Les sessions et les objets sont vérifiés sur PC1. PostgreSQL n’est pas exposé aux clients ; HTTPS conserve la validation de chaîne et de correspondance d’adresse, y compris dans le mode optionnel de rotation de certificat réseau.

Les secrets SMTP, PostgreSQL, NVIDIA et les magasins privés restent hors du dépôt et ne sont pas contenus dans les QR codes. Les codes et mots de passe ne doivent pas apparaître dans les captures du rapport. Les journaux publics de diagnostic évitent de publier les données détaillées du fournisseur lorsque celles-ci peuvent révéler des informations internes.

| Risque | Réponse implémentée | Limite restante |
| --- | --- | --- |
| Usurpation du rôle | Vérification de session et d’autorisation serveur | Revue de sécurité globale nécessaire avant exposition publique |
| Écrasement concurrent | Versions/révisions comparées sous verrou | Anciens clients à mettre à jour |
| Perte de saisie | Autosauvegarde, confirmation et reprise | Fermeture forcée avant confirmation non récupérable |
| Fuite de contexte IA | Clé sur PC1, pas d’identité ajoutée au prompt | Le texte libre peut contenir des données privées |
| Vol de jeton mobile | Session en mémoire, cookie de confiance HttpOnly/Secure/Strict | Protection complète du terminal hors périmètre |

Le portail applique notamment no-store et une politique CSP restrictive. Les préférences visuelles stockées localement sont séparées des données d’authentification. Ni le cookie de confiance ni une empreinte de révision ne remplacent l’autorisation du compte.

Sources : S04, S06, S09, S14


## Page logique 23 — 20. Déploiement et maintenance

Le projet cible Java 25 avec JavaFX 25.0.5, Maven Wrapper et PostgreSQL 16/pgvector dans Docker. Les bibliothèques comprennent Jackson pour JSON, Angus/Jakarta Mail pour SMTP et ZXing pour le QR. Le portail mobile est livré dans les ressources du même projet Java, sans second serveur Node en production.

Le lancement depuis les sources demande un JDK complet et les dépendances Maven. Les installateurs MSI clients, lorsqu’ils sont construits et validés pour la bonne autorité publique PC1, embarquent leur runtime : les postes utilisateurs n’ont alors pas à installer le JDK de développement. Les MSI de recette CI avec CA éphémère ne sont pas distribuables pour la classe.

La disponibilité de PC1 est une condition du fonctionnement. La plateforme ne met pas en place automatiquement réplication, reprise après sinistre, accès Internet public ou supervision d’établissement. Une sauvegarde sans essai de restauration n’est pas une preuve de récupérabilité.

- Préparer et sauvegarder la configuration privée et la base sur PC1.

- Arrêter les interfaces et le service HTTPS avant une mise à jour coordonnée.

- Appliquer les migrations nécessaires jusqu’à 25, sans supprimer le volume existant.

- Vérifier le certificat public et son empreinte indépendamment ; ne transférer aucune clé privée.

- Relancer les services puis les clients à jour ; tester compte, contenu, sauvegarde et reprise.

- Pour le mobile, fournir une origine réseau joignable et un certificat reconnu par le téléphone.

- Utiliser les diagnostics SMTP, réseau et HTTPS ; conserver les journaux expurgés des secrets.

Sources : S01, S07, S09, S18


## Page logique 24 — 21. Validation : résultats réellement vérifiés

La validation de ce rapport associe exécutions locales reproductibles et consultation des résultats GitHub Actions. Les résultats n’ont pas tous le même périmètre ; un test de contenu de fichier ne remplace ni une transaction PostgreSQL ni une interaction humaine avec lecteur d’écran.

| Vérification | Résultat observé | Périmètre |
| --- | --- | --- |
| Python local | 198 tests réussis | Contrats structurels ; pas une exécution JavaFX |
| JavaScript local | 23 tests réussis, 0 ignoré | Fonctions du portail et logique sans serveur réel |
| Chromium local | 1 scénario réussi, trois rôles | Navigation, formulaires, sauvegarde et responsive sur fixtures |
| Java/PostgreSQL CI | 266 recensés ; 261 exécutés ; 5 ignorés ; 0 échec/erreur | Run 49187266415, code 78d3e9b inclus dans main |
| Windows CI | Workflow terminé avec succès | Run 49187266343 ; preuve automatisée, pas recette de PC1 |
| JavaFX local / PC1 réel | Non exécuté pour ce rapport | Pas de JDK, Maven, Docker ni accès au poste cible |

Les annotations Surefire ont été consultées directement sur GitHub : les cinq tests ignorés ne sont pas comptés comme réussis. Le nom historique du workflow « Tests reinitialisation » ne signifie plus qu’il n’exécute que 26 tests : sa commande actuelle lance la suite Maven et les contrôles mobiles.

Le retour utilisateur antérieur confirme la réception d’un message du diagnostic SMTP Gmail. Il ne doit pas être requalifié en nouvelle recette de la version 277b7be. Les appels NVIDIA réels, la délivrabilité SMTP actuelle et le fonctionnement Safari/Android doivent être éprouvés sur l’installation cible.

> Les quatre captures montrent l’interface réelle face à des API simulées. Aucun succès serveur de ces captures n’est présenté comme une écriture JDBC réelle.

Sources : S15, S16, S17


## Page logique 25 — 22. Traçabilité et scénarios de recette

Pour chaque essai, consigner commit, environnement, préconditions, étapes, résultat attendu, résultat obtenu et preuve expurgée. Utiliser des comptes synthétiques dédiés et une base sauvegardée. Une capture seule montre un état ; les étapes et assertions sont nécessaires pour prouver une transition.

La priorité de recette est la conservation : couper le réseau pendant un enregistrement, observer le message, préserver la saisie puis vérifier PC1 avant de renvoyer. Une écriture peut avoir réussi même si la réponse a été perdue. Les cas concurrents et les anciens clients méritent un protocole distinct.

| Scénario | Points à vérifier sur la cible | Composants de référence |
| --- | --- | --- |
| Compte et activation | Demande, décision, PIN, code de connexion, rôle et refus | VueConnexionServeur, service HTTPS |
| Offre et inscription | Publication, demande, décision humaine/bot et accès réel | OffreEnseignantView, dépôt pédagogique |
| Édition concurrente | Deux éditeurs, publication, refus de révision périmée | EditeurStructure, révision niveau |
| Réponse d’exercice | Saisie, confirmation PC1, fermeture et relecture | ExerciceSauvegarde, migration 21 |
| Tentative multi-appareils | Reprise desktop/mobile, conflit et absence d’écrasement | TestServeurView, mobile/app.js |
| Correction | Brouillon privé, publication, note et niveau suivant | SuiviPedagogique, transactions JDBC |
| IA pendant test | Copie EN_COURS puis refus IA par le serveur | Route aideIa et état PostgreSQL |
| Archivage/transfert | Aperçu, conservation des données et droits réels | PostgresCompteRepository |
| Accessibilité | Clavier, focus, NVDA, échelles Windows et mouvement réduit | Protocole de recette audit |

Sources : S12, S13, S14, S17


## Page logique 26 — 23. Limites et feuille de route

L’audit UI/UX comporte 69 constats. Son bilan conservateur dans le dépôt est de 8 corrigés côté code, 60 partiels et 1 ouvert ; aucun n’est présenté comme accepté par une recette humaine globale. Cette mesure porte sur des constats d’audit, pas sur un pourcentage fiable de conformité de la plateforme.

Plusieurs limites sont intentionnelles : la révision rapide n’attribue aucune note ; le code saisi n’est pas exécuté par le parcours pédagogique ; l’horloge de test reste indicative ; l’IA ne décide pas de la progression. D’autres sont des chantiers : raccordement des cours enseignants au corpus IA, parité mobile partielle et preuves d’accessibilité incomplètes.

| Priorité | Prochaine étape | Critère de réussite proposé |
| --- | --- | --- |
| P1 | Recette réelle multi-postes et téléphone | Parcours complet et reprises observés sur PC1 avec données de test |
| P1 | Sauvegarde/restauration et coupures réseau | Absence de perte silencieuse, procédure documentée et rejouée |
| P1 | Clavier, NVDA et échelles Windows | Rapport de recette humaine avec défauts et preuves |
| P2 | Évaluation pédagogique de l’IA | Jeu de questions, jugement humain et analyse des refus |
| P2 | Corpus des cours enseignants | Droits, versions et citations reliés aux contenus autorisés |
| P2 | Distribution MSI de la version cible | CA PC1 vérifiée, installation et connexion validées |

La dépendance à PC1 et aux services externes reste un choix d’architecture à assumer. Avant une exposition Internet publique ou un usage d’examen à enjeu, une revue de sécurité et des garanties opérationnelles supplémentaires sont nécessaires. Une validation automatisée verte ne suffit pas à autoriser ces usages.

Sources : S03, S09, S10, S13, S18


## Page logique 27 — 24. Conclusion et démonstration proposée

La version étudiée relie maintenant gestion des accès, offres, édition structurée, apprentissage, sauvegarde des réponses et publication des résultats. L’extension mobile prolonge le parcours sur le même PC1 sans lui attribuer les fonctions d’édition et de correction avancées du desktop. La révision rapide fournit un espace autonome clairement séparé des évaluations notées.

L’intérêt principal réside dans les frontières : compte accepté ne signifie pas inscription à une offre ; brouillon ne signifie pas publication ; sauvegarde ne signifie pas soumission ; réponse générative ne signifie pas validation pédagogique. Les révisions et les messages d’état rendent ces frontières explicites pour éviter les faux succès et les pertes silencieuses.

Le rapport décrit le code et des preuves identifiées, sans prétendre à une validation universelle. Les tests locaux et la CI apportent une base reproductible ; la recette de l’installation cible, la qualité pédagogique et l’accessibilité restent des engagements à documenter.

### Scénario de démonstration de fin de projet

Préparer hors séance une offre publiée, deux sessions de test et un niveau complet. Montrer l’accès apprenant, une réponse d’exercice enregistrée et sa reprise. Consulter la préparation du test, répondre, sauvegarder et reprendre sur l’autre client à jour. Soumettre puis publier une correction avec l’enseignant. Vérifier la décision visible et la progression.

### Démonstration complémentaire, si le temps le permet

Présenter la révision libre et ses QCM multiples, puis le QR apprenant et l’accueil mobile. Pour l’IA, montrer une question contextualisée et le refus pendant une copie ouverte. Si un service externe manque, expliquer le refus réel plutôt que présenter une réponse préfabriquée comme un appel réussi.

> Une plateforme d’apprentissage structurée, une aide IA encadrée, des décisions pédagogiques humaines et des états de données vérifiables.

Sources : S01, S02, S09, S14


## Page logique 28 — Références et registre des illustrations

Les sources locales citées sont accessibles dans le dépôt à la référence 277b7be. Les résultats CI proviennent du code 78d3e9b, ancêtre inclus dans cette version. Les documents historiques sont utilisés avec prudence lorsqu’ils divergent des classes actuelles.

Figures 1–4 : schémas originaux de synthèse générés pour le rapport, non captures JavaFX. Figures 5–8 : captures réelles Chromium de ressources du portail, sur fixtures locales sans serveur PC1 réel, extraits recadrés. Les fichiers pleine hauteur sont conservés avec les extraits pour inspection. Aucun identifiant privé, PIN réel ni donnée d’élève n’est inclus.

[S01] Vue d’ensemble et lancement — README.md

[S02] Version et dernier changement QR — pom.xml ; VueConnexionServeur.java, bloc role APPRENANT ; commit 78d3e9b

[S03] État de l’audit — docs/matrice-audit-69.md

[S04] Authentification et stockage des comptes — api/service/AuthentificationApiHttps.java ; api/persistence/PostgresAuthentificationService.java

[S05] Offres et bots à règles — docs/inscription-aux-offres.md ; BotInscription.java ; BotDemandes.java

[S06] Récupération et confiance — docs/recuperation-et-suppression-comptes.md ; docs/appareil-confiance-48h.md

[S07] Migrations et configuration PostgreSQL — db/README-db.md ; db/01 à 25-*.sql ; db/docker-compose.yml

[S08] Révision libre et catalogue — docs/revision-rapide.md ; resources/fr/ihm2026/revision/exercices.json

[S09] Portail mobile et confiance navigateur — docs/portail-mobile.md ; PortailMobileHttps.java ; ConfianceNavigateur.java ; AccesMobile.java

[S10] Assistance générative — docs/assistant-conversation.md ; docs/ia/nvidia-nemotron.md ; api/ia/ModeleNvidia.java

[S11] Stockage pédagogique — api/persistence/PostgresPedagogieRepository.java

[S12] Évolutions de l’audit — docs/suivi-audit-ui-ux.md ; docs/preuves-validation-audit.md

[S13] Recette humaine et accessibilité — docs/accessibilite.md ; docs/recette-audit-windows.md

[S14] Composants actuels — ui/commun/EditeurStructure.java ; ui/apprenant/TestServeurView.java ; ExerciceSauvegarde.java ; RevisionRapideView.java ; mobile/app.js

[S15] CI Java/PostgreSQL réussie — https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49187266415

[S16] CI Windows réussie — https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49187266343

[S17] Tests locaux et captures du rapport — outils/tests/*.py ; outils/tests/mobile/portail.test.cjs ; recette-navigateur.cjs ; docs/rapport/preuves/

[S18] Distribution Windows — docs/installateurs-windows.md ; outils/installateur/
