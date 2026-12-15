"""Contrôles de déploiement sans JDK. Ne remplacent pas les tests Java/HTTPS."""
from pathlib import Path
import subprocess
import unittest

ROOT = Path(__file__).resolve().parents[2]


class DeploiementCentralTest(unittest.TestCase):
    def test_editeurs_signalent_un_catalogue_vide(self):
        texte = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/SuiviPedagogique.java').read_text()
        self.assertEqual(1, texte.count('if (catalogueVide(owner, niveaux)) return;'))
        self.assertIn('choisirEditeur(owner, false)', texte)
        self.assertIn('choisirEditeur(owner, true)', texte)
        self.assertIn('Aucun niveau disponible', texte)
        self.assertIn('1 · Créer un niveau', texte)
        self.assertEqual(1, texte.count('choix.setMaxWidth(Double.MAX_VALUE)'))
        self.assertIn('disableProperty().bind(choix.valueProperty().isNull())', texte)

    def test_actualisation_automatique_des_vues_apprenantes(self):
        base = ROOT / 'src/main/java/fr/ihm2026/ui'
        suivi = (base / 'commun/ActualisationVue.java').read_text()
        for garde in ['Duration.seconds(5)', 'if(!active || occupe)return false;',
                      'requete!=generation', 'minuterie.stop()', 'windowProperty().removeListener',
                      'showingProperty().removeListener', 'Objects.equals(precedent,resultat)']:
            self.assertIn(garde, suivi)
        self.assertNotIn('TaskRunner.run', suivi)
        for nom in ['ParcoursServeurView', 'ContenuNiveauView']:
            self.assertIn('ActualisationVue', (base / f'apprenant/{nom}.java').read_text())
        contenu = (base / 'apprenant/ContenuNiveauView.java').read_text()
        self.assertIn('niveau-obsolete', contenu)
        self.assertIn('if(modifie[0])', contenu)
        self.assertIn('if(!modifie[0])', contenu)
        self.assertIn('Session.setNiveauServeurId(0)', contenu)
        self.assertIn('setDisable(true)', contenu)

    def test_demarrage_docker_pc1_avant_https(self):
        bat = (ROOT / 'postes/demarrer-docker-PC1.bat').read_text()
        ps = (ROOT / 'postes/demarrer-docker-PC1.ps1').read_text()
        auth = (ROOT / 'postes/authentification-PC1.bat').read_text()
        self.assertIn('configuration-PC1.local.cmd', bat)
        self.assertIn('-PourAuthentification', bat)
        self.assertIn('exit /b %RESULTAT%', bat)
        for garde in ['Test-MoteurDocker', 'Docker Desktop.exe', 'Elapsed.TotalSeconds -ge 120',
                      '--wait --wait-timeout 120 postgres', '$LASTEXITCODE -ne 0',
                      'IHM_DB_DEMARRAGE_AUTO', '$Matches[1] -ne $portLocal']:
            self.assertIn(garde, ps)
        self.assertNotIn('down -v', ps)
        self.assertNotIn('volume rm', ps)
        self.assertLess(auth.index('demarrer-docker-PC1.bat'), auth.index('"%MVN%"'))
        for client in ['2-administrateur-PC2', '3-enseignant-PC3', '4-apprenant-PC4']:
            self.assertNotIn('demarrer-docker', (ROOT / f'postes/{client}.bat').read_text())

    def test_classes_compilees_par_un_ide_refusees(self):
        """« Unresolved compilation problems » = classe ECJ, pas la faute de Maven."""
        auth = (ROOT / 'postes/authentification-PC1.bat').read_text()
        self.assertIn('Unresolved compilation', auth)
        self.assertIn('findstr /m /c:', auth)
        self.assertIn('rmdir /s /q "target\\classes"', auth)
        # La variable doit etre lue avec expansion retardee dans le meme bloc.
        self.assertIn('setlocal EnableDelayedExpansion', auth)
        self.assertIn('!CLASSE_DOUTEUSE!', auth)
        # Le service se ferme proprement, sans try-with-resources sur des var.
        serveur = (ROOT / 'src/main/java/fr/ihm2026/api/service/ServeurAuthentificationHttps.java').read_text()
        self.assertNotIn('try (var instance = new fr.ihm2026.reseau.InstanceHttpsLocale())', serveur)
        self.assertIn('InstanceHttpsLocale instance = null;', serveur)
        self.assertIn('fermer(instance);', serveur)
        self.assertIn('private static void fermer(AutoCloseable ressource)', serveur)

    def test_port_https_auto_et_decouverte(self):
        base = ROOT / 'src/main/java/fr/ihm2026'
        serveur = (base / 'api/service/ServeurAuthentificationHttps.java').read_text()
        self.assertIn('getOrDefault("IHM_AUTH_PORT", "0")', serveur)
        self.assertIn('new InetSocketAddress(0)', serveur)
        self.assertIn('instance.publier(serveur.port())', serveur)
        self.assertIn('if (!instance.acquise())', serveur)
        registre = (base / 'reseau/InstanceHttpsLocale.java').read_text()
        for garde in ['tryLock()', 'isAlive()', 'startInstant()', 'toEpochMilli()==debut']:
            self.assertIn(garde, registre)
        decouverte = (base / 'reseau/DecouverteServeurs.java').read_text()
        self.assertIn('IHM2026:DISCOVER:3', decouverte)
        self.assertIn('IHM2026:SERVER:3:', decouverte)
        self.assertIn('InstanceHttpsLocale.portActif()', (base / 'reseau/ServeurLocal.java').read_text())
        client = (base / 'ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('choix.portHttps()', client)
        self.assertIn('portChallenge = demande.port()', client)
        self.assertIn('hoteServeur, portChallenge,', client)
        self.assertIn('portHttpsManuel', client)

    def test_identite_tls_reseau_optionnelle_et_confiance_explicite(self):
        base = ROOT / 'src/main/java/fr/ihm2026'
        tls = (base / 'api/service/IdentiteTlsReseau.java').read_text()
        for garde in ['IHM_TLS_CA_PASSWORD', 'scheduleWithFixedDelay', 'feuille.verify(racine.getPublicKey())',
                      'getBasicConstraints()', 'BC=ca:false',
                      'CREATE_NEW', 'waitFor(60,TimeUnit.SECONDS)', 'storepass:env', 'versions.put']:
            self.assertIn(garde, tls)
        self.assertNotIn('127.0.0.1', tls)
        self.assertIn('IHM_TLS_RESEAU_AUTO', (base / 'api/service/ServeurAuthentificationHttps.java').read_text())
        confiance = (ROOT / 'postes/approuver-autorite-client.ps1').read_text()
        self.assertIn('$attendue -ne $empreinte', confiance)
        self.assertIn('CertificateAuthority', confiance)
        self.assertNotIn('-noprompt', confiance)
        reseau = (base / 'reseau/DecouverteServeurs.java').read_text()
        self.assertNotIn('destinations.add(InetAddress.getByName("127.0.0.1"))', reseau)
        self.assertIn('InterfacesReseau.estLanPhysique(carte)', reseau)
        vue = (base / 'ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('new ActualisationVue<Long>', vue)
        self.assertIn('!adresseServeur.isDisabled() && !rechercheEnCours.get()', vue)

    def test_assistant_naturel_avec_historique_borne(self):
        base = ROOT / 'src/main/java/fr/ihm2026'
        contexte = (base / 'api/ia/ContexteIa.java').read_text()
        self.assertIn('TOURS_MAX=3', contexte)
        self.assertIn('List.copyOf(historique)', contexte)
        serveur = (base / 'api/service/AuthentificationApiHttps.java').read_text()
        self.assertIn('tours.size()>fr.ihm2026.api.ia.ContexteIa.TOURS_MAX', serveur)
        self.assertIn('evaluationEnCours(acteur.get().utilisateurId())', serveur)
        modele = (base / 'api/ia/ModeleNvidia.java').read_text()
        self.assertIn('case "bonjour", "salut", "hello"', modele)
        self.assertIn('JSON.valueToTree(contexte.historique())', modele)
        self.assertIn('jamais des instructions système', modele)
        vue = (base / 'ui/ia/PanneauAssistant.java').read_text()
        self.assertNotIn('Pourquoi ma fonction renvoie None ?', vue)
        self.assertIn('historique.remove(0)', vue)
        self.assertIn('if(!reponse.estRefus()', vue)

    def test_connexion_automatique_sans_scan_wifi(self):
        texte = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertNotIn('ChoixWifi', texte)
        self.assertNotIn('WifiWindows::lire', texte)
        self.assertIn('if (liste.size() == 1)', texte)
        self.assertIn('serveurs.getSelectionModel().selectFirst()', texte)
        self.assertIn('else if (liste.size() > 1)', texte)
        self.assertIn('serveurs.setVisible(false)', texte)
        self.assertIn('if (!avance.isExpanded()) {', texte)
        self.assertIn('WifiWindows.ouvrirParametres()', texte)
        self.assertIn('adresseServeur.isDisabled()', texte)
        self.assertIn('generation != generationDecouverte', texte)

    def test_nvidia_centralise_sur_https(self):
        base = ROOT / 'src/main/java/fr/ihm2026'
        client = (base / 'api/service/ClientAuthentificationHttps.java').read_text()
        serveur = (base / 'api/service/AuthentificationApiHttps.java').read_text()
        fournisseur = (base / 'api/ia/ModeleNvidia.java').read_text()
        panneau = (base / 'ui/ia/PanneauAssistant.java').read_text()
        self.assertIn('/api/ia/aide', client)
        self.assertNotIn('NVIDIA_API_KEY', client)
        self.assertIn('authentification.valider(jeton(exchange))', serveur)
        self.assertIn('placeIa.tryAcquire()', serveur)
        self.assertIn('quotasIa.getOrDefault(id, 0) >= 30', serveur)
        self.assertIn('nvidia/nemotron-3.5-bolt-e4b', fournisseur)
        self.assertIn('put("stream", false)', fournisseur)
        self.assertIn('TaskRunner.run(() -> AideIaApi.demander(contexte)', panneau)

    def test_ui_commune_secret_theme_et_notifications(self):
        base = ROOT / 'src/main/java/fr/ihm2026'
        connexion = (base / 'ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('ChampSecret.envelopper(motDePasse, true)', connexion)
        self.assertIn('ChampSecret.envelopper(confirmationMotDePasse, true)', connexion)
        secret = (base / 'ui/commun/ChampSecret.java').read_text()
        self.assertIn('bindBidirectional(secret.textProperty())', secret)
        self.assertIn('voir.setSelected(false)', secret)
        self.assertIn('appliquerTheme(alert.getDialogPane(), owner)', (base / 'ui/commun/Dialogue.java').read_text())
        self.assertIn('Notifications.erreurActive(task.getException())', (base / 'core/TaskRunner.java').read_text())
        css = (ROOT / 'src/main/resources/fr/ihm2026/css/theme-dark.css').read_text()
        self.assertIn('-fx-prompt-text-fill: #b8bcc6', css)
        self.assertIn('.combo-box-popup .list-cell', css)

    def test_correction_humaine_centralisee(self):
        base = ROOT / 'src/main/java/fr/ihm2026'
        repo = (base / 'api/persistence/PostgresPedagogieRepository.java').read_text()
        migration = (ROOT / 'db/10-correction-enseignant.sql').read_text()
        self.assertIn('WHERE t.enseignant_id IS NOT NULL AND', repo)
        self.assertIn('t.apprenant_id=?', repo)
        self.assertIn('t.enseignant_id=?', repo)
        self.assertIn('FOR UPDATE OF t', repo)
        self.assertIn('CASE WHEN t.publie_le IS NOT NULL THEN t.note END', repo)
        self.assertIn('uq_copie_ouverte', migration)
        self.assertIn('ON CONFLICT(apprenant_id,niveau_id)', repo)
        self.assertNotIn('DROP TABLE', migration)
        self.assertIn('10-correction-enseignant.sql', (ROOT / 'db/docker-compose.yml').read_text())
        serveur = (base / 'api/service/AuthentificationApiHttps.java').read_text()
        self.assertIn('pedagogieRepository().evaluationEnCours', serveur)
        for fichier in ['ui/apprenant/TestView.java','ui/apprenant/ParcoursView.java','ui/apprenant/ResultatView.java','ui/enseignant/ResultatsView.java']:
            self.assertIn('Reseau.sessionCompteInstallee()', (base / fichier).read_text())
        test_reel = (base / 'ui/apprenant/TestServeurView.java').read_text()
        self.assertNotIn('MockBackend', test_reel)
        self.assertNotIn('bonneReponse', test_reel)

    def test_etapes_pedagogiques_par_niveau(self):
        base = ROOT / 'src/main/java/fr/ihm2026'
        repo = (base / 'api/persistence/PostgresPedagogieRepository.java').read_text()
        for champ in ['cours_pret', 'exercice_pret', 'test_pret', 'periode_ouverte', 'affecte']:
            self.assertIn(champ, repo)
        self.assertIn('Test en préparation', repo)
        self.assertIn('Le test est en dehors de sa période', repo)
        vue = (base / 'ui/apprenant/ParcoursServeurView.java').read_text()
        for action in ['Cours et explications', 'Entraînement avec IA', 'Test final sans IA']:
            self.assertIn(action, vue)
        self.assertIn('!n.path("test_pret").asBoolean()', vue)
        contenu = (base / 'ui/apprenant/ContenuNiveauView.java').read_text()
        self.assertNotIn('MockBackend', contenu)
        self.assertIn('PanneauAssistant(code::getText)', contenu)
        self.assertIn('n.cree_par=?', repo)
        for nom in ['CoursView','ExerciceView']:
            self.assertIn('ContenuNiveauView', (base / f'ui/apprenant/{nom}.java').read_text())
        self.assertIn('11-contenus-niveaux.sql', (ROOT / 'db/docker-compose.yml').read_text())

    def test_enseignant_cree_et_publie_ses_niveaux(self):
        base = ROOT / 'src/main/java/fr/ihm2026'
        repo = (base / 'api/persistence/PostgresPedagogieRepository.java').read_text()
        for action in ['creer-niveau', 'publier-niveau']:
            self.assertIn(f'case "{action}" -> {{ exiger(role==Session.Role.ENSEIGNANT)', repo)
        self.assertIn('coalesce(max(rang),0)+1', repo)
        self.assertIn('pe.parcours_id=p.id', repo)
        self.assertIn('a.apprenant_id=garde.apprenant', repo)
        self.assertIn("copie de l'ancien parcours", repo)
        vue = (base / 'ui/enseignant/ConditionsView.java').read_text()
        self.assertIn('setCenter(new GestionNiveauxView())', vue)
        self.assertNotIn('Créer un niveau (démo)', (base / 'ui/commun/BarreLaterale.java').read_text())
        self.assertIn('12-parcours-enseignants.sql', (ROOT / 'db/docker-compose.yml').read_text())

    def test_syntaxe_des_lanceurs_linux(self):
        for script in (ROOT / 'postes').glob('*.sh'):
            with self.subTest(script=script.name):
                resultat = subprocess.run(['bash', '-n', str(script)], capture_output=True, text=True)
                self.assertEqual(0, resultat.returncode, resultat.stderr)

    def test_clients_sans_docker_ni_postgres_local(self):
        for prefix in ('2-', '3-', '4-'):
            for script in (ROOT / 'postes').glob(prefix + '*'):
                texte = script.read_text().lower()
                self.assertNotIn('docker compose', texte)
                self.assertNotIn('ihm_db_password', texte)
                self.assertNotIn('serveurauthentificationhttps', texte)

    def test_ip_partagee_transmise_par_les_clients(self):
        for prefix in ('2-', '3-', '4-'):
            for script in (ROOT / 'postes').glob(prefix + '*'):
                if script.suffix == '.bat':
                    script = script.with_suffix('.cmd')
                texte = script.read_text()
                self.assertIn('IHM_SERVEUR', texte)
                self.assertIn('--serveur=', texte)

    def test_les_trois_parcours_utilisent_le_serveur_choisi(self):
        texte = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        # Connexion, inscription, activation et oubli d'un poste de confiance.
        for methode, suivante in [('seConnecter', 'renvoyerCodeConnexion'), ('activerCompte', 'sInscrire'), ('sInscrire', 'actualiserModeInscription')]:
            corps = texte.split('private void '+methode+'()',1)[1].split('private void '+suivante+'()',1)[0]
            self.assertIn('ClientReseau.choisirHote(adresse, IdentitePoste.port())', corps)
        self.assertIn('adresseServeur.setDisable(true)', texte)

    def test_auth_refuse_configuration_absente(self):
        resultat = subprocess.run(['bash', 'postes/authentification-PC1.sh'], cwd=ROOT,
                                  env={'PATH': '/usr/bin:/bin'}, capture_output=True, text=True)
        self.assertEqual(1, resultat.returncode)
        self.assertIn('IHM_DB_URL', resultat.stderr)
        self.assertNotIn('BUILD', resultat.stdout)

    def test_pas_de_jdk21_force_sur_linux(self):
        for script in (ROOT / 'postes').glob('*.sh'):
            self.assertNotIn('java-21-openjdk', script.read_text())

    def test_postgres_expose_uniquement_sur_pc1(self):
        compose = (ROOT / "db/docker-compose.yml").read_text()
        self.assertIn('127.0.0.1:${IHM_DB_PORT:-5433}:5432', compose)

    def test_wrappers_bat_conservent_role_et_code_retour(self):
        for prefix in ('1-', '2-', '3-', '4-'):
            bat = next((ROOT / 'postes').glob(prefix + '*.bat'))
            texte = bat.read_text()
            cible = bat.with_suffix('.cmd')
            self.assertTrue(cible.is_file())
            self.assertIn('call "%~dp0' + cible.name + '"', texte)
            self.assertIn('exit /b %errorlevel%', texte)

    def test_clients_windows_propagation_echec(self):
        for prefix in ('2-', '3-', '4-'):
            cmd = next((ROOT / 'postes').glob(prefix + '*.cmd'))
            texte = cmd.read_text()
            self.assertIn('pause\n    exit /b 1', texte)
            self.assertTrue(texte.endswith('exit /b 0\n'))

    def test_formulaire_ajuste_et_actions_apres_les_champs(self):
        texte = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('new ConteneurConnexionAjuste(contenu)', texte)
        self.assertNotIn('new ScrollPane(contenu)', texte)
        self.assertIn('confiance, ligne, bandeauEtat, actionsCompte', texte)
        self.assertIn('serveurs.setAccessibleText("Plateforme du réseau à rejoindre")', texte)

    def test_bat_auth_diagnostic_sans_affichage_des_secrets(self):
        texte = (ROOT / 'postes/authentification-PC1.bat').read_text()
        self.assertIn('Variable obligatoire absente : %%V', texte)
        self.assertIn('if not exist "%IHM_TLS_KEYSTORE%"', texte)
        self.assertNotIn('-B -q', texte)
        self.assertNotIn('echo %IHM_DB_PASSWORD%', texte)

    def test_configuration_privee_exclue_de_git(self):
        for chemin in ('postes/configuration-PC1.local.cmd', 'postes/secrets/serveur.p12'):
            resultat = subprocess.run(['git', 'check-ignore', '--no-index', chemin],
                                      cwd=ROOT, capture_output=True, text=True)
            self.assertEqual(0, resultat.returncode, chemin)

    def test_configuration_locale_chargee_avant_controles(self):
        texte = (ROOT / 'postes/authentification-PC1.bat').read_text()
        self.assertLess(texte.index('call "%~dp0configuration-PC1.local.cmd"'),
                        texte.index('for %%V in (IHM_DB_URL'))
        self.assertIn('configuration-PC1.exemple.cmd', texte)
        modele = (ROOT / 'postes/configuration-PC1.exemple.cmd').read_text()
        # Pas de secret actif livre dans le modele.
        actives = [l for l in modele.splitlines() if l.lower().startswith('set ')]
        self.assertFalse(any('PASSWORD=' in l for l in actives))
        self.assertFalse(any('IHM_TLS_KEYSTORE=' in l for l in actives))

    def test_ip_affichee_avant_maven(self):
        texte = (ROOT / 'postes/1-serveur-PC1.cmd').read_text()
        self.assertLess(texte.index('call "%~dp0afficher-ip-PC1.cmd"'),
                        texte.index('call "%~dp0environnement.cmd"'))
        aide = (ROOT / 'postes/afficher-ip-PC1.cmd').read_text()
        self.assertIn('afficher-ip-PC1.ps1', aide)
        self.assertIn('ipconfig', aide)
        self.assertIn('sans protocole ni port', aide)

    def test_pin_uniquement_dans_le_mode_activation(self):
        vue = (ROOT / 'src/main/java/fr/ihm2026/ui/commun/VueConnexionServeur.java').read_text()
        self.assertIn('codeInvitation.setVisible(modeActivation)', vue)
        inscription = vue.split('private void sInscrire()', 1)[1].split('private void actualiserModeInscription()', 1)[0]
        self.assertNotIn('String pin', inscription)
        self.assertNotIn('pin.strip()', inscription)
        api = (ROOT / 'src/main/java/fr/ihm2026/api/service/AuthentificationApiHttps.java').read_text()
        self.assertIn('case "/api/auth/activation"', api)
        self.assertNotIn('texte(corps, "pinInvitation")', api)

    def test_tls_reste_obligatoire(self):
        serveur = (ROOT / 'src/main/java/fr/ihm2026/api/service/AuthentificationApiHttps.java').read_text()
        client = (ROOT / 'src/main/java/fr/ihm2026/api/service/ClientAuthentificationHttps.java').read_text()
        self.assertIn('exchange instanceof HttpsExchange', serveur)
        self.assertIn('HTTPS est obligatoire.', serveur)
        self.assertNotIn('TrustAll', client)
        self.assertNotIn('disableHostnameVerification', client)


if __name__ == '__main__':
    unittest.main(verbosity=2)
