"""La présentation verre ne retire aucune action de compte ou de sécurité."""
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[2]
class ConnexionGlassTest(unittest.TestCase):
    def test_formulaire_glass_et_actions_conservees(self):
        source = (ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('"connexion-nuit", "connexion-glass"', source)
        self.assertIn('new VBox(18, carte, pied)', source)
        self.assertNotIn('aideRepliable', source)
        self.assertNotIn('Activation et poste de confiance', source)
        for action in ('motDePasseOublie.setOnAction', 'oublierAppareil.setOnAction',
                       'activation.setOnAction', 'inscription.setOnAction'):
            self.assertIn(action, source)
        self.assertIn('confiance, ligne, bandeauEtat, actionsCompte', source)
    def test_verre_sans_flou_sur_texte(self):
        css = (ROOT/'src/main/resources/fr/ihm2026/css/app.css').read_text()
        self.assertIn('.connexion-nuit.connexion-glass .connexion-carte-nuit', css)
        for theme in ('light','dark'):
            palette = (ROOT/f'src/main/resources/fr/ihm2026/css/theme-{theme}.css').read_text()
            for token in ('reflet','surface','bord','champ'):
                self.assertIn('-color-glass-'+token+': rgba(', palette)

    def test_pas_de_bouton_wifi_ni_rang_vide_en_haut(self):
        source = (ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertNotIn('ligneTitre', source)
        self.assertNotIn('ouvrirReseau.setGraphic', source)
        self.assertIn('new VBox(10, formulaireAnime)', source)
        self.assertIn('piedPoste, version, statutReseau)', source)
        self.assertNotIn('ouvrirReseau', source)
        self.assertNotIn('connexion-parametres-reseau', source)
        self.assertNotIn('menuReseau', source)
