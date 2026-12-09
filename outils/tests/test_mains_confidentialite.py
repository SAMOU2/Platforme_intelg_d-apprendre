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
        self.assertIn('new KeyValue(main.translateYProperty(),42)', source)
        self.assertIn('new KeyValue(main.translateYProperty(),0,Interpolator.EASE_BOTH)', source)
        self.assertIn('Animations.arreter(couverture)', source)
        self.assertIn('m.setVisible(secret)', source)
        self.assertIn('if(secret||!Animations.actives())', source)

    def test_bouton_oeil_indique_le_secret_revele(self):
        source = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/ChampSecret.java').read_text()
        self.assertIn('barre.visibleProperty().bind(voir.selectedProperty())', source)
