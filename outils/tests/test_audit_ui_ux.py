"""Contrôles structurels du premier lot d'audit ; ne remplacent pas JavaFX/NVDA."""
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]

def source(path):
    return (ROOT / 'src/main/java/fr/ihm2026' / path).read_text(encoding='utf-8')

class AuditUiUxTest(unittest.TestCase):
    def test_connected_dashboard_never_uses_demo_path(self):
        text = source('ui/apprenant/TableauBordView.java')
        self.assertLess(text.index('sessionCompteInstallee()) return vueConnectee'), text.index('CoursApi.niveaux(langage)'))
        connected = text[text.index('private VBox vueConnectee'):text.index('private VBox vueLangage')]
        self.assertNotIn('CoursApi', connected)
        self.assertIn('Aucune note publiée', connected)
        for setter in ('setLangage(langage)', 'setNiveauServeurId', 'setRangNiveauCourant', 'setEtapeAtelier'):
            self.assertIn(setter, connected)

    def test_unchanged_success_completes_refresh(self):
        text = source('ui/commun/ActualisationVue.java')
        self.assertLess(text.index('lectureReussie.run()'), text.index('if(!Objects.equals'))
        self.assertIn('suivi.surLectureReussie', source('ui/apprenant/OffresEnseignantsView.java'))

    def test_historical_acceptance_is_not_current_access(self):
        text = source('ui/apprenant/OffresEnseignantsView.java')
        self.assertNotIn('if (inscrit || "ACCEPTEE".equals(statut))', text)
        self.assertIn('Ancienne inscription acceptée', text)

    def test_identity_trust_is_reset(self):
        text = source('ui/commun/VueConnexionServeur.java')
        self.assertIn('memoriserAppareil.setSelected(!modeActivation && !modeInscription', text)

    def test_grade_confirmation_identifies_target(self):
        text = source('ui/commun/SuiviPedagogique.java')
        self.assertIn('"Apprenant : " + copie.path("apprenant")', text)
        self.assertIn('Commentaire publié', text)

class RepriseTestStructure(unittest.TestCase):
    def test_server_partial_save_retains_open_state(self):
        text = source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('"sauvegarder-tentative"', text)
        self.assertIn('if (!brouillon && !manquantes.isEmpty())', text)
        self.assertIn('UPDATE tentatives SET reponses_snapshot=?::jsonb,code_source=? WHERE id=?', text)
        self.assertIn('reprise.set("reponses"', text)
        self.assertIn('reprise.put("code"', text)

    def test_save_guard_and_explicit_failure(self):
        text = source('ui/apprenant/TestServeurView.java')
        self.assertIn('revision != version', text)
        self.assertIn('Échec de sauvegarde', text)
        self.assertIn('getProperties().put("autoriser-sortie"', text)
        self.assertIn('client.pedagogie(demande)', text)
        self.assertIn('if (!router.peutQuitterVue())', (ROOT / 'src/main/java/fr/ihm2026/App.java').read_text())

class BrouillonCorrectionStructure(unittest.TestCase):
    def test_partial_draft_is_not_publication(self):
        text = source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('d.path("note").isNull()', text)
        self.assertIn('if (publier && (note == null || commentaire.isBlank()', text)

    def test_selection_guard_and_save_keep_record(self):
        text = source('ui/commun/SuiviPedagogique.java')
        self.assertIn('if (correctionModifiee)', text)
        self.assertIn('table.getSelectionModel().select(a)', text)
        self.assertIn('delaiCorrection.setOnFinished', text)
        self.assertIn('client.pedagogie(d)', text)
        self.assertIn('Vos champs sont conservés sur cette copie', text)

class EditeurNiveauStructure(unittest.TestCase):
    def test_named_context_and_no_close_on_error(self):
        text = source('ui/commun/EditeurStructure.java')
        self.assertIn('dialogue.setHeaderText(cible())', text)
        self.assertIn('getButtonTypes().addAll(sauverType,apercuType,publierType', text)
        self.assertIn('Échec : vos saisies sont conservées', text)
        self.assertIn('dialogue.setOnCloseRequest', text)
        self.assertIn('private void propositions', text)
        self.assertIn('client.pedagogie(instantane)', text)

    def test_editor_read_is_authorized(self):
        text = source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('case "edition-niveau" -> { droitEdition', text)
        view = source('ui/enseignant/GestionNiveauxView.java')
        self.assertIn('publierContenus(getScene().getWindow(), niveaux.getSelectionModel().getSelectedItem())', view)

class BrouillonsContenusStructure(unittest.TestCase):
    def test_storage_and_deployment(self):
        migration = (ROOT / 'db/18-brouillons-contenus.sql').read_text()
        self.assertIn('PRIMARY KEY (auteur_id,niveau_id,type_editeur)', migration)
        self.assertIn('18-brouillons-contenus.sql', (ROOT / 'db/docker-compose.yml').read_text())
        self.assertIn('18-brouillons-contenus.sql', (ROOT / 'postes/appliquer-migrations-PC1.ps1').read_text())
        serveur = source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('version != d.path("version").asLong()', serveur)
        self.assertIn('case "enregistrer-brouillon-contenu" -> { droitEdition', serveur)

    def test_private_draft_restoration_is_explicit(self):
        text = source('ui/commun/EditeurStructure.java')
        self.assertIn('Reprendre le brouillon privé ?', text)
        self.assertIn('Enregistrer le brouillon privé', text)
        self.assertIn('version=ok.path("version").asLong()', text)

class ProtectionsAuditStructure(unittest.TestCase):
    def test_deletion_preserves_learning_records(self):
        text = source('api/persistence/PostgresCompteRepository.java')
        self.assertLess(text.index('Suppression refusée pour'), text.index('String[] suppressions'))
        self.assertIn('Aucun compte du lot n’a été supprimé', text)
        view = source('ui/admin/ComptesView.java')
        self.assertIn('Zone sensible — suppression des comptes cochés', view)
        self.assertIn('isNotEqualTo("SUPPRIMER")', view)

    def test_publication_uses_locked_revision(self):
        text = source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('SELECT revision_edition FROM niveaux WHERE id=? FOR UPDATE', text)
        self.assertIn('revision_edition=revision_edition+1', text)
        self.assertIn('.put("revisionEdition",revision)', source('ui/commun/EditeurStructure.java'))
        self.assertIn('19-version-publication-contenus.sql', (ROOT / 'db/docker-compose.yml').read_text())

    def test_accessibility_preferences(self):
        self.assertIn('mouvementReduit(mouvementReduit.isSelected())', source('ui/commun/BarreTitre.java'))
        self.assertIn('PREFERENCES.putBoolean("mouvement-reduit", reduit)', source('core/Animations.java'))
        self.assertNotIn('new ConseilsFlottantsConnexion()', source('ui/commun/VueConnexionServeur.java'))

class RecuperationCompteStructure(unittest.TestCase):
    def test_reset_keeps_fields_until_confirmed(self):
        text = source('ui/commun/VueConnexionServeur.java')
        reset = text[text.index('private void saisirCodeReinitialisation'):text.index('private void oublierAppareilConfiance')]
        self.assertIn('valider.addEventFilter', reset)
        self.assertIn('ChampSecret.envelopper(secret)', reset)
        self.assertIn('ChampSecret.envelopper(confirmation)', reset)
        self.assertIn('Vos champs sont conservés', reset)
        self.assertIn('dialogue.setOnCloseRequest', reset)
        self.assertNotIn('setResultConverter', reset)
        self.assertIn('attente[0] = 60', reset)
        self.assertIn('setOnHidden(e -> { delai.stop()', reset)

    def test_registration_wording_is_request(self):
        text = source('ui/commun/VueConnexionServeur.java')
        self.assertIn('"Demander un compte " + role.label()', text)
        self.assertIn('email.requestFocus()', text)

class ConservationComptesStructure(unittest.TestCase):
    def test_archive_is_separate_and_revokes_access(self):
        text=source('api/persistence/PostgresCompteRepository.java')
        self.assertIn('archive_le=now()',text)
        self.assertIn('Restaurez l’archive avant toute réactivation',text)
        self.assertIn('List.of("sessions","codes_connexion")',text)
        self.assertIn('u.archive_le IS NULL',text)
        self.assertIn('compte_archive_inactif',(ROOT/'db/20-archives-comptes.sql').read_text())

    def test_transfer_preserves_published_grades_and_versions(self):
        text=source('api/persistence/PostgresCompteRepository.java')
        self.assertIn('AND publie_le IS NULL',text)
        self.assertIn('revision_edition=revision_edition+1 WHERE cree_par=?',text)
        self.assertIn('Aucun transfert effectué',text)
        self.assertIn('TRANSFERT_PEDAGOGIQUE',text)
        self.assertIn('if(!apercu)',text)
        api=source('api/service/AuthentificationApiHttps.java')
        body=api[api.index('private void conserverComptes'):api.index('private void supprimerComptes')]
        self.assertIn('sessionAdministrateur(exchange)',body)

    def test_activation_guidance_distinguishes_codes(self):
        text=source('ui/commun/VueConnexionServeur.java')
        self.assertIn('code de connexion à 6 chiffres',text)
        self.assertIn('demandez un nouveau PIN à l’administrateur',text)

class ExercicesEtPreparationStructure(unittest.TestCase):
    def test_practice_is_per_exercise_and_conflict_checked(self):
        text=source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('case "sauver-exercice"',text)
        self.assertIn('r.apprenant_id=? WHERE e.niveau_id=?',text)
        self.assertIn('AND exercice_id=? AND version=? RETURNING version',text)
        self.assertIn('Copier ma réponse',source('ui/apprenant/ExerciceSauvegarde.java'))

    def test_preparation_is_read_only_and_start_explicit(self):
        text=source('api/persistence/PostgresPedagogieRepository.java')
        preparation=text.split('private static JsonNode preparationTest',1)[1].split('private static JsonNode marquerLecture',1)[0]
        self.assertNotIn('INSERT',preparation)
        vue=source('ui/apprenant/TestServeurView.java')
        self.assertIn('new Button("Commencer ma tentative")',vue)
        self.assertIn('commencer.setOnAction',vue)
        self.assertIn('private void demarrer(',vue)

class HistoriqueServeurStructure(unittest.TestCase):
    def test_pagination_and_filters_stay_authorized(self):
        text=source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('case "copies-page"',text)
        self.assertIn('ORDER BY t.id DESC LIMIT ? OFFSET ?',text)
        self.assertIn('AND t.apprenant_id=?',text)
        self.assertIn('Math.min(page,pages)',text)
        self.assertIn('new Button("Page suivante")',source('ui/commun/SuiviPedagogique.java'))

    def test_admin_journal_is_not_ai_diagnostics(self):
        text=source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('case "journal-comptes" -> {exiger(role==Session.Role.ADMINISTRATEUR)',text)
        self.assertIn('FROM journal_audit j LEFT JOIN utilisateurs',text)
        self.assertIn('new JournalComptesView()',source('ui/admin/ComptesView.java'))

class CycleOffresRepriseStructure(unittest.TestCase):
    def test_archive_keeps_records_and_guards_prerequisites(self):
        text=source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('suivants_publies',text)
        self.assertIn('copies_ouvertes',text)
        self.assertIn('n.archive_le IS NULL',text)
        self.assertIn('archiver-niveau',source('ui/enseignant/GestionNiveauxView.java'))

    def test_private_offer_and_resume_are_explicit(self):
        text=source('api/persistence/PostgresPedagogieRepository.java')
        self.assertIn('WHERE brouillons_offres.version=? RETURNING version',text)
        self.assertIn('!niveaux.isEmpty() && valides==niveaux.size()',text)
        self.assertIn('Reprendre le brouillon privé',source('ui/enseignant/OffreEnseignantView.java'))
        self.assertIn('Reprendre ma dernière consultation',source('ui/apprenant/TableauBordView.java'))

class AdmissionsFinitionsStructure(unittest.TestCase):
    def test_refusal_preserves_input_until_server_confirmation(self):
        text=source('ui/enseignant/DemandesInscriptionView.java')
        self.assertIn('filtre.setValue("En attente")',text)
        self.assertIn('if(occupe)return;',text)
        self.assertIn('motifs.put(identifiant,b)',text)
        self.assertIn('confirmer.addEventFilter',text)
        self.assertIn('e.consume();if(envoi[0])return;',text)
        self.assertIn('Refus non confirmé. Motif conservé.',text)
        self.assertIn('lire(d,"motif")',text)

    def test_offer_confirmation_names_scope_and_preserves_existing_access(self):
        text=source('ui/enseignant/OffreEnseignantView.java')
        self.assertIn('Publier cette offre et ses règles ?',text)
        self.assertIn('Les accès existants ne sont pas retirés',text)
        self.assertIn('inscriptions fermées ; accès existants conservés.',text)

class CreationComptePersistanteStructure(unittest.TestCase):
    def test_creation_keeps_dialog_until_confirmed_and_clears_password_on_exit(self):
        text=source('ui/admin/ComptesView.java')
        creation=text.split('private void creerCompte()',1)[1].split('private void creerInvitation()',1)[0]
        self.assertIn('confirmer.addEventFilter',creation)
        self.assertIn('e.consume();if(envoi[0])return;',creation)
        self.assertIn('TaskRunner.run(()->AdminApi.creerCompte',creation)
        self.assertIn('Character.codePointCount',creation)
        self.assertIn('Création non confirmée ; saisies conservées',creation)
        self.assertIn('finally{motDePasse.clear();}',creation)
        self.assertNotIn('setResultConverter',creation)
        self.assertIn('Aucun e-mail envoyé',creation)

class BanqueExercicesStructure(unittest.TestCase):
    def test_catalogue_filters_and_route_are_wired(self):
        text=source('ui/apprenant/BanqueExercicesView.java')
        for value in ('C++','Java','Python','Théorique','Exercice pratique','QCM (évaluation)','theme','recherche','Page suivante','catalogue-exercices'):
            self.assertIn(value,text)
        self.assertIn('Router.BANQUE_EXERCICES',source('App.java'))
        self.assertIn('entree("Exercices", Router.BANQUE_EXERCICES',source('ui/commun/BarreLaterale.java'))

    def test_categories_are_explicit_and_locked_text_is_not_searchable(self):
        text=source('api/persistence/PostgresPedagogieRepository.java')
        bank=text.split('private static JsonNode catalogueExercices',1)[1].split('private static JsonNode contenus',1)[0]
        self.assertIn('a.apprenant_id=?',bank)
        self.assertIn("CASE WHEN accessible THEN apercu ELSE '' END",bank)
        self.assertNotIn('propositions',bank)
        self.assertIn('categorie',source('ui/commun/EditeurStructure.java'))
        self.assertIn('theme',source('ui/commun/EditeurStructure.java'))

class DialoguesSansOmbreStructure(unittest.TestCase):
    def test_shared_dialog_content_is_flat(self):
        css=(ROOT/'src/main/resources/fr/ihm2026/css/app.css').read_text(encoding='utf-8')
        content=css.split('.dialogue > .content {',1)[1].split('}',1)[0]
        self.assertIn('-fx-effect: none;',content)
        self.assertNotIn('dropshadow',content)
        window=css.split('.fenetre {',1)[1].split('}',1)[0]
        self.assertIn('dropshadow',window)
        self.assertIn('pane.getStyleClass().add("dialogue")',source('ui/commun/Dialogue.java'))

if __name__ == '__main__':
    unittest.main()
