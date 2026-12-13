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
        for interdit in ('localStorage','sessionStorage','innerHTML','document.cookie','eval('):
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
