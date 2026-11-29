#!/usr/bin/env python3
"""Soutenance FR, 14 diapositives / 13 min. PPTX natif + PDF + aperçus du même modèle.

Installation : python -m pip install -r outils/presentation/requirements.txt
Génération : python outils/presentation/generer_soutenance.py
Les PNG sont des rendus du modèle graphique, pas des captures JavaFX ni PowerPoint.
Aucun accès réseau ni secret nécessaire. Polices de rendu : DejaVu Sans.
"""
from __future__ import annotations

import json
import os
import textwrap
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE, MSO_CONNECTOR
from pptx.enum.text import MSO_ANCHOR
from pptx.util import Inches, Pt
from reportlab.pdfgen import canvas
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.colors import HexColor

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "docs" / "presentation"
PREVIEW = OUT / "apercus"
W, H = 1280, 720
NAVY, PANEL, WHITE = "101F32", "1B3047", "FFFFFF"
TEAL, ORANGE, MUTED = "67D9C3", "FFB56B", "A7BBCE"
INK, PAPER, GRAY, LINE = "13263C", "F4F3EE", "526377", "D9DFE2"
FONT_DIR = Path(os.environ.get("PRESENTATION_FONT_DIR", "/usr/share/fonts/truetype/dejavu"))
REG, BOLD = FONT_DIR / "DejaVuSans.ttf", FONT_DIR / "DejaVuSans-Bold.ttf"
FONTS = {}


def font(size, bold=False):
    key = (size, bold)
    if key not in FONTS:
        FONTS[key] = ImageFont.truetype(str(BOLD if bold else REG), size)
    return FONTS[key]


def wrap(text, size, width, bold=False):
    """Lignes explicites identiques dans les trois sorties ; refus des mots trop longs."""
    f = font(size, bold)
    lines = []
    for para in text.split("\n"):
        line = ""
        for word in para.split():
            if f.getlength(word) > width:
                raise ValueError(f"Mot trop large : {word!r}")
            candidate = f"{line} {word}".strip()
            if line and f.getlength(candidate) > width:
                lines.append(line)
                line = word
            else:
                line = candidate
        lines.append(line)
    return lines


class Slide:
    def __init__(self, section, title, seconds, notes, sources, dark=False):
        self.section, self.title, self.seconds = section, title, seconds
        self.notes = textwrap.dedent(notes).strip()
        self.sources = sources
        self.dark = dark
        self.bg = NAVY if dark else PAPER
        self.fg = WHITE if dark else INK
        self.sub = MUTED if dark else GRAY
        self.ops = []

    def rect(self, x, y, w, h, fill, radius=0, border=None):
        self.ops.append(dict(kind="rect", x=x, y=y, w=w, h=h, fill=fill, radius=radius, border=border))

    def text(self, x, y, w, text, size=24, color=None, bold=False, h=None):
        lines = wrap(text, size, w - 2, bold)
        needed = len(lines) * size * 1.3 + 6
        if h is not None and needed > h:
            raise ValueError(f"Texte trop haut : {self.title}: {text!r} ({needed} > {h})")
        height = h if h is not None else needed
        if x < 0 or y < 0 or x + w > W + 1 or y + height > H + 1:
            raise ValueError(f"Hors diapositive : {self.title}: {text!r}")
        self.ops.append(dict(kind="text", x=x, y=y, w=w, h=height, lines=lines,
                             size=size, color=color or self.fg, bold=bold))
        return height

    def line(self, x1, y1, x2, y2, color=TEAL, width=3, arrow=False):
        self.ops.append(dict(kind="line", x1=x1, y1=y1, x2=x2, y2=y2, color=color,
                             width=width, arrow=arrow))

    def pill(self, x, y, text, w=210, fill=TEAL, color=INK):
        self.rect(x, y, w, 34, fill, radius=17)
        self.text(x+14, y+5, w-25, text, size=16, bold=True, color=color, h=28)

    def card(self, x, y, w, h, label, title, body, accent=TEAL, dark=False):
        self.rect(x, y, w, h, PANEL if dark else WHITE, radius=12)
        self.rect(x, y, 5, h, accent)
        self.text(x+23, y+22, w-45, label, size=16, bold=True,
                  color=accent if dark else GRAY)
        self.text(x+23, y+64, w-45, title, size=28, bold=True,
                  color=WHITE if dark else INK, h=85)
        self.text(x+23, y+159, w-45, body, size=22,
                  color=MUTED if dark else GRAY, h=h-168)

    def header(self, index):
        self.text(54, 29, 1050, self.section.upper(), size=14, color=self.sub, bold=True, h=26)
        self.text(54, 78, 1172, self.title, size=42, bold=True, h=116)
        self.rect(54, 194, 64, 4, TEAL if self.dark else "218C7B")
        self.footer(index)

    def footer(self, index):
        self.line(54, 666, 1226, 666, color=PANEL if self.dark else LINE, width=1)
        self.text(54, 680, 950, "PLATEFORME D’APPRENTISSAGE  /  PROJET IHM 2026", size=12, color=self.sub, h=22)
        self.text(1166, 678, 70, f"{index:02d} / 14", size=14, color=self.sub, h=25)


SLIDES = []


def add(section, title, seconds, notes, sources, dark=False):
    s = Slide(section, title, seconds, notes, sources, dark)
    SLIDES.append(s)
    s.header(len(SLIDES))
    return s


def build():
    SLIDES.clear()
    s = Slide("Soutenance de projet", "Plateforme intelligente d’apprentissage", 35, """
        Bonjour. Notre projet est une application de bureau consacrée à l’apprentissage
        de Java, Python et C++. L’idée centrale est simple : accompagner l’apprenant pendant
        l’entraînement sans remplacer le jugement de l’enseignant pendant l’évaluation.
        Nous allons présenter le besoin, les choix d’architecture, l’assistant IA et les
        garanties de sécurité, puis illustrer le parcours par une courte démonstration.
        Transition : pourquoi réunir ces outils dans une seule plateforme ?
    """, ["README.md §1–2"], True)
    SLIDES.append(s)
    s.text(62, 42, 1000, "SOUTENANCE DE PROJET  /  IHM 2026", size=16, color=TEAL, bold=True)
    s.text(62, 127, 800, "Apprendre à coder.\nÊtre accompagné.\nProgresser par niveaux.", size=53, bold=True, h=225)
    s.text(64, 383, 735, "Plateforme intelligente d’apprentissage\nde Java, Python et C++", size=28, color=MUTED, h=90)
    s.pill(64, 513, "JAVA", 130)
    s.pill(209, 513, "PYTHON", 145)
    s.pill(369, 513, "C++", 115)
    s.text(64, 583, 760, "3 rôles  •  1 serveur central  •  une IA encadrée", size=21, color=MUTED)
    for i, (y, label, num) in enumerate([(400, "COURS", "01"), (286, "ENTRAÎNEMENT", "02"), (172, "VALIDATION", "03")]):
        x = 890 + 40*i
        s.rect(x, y, 230, 94, PANEL, radius=10)
        s.text(x+18, y+15, 50, num, size=22, color=TEAL, bold=True)
        s.text(x+18, y+53, 205, label, size=16, bold=True)
    s.footer(1)

    s = add("01 / Problématique", "Relier apprendre, pratiquer et évaluer", 45, """
        Nous partons d’un besoin de conception, pas d’une enquête chiffrée : rendre lisible
        un parcours d’apprentissage de la programmation. Un support de cours ne suffit pas
        à organiser l’entraînement, la correction et l’ouverture du niveau suivant.
        L’apprenant a besoin d’une aide compréhensible ; l’enseignant doit garder la maîtrise
        de ses contenus et de ses décisions. Une IA disponible sans distinction de contexte
        poserait aussi un problème pendant les tests. Notre réponse est donc un parcours
        continu, avec une séparation explicite entre entraînement et évaluation.
    """, ["README.md §1", "docs/sources-v2/analyse-des-besoins-v2.md"])
    s.card(54, 231, 375, 303, "BESOIN 01", "Un parcours lisible", "Relier le cours, les exercices et le résultat du test.")
    s.card(453, 231, 375, 303, "BESOIN 02", "Une aide adaptée", "Expliquer une notion sans faire le travail à la place de l’apprenant.")
    s.card(852, 231, 374, 303, "BESOIN 03", "Une évaluation claire", "Séparer l’aide IA de la correction et de la validation humaines.", accent=ORANGE)
    s.text(55, 572, 1165, "Question directrice : comment accompagner sans évaluer à la place de l’enseignant ?", size=26, bold=True, h=80)

    s = add("02 / Objectifs et utilisateurs", "Trois rôles, des responsabilités distinctes", 45, """
        Les objectifs se déclinent autour de trois acteurs. L’administrateur contrôle les
        comptes et les rôles, sans intervenir dans la publication pédagogique. L’enseignant
        construit une offre et ses niveaux, accepte les demandes d’inscription et corrige
        les copies. L’apprenant choisit son enseignant, pratique et consulte ses résultats.
        Le système doit relier ces actions sans mélanger les droits. Un point important du
        fonctionnement actuel : l’administrateur n’affecte plus les apprenants ; le choix
        part du catalogue et passe par une demande acceptée côté enseignant.
    """, ["README.md §1", "docs/inscription-aux-offres.md"])
    s.card(54, 232, 375, 342, "ADMINISTRATEUR", "Gérer les accès", "Accepter les comptes\nActiver ou désactiver\nGérer les rôles et l’audit")
    s.card(453, 232, 375, 342, "ENSEIGNANT", "Organiser et valider", "Publier l’offre et les niveaux\nAccepter les inscriptions\nCorriger les tests finaux")
    s.card(852, 232, 374, 342, "APPRENANT", "Choisir et progresser", "Demander une inscription\nApprendre et s’entraîner\nConsulter ses résultats", accent=ORANGE)
    s.text(55, 606, 1160, "Objectif commun : un apprentissage structuré, avec des décisions traçables.", size=23, bold=True)

    s = add("03 / Architecture", "PC1 centralise les services et la confiance", 70, """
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
    """, ["README.md §2", "db/docker-compose.yml", "docs/ia/nvidia-nemotron.md"], True)
    for y, title, sub in [(231, "PC2 · Administrateur", "Interface JavaFX"), (350, "PC3 · Enseignant", "Interface JavaFX"), (469, "PC4 · Apprenant", "Interface JavaFX")]:
        s.rect(54, y, 320, 98, PANEL, radius=10)
        s.text(72, y+14, 285, title, size=22, bold=True)
        s.text(72, y+53, 285, sub, size=18, color=MUTED)
        s.line(375, y+49, 507, y+49, arrow=True)
    s.rect(511, 231, 339, 336, PANEL, radius=12, border=TEAL)
    s.text(537, 253, 285, "PC1 · SERVEUR", size=27, color=TEAL, bold=True)
    s.text(537, 310, 285, "Découverte réseau\nAPI HTTPS / JSON\nComptes et rôles\nDonnées pédagogiques", size=24, h=181)
    s.text(390, 597, 444, "RÉSEAU LOCAL + HTTPS", size=17, color=TEAL, bold=True)
    for y, title, sub, color in [(231, "PostgreSQL 16", "Docker + pgvector", TEAL), (350, "SMTP", "Codes par e-mail", ORANGE), (469, "API NVIDIA", "Aide IA via Internet", TEAL)]:
        s.line(851, y+49, 922, y+49, color=color, arrow=True)
        s.rect(926, y, 300, 98, PANEL, radius=10)
        s.text(944, y+14, 264, title, size=23, bold=True)
        s.text(944, y+53, 264, sub, size=18, color=MUTED)

    s = add("04 / Parcours apprenant", "Un niveau = apprendre, pratiquer, démontrer", 55, """
        Après connexion, l’apprenant choisit un enseignant et demande une inscription.
        Dès qu’elle est acceptée, il accède aux niveaux disponibles. À l’intérieur d’un niveau,
        cours, entraînement et test sont réunis dans la même fenêtre pour limiter les ruptures.
        L’IA accompagne uniquement l’entraînement. Le test final ouvre une copie à soumettre,
        ensuite corrigée et publiée par l’enseignant. C’est cette validation pédagogique qui
        commande la progression. Une réponse de l’IA ne peut donc ni attribuer une note ni
        ouvrir le niveau suivant. Nous séparons bien activation du compte, inscription à
        l’offre et validation d’un niveau : ce sont trois décisions différentes.
    """, ["README.md §1", "docs/parcours-par-niveau.md", "docs/parcours-correction-enseignant.md"])
    s.pill(55, 227, "AVANT LE NIVEAU", 218)
    s.text(294, 231, 913, "Catalogue → demande d’inscription → acceptation", size=25, bold=True)
    for x, num, title, desc, color in [(54,"01","Cours","Comprendre\nles notions",TEAL), (354,"02","Entraînement","Pratiquer\navec l’aide IA",TEAL), (654,"03","Test final","Soumettre\nsans aide IA",ORANGE), (954,"04","Correction","Décision de\nl’enseignant",ORANGE)]:
        s.rect(x, 317, 272, 226, WHITE, radius=12)
        s.text(x+20, 335, 220, num, size=18, color=GRAY, bold=True)
        s.text(x+20, 377, 234, title, size=27, bold=True)
        s.text(x+20, 430, 234, desc, size=23, color=GRAY, h=84)
        s.rect(x, 537, 272, 6, color)
        if x < 954: s.line(x+274, 421, x+294, 421, color=GRAY, arrow=True)
    s.text(55, 587, 1159, "Niveau suivant : débloqué après validation, jamais par une décision du modèle IA.", size=25, bold=True, h=76)

    s = add("05 / Fonctionnalités pédagogiques", "L’enseignant garde la maîtrise du parcours", 60, """
        Du côté enseignant, le premier objet est l’offre : elle rend visible un enseignement
        dans le catalogue. L’enseignant organise ensuite les niveaux, avec les cours, les
        exercices et les tests associés. Il gère les demandes d’inscription, directement ou
        via le bot prévu pour ce traitement. Ce bot d’inscription ne doit pas être confondu
        avec l’assistant pédagogique. Enfin, l’enseignant consulte la copie, décide de la
        correction et publie le résultat. Le serveur persiste ces objets dans PostgreSQL.
        L’intérêt n’est pas seulement de disposer de plusieurs écrans : c’est de relier
        inscription, contenu et validation avec des responsabilités cohérentes.
    """, ["docs/niveaux-enseignant.md", "docs/inscription-aux-offres.md", "docs/parcours-correction-enseignant.md"])
    for y, n, title, body in [(232,"01","Publier","Offre, niveaux, cours, exercices et tests"), (349,"02","Accepter","Demandes d’inscription à son offre"), (466,"03","Corriger","Copies de tests, résultats et validation")]:
        s.rect(54, y, 738, 97, WHITE, radius=10)
        s.text(75, y+27, 55, n, size=24, color="218C7B", bold=True)
        s.text(145, y+11, 610, title, size=26, bold=True)
        s.text(145, y+52, 610, body, size=21, color=GRAY)
    s.rect(829, 232, 397, 331, INK, radius=12)
    s.text(855, 260, 340, "LE POINT CLÉ", size=16, bold=True, color=TEAL)
    s.text(855, 311, 340, "La publication\nd’un résultat\nreste humaine.", size=34, bold=True, color=WHITE, h=155)
    s.text(855, 486, 340, "L’IA n’a pas de droit de notation.", size=22, color=MUTED, h=70)
    s.text(55, 603, 1160, "Données persistantes : offres, inscriptions, contenus, copies et progressions.", size=23, bold=True)

    s = add("06 / Intelligence artificielle", "Une aide contextualisée, pas un correcteur", 70, """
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
    """, ["src/main/java/fr/ihm2026/api/ia/ModeleNvidia.java", "docs/assistant-conversation.md", "docs/ia/nvidia-nemotron.md"], True)
    for x, num, title, body in [(54,"1","Contexte","Question + code\n3 échanges max."), (354,"2","Extraits","Corpus embarqué\n4 extraits max."), (654,"3","NVIDIA","Génération\nvia PC1 uniquement"), (954,"4","Contrôles","JSON + citations\nFiltres entrée / sortie")]:
        s.rect(x, 244, 272, 199, PANEL, radius=10)
        s.text(x+20, 262, 220, num, size=17, color=TEAL, bold=True)
        s.text(x+20, 303, 234, title, size=27, bold=True)
        s.text(x+20, 354, 234, body, size=21, color=MUTED, h=82)
        if x<954: s.line(x+274, 343, x+294, 343, arrow=True)
    s.rect(54, 479, 1172, 144, PANEL, radius=10)
    s.text(78, 497, 700, "AUTORISÉ : expliquer, reformuler, donner une piste", size=24, color=TEAL, bold=True, h=73)
    s.text(78, 578, 1100, "INTERDIT : noter, valider un niveau, fournir une solution complète", size=22, color=ORANGE, bold=True)
    s.text(855, 498, 340, "Citations ≠ garantie\nde justesse pédagogique", size=22, color=MUTED, h=80)

    s = add("07 / Sécurité", "La confiance se vérifie sur le serveur", 60, """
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
    """, ["src/main/java/fr/ihm2026/api/service/AuthentificationApiHttps.java : aideIa", "src/main/java/fr/ihm2026/api/persistence/PostgresAuthentificationService.java", "db/docker-compose.yml", ".gitignore"])
    s.card(54, 232, 375, 335, "IDENTITÉ", "Comptes et sessions", "Mots de passe hachés\nCodes par e-mail\nAutorisations côté PC1")
    s.card(453, 232, 375, 335, "COMMUNICATION", "HTTPS et secrets", "Certificat approuvé\nPas d’accès client à la BD\nClés privées hors de Git")
    s.card(852, 232, 374, 335, "INTÉGRITÉ", "Évaluation sans IA", "Copie ouverte vérifiée en BD\nRefus dans la route IA\nValidation par l’enseignant", accent=ORANGE)
    s.text(55, 603, 1160, "Principe : désactiver un bouton ne suffit pas à protéger une opération.", size=25, bold=True)

    s = add("08 / Interface et accessibilité", "Rendre l’état du système compréhensible", 55, """
        L’interface doit répondre à deux questions : où suis-je, et que puis-je faire ensuite ?
        La navigation et les cartes de niveaux portent des libellés explicites. Les états
        d’attente, de succès ou d’erreur combinent texte et repères visuels. Les opérations
        réseau sont exécutées hors du fil d’affichage pour préserver la réactivité.
        L’accessibilité commence par des contrôles natifs, des noms accessibles, un focus
        visible et des raccourcis : Tab pour les commandes, F6 pour les régions, F1 pour l’aide,
        F8 pour relire une notification. Pendant un test, l’assistant reste visible mais
        verrouillé, avec la raison affichée. Ce sont des mesures implémentées ; la compatibilité
        réelle avec NVDA et une éventuelle conformité RGAA nécessitent une recette dédiée.
    """, ["docs/accessibilite.md", "docs/assistant-conversation.md", "src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java"])
    s.rect(54, 232, 744, 348, WHITE, radius=12)
    for y, title, body in [(255,"Se repérer","Navigation nommée, niveaux et statuts explicites"), (360,"Comprendre","Chargement, succès et erreurs expliqués"), (465,"Continuer","Interface réactive pendant les appels réseau")]:
        s.text(78, y, 690, title, size=28, bold=True)
        s.text(78, y+46, 690, body, size=22, color=GRAY, h=59)
    s.rect(829, 232, 397, 348, INK, radius=12)
    for y, key, desc in [(260,"TAB","Parcourir"), (329,"F6","Changer de région"), (398,"F1","Aide clavier"), (467,"F8","Relire un message")]:
        s.pill(853, y, key, 93)
        s.text(967, y+3, 235, desc, size=20, color=WHITE, h=57)
    s.text(55, 606, 1160, "Base d’accessibilité ≠ certification RGAA ; recette lecteur d’écran à compléter.", size=23, bold=True)

    s = add("09 / Tests et preuves", "Des résultats ciblés, pas une validation totale", 50, """
        Pour illustrer notre stratégie de validation, nous présentons un résultat précis :
        vingt-six tests ciblés réussis dans GitHub Actions, avec Java 25 et PostgreSQL 16.
        Neuf vérifient le traitement d’envoi de récupération, sept la configuration SMTP,
        six les diagnostics du serveur et quatre la gestion des comptes en base.
        Ces tests couvrent notamment un refus SMTP local réel, les délais, les erreurs SQL
        et la récupération avec révocation des sessions. Le périmètre est important :
        ce résultat porte sur le commit b638f8d, pas sur une exécution exhaustive de toutes
        les évolutions plus récentes. Le diagnostic SMTP a aussi été confirmé par réception
        d’un courriel sur PC1. Ni l’un ni l’autre ne prouve à lui seul toute l’application.
    """, ["docs/preuves/reinitialisation-tests.md", "https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/45379029009", "Retour utilisateur : message de test SMTP reçu sur PC1"])
    s.rect(54, 233, 365, 348, INK, radius=12)
    s.text(81, 253, 300, "26", size=112, color=TEAL, bold=True, h=158)
    s.text(81, 418, 300, "tests ciblés réussis", size=26, color=WHITE, bold=True, h=80)
    s.text(81, 514, 310, "0 échec · 0 erreur · 0 ignoré", size=18, color=MUTED)
    s.text(458, 236, 738, "EXÉCUTION CI VÉRIFIÉE", size=16, color=GRAY, bold=True)
    for y, title, count in [(283,"Traitement des envois",9),(351,"Configuration SMTP",7),(419,"Diagnostics du serveur",6),(487,"Gestion des comptes / PostgreSQL",4)]:
        s.text(458, y, 660, title, size=23)
        s.text(1160, y-3, 60, str(count), size=27, color="218C7B", bold=True)
        s.line(458,y+47,1225,y+47,color=LINE,width=1)
    s.text(55, 606, 1160, "Preuve datée : CI n°45379029009 · code b638f8d · ne couvre pas tout le produit.", size=21, bold=True)

    s = add("10 / Fiabilité : retour d’expérience", "Mot de passe oublié : sortir du faux succès", 60, """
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
    """, ["src/main/java/fr/ihm2026/api/service/EnvoiReinitialisation.java", "docs/recuperation-et-suppression-comptes.md", "Retour utilisateur : diagnostic Gmail SMTP réussi"])
    s.card(54, 232, 562, 304, "AVANT", "Succès annoncé trop tôt", "Réponse immédiate\nÉchec caché dans la console\nSaisie du PIN malgré l’absence d’envoi", accent=ORANGE)
    s.card(641, 232, 585, 304, "APRÈS", "Résultat attendu et explicite", "Traitement DB + SMTP attendu\nErreurs visibles et délai borné\nDiagnostic local sur PC1")
    s.rect(54, 567, 1172, 73, INK, radius=10)
    s.text(77, 586, 1120, "Leçon : demande acceptée ≠ envoi confirmé ≠ réception du message.", size=22, color=WHITE, bold=True, h=46)

    s = add("11 / Démonstration guidée", "Un scénario court, une règle visible", 100, """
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
    """, ["README.md §1–4", "docs/parcours-par-niveau.md", "docs/assistant-conversation.md"], True)
    for y, time, title, desc in [(235,"00–20 s","Accéder au niveau","Offre choisie et inscription déjà acceptée"), (325,"20–45 s","S’entraîner avec l’IA","Une question courte ; une citation si disponible"), (415,"45–70 s","Ouvrir et soumettre un test","Vérifier que l’assistance est verrouillée"), (505,"70–100 s","Publier et consulter le résultat","Correction enseignant, puis retour apprenant")]:
        s.pill(55,y+8,time,148)
        s.text(231,y,955,title,size=27,bold=True)
        s.text(231,y+42,955,desc,size=21,color=MUTED)
    s.text(55, 612, 1160, "Préparer les sessions et une copie de test. Si l’IA échoue, montrer le refus sans le masquer.", size=20, color=ORANGE, bold=True)

    s = add("12 / Limites et perspectives", "Consolider avant d’élargir", 45, """
        Trois axes restent prioritaires. D’abord, enrichir l’assistant à partir des contenus
        réellement publiés par les enseignants : ce raccordement n’est pas automatique
        aujourd’hui. Il faudra gérer version, droits et pertinence des extraits. Ensuite,
        objectiver la qualité pédagogique, avec des questions représentatives et une
        évaluation humaine des réponses et refus. Enfin, renforcer la recette du produit :
        installation Windows, réseau multi-postes, accessibilité avec NVDA, sauvegarde et
        restauration. PC1 reste un point de dépendance ; SMTP et NVIDIA sont des services
        externes. Ces limites définissent une feuille de route, pas des fonctionnalités
        déjà livrées. Aucun test de charge global ni certification d’accessibilité n’est revendiqué.
    """, ["docs/assistant-conversation.md", "docs/accessibilite.md", "docs/installateurs-windows.md", "README.md §2"])
    s.card(54,232,375,342,"PRIORITÉ 01","Raccorder les contenus","Intégrer les cours enseignants au corpus de l’assistant, avec contrôle des droits.")
    s.card(453,232,375,342,"PRIORITÉ 02","Mesurer la qualité IA","Évaluer justesse, citations et refus sur un jeu de questions représentatif.")
    s.card(852,232,374,342,"PRIORITÉ 03","Élargir la recette","Valider multi-postes, installation Windows, NVDA et restauration.",accent=ORANGE)
    s.text(55,606,1160,"Dépendances assumées : disponibilité de PC1, du réseau, du SMTP et de l’API IA.",size=23,bold=True)

    s = add("13 / Conclusion", "Accompagner l’apprentissage.\nPréserver la décision pédagogique.", 30, """
        Pour conclure, la plateforme relie trois dimensions : un parcours par niveaux,
        une architecture centralisée qui vérifie les accès et une assistance IA limitée à
        l’entraînement. L’enseignant reste responsable des contenus, de la correction et de
        la validation. Les tests et le retour d’expérience sur les e-mails montrent aussi
        l’importance de distinguer comportement attendu et preuve réelle de fonctionnement.
        La prochaine étape est de consolider la recette et de rapprocher le corpus IA des
        contenus enseignants. Merci pour votre attention ; nous sommes prêts pour vos questions.
    """, ["README.md", "docs/preuves/reinitialisation-tests.md"], True)
    for x, num, title, body in [(54,"01","Structurer","Cours → entraînement → test"),(453,"02","Protéger","Accès et règles côté serveur"),(852,"03","Accompagner","Aide IA, validation humaine")]:
        s.rect(x,253,374,202,PANEL,radius=12)
        s.text(x+22,274,328,num,size=18,color=TEAL,bold=True)
        s.text(x+22,317,328,title,size=31,bold=True)
        s.text(x+22,377,328,body,size=21,color=MUTED,h=68)
    s.text(55,521,1160,"Merci pour votre attention.",size=40,bold=True)
    s.text(57,587,1100,"Questions & échanges",size=25,color=TEAL)


# ---------------------------------------------------------------------------
# Trois sorties issues d'une scène unique : formes et textes modifiables en PPTX.
# Les PDF et PNG sont des rendus de référence ; vérifier aussi le PPTX dans Office.
# ---------------------------------------------------------------------------

def rgb(h):
    return RGBColor.from_string(h)


def render_pptx():
    prs = Presentation()
    prs.slide_width, prs.slide_height = Inches(W/96), Inches(H/96)
    prs.core_properties.title = "Plateforme intelligente d’apprentissage — Soutenance"
    prs.core_properties.subject = "Projet IHM · Java, Python, C++ · soutenance de 13 minutes"
    prs.core_properties.author = "Équipe projet"
    prs.core_properties.keywords = "soutenance, IHM, JavaFX, PostgreSQL, IA, sécurité"
    for i, model in enumerate(SLIDES, 1):
        slide = prs.slides.add_slide(prs.slide_layouts[6])
        slide.background.fill.solid()
        slide.background.fill.fore_color.rgb = rgb(model.bg)
        for op in model.ops:
            if op['kind'] == 'rect':
                shape = slide.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE if op['radius'] else MSO_SHAPE.RECTANGLE,
                    Inches(op['x']/96), Inches(op['y']/96), Inches(op['w']/96), Inches(op['h']/96))
                if op['radius']:
                    shape.adjustments[0] = min(.3, op['radius']/min(op['w'],op['h']))
                shape.fill.solid()
                shape.fill.fore_color.rgb = rgb(op['fill'])
                if op['border']:
                    shape.line.color.rgb = rgb(op['border'])
                    shape.line.width = Pt(1)
                else:
                    shape.line.fill.background()
            elif op['kind'] == 'line':
                line = slide.shapes.add_connector(MSO_CONNECTOR.STRAIGHT,
                    Inches(op['x1']/96), Inches(op['y1']/96), Inches(op['x2']/96), Inches(op['y2']/96))
                line.line.color.rgb = rgb(op['color'])
                line.line.width = Pt(op['width']*.75)
                if op['arrow']:
                    from pptx.oxml.xmlchemy import OxmlElement
                    tail = OxmlElement('a:tailEnd')
                    tail.set('type', 'triangle')
                    line.line._get_or_add_ln().append(tail)
            else:
                box = slide.shapes.add_textbox(Inches(op['x']/96), Inches(op['y']/96), Inches(op['w']/96), Inches(op['h']/96))
                tf = box.text_frame
                tf.margin_top = tf.margin_bottom = tf.margin_left = tf.margin_right = 0
                tf.word_wrap = False
                tf.vertical_anchor = MSO_ANCHOR.TOP
                p = tf.paragraphs[0]
                p.text = '\v'.join(op['lines'])
                p.font.name = 'Arial'
                p.font.size = Pt(op['size']*.75)
                p.font.bold = op['bold']
                p.font.color.rgb = rgb(op['color'])
                p.line_spacing = Pt(op['size']*1.3*.75)
                p.space_before = p.space_after = Pt(0)
        slide.notes_slide.notes_text_frame.text = (
            f"DIAPOSITIVE {i:02d} — {model.title}\n"
            f"Durée cible : {model.seconds} secondes.\n\n{model.notes}\n\n"
            + "SOURCES ET PÉRIMÈTRE\n" + '\n'.join(model.sources))
    path = OUT / 'Soutenance-plateforme-apprentissage.pptx'
    prs.save(path)
    return path


def render_pdf_png():
    pdfmetrics.registerFont(TTFont('DejaVu', str(REG)))
    pdfmetrics.registerFont(TTFont('DejaVu-Bold', str(BOLD)))
    pdf = canvas.Canvas(str(OUT/'Soutenance-plateforme-apprentissage.pdf'), pagesize=(W*.75,H*.75))
    pdf.setTitle('Plateforme intelligente d’apprentissage — Soutenance')
    pdf.setAuthor('Équipe projet')
    for i, model in enumerate(SLIDES,1):
        im = Image.new('RGB',(W,H),'#'+model.bg)
        draw = ImageDraw.Draw(im)
        pdf.setFillColor(HexColor('#'+model.bg))
        pdf.rect(0,0,W*.75,H*.75,fill=1,stroke=0)
        for op in model.ops:
            if op['kind']=='rect':
                x,y,w,h = (op[k] for k in ('x','y','w','h'))
                draw.rounded_rectangle((x,y,x+w,y+h),radius=op['radius'],fill='#'+op['fill'],outline='#'+op['border'] if op['border'] else None)
                pdf.setFillColor(HexColor('#'+op['fill']))
                pdf.setStrokeColor(HexColor('#'+(op['border'] or op['fill'])))
                pdf.roundRect(x*.75,(H-y-h)*.75,w*.75,h*.75,op['radius']*.75,fill=1,stroke=bool(op['border']))
            elif op['kind']=='line':
                x1,y1,x2,y2 = (op[k] for k in ('x1','y1','x2','y2'))
                draw.line((x1,y1,x2,y2),fill='#'+op['color'],width=op['width'])
                pdf.setStrokeColor(HexColor('#'+op['color']))
                pdf.setLineWidth(op['width']*.75)
                pdf.line(x1*.75,(H-y1)*.75,x2*.75,(H-y2)*.75)
                if op['arrow']:
                    points=[(x2,y2),(x2-9,y2-5),(x2-9,y2+5)]
                    draw.polygon(points,fill='#'+op['color'])
                    p=pdf.beginPath(); p.moveTo(x2*.75,(H-y2)*.75)
                    p.lineTo((x2-9)*.75,(H-y2+5)*.75);p.lineTo((x2-9)*.75,(H-y2-5)*.75);p.close()
                    pdf.setFillColor(HexColor('#'+op['color']));pdf.drawPath(p,fill=1,stroke=0)
            else:
                f=font(op['size'],op['bold'])
                pdf.setFillColor(HexColor('#'+op['color']))
                pdf.setFont('DejaVu-Bold' if op['bold'] else 'DejaVu',op['size']*.75)
                for n,line in enumerate(op['lines']):
                    y=op['y']+n*op['size']*1.3
                    draw.text((op['x'],y),line,font=f,fill='#'+op['color'],anchor='lt')
                    pdf.drawString(op['x']*.75,(H-y-op['size']*.98)*.75,line)
        im.save(PREVIEW/f'{i:02d}.png',optimize=True)
        pdf.showPage()
    pdf.save()
    # Planche de contrôle, pas un ensemble de captures de l'application.
    grid=Image.new('RGB',(1280,4*201+42),'#E6E9EB')
    d=ImageDraw.Draw(grid)
    d.text((15,10),'APERÇU DU MODÈLE DES 14 DIAPOSITIVES — pas une capture PowerPoint',font=font(17),fill='#'+INK)
    for i in range(14):
        thumb=Image.open(PREVIEW/f'{i+1:02d}.png').resize((304,171),Image.Resampling.LANCZOS)
        x=12+(i%4)*320;y=42+(i//4)*201
        grid.paste(thumb,(x,y));d.text((x,y+174),f'{i+1:02d}',font=font(14,True),fill='#'+INK)
    grid.save(OUT/'Apercu-soutenance.png',optimize=True)


def write_notes():
    elapsed=0
    blocks=['# Notes de soutenance — 13 minutes\n',
            'Référence technique : `7cbbc30` (main synchronisé le 24 novembre 2026).\n',
            'Les notes sont aussi intégrées dans le mode Présentateur du PPTX. '
            'Les durées sont des repères de répétition, pas des transitions automatiques.\n']
    for i,s in enumerate(SLIDES,1):
        end=elapsed+s.seconds
        stamp=lambda t:f'{t//60:02d}:{t%60:02d}'
        blocks.append(f'## {i:02d}. {s.title.replace(chr(10), " ")}\n\n'
                      f'**{stamp(elapsed)}–{stamp(end)} · {s.seconds} s**\n\n{s.notes}\n\n'
                      '**Sources**\n'+''.join(f'- {p}\n' for p in s.sources))
        elapsed=end
    blocks.append('## Questions possibles du jury\n\n'
                  '- **Pourquoi centraliser ?** Simplifier données et autorisations ; contrepartie : dépendance à PC1.\n'
                  '- **Pourquoi pas noter avec l’IA ?** Séparer accompagnement et décision pédagogique humaine.\n'
                  '- **Est-ce un RAG vectoriel ?** Le runtime NVIDIA actuel sélectionne lexicalement des extraits embarqués ; pgvector présent ne signifie pas que les cours enseignants alimentent ce runtime.\n'
                  '- **Les citations prouvent-elles la vérité ?** Non : elles sont contrôlées par rapport aux extraits transmis, mais la justesse demande une évaluation humaine.\n'
                  '- **Les 26 tests valident-ils toute la plateforme ?** Non : résultat ciblé sur b638f8d ; une nouvelle recette complète reste nécessaire.\n'
                  '- **Une IA externe voit-elle mes données ?** Question, code et contexte envoyés au fournisseur ; aucune identité ajoutée, mais le texte libre peut contenir des données saisies par l’utilisateur.\n'
                  '- **Fonctionnement hors ligne ?** Pas de connexion aux services sans PC1 ; SMTP et NVIDIA demandent leur connectivité.\n')
    (OUT/'Notes-orateur.md').write_text('\n\n'.join(blocks),encoding='utf-8')


def validate(path):
    prs=Presentation(path)
    assert len(prs.slides)==14
    assert sum(s.seconds for s in SLIDES)==780
    native_texts=0
    for i,slide in enumerate(prs.slides):
        assert slide.notes_slide.notes_text_frame.text
        for shape in slide.shapes:
            assert shape.left>=0 and shape.top>=0
            assert shape.left+shape.width<=prs.slide_width+10
            assert shape.top+shape.height<=prs.slide_height+10
            if shape.has_text_frame:
                native_texts+=1
        assert SLIDES[i].sources
    report={"diapositives":14,"duree_cible_secondes":780,"format":"16:9", "zones_texte_natives":native_texts,
            "notes_et_sources_sur_chaque_diapositive":True,"elements_dans_les_limites":True,
            "rendu_powerpoint_ou_libreoffice_execute":False,
            "apercus":"Rendus du modèle partagé ; pas de captures de l’application ou de PowerPoint.",
            "reference_code":"7cbbc30"}
    (OUT/'validation.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(report,ensure_ascii=False,indent=2))


def main():
    if not REG.exists() or not BOLD.exists():
        raise SystemExit('Installer DejaVu Sans ou définir PRESENTATION_FONT_DIR vers son dossier TTF.')
    PREVIEW.mkdir(parents=True,exist_ok=True)
    build()
    path=render_pptx()
    render_pdf_png()
    write_notes()
    validate(path)
    print(f'Livrable : {path.relative_to(ROOT)}')


if __name__=='__main__':
    main()
