"""Contrats du portail mobile ; les droits restent ceux des API de PC1."""
from pathlib import Path
import json
import unittest
ROOT=Path(__file__).resolve().parents[2]
MOBILE=ROOT/'src/main/resources/fr/ihm2026/mobile'
class PortailMobileTest(unittest.TestCase):
    def test_ressources_autonomes_sans_cdn(self):
        for nom in ('index.html','app.js','style.css','icon.svg','manifest.webmanifest'):
            self.assertTrue((MOBILE/nom).is_file())
        manifest=json.loads((MOBILE/'manifest.webmanifest').read_text())
        self.assertEqual('/mobile/',manifest['scope'])
        html=(MOBILE/'index.html').read_text()
        self.assertIn('name="viewport"',html)
        self.assertNotIn('https://',html)
    def test_pas_de_secret_persistant_ni_html_injecte(self):
        js=(MOBILE/'app.js').read_text()
        for interdit in ('sessionStorage','innerHTML','document.cookie','eval('):
            self.assertNotIn(interdit,js)
        self.assertIn('version, reponse: texte',js)
        self.assertIn('modifications.size',js)
        self.assertIn("credentials: 'omit'",js)
        self.assertIn("roleAttendu !== session.role",js)
    def test_pc1_sert_portail_sur_meme_https(self):
        serveur=(ROOT/'src/main/java/fr/ihm2026/api/service/ServeurAuthentificationHttps.java').read_text()
        self.assertIn('serveur.createContext("/mobile/", new PortailMobileHttps())',serveur)
        handler=(ROOT/'src/main/java/fr/ihm2026/api/service/PortailMobileHttps.java').read_text()
        self.assertIn('exchange instanceof HttpsExchange',handler)
        self.assertIn('FICHIERS.get(exchange.getRequestURI().getPath())',handler)
        self.assertIn("connect-src 'self'",handler)
    def test_qr_local_sans_jeton(self):
        qr=(ROOT/'src/main/java/fr/ihm2026/ui/commun/AccesMobile.java').read_text()
        self.assertIn('QRCodeWriter',qr)
        self.assertIn('IHM_MOBILE_URL',qr)
        self.assertIn('origine.resolve("/mobile/?role="+role.name())',qr)
        self.assertNotIn('Session.jeton',qr)
        login=(ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('telephone.setId("connexion-mobile")',login)
        debut=login.index('if (role == Session.Role.APPRENANT) {', login.index('VBox actionsCompte'))
        fin=login.index('actionsCompte.getChildren().add(telephone);',debut)
        self.assertIn('Button telephone = new Button(',login[debut:fin])
        self.assertNotIn('}',login[debut:fin])


    def test_navigation_mobile_accessible_et_reduction_mouvement(self):
        css=(MOBILE/'style.css').read_text()
        self.assertIn('env(safe-area-inset-bottom)',css)
        self.assertIn('prefers-reduced-motion:reduce',css)
        self.assertIn('aria-current=page',css)
        html=(MOBILE/'index.html').read_text()
        self.assertIn('id="avatar"',html)
        self.assertIn('class="connexion-presentation"',html)
        self.assertIn('tabindex="-1"',html)
    def test_dashboard_depend_des_donnees_serveur(self):
        js=(MOBILE/'app.js').read_text()
        self.assertIn('async function tableauDeBord()',js)
        self.assertIn('Promise.all(langues.map',js)
        self.assertIn("pedagogie('bilan-parcours',{langage})",js)
        self.assertIn("progression.setAttribute('aria-label'",js)
        self.assertIn("$('lecture').setAttribute('aria-busy'",js)

    def test_compte_mobile_sans_delegation_des_droits(self):
        html=(MOBILE/'index.html').read_text();js=(MOBILE/'app.js').read_text()
        for formulaire in ('activer','recuperer','reinitialiser'):
            self.assertIn('id="'+formulaire+'"',html)
        for route in ('activation','mot-de-passe/demande','mot-de-passe/confirmer'):
            self.assertIn('/api/auth/'+route,js)
        self.assertIn("new TextEncoder().encode(secret).length > 72",js)
        self.assertIn("const cleCouleur = 'ihm.mobile.couleur.v1'",js)
        self.assertIn('localStorage.setItem(cleCouleur,couleur)',js)
    def test_evaluation_reprise_timer_et_sauvegarde_protegee(self):
        js=(MOBILE/'app.js').read_text()
        self.assertIn("pedagogie('preparation-test'",js)
        self.assertIn("pedagogie('commencer'",js)
        self.assertIn("pedagogie('sauvegarder-tentative'",js)
        self.assertIn("pedagogie('soumettre'",js)
        self.assertIn('if(manquantes.length){afficherQuestion(manquantes[0]-1)',js)
        self.assertIn('secondesInitiales-Math.max(0,Math.floor((maintenant-depart)/1000))',js)
        self.assertIn('revision,reponses:{...reponses}',js)
        self.assertIn('clearInterval(horloge)',js)
    def test_desktop_et_mobile_partagent_la_revision(self):
        repo=(ROOT/'src/main/java/fr/ihm2026/api/persistence/PostgresPedagogieRepository.java').read_text()
        desktop=(ROOT/'src/main/java/fr/ihm2026/ui/apprenant/TestServeurView.java').read_text()
        self.assertIn('if(d.has("revision")',repo)
        self.assertIn('return contexteTemps(c,copie).put("ok", true)',repo)
        self.assertIn('revisionServeur=ok.path("revision")',desktop)
        self.assertIn('demande.put("revision",revisionServeur)',desktop)
