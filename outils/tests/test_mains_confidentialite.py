"""Contrat de confidentialité des mascottes : aucun œil visible en clair."""
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[2]

class MainsConfidentialiteTest(unittest.TestCase):
    def test_fermeture_complete_et_mains_animees(self):
        source = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('o.setScaleY(secret?0:1);o.setVisible(!secret)', source)
        self.assertIn('main.getStyleClass().add("mascotte-main")', source)
        self.assertIn('new Circle(8)', source)
        self.assertIn('new KeyValue(main.translateYProperty(),depart[i])', source)
        self.assertIn('Duration.millis(560)', source)
        self.assertIn('Interpolator.SPLINE(.4,0,.2,1)', source)
        self.assertIn('main.setManaged(false)', source)
        self.assertIn('Animations.arreter(couverture)', source)
        self.assertIn('m.setVisible(secret)', source)
        self.assertIn('if(secret||!Animations.actives())', source)

    def test_bouton_oeil_indique_le_secret_revele(self):
        source = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/ChampSecret.java').read_text()
        self.assertIn('barre.visibleProperty().bind(voir.selectedProperty())', source)

    def test_contours_contrastes_sur_corps_clairs_et_noir(self):
        css = (ROOT / 'src/main/resources/fr/ihm2026/css/app.css').read_text()
        self.assertIn('.mascotte-main .mascotte-paume-contour', css)
        self.assertIn('.mascotte-main .mascotte-noire', css)
        self.assertIn('-fx-stroke: -color-mascotte-oeil;', css)

    def test_doigts_articules_et_poignets_suivent_la_pose(self):
        source = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('doigt<4', source)
        self.assertIn('"mascotte-pouce"', source)
        self.assertIn('flexion.angleProperty().bind(main.translateYProperty()', source)
        self.assertIn('pliPouce.angleProperty().bind(main.translateYProperty()', source)
        self.assertIn('poignet.angleProperty().bind(main.translateYProperty()', source)
        css = (ROOT / 'src/main/resources/fr/ihm2026/css/app.css').read_text()
        self.assertIn('.mascotte-main .mascotte-doigt', css)

    def test_mains_pleines_et_bouches_distinctes(self):
        css = (ROOT / 'src/main/resources/fr/ihm2026/css/app.css').read_text()
        for couleur in ('violette', 'noire', 'orange', 'jaune'):
            self.assertIn('-fx-fill: -color-main-' + couleur, css)
            for theme in ('light', 'dark'):
                palette = (ROOT / ('src/main/resources/fr/ihm2026/css/theme-' + theme + '.css')).read_text()
                self.assertIn('-color-main-' + couleur + ':', palette)
        source = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('"mascotte-bouche",couleur+"-bouche"', source)
        self.assertIn('"mascotte-fossette"', source)

    def test_bouches_animees_sans_boucle_supplementaire(self):
        source = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('bouche.getTransforms().add(expression)', source)
        self.assertIn('danse.getKeyFrames().addAll(creerAnimationBouches(2400,false)', source)
        self.assertIn('reaction.getKeyFrames().addAll(creerAnimationBouches(280,acceptee)', source)
        self.assertIn('expressions.forEach(e->{e.setX(1);e.setY(1);})', source)

    def test_articulation_reelle_plus_vive(self):
        source = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        for propriete in ('rectangle.heightProperty()', 'arc.radiusYProperty()', 'courbe.controlYProperty()'):
            self.assertIn(propriete, source)
        self.assertIn('new KeyValue(forme,ouverte,Interpolator.EASE_BOTH)', source)
        self.assertIn('Duration.millis(2400)', source)

    def test_mains_geometriques_pleines_sans_effet_squelette(self):
        source = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('new Rectangle(-4,0,8,24)', source)
        self.assertIn('new Rectangle(base-2.1,-5-longueur,4.2,longueur+6)', source)
        self.assertIn('phalange.setArcWidth(4.2)', source)
        self.assertIn('(doigt-1.5)*.10', source)
        css = (ROOT / 'src/main/resources/fr/ihm2026/css/app.css').read_text()
        mains = css.split('.mascotte-main .mascotte-bras-contour,', 1)[1].split('}', 1)[0]
        self.assertIn('-fx-stroke: transparent;', mains)
        self.assertIn('-fx-stroke-width: 0;', mains)
