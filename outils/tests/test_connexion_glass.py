"""La présentation verre ne retire aucune action de compte ou de sécurité."""
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[2]
class ConnexionGlassTest(unittest.TestCase):
    def test_formulaire_glass_et_actions_conservees(self):
        source = (ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('"connexion-nuit", "connexion-glass"', source)
        self.assertIn('new VBox(18, carte)', source)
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
        self.assertNotIn('ouvrirReseau', source)
        self.assertNotIn('connexion-parametres-reseau', source)
        self.assertNotIn('menuReseau', source)

    def test_positions_role_version_et_detection(self):
        source = (ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('new VBox(4, nomPlateforme, piedPoste)', source)
        self.assertIn('new VBox(4, securite, statutReseau)', source)
        self.assertIn('new VBox(10, entetePage, zoneCentrale)', source)
        self.assertIn('StackPane.setAlignment(version, Pos.BOTTOM_LEFT)', source)
        self.assertIn('StackPane.setMargin(version, new javafx.geometry.Insets(0, 0, 0, 24))', source)
        self.assertIn('getChildren().add(version)', source)
        self.assertNotIn('VBox.setMargin(version', source)
        self.assertIn('new Label("v" + fr.ihm2026.core.Config.VERSION)', source)
        self.assertNotIn('IdentitePoste.nom()', source)

    def test_image_fond_embarquee_et_sans_deformation(self):
        css = (ROOT/'src/main/resources/fr/ihm2026/css/app.css').read_text()
        fond = css.split('.connexion-nuit.connexion-glass {', 1)[1].split('}', 1)[0]
        self.assertIn('url("../images/connexion-code.jpg")', fond)
        self.assertIn('-fx-background-size: cover;', fond)
        self.assertIn('-fx-background-position: center center;', fond)
        self.assertIn('-fx-background-repeat: no-repeat;', fond)
        image = ROOT/'src/main/resources/fr/ihm2026/images/connexion-code.jpg'
        self.assertTrue(image.is_file())
        self.assertEqual(image.read_bytes()[:2], bytes.fromhex('ffd8'))

    def test_connexion_sans_scroll_avec_ajustement(self):
        source = (ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertNotIn('ScrollPane', source)
        self.assertIn('new ConteneurConnexionAjuste(contenu)', source)
        ajuste = (ROOT/'src/main/java/fr/ihm2026/ui/commun/ConteneurConnexionAjuste.java').read_text()
        self.assertIn('contenu.prefHeight(largeurNaturelle)', ajuste)
        self.assertIn('hauteur / hauteurNaturelle', ajuste)
        self.assertIn('ajustement.setY(facteur)', ajuste)

    def test_formulaire_aligne_a_droite(self):
        source = (ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('HBox.setHgrow(espaceAccueil, Priority.ALWAYS)', source)
        self.assertIn('new HBox(30,espaceAccueil,colonne)', source)
        self.assertIn('accueil.setAlignment(Pos.CENTER_RIGHT)', source)
        self.assertIn('colonne.setPrefWidth(556)', source)

    def test_personnages_centres_sur_symbole_du_fond(self):
        source = (ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('new DecorCodingConnexion(mascottes)', source)
        self.assertNotIn('new HBox(30,mascottes', source)
        decor = (ROOT/'src/main/java/fr/ihm2026/ui/commun/DecorCodingConnexion.java').read_text()
        self.assertIn('Math.max(getWidth() / fond.getWidth(), getHeight() / fond.getHeight())', decor)
        self.assertIn('(.30 - .5) * fond.getWidth() * couverture', decor)
        self.assertIn('(.49 - .5) * fond.getHeight() * couverture', decor)
        self.assertIn('setMouseTransparent(true)', decor)
        self.assertIn('1.4 * Math.min(1, getHeight() / 700)', decor)
