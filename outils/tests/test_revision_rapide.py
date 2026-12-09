"""Contrôle éditorial du catalogue livré, pas une recette graphique."""
import collections
import json
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
DATA = ROOT / 'src/main/resources/fr/ihm2026/revision/exercices.json'

class RevisionRapideTest(unittest.TestCase):
    def setUp(self):
        self.items = json.loads(DATA.read_text(encoding='utf-8'))

    def test_six_of_each_type_for_each_language(self):
        self.assertEqual(54, len(self.items))
        self.assertEqual(54, len({x['id'] for x in self.items}))
        counts = collections.Counter((x['langage'], x['type']) for x in self.items)
        self.assertEqual({(l,t):6 for l in ('python','java','cpp') for t in ('QCM','PRATIQUE','THEORIQUE')}, dict(counts))

    def test_qcm_one_question_four_unique_options_and_one_correct_index(self):
        for item in self.items:
            with self.subTest(id=item['id']):
                for key in ('theme','titre','enonce','corrige'):
                    self.assertTrue(item[key].strip())
                self.assertIn(item['dureeMinutes'], (3,5))
                if item['type'] == 'QCM':
                    self.assertEqual(4,len(item['propositions']))
                    self.assertEqual(4,len(set(item['propositions'])))
                    self.assertTrue(all(p.strip() for p in item['propositions']))
                    self.assertIs(type(item['correcte']), int)
                    self.assertIn(item['correcte'],range(4))

    def test_revision_is_separate_from_marked_assessments(self):
        ui=(ROOT/'src/main/java/fr/ihm2026/ui/apprenant/RevisionRapideView.java').read_text()
        self.assertNotIn('pedagogie(',ui)
        self.assertNotIn('terminerEvaluation',ui)
        self.assertIn('groupe.getSelectedToggle()==null',ui)
        self.assertIn('Aucune exécution ni notation automatique',ui)
        self.assertIn('Révision rapide — 54 exercices',(ROOT/'src/main/java/fr/ihm2026/ui/apprenant/BanqueExercicesView.java').read_text())

    def test_python_practice_reference_solutions(self):
        scope = {}
        for item in self.items:
            if item['langage']=='python' and item['type']=='PRATIQUE':
                exec(compile(item['corrige'],item['id'],'exec'),scope)
        self.assertTrue(scope['est_pair'](0))
        self.assertFalse(scope['est_pair'](-3))
        self.assertEqual(0,scope['somme'](0))
        self.assertEqual(10,scope['somme'](4))
        self.assertEqual([3,1],scope['positifs']([-2,0,3,1]))
        self.assertEqual(2,scope['compter_voyelles']('Java'))
        self.assertEqual({'a':2,'b':1},scope['frequences'](['a','b','a']))
        self.assertEqual(-2,scope['maximum']([-8,-2,-5]))
