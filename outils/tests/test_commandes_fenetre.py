"""Symboles permanents et visibilité conditionnelle du thème."""
import pathlib
import unittest
ROOT=pathlib.Path(__file__).resolve().parents[2]
class CommandesFenetreTest(unittest.TestCase):
    def test_window_controls_are_identifiable_without_hover(self):
        java=(ROOT/'src/main/java/fr/ihm2026/ui/commun/BarreTitre.java').read_text()
        for symbol in ('"×"','"−"','"□"'):
            self.assertIn(symbol,java)
        self.assertIn('Restaurer la taille de la fenêtre',java)
        self.assertIn('Réduire dans la barre des tâches',java)
        self.assertIn('stage.maximizedProperty().addListener',java)
        css=(ROOT/'src/main/resources/fr/ihm2026/css/app.css').read_text()
        for color in ('rouge','jaune','vert'):
            self.assertIn('.feux .button.feu-'+color,css)
        self.assertIn('.barre-titre .feux .button.feu > .text { -fx-font-size: 17px; }',css)
    def test_theme_respects_both_style_and_screen(self):
        java=(ROOT/'src/main/java/fr/ihm2026/ui/commun/BarreTitre.java').read_text()
        self.assertIn('themeAutorise && !StyleVisuel.estRetro()',java)
        self.assertIn('themeAutorise = afficher;',java)
        self.assertIn('theme.setVisible(visible);theme.setManaged(visible);',java)
        action=java.split('style.setOnAction',1)[1].split('iconeTheme.setText',1)[0]
        self.assertIn('actualiserVisibiliteTheme()',action)
