"""Contrôles structurels de la barre latérale réduite/agrandie.

Ces contrôles protègent le positionnement du bouton hamburger, le maintien
d'une navigation en icônes plutôt qu'un masquage complet, et les couleurs
sémantiques. Ils ne remplacent ni la compilation JavaFX ni la recette
clavier/NVDA sous Windows.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / 'src/main/java/fr/ihm2026'
CSS = ROOT / 'src/main/resources/fr/ihm2026/css'


class BarreLateraleReductibleTest(unittest.TestCase):
    def test_bouton_suit_le_cote_de_navigation(self):
        titre = (JAVA / 'ui/commun/BarreTitre.java').read_text()
        self.assertIn('espace, mouvementReduit, style, theme, aide, boutonLaterale()', titre)
        for attendu in ['router.lateraleADroite()', 'Déplacer la navigation à gauche',
                        'Déplacer la navigation à droite', 'getChildren().add(cible, laterale)',
                        'laterale.setAccessibleText(action)', 'icone-bouton-laterale']:
            self.assertIn(attendu, titre)

    def test_deplacement_ne_deplace_pas_assistant(self):
        routeur = (JAVA / 'core/Router.java').read_text()
        action = routeur.split('public void basculerLaterale()',1)[1].split('public boolean lateraleADroite()',1)[0]
        self.assertIn('lateraleADroite = !lateraleADroite', action)
        self.assertIn('if (lateraleADroite) root.setRight(barreLaterale)', action)
        self.assertIn('else root.setLeft(barreLaterale)', action)
        self.assertNotIn('contenu.setRight', action)
        self.assertNotIn('PanneauAssistant', action)
        laterale = (JAVA / 'ui/commun/BarreLaterale.java').read_text()
        self.assertIn('bouton.setTooltip(new Tooltip(nom))', laterale)
        self.assertIn('public void setReduite(boolean reduite)', laterale)

    def test_couleurs_semantiques_pour_chaque_fonction(self):
        laterale = (JAVA / 'ui/commun/BarreLaterale.java').read_text()
        app = (CSS / 'app.css').read_text()
        for classe in ['nav-parcours', 'nav-offres', 'nav-resultats',
                       'nav-bord', 'nav-enseigner', 'nav-comptes']:
            self.assertIn(classe, laterale)
            self.assertIn('.' + classe, app)
        for theme in ['theme-light.css', 'theme-dark.css']:
            palette = (CSS / theme).read_text()
            for jeton in ['-color-nav-parcours:', '-color-nav-cours:', '-color-nav-exercice:',
                          '-color-nav-resultats:', '-color-nav-bord:', '-color-nav-enseigner:',
                          '-color-nav-comptes:']:
                self.assertIn(jeton, palette)
        for attendu in ['tuile-icone-laterale', 'barre-laterale-reduite',
                        '-color-nav-entree', 'monogramme-parcours']:
            self.assertIn(attendu, app)


if __name__ == '__main__':
    unittest.main()
