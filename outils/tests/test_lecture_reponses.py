"""Contrats de lisibilité ; une recette Windows reste nécessaire."""
import pathlib
import unittest
ROOT=pathlib.Path(__file__).resolve().parents[2]/'src/main/java/fr/ihm2026'
class LectureReponsesTest(unittest.TestCase):
    def test_answers_first_and_expandable_for_both_roles(self):
        text=(ROOT/'ui/commun/SuiviPedagogique.java').read_text()
        self.assertIn('new SplitPane()',text)
        self.assertIn('Lecture des réponses en grand',text)
        self.assertIn('Lire cette réponse en grand',text)
        self.assertIn('sujetRepliable.setExpanded(true)',text)
        self.assertIn('entete,sujetRepliable,statut,reponse,',text)
        self.assertIn('finally{dialogue.getDialogPane().setContent(null);espaceCopies.getItems().add',text)
    def test_large_editor_edits_original_response_and_unbinds(self):
        text=(ROOT/'ui/commun/ReponseEtendue.java').read_text()
        self.assertIn('bindBidirectional(source.textProperty())',text)
        self.assertIn('finally{grand.textProperty().unbindBidirectional(source.textProperty())',text)
        self.assertIn('grand.setEditable(source.isEditable())',text)
        self.assertIn('dialogue.setResizable(true)',text)
        self.assertNotIn('soumettre',text)
        for file in ('ExerciceSauvegarde','TestServeurView','RevisionRapideView'):
            self.assertIn('ReponseEtendue.bouton(', (ROOT/f'ui/apprenant/{file}.java').read_text())
    def test_outer_scroll_does_not_push_copy_reader_below_fold(self):
        teacher=(ROOT/'ui/enseignant/ResultatsView.java').read_text().split('getStyleClass().add("vue");',2)[1]
        self.assertIn('demandes.setExpanded(false)',teacher)
        self.assertIn('VBox.setVgrow(suivi,Priority.ALWAYS)',teacher)
        student=(ROOT/'ui/apprenant/ResultatView.java').read_text()
        self.assertIn('setCenter(new fr.ihm2026.ui.commun.SuiviPedagogique(false))',student)

    def test_copies_have_readable_columns_and_one_question_at_a_time(self):
        text=(ROOT/'ui/commun/SuiviPedagogique.java').read_text()
        self.assertIn('qui.setMinWidth(130)',text)
        self.assertIn('TableView.UNCONSTRAINED_RESIZE_POLICY',text)
        self.assertIn('carte.setManaged(i==questionLue)',text)
        self.assertIn('questionAvant.setOnAction',text)
        self.assertIn('questionApres.setOnAction',text)
        self.assertIn('Réponse soumise — copie corrigée',text)
        self.assertNotIn('Réponse de l’étudiant (non évaluée)',text)
