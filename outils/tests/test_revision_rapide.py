"""Contrôle éditorial du catalogue livré, pas une recette graphique."""
import collections
import json
import pathlib
import unittest
import shutil
import subprocess
import tempfile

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

    def test_qcm_one_question_four_unique_options_and_multiple_correct_indices(self):
        for item in self.items:
            with self.subTest(id=item['id']):
                for key in ('theme','titre','enonce','corrige'):
                    self.assertTrue(item[key].strip())
                self.assertIn(item['dureeMinutes'], (3,5))
                if item['type'] == 'QCM':
                    self.assertEqual(4,len(item['propositions']))
                    self.assertEqual(4,len(set(item['propositions'])))
                    self.assertTrue(all(p.strip() for p in item['propositions']))
                    self.assertGreaterEqual(len(item['correctes']),2)
                    self.assertEqual(len(item['correctes']),len(set(item['correctes'])))
                    for correct in item['correctes']:
                        self.assertIs(type(correct),int)
                        self.assertIn(correct,range(4))

    def test_revision_is_separate_from_marked_assessments(self):
        ui=(ROOT/'src/main/java/fr/ihm2026/ui/apprenant/RevisionRapideView.java').read_text()
        self.assertNotIn('pedagogie(',ui)
        self.assertNotIn('terminerEvaluation',ui)
        self.assertIn('choix.isEmpty()',ui)
        self.assertIn('choix.equals(attendues)',ui)
        self.assertIn('Animations.confirmerReponse(option)',ui)
        self.assertIn('new CheckBox',ui)
        self.assertNotIn('RadioButton',ui)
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

    @unittest.skipUnless(shutil.which('g++'), 'Compilateur C++ indisponible')
    def test_cpp_practice_reference_solutions(self):
        snippets = '\n'.join(x['corrige'] for x in self.items if x['langage']=='cpp' and x['type']=='PRATIQUE')
        code = '#include <cassert>\n' + snippets + r"""
int main() {
    assert(est_pair(4)); assert(!est_pair(7));
    assert(somme(4)==10); assert(somme(0)==0);
    assert(compter_positifs({-2,0,3,1})==2);
    assert(compter("banana",'a')==3);
    int a=2,b=5; echanger(a,b); assert(a==5 && b==2);
    assert(maximum({-8,-2,-5})==-2);
}
"""
        with tempfile.TemporaryDirectory() as tmp:
            source = pathlib.Path(tmp)/'revision.cpp'
            binary = pathlib.Path(tmp)/'revision'
            source.write_text(code, encoding='utf-8')
            result = subprocess.run(['g++','-std=c++20','-Wall','-Wextra','-pedantic',str(source),'-o',str(binary)],capture_output=True,text=True,timeout=30)
            self.assertEqual(0,result.returncode,result.stderr)
            subprocess.run([str(binary)],check=True,timeout=5)

    def test_login_mascots_are_optional_and_do_not_read_credentials(self):
        source=(ROOT/'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('Animations.actives()',source)
        self.assertIn('Animations.arreter(rythme)',source)
        self.assertNotIn('Mettre l’animation en pause',source)
        self.assertIn('fenetre.isShowing()',source)
        self.assertIn('setMouseTransparent(true)',source)
        self.assertNotIn('getText()',source)
        login=(ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('widthProperty().greaterThanOrEqualTo(1000)',login)
        self.assertIn('mascottes.secretReveleProperty().bind',login)

    def test_geometric_login_keeps_account_and_recovery_controls(self):
        login=(ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        for control in ('Créer un compte','Activer mon compte avec le PIN reçu','motDePasseOublie.setOnAction','renvoyerConnexion.setOnAction','connexion-parametres-reseau','codeInvitation','confirmationMotDePasse'):
            self.assertIn(control,login)
        decor=(ROOT/'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        for silhouette in ('mascotte-violette','mascotte-noire','mascotte-orange','mascotte-jaune'):
            self.assertIn(silhouette,decor)
        self.assertIn('removeEventHandler',decor)
        self.assertIn('secret||!Animations.actives()',decor)
        self.assertNotIn('consume()',decor)

    def test_mascot_bodies_move_and_reset_on_detach(self):
        source=(ROOT/'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('private void danser()',source)
        self.assertIn('Animations.arreter(danse);reinitialiserCorps();',source)
        self.assertIn('Animations.suivre(danse)',source)
        self.assertIn('if(!peutBouger())return;',source)
        self.assertIn('new javafx.scene.transform.Rotate(0,x,260)',source)
        self.assertIn('personnageJaune.getChildren().add(1,piedJaune)',source)
        self.assertNotIn('danse.setCycleCount(Animation.INDEFINITE)',source)

    def test_mascot_eyes_follow_password_reveal_not_masked_field_focus(self):
        login=(ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('mascottes.secretReveleProperty().bind(ChampSecret.reveleProperty(motDePasse)',login)
        self.assertIn('.or(ChampSecret.reveleProperty(confirmationMotDePasse))',login)
        decor=(ROOT/'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('secretRevele.addListener((o,a,b)->protegerSaisie(b))',decor)
        self.assertNotIn('motDePasse.isFocused()||confirmationMotDePasse.isFocused()',login)
        field=(ROOT/'src/main/java/fr/ihm2026/ui/commun/ChampSecret.java').read_text()
        self.assertIn('etatRevele(secret).bind(voir.selectedProperty())',field)
        self.assertIn('getReadOnlyProperty()',field)
        for cleanup in ('if (b) voir.setSelected(false)','if (!b) voir.setSelected(false)','if (b == null) voir.setSelected(false)'):
            self.assertIn(cleanup,field)

    def test_authentication_reactions_use_server_result_not_error_text(self):
        login=(ROOT/'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('refus.codeHttp()==401',login)
        self.assertIn('mascottes.reagirAuthentification(false)',login)
        self.assertIn('mascottes.reagirAuthentification(true)',login)
        decor=(ROOT/'src/main/java/fr/ihm2026/ui/commun/MascottesConnexion.java').read_text()
        self.assertIn('acceptee?corps.translateYProperty():corps.translateXProperty()',decor)
        self.assertIn('Animations.arreter(reaction)',decor)
        self.assertIn('Animations.suivre(reaction)',decor)
