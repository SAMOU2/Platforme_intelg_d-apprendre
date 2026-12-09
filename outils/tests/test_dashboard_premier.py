"""Ordre d'accueil et réutilisation des classes globales, sans recette visuelle."""
import pathlib
import unittest
ROOT=pathlib.Path(__file__).resolve().parents[2]/'src/main/java/fr/ihm2026'
class DashboardPremierTest(unittest.TestCase):
    def test_dashboard_first_for_learners(self):
        s=(ROOT/'ui/commun/BarreLaterale.java').read_text()
        learner=s.split('case APPRENANT ->',1)[1].split('case ENSEIGNANT ->',1)[0]
        self.assertLess(learner.index('Router.TABLEAU_BORD'),learner.index('Router.PARCOURS'))
        self.assertEqual(1,learner.count('Router.TABLEAU_BORD'))
        self.assertIn('default -> go(TABLEAU_BORD);',(ROOT/'core/Router.java').read_text())
        self.assertIn('default -> Router.TABLEAU_BORD;',(ROOT/'ui/commun/VueConnexionServeur.java').read_text())
    def test_exercise_actions_reuse_global_styles(self):
        bank=(ROOT/'ui/apprenant/BanqueExercicesView.java').read_text()
        for name in ('appliquer','ouvrir'):
            self.assertIn(name+'.getStyleClass().add("btn-primary")',bank)
        for name in ('precedent','suivant','reset'):
            self.assertIn(name+'.getStyleClass().add("btn-secondaire")',bank)
        revision=(ROOT/'ui/apprenant/RevisionRapideView.java').read_text()
        self.assertIn('verifier.getStyleClass().add("btn-primary")',revision)
        self.assertIn('reset.getStyleClass().add("btn-secondaire")',revision)
