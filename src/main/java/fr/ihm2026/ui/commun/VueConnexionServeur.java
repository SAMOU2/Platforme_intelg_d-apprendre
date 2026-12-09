package fr.ihm2026.ui.commun;

import fr.ihm2026.api.service.ClientAuthentificationHttps;
import fr.ihm2026.core.Animations;
import fr.ihm2026.core.Router;
import fr.ihm2026.core.Session;
import fr.ihm2026.core.TaskRunner;
import fr.ihm2026.reseau.ClientReseau;
import fr.ihm2026.reseau.EtatReseau;
import fr.ihm2026.reseau.IdentitePoste;
import fr.ihm2026.reseau.MemoireAppareilConfiance;
import fr.ihm2026.reseau.Reseau;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Écran d'entrée d'un poste du réseau local (v0.13.0).
 *
 * <p>Chaque poste humain ouvre sa <b>propre</b> fenêtre, avec son rôle déjà fixé par son fichier de
 * lancement. Le serveur est découvert automatiquement sur le réseau local. L'inscription ne demande aucun PIN ; le compte accepté
 * est ensuite activé par un PIN envoyé par e-mail ; la connexion est confirmée par e-mail.</p>
 *
 * <p>L'authentification HTTPS et l'annonce du poste se font hors du fil d'affichage
 * ({@link TaskRunner}) afin que l'interface reste réactive en cas de problème réseau.</p>
 */
public class VueConnexionServeur extends StackPane {

    private final Router router;
    private MascottesConnexion mascottes;
    private final Session.Role role;
    private final TextField adresseServeur = new TextField();
    private final TextField codeInvitation = new TextField();
    private final TextField nom = new TextField();
    private final TextField email = new TextField();
    private final TextField codeConnexion = new TextField();
    private final Button renvoyerConnexion = new Button("Renvoyer le code de connexion");
    private java.time.Instant prochainCodeConnexion = java.time.Instant.EPOCH;
    private final javafx.animation.Timeline delaiCodeConnexion = new javafx.animation.Timeline();
    private final PasswordField motDePasse = new PasswordField();
    private final PasswordField confirmationMotDePasse = new PasswordField();
    private final Label etiquetteNom = new Label("Nom et prénom");
    private final Label etiquetteInvitation = new Label("PIN d'activation après acceptation");
    private final Label etiquetteConfirmation = new Label("Confirmer le mot de passe");
    private final Label etiquetteCodeConnexion = new Label("Code reçu par e-mail");
    private final Label etat = new Label();
    private final Label symboleEtat = new Label("ℹ");
    private final ProgressIndicator indicateurChargement = new ProgressIndicator();
    private final HBox bandeauEtat = new HBox(8, symboleEtat, etat, indicateurChargement);
    private ScrollPane defilementConnexion;
    private final Label titreFormulaire = new Label("Connexion");
    private final Label sousTitreFormulaire = new Label("Retrouvez votre espace d'apprentissage.");
    private VBox formulaireAnime;
    private javafx.animation.Timeline transitionFormulaire;
    private final Button connecter = new Button("Se connecter");
    private final CheckBox memoriserAppareil =
            new CheckBox("Faire confiance à ce poste pendant 2 jours");
    private final Button motDePasseOublie = new Button("Mot de passe oublié ?");
    private final Button oublierAppareil = new Button("Oublier ce poste de confiance");
    private final Button inscription = new Button("Créer un compte");
    private boolean modeActivation;
    private final Button activation = new Button("Activer mon compte avec le PIN reçu");
    private final Label etiquetteMotDePasse = new Label("Mot de passe");
    private boolean modeInscription;
    private boolean attenteCodeConnexion;
    private String identifiantChallenge;
    private String hoteServeur;
    private long generationDecouverte;
    private final TextField portHttpsManuel = new TextField(Integer.toString(ClientAuthentificationHttps.portConfigure()));
    private int portChoisi = ClientAuthentificationHttps.portConfigure();
    private boolean portSaisiManuellement;
    private boolean miseAJourPortAutomatique;

    private void afficherPortAutomatique(int port) {
        miseAJourPortAutomatique = true;
        try { portHttpsManuel.setText(Integer.toString(port)); }
        finally { miseAJourPortAutomatique = false; }
    }
    /** Dernier couple hote:port deja rechauffe ; evite de relancer l'echauffement a chaque tick. */
    private String prechauffageCle = null;
    private int portChallenge;
    /**
     * Le port HTTPS est choisi librement au démarrage du service : il change donc à chaque
     * relance. Quand le serveur est sur ce même poste, on relit le port publié à l'instant
     * de l'appel plutôt que de garder une valeur qui n'existe plus.
     */
    /**
     * Rechauffe la pile TLS/HTTP des que l'adresse du serveur est connue, donc avant le
     * premier clic : la premiere tentative n'a plus a payer le demarrage a froid de JSSE.
     * Sans effet visible si le serveur n'est pas encore joignable.
     */
    private void prechaufferSiPossible() {
        String hote = adresseServeur.getText() == null ? "" : adresseServeur.getText().strip();
        int port;
        try {
            port = Integer.parseInt(portHttpsManuel.getText().strip());
        } catch (Exception ex) {
            return;
        }
        if (hote.isEmpty() || port == fr.ihm2026.reseau.DecouverteServeurs.PORT_REPLI) {
            return;
        }
        String cle = hote + ":" + port;
        if (cle.equals(prechauffageCle)) {
            return;
        }
        prechauffageCle = cle;
        ClientAuthentificationHttps.prechauffer(hote, port);
    }

    private int portHttpsPour(String hote) {
        int port = portChoisi;
        if (!portSaisiManuellement && fr.ihm2026.reseau.InterfacesReseau.adresseLocale(hote)) {
            int publie = fr.ihm2026.reseau.InstanceHttpsLocale.portActif();
            if (publie > 0) {
                if (publie != port) {
                    System.out.println("[connexion] port HTTPS relu sur ce poste : " + publie
                            + " (valeur affichée obsolète : " + port + ")");
                }
                port = publie;
            }
        }
        if(port<1 || port>65535)throw new IllegalArgumentException("Le port HTTPS doit être compris entre 1 et 65535.");
        return port;
    }

    public VueConnexionServeur(Router router, Session.Role role) {
        this.router = router;
        this.role = java.util.Objects.requireNonNull(role,
                "Un rôle de poste doit être configuré avant la connexion.");
        portHttpsManuel.textProperty().addListener((o,a,b) -> {
            try { portChoisi=Integer.parseInt(b.strip()); } catch(NumberFormatException ex){portChoisi=-1;}
            if (!miseAJourPortAutomatique) portSaisiManuellement = true;
        });
        getStyleClass().add("login-view");
        getStyleClass().add("connexion-nuit");
        etat.textProperty().addListener((o, ancien, message) -> actualiserPresentationEtat(message));

        javafx.scene.control.ComboBox<fr.ihm2026.reseau.DecouverteServeurs.Serveur> serveurs =
                new javafx.scene.control.ComboBox<>();
        serveurs.setId("serveurs-locaux");
        serveurs.setAccessibleText("Plateforme du réseau à rejoindre");
        portHttpsManuel.setAccessibleText("Port HTTPS, connexion manuelle de secours");
        serveurs.setPromptText("Plusieurs plateformes : choisissez celle de votre établissement…");
        serveurs.setMaxWidth(Double.MAX_VALUE);
        serveurs.setVisible(false);
        serveurs.setManaged(false);
        Button actualiserServeurs = new Button("Réessayer la connexion");
        Button parametresWifi = new Button("Paramètres Wi-Fi Windows");
        parametresWifi.setVisible(fr.ihm2026.reseau.WifiWindows.disponible());
        parametresWifi.setManaged(parametresWifi.isVisible());
        Label etatDecouverte = new Label();
        etatDecouverte.setWrapText(true);
        etatDecouverte.setMaxWidth(Double.MAX_VALUE);
        etatDecouverte.getStyleClass().addAll("etat-reseau", "etat-information");
        etatDecouverte.textProperty().addListener((o, ancien, message) ->
                actualiserPresentationReseau(etatDecouverte, message));
        javafx.scene.control.TitledPane avance = new javafx.scene.control.TitledPane(
                "Adresse manuelle", new VBox(8,new Label("Adresse du serveur"),adresseServeur,
                        new Label("Port HTTPS"),portHttpsManuel));
        avance.setExpanded(false);
        serveurs.disableProperty().bind(adresseServeur.disableProperty());
        avance.disableProperty().bind(adresseServeur.disableProperty());
        parametresWifi.disableProperty().bind(adresseServeur.disableProperty());
        javafx.beans.property.BooleanProperty rechercheEnCours =
                new javafx.beans.property.SimpleBooleanProperty(false);
        actualiserServeurs.disableProperty().bind(rechercheEnCours.or(adresseServeur.disableProperty()));
        serveurs.setOnAction(e -> {
            var choix = serveurs.getValue();
            if (choix != null && !adresseServeur.isDisabled()) {
                portSaisiManuellement = false;
                afficherPortAutomatique(choix.portHttps());
                adresseServeur.setText(choix.hote());
                prechaufferSiPossible();
                if (choix.portHttps() == fr.ihm2026.reseau.DecouverteServeurs.PORT_REPLI) {
                    etatDecouverte.setText("Plateforme sélectionnée, mais son port HTTPS n'est pas annoncé. "
                            + "Gardez la fenêtre d'authentification ouverte, puis cliquez sur Réessayer.");
                } else {
                    etatDecouverte.setText("Plateforme sélectionnée : " + choix.nom() + " ("
                            + choix.hote() + ":" + choix.portHttps()
                            + "). Connectez-vous à votre compte. L'identité sera vérifiée par HTTPS.");
                }
            }
        });
        Runnable rechercher = () -> {
            if (adresseServeur.isDisabled() || rechercheEnCours.get()) return;
            long generation = ++generationDecouverte;
            rechercheEnCours.set(true);
            // Garder le formulaire et la selection utilisables pendant la recherche de fond.
            if(serveurs.getItems().isEmpty())etatDecouverte.setText("Recherche de la plateforme sur votre réseau…");
            TaskRunner.run(() -> fr.ihm2026.reseau.DecouverteServeurs.chercher(IdentitePoste.port()),
                    liste -> {
                        if (generation != generationDecouverte) return;
                        rechercheEnCours.set(false);
                        if (adresseServeur.isDisabled()) return;
                        if (avance.isExpanded() && !adresseServeur.getText().isBlank()) {
                            String hoteManuel = adresseServeur.getText().strip();
                            for (var candidat : liste) {
                                if (candidat.hote().equals(hoteManuel)
                                        && candidat.portHttps() != fr.ihm2026.reseau.DecouverteServeurs.PORT_REPLI) {
                                    if (!portSaisiManuellement) afficherPortAutomatique(candidat.portHttps());
                                    prechaufferSiPossible();
                                    etatDecouverte.setText("Adresse manuelle conservée (" + hoteManuel
                                            + "), " + (portSaisiManuellement ? "port saisi conservé : " + portChoisi
                                            : "port HTTPS pris du réseau : " + candidat.portHttps()) + ".");
                                    return;
                                }
                            }
                            if (!portSaisiManuellement && portChoisi == fr.ihm2026.reseau.DecouverteServeurs.PORT_REPLI) {
                                etatDecouverte.setText("Port HTTPS non annoncé pour " + hoteManuel + " : la valeur "
                                        + fr.ihm2026.reseau.DecouverteServeurs.PORT_REPLI
                                        + " est un ancien repli. Videz l'adresse pour revenir à la découverte "
                                        + "automatique, ou saisissez le port de la fenêtre d'authentification.");
                            } else {
                                etatDecouverte.setText("Adresse manuelle conservée. Connectez-vous à votre compte.");
                            }
                            return;
                        }
                        var selection=serveurs.getValue();
                        if(!serveurs.getItems().equals(liste))serveurs.getItems().setAll(liste);
                        serveurs.setVisible(liste.size()>1);serveurs.setManaged(liste.size()>1);
                        if (liste.size() == 1) {
                            serveurs.getSelectionModel().selectFirst();
                            adresseServeur.setText(liste.get(0).hote());
                            portSaisiManuellement = false;
                            afficherPortAutomatique(liste.get(0).portHttps());
                            prechaufferSiPossible();
                            if (liste.get(0).portHttps() == fr.ihm2026.reseau.DecouverteServeurs.PORT_REPLI) {
                                etatDecouverte.setText("Plateforme trouvée, mais son port HTTPS n'est pas annoncé "
                                        + "(valeur par défaut " + fr.ihm2026.reseau.DecouverteServeurs.PORT_REPLI
                                        + "). Gardez la fenêtre d'authentification ouverte, attendez quelques "
                                        + "secondes, puis cliquez sur Réessayer.");
                            } else {
                                etatDecouverte.setText("Plateforme trouvée : " + liste.get(0).hote() + ":"
                                        + liste.get(0).portHttps() + ". Connectez-vous à votre compte. "
                                        + "L'identité est vérifiée par HTTPS.");
                            }
                        } else if (liste.size() > 1) {
                            serveurs.setVisible(true);
                            serveurs.setManaged(true);
                            if(selection!=null && liste.contains(selection))serveurs.getSelectionModel().select(selection);
                            else adresseServeur.clear();
                            etatDecouverte.setText("Plusieurs plateformes détectées. Choisissez celle de votre établissement.");
                        } else {
                            adresseServeur.clear();
                            etatDecouverte.setText("Aucun serveur de plateforme trouvé. Vérifiez votre connexion réseau "
                                    + "et que PC1 est démarré, puis cliquez sur Réessayer.");
                        }
                    }, erreur -> {
                        if (generation != generationDecouverte) return;
                        rechercheEnCours.set(false);
                        etatDecouverte.setText("Recherche impossible. Vérifiez votre réseau, puis réessayez "
                                + "ou utilisez les options avancées.");
                    });
        };
        actualiserServeurs.setOnAction(e -> {
            if (!avance.isExpanded()) {
                portSaisiManuellement = false;
                adresseServeur.clear();
            }
            rechercher.run();
        });
        new ActualisationVue<Long>(this,System::nanoTime,tick -> {
            // La recherche tourne aussi en mode adresse manuelle : elle n'ecrase jamais
            // l'adresse saisie, elle se contente d'actualiser le port HTTPS annonce.
            if(!adresseServeur.isDisabled() && !rechercheEnCours.get())rechercher.run();
        },erreur -> { });
        sceneProperty().addListener((o,a,b) -> {
            if (b == null) {
                generationDecouverte++;
                terminerTransitionFormulaire();
            }
        });
        parametresWifi.setOnAction(e -> TaskRunner.run(() -> {
            fr.ihm2026.reseau.WifiWindows.ouvrirParametres();
            return true;
        }, ok -> etatDecouverte.setText("Windows gère votre connexion Wi-Fi. Une fois connecté, cliquez sur Réessayer."),
                erreur -> etatDecouverte.setText("Ouvrez les paramètres réseau dans Windows, puis cliquez sur Réessayer.")));
        adresseServeur.setText(System.getProperty("ihm.serveur", ""));
        avance.setExpanded(!adresseServeur.getText().isBlank());
        adresseServeur.setPromptText("ex : 192.168.1.50");
        adresseServeur.setMaxWidth(Double.MAX_VALUE);
        adresseServeur.getStyleClass().add("champ-adresse");
        adresseServeur.setId("serveur-ip");
        adresseServeur.setAccessibleText("Adresse IP ou nom du PC serveur, uniquement pour la connexion manuelle de secours.");
        etiquetteInvitation.getStyleClass().add("role-nom");
        codeInvitation.setPromptText("PIN à 8 chiffres reçu après acceptation");
        codeInvitation.getStyleClass().add("champ-adresse");
        codeInvitation.setMaxWidth(Double.MAX_VALUE);

        Label etiquetteEmail = new Label("Adresse e-mail du compte");
        etiquetteEmail.getStyleClass().add("role-nom");
        email.setPromptText("nom@exemple.fr");
        email.getStyleClass().add("champ-adresse");
        email.setMaxWidth(Double.MAX_VALUE);

        nom.setPromptText("Nom et prénom");
        nom.getStyleClass().add("champ-adresse");
        nom.setMaxWidth(Double.MAX_VALUE);
        etiquetteNom.getStyleClass().add("role-nom");

        email.setAccessibleText("Adresse e-mail du compte");
        nom.setAccessibleText("Nom et prénom");
        motDePasse.setAccessibleText("Mot de passe du compte");
        confirmationMotDePasse.setAccessibleText("Confirmation du mot de passe");
        codeInvitation.setAccessibleText("PIN d’activation, reçu après acceptation du compte");
        codeConnexion.setAccessibleText("Code de connexion reçu par e-mail, six chiffres");
        renvoyerConnexion.setVisible(false); renvoyerConnexion.setManaged(false);
        renvoyerConnexion.setAccessibleText("Demander un nouveau code de connexion à six chiffres pour cette adresse");
        renvoyerConnexion.setOnAction(e -> renvoyerCodeConnexion());
        delaiCodeConnexion.getKeyFrames().add(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), e -> {
            long secondes=Math.max(0, java.time.Duration.between(java.time.Instant.now(),prochainCodeConnexion).getSeconds());
            renvoyerConnexion.setText(secondes>0?"Renvoyer dans "+secondes+" s":"Renvoyer le code de connexion");
            renvoyerConnexion.setDisable(secondes>0 || connecter.isDisabled());
        }));
        delaiCodeConnexion.setCycleCount(javafx.animation.Animation.INDEFINITE);
        sceneProperty().addListener((o,a,b) -> { if(b==null)delaiCodeConnexion.stop();else if(attenteCodeConnexion)delaiCodeConnexion.play(); });
        memoriserAppareil.setAccessibleText("Faire confiance à ce poste pendant deux jours. "
                + "Le mot de passe restera demandé, mais le code e-mail ne sera pas redemandé "
                + "avant quarante-huit heures. Ne cochez pas cette case sur un poste partagé.");
        oublierAppareil.setAccessibleText("Oublier ce poste de confiance pour l'adresse e-mail saisie");
        oublierAppareil.setOnAction(e -> oublierAppareilConfiance());
        motDePasseOublie.setOnAction(e -> commencerReinitialisation());
        motDePasseOublie.setAccessibleText("Réinitialiser le mot de passe par e-mail");
        email.textProperty().addListener((observable, ancien, nouveau) -> {
            memoriserAppareil.setSelected(!modeActivation && !modeInscription
                    && MemoireAppareilConfiance.lire(nouveau, role).isPresent());
        });
        etat.setFocusTraversable(true);
        etat.setAccessibleHelp("État de la connexion ou erreur. Utilisez les commandes de lecture du lecteur d’écran.");
        bandeauEtat.setId("connexion-bandeau-etat");
        bandeauEtat.getStyleClass().addAll("etat-formulaire", "etat-information");
        bandeauEtat.setAlignment(Pos.CENTER_LEFT);
        bandeauEtat.setMaxWidth(Double.MAX_VALUE);
        symboleEtat.getStyleClass().add("etat-symbole");
        symboleEtat.setFocusTraversable(false);
        symboleEtat.setAccessibleText("Information");
        etat.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(etat, Priority.ALWAYS);
        indicateurChargement.getStyleClass().add("indicateur-chargement");
        indicateurChargement.setPrefSize(16, 16);
        indicateurChargement.setVisible(false);
        indicateurChargement.setManaged(false);
        indicateurChargement.setAccessibleText("Chargement en cours");
        etatDecouverte.setFocusTraversable(true);
        etiquetteEmail.setLabelFor(email);
        etiquetteMotDePasse.setLabelFor(motDePasse);
        etiquetteNom.setLabelFor(nom);
        etiquetteInvitation.setLabelFor(codeInvitation);
        etiquetteConfirmation.setLabelFor(confirmationMotDePasse);
        etiquetteCodeConnexion.setLabelFor(codeConnexion);
        etiquetteMotDePasse.getStyleClass().add("role-nom");
        motDePasse.setPromptText("••••••••••••");
        motDePasse.getStyleClass().add("champ-adresse");
        motDePasse.setMaxWidth(Double.MAX_VALUE);
        confirmationMotDePasse.setPromptText("Confirmer le mot de passe");
        confirmationMotDePasse.getStyleClass().add("champ-adresse");
        confirmationMotDePasse.setMaxWidth(Double.MAX_VALUE);
        etiquetteConfirmation.getStyleClass().add("role-nom");
        codeConnexion.setPromptText("6 chiffres");
        codeConnexion.getStyleClass().add("champ-adresse");
        codeConnexion.setMaxWidth(Double.MAX_VALUE);
        etiquetteCodeConnexion.getStyleClass().add("role-nom");
        etiquetteCodeConnexion.setVisible(false);
        etiquetteCodeConnexion.setManaged(false);
        codeConnexion.setVisible(false);
        codeConnexion.setManaged(false);
        etiquetteInvitation.setVisible(false);
        etiquetteInvitation.setManaged(false);
        codeInvitation.setVisible(false);
        codeInvitation.setManaged(false);

        connecter.setId("connexion-valider");
        inscription.setId("connexion-inscription");
        inscription.setVisible(role != Session.Role.ADMINISTRATEUR);
        inscription.setManaged(role != Session.Role.ADMINISTRATEUR);
        activation.setId("compte-activation");
        codeInvitation.setId("compte-pin-activation");
        email.setId("connexion-email");
        motDePasse.setId("connexion-mot-de-passe");
        codeConnexion.setId("connexion-code");
        memoriserAppareil.setId("connexion-appareil-confiance");
        oublierAppareil.setId("connexion-oublier-appareil");
        oublierAppareil.setText("Oublier ce poste");
        etat.setId("connexion-etat");
        connecter.getStyleClass().add("btn-primary");
        connecter.setDefaultButton(true);
        connecter.setOnAction(e -> seConnecter());
        activation.setOnAction(e -> {
            terminerTransitionFormulaire();
            modeActivation = !modeActivation;
            modeInscription = false;
            motDePasse.clear();
            confirmationMotDePasse.clear();
            codeInvitation.clear();
            actualiserModeInscription();
        });
        inscription.setOnAction(e -> {
            if (modeActivation) {
                terminerTransitionFormulaire();
                modeActivation = false;
                codeInvitation.clear();
                actualiserModeInscription();
                return;
            }
            if (attenteCodeConnexion) {
                terminerTransitionFormulaire();
                attenteCodeConnexion = false;
                identifiantChallenge = null;
                hoteServeur = null;
                codeConnexion.clear();
                modeInscription = false;
                actualiserModeInscription();
                definirChampsActifs(true);
                etat.setText("Vérification annulée. Vous pouvez recommencer la connexion.");
                return;
            }
            if (modeInscription) {
                motDePasse.clear();
                confirmationMotDePasse.clear();
            }
            modeInscription = !modeInscription;
            actualiserModeInscription();
            animerChangementFormulaire(modeInscription);
            if (modeInscription) nom.requestFocus();
            else email.requestFocus();
        });

        // Panneau réseau superposé : les contrôles et leur logique de découverte restent inchangés.
        javafx.stage.Popup menuReseau = new javafx.stage.Popup();
        menuReseau.setAutoHide(true);
        menuReseau.setHideOnEscape(true);
        Label titreReseau = new Label("PARAMÈTRES RÉSEAU");
        titreReseau.getStyleClass().add("connexion-menu-titre");
        actualiserServeurs.getStyleClass().add("connexion-menu-action");
        actualiserServeurs.setGraphic(icone("M20 7 V3 M20 3 H16 M20 3 L17 6 C13 2 6 4 4 9 M4 17 V21 M4 21 H8 M4 21 L7 18 C11 22 18 20 20 15"));
        parametresWifi.getStyleClass().add("connexion-menu-action");
        parametresWifi.setGraphic(icone("M5 3 V21 M12 3 V21 M19 3 V21 M2 8 H8 M9 15 H15 M16 9 H22"));
        actualiserServeurs.setMaxWidth(Double.MAX_VALUE);
        parametresWifi.setMaxWidth(Double.MAX_VALUE);
        avance.getStyleClass().add("connexion-menu-avance");
        Button appliquerAdresse = new Button("Appliquer");
        appliquerAdresse.getStyleClass().add("connexion-menu-appliquer");
        appliquerAdresse.setMaxWidth(Double.MAX_VALUE);
        appliquerAdresse.setOnAction(e -> { prechaufferSiPossible(); menuReseau.hide(); });
        VBox contenuAvance = (VBox) avance.getContent();
        contenuAvance.getChildren().add(appliquerAdresse);
        VBox panneauReseau = new VBox(6, titreReseau, actualiserServeurs, parametresWifi,
                avance, serveurs, etatDecouverte);
        panneauReseau.setPrefWidth(360);
        panneauReseau.getStyleClass().add("connexion-menu-reseau");
        menuReseau.getContent().add(panneauReseau);
        Button ouvrirReseau = new Button();
        ouvrirReseau.setId("connexion-parametres-reseau");
        ouvrirReseau.setAccessibleText("Ouvrir les paramètres réseau");
        ouvrirReseau.setGraphic(icone("M2 9 C8 3 16 3 22 9 M5 12 C9 8 15 8 19 12 M8 15 C10 13 14 13 16 15 M12 19 L12 19.1"));
        ouvrirReseau.getStyleClass().add("connexion-reseau-bouton");
        ouvrirReseau.disableProperty().bind(adresseServeur.disableProperty());
        ouvrirReseau.setOnAction(e -> {
            if (menuReseau.isShowing()) { menuReseau.hide(); return; }
            var bounds = ouvrirReseau.localToScreen(ouvrirReseau.getBoundsInLocal());
            if (bounds == null || getScene() == null) return;
            menuReseau.getScene().getStylesheets().setAll(getScene().getStylesheets());
            menuReseau.show(ouvrirReseau, Math.max(0, bounds.getMaxX() - 360), bounds.getMaxY() + 8);
        });
        sceneProperty().addListener((o, avant, apres) -> { if (apres == null) menuReseau.hide(); });

        Label statutReseau = new Label("●  Recherche de la plateforme…");
        statutReseau.getStyleClass().add("connexion-statut-reseau");
        statutReseau.setWrapText(true);
        etatDecouverte.textProperty().addListener((o, ancien, message) -> {
            String texte = message == null ? "" : message;
            boolean trouve = texte.startsWith("Plateforme trouvée :") || texte.startsWith("Plateforme sélectionnée :");
            String resume = trouve ? "Plateforme détectée"
                    : texte.startsWith("Adresse manuelle conservée") ? "Adresse manuelle configurée"
                    : texte.startsWith("Plusieurs plateformes") ? "Plusieurs plateformes : choisissez dans les paramètres réseau"
                    : texte.contains("Recherche") ? "Recherche de la plateforme…" : "Vérifier le réseau";
            statutReseau.setText("●  " + resume);
            statutReseau.setAccessibleText(texte);
            statutReseau.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("pret"), trouve);
        });

        Region espaceTitre = new Region();
        HBox.setHgrow(espaceTitre, Priority.ALWAYS);
        HBox ligneTitre = new HBox(10, espaceTitre, ouvrirReseau);
        ligneTitre.setAlignment(Pos.CENTER_LEFT);
        ouvrirReseau.setTooltip(new javafx.scene.control.Tooltip("Paramètres réseau : adresse et port du serveur"));
        titreFormulaire.getStyleClass().add("connexion-titre");
        sousTitreFormulaire.getStyleClass().add("connexion-sous-titre");
        sousTitreFormulaire.setWrapText(true);

        StackPane champEmail = champAvecIcone(email, "M3 5 H21 V19 H3 Z M3 6 L12 13 L21 6");
        StackPane champMotDePasse = champAvecIcone(ChampSecret.envelopper(motDePasse, true),
                "M5 10 H19 V21 H5 Z M8 10 V7 A4 4 0 0 1 16 7 V10");
        champMotDePasse.visibleProperty().bind(motDePasse.visibleProperty());
        champMotDePasse.managedProperty().bind(motDePasse.managedProperty());
        StackPane champConfirmation = champAvecIcone(ChampSecret.envelopper(confirmationMotDePasse, true),
                "M5 10 H19 V21 H5 Z M8 10 V7 A4 4 0 0 1 16 7 V10");
        champConfirmation.visibleProperty().bind(confirmationMotDePasse.visibleProperty());
        champConfirmation.managedProperty().bind(confirmationMotDePasse.managedProperty());

        connecter.setMaxWidth(Double.MAX_VALUE);
        connecter.getStyleClass().add("connexion-bouton-principal");
        connecter.setGraphic(icone("M4 12 H20 M14 6 L20 12 L14 18"));
        connecter.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
        connecter.setGraphicTextGap(12);
        HBox ligne = new HBox(connecter);
        HBox.setHgrow(connecter, Priority.ALWAYS);
        for (Button action : java.util.List.of(inscription, activation, oublierAppareil, motDePasseOublie)) {
            action.getStyleClass().add("connexion-action-compte");
        }
        Label inviteInscription = new Label("Pas encore de compte ?");
        inviteInscription.getStyleClass().add("connexion-invite-compte");
        inviteInscription.visibleProperty().bind(inscription.visibleProperty()
                .and(inscription.textProperty().isEqualTo("Créer un compte")));
        inviteInscription.managedProperty().bind(inviteInscription.visibleProperty());
        javafx.scene.layout.FlowPane ligneInscription = new javafx.scene.layout.FlowPane(8, 4,
                inviteInscription, inscription);
        ligneInscription.setAlignment(Pos.CENTER_LEFT);
        ligneInscription.visibleProperty().bind(inscription.visibleProperty());
        ligneInscription.managedProperty().bind(ligneInscription.visibleProperty());
        Label inviteActivation = new Label("Déjà accepté ?");
        inviteActivation.getStyleClass().add("connexion-invite-compte");
        inviteActivation.visibleProperty().bind(activation.visibleProperty());
        inviteActivation.managedProperty().bind(inviteActivation.visibleProperty());
        javafx.scene.layout.FlowPane ligneActivation = new javafx.scene.layout.FlowPane(8, 4,
                inviteActivation, activation, oublierAppareil);
        ligneActivation.setAlignment(Pos.CENTER_LEFT);
        ligneActivation.visibleProperty().bind(activation.visibleProperty().or(oublierAppareil.visibleProperty()));
        ligneActivation.managedProperty().bind(ligneActivation.visibleProperty());
        VBox actionsCompte = new VBox(6, ligneInscription, ligneActivation, motDePasseOublie);
        actionsCompte.getStyleClass().add("connexion-actions-compte");

        Label conseilConfiance = new Label("À éviter sur un ordinateur partagé.");
        conseilConfiance.getStyleClass().add("connexion-conseil-confiance");
        conseilConfiance.setWrapText(true);
        VBox confiance = new VBox(4, memoriserAppareil, conseilConfiance);
        confiance.visibleProperty().bind(memoriserAppareil.visibleProperty());
        confiance.managedProperty().bind(memoriserAppareil.managedProperty());

        etat.getStyleClass().add("etat-texte");
        etat.setWrapText(true);

        Label aide = new Label("Envoyez votre demande sans PIN. Après acceptation, un PIN d'activation "
                + "vous sera envoyé par e-mail. Sur un poste de confiance, le code e-mail de connexion "
                + "n'est redemandé qu'après 2 jours ; le mot de passe reste demandé à chaque ouverture.");
        aide.getStyleClass().add("connexion-aide-texte");
        aide.setWrapText(true);
        Label titreAide = new Label("Activation et poste de confiance");
        titreAide.getStyleClass().add("connexion-aide-titre");
        titreAide.setWrapText(true);
        titreAide.setMinWidth(0);
        Label sousTitreAide = new Label("Comment fonctionnent le PIN et le code de connexion ?");
        sousTitreAide.getStyleClass().add("connexion-aide-sous-titre");
        sousTitreAide.setWrapText(true);
        sousTitreAide.setMinWidth(0);
        VBox texteAide = new VBox(3, titreAide, sousTitreAide);
        texteAide.setMinWidth(0);
        HBox.setHgrow(texteAide, Priority.ALWAYS);
        HBox enTeteAide = new HBox(10,
                icone("M12 2 A10 10 0 1 0 12 22 A10 10 0 1 0 12 2 M12 10 V17 M12 7 V7.1"), texteAide);
        enTeteAide.setAlignment(Pos.CENTER_LEFT);
        enTeteAide.setMinWidth(0);
        javafx.scene.control.TitledPane aideRepliable = new javafx.scene.control.TitledPane("", aide);
        aideRepliable.setGraphic(enTeteAide);
        aideRepliable.setAccessibleText("Activation et poste de confiance : développer l'aide");
        aideRepliable.getStyleClass().add("connexion-aide");
        aideRepliable.setExpanded(false);
        aideRepliable.setMaxWidth(Double.MAX_VALUE);

        formulaireAnime = new VBox(10, titreFormulaire, sousTitreFormulaire,
                etiquetteInvitation, codeInvitation, etiquetteNom, nom, etiquetteEmail, champEmail,
                etiquetteMotDePasse, champMotDePasse,
                etiquetteConfirmation, champConfirmation, etiquetteCodeConnexion, codeConnexion, renvoyerConnexion,
                confiance, ligne, bandeauEtat, actionsCompte);
        formulaireAnime.setId("connexion-formulaire");
        VBox carte = new VBox(10, ligneTitre, formulaireAnime);
        carte.getStyleClass().addAll("card", "login-card", "carte-reseau", "connexion-carte-nuit");
        carte.setAlignment(Pos.CENTER_LEFT);
        carte.setMaxWidth(556);
        carte.setMinHeight(Region.USE_PREF_SIZE);
        carte.setMaxHeight(Region.USE_PREF_SIZE);
        VBox.setMargin(etiquetteEmail, new javafx.geometry.Insets(20, 0, 0, 0));
        VBox.setMargin(confiance, new javafx.geometry.Insets(14, 0, 8, 0));
        VBox.setMargin(actionsCompte, new javafx.geometry.Insets(20, 0, 0, 0));
        actualiserModeInscription();

        Label piedPoste = new Label("Poste " + this.role.label());
        piedPoste.getStyleClass().add("connexion-version");
        Label version = new Label("v" + fr.ihm2026.core.Config.VERSION + "  ·  " + IdentitePoste.nom());
        version.getStyleClass().add("connexion-version");
        javafx.scene.layout.FlowPane pied = new javafx.scene.layout.FlowPane(16, 8,
                piedPoste, version, statutReseau);
        pied.setAlignment(Pos.CENTER_LEFT);
        statutReseau.setMaxWidth(Double.MAX_VALUE);

        // La marque de la maquette est remplacée par un pictogramme neutre.
        StackPane pictogramme = new StackPane(icone("M3 5 C7 4 10 5 12 7 C14 5 17 4 21 5 V19 C17 18 14 19 12 21 C10 19 7 18 3 19 Z M12 7 V21"));
        pictogramme.getStyleClass().add("connexion-logo-neutre");
        Label nomPlateforme = new Label("Plateforme d'apprentissage");
        nomPlateforme.getStyleClass().add("connexion-entete-nom");
        nomPlateforme.setWrapText(true);
        nomPlateforme.setMinWidth(0);
        Region espaceEntete = new Region();
        HBox.setHgrow(espaceEntete, Priority.ALWAYS);
        Label securite = new Label("Sécurisé par HTTPS", icone("M12 2 L20 5 V11 C20 16 17 20 12 22 C7 20 4 16 4 11 V5 Z M9 12 L11 14 L15 10"));
        securite.getStyleClass().add("connexion-securite");
        securite.setWrapText(true);
        securite.setMinWidth(0);
        HBox entetePage = new HBox(12, pictogramme, nomPlateforme, espaceEntete, securite);
        entetePage.getStyleClass().add("connexion-entete-page");
        entetePage.setAlignment(Pos.CENTER_LEFT);
        entetePage.setMaxWidth(1200);

        VBox colonne = new VBox(18, carte, aideRepliable, pied);
        colonne.setMaxWidth(556);
        colonne.setMaxHeight(Region.USE_PREF_SIZE);
        colonne.setAlignment(Pos.CENTER);
        mascottes=new MascottesConnexion();
        mascottes.visibleProperty().bind(widthProperty().greaterThanOrEqualTo(1000));mascottes.managedProperty().bind(mascottes.visibleProperty());
        // La confidentialité dépend de la révélation, jamais du focus du champ masqué.
        mascottes.secretReveleProperty().bind(ChampSecret.reveleProperty(motDePasse)
                .or(ChampSecret.reveleProperty(confirmationMotDePasse)));
        HBox accueil=new HBox(30,mascottes,colonne);accueil.setAlignment(Pos.CENTER);accueil.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane zoneCentrale = new StackPane(accueil);
        zoneCentrale.setPadding(new javafx.geometry.Insets(28, 0, 24, 0));
        VBox.setVgrow(zoneCentrale, Priority.ALWAYS);
        VBox contenu = new VBox(entetePage, zoneCentrale);
        contenu.setPadding(new javafx.geometry.Insets(24));
        contenu.setAlignment(Pos.TOP_CENTER);
        ScrollPane defilement = new ScrollPane(contenu);
        defilementConnexion = defilement;
        defilement.setId("connexion-defilement");
        defilement.getStyleClass().add("connexion-scroll");
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        contenu.minHeightProperty().bind(defilement.heightProperty().subtract(4));
        // Les conseils restent derrière le formulaire, et ne capturent jamais la souris.
        // La connexion reste centrée sur la tâche : aucun conseil flottant animé autour du formulaire.
        getChildren().add(defilement);
        rechercher.run();
        setAlignment(Pos.CENTER);

        javafx.application.Platform.runLater(() -> {
            javafx.stage.Window fenetre = email.getScene() == null
                    ? null : email.getScene().getWindow();
            if (fenetre != null) {
                fenetre.requestFocus();     // la fenêtre doit être active pour recevoir le clavier
            }
            email.requestFocus();
            // Entrée du login : la carte monte et se découvre (fondu + légère croissance).
            Animations.apparaitrePanneau(carte);
        });
    }

    /** Le changement de mode est immédiat ; seule son apparition est animée. */
    private void animerChangementFormulaire(boolean versInscription) {
        terminerTransitionFormulaire();
        transitionFormulaire = Animations.transitionFormulaire(formulaireAnime, versInscription);
    }

    private void terminerTransitionFormulaire() {
        Animations.arreter(transitionFormulaire);
        transitionFormulaire = null;
        if (formulaireAnime != null) {
            formulaireAnime.setOpacity(1);
            formulaireAnime.setTranslateX(0);
        }
    }

    private static javafx.scene.shape.SVGPath icone(String chemin) {
        javafx.scene.shape.SVGPath icone = new javafx.scene.shape.SVGPath();
        icone.setContent(chemin);
        icone.getStyleClass().add("connexion-icone");
        icone.setMouseTransparent(true);
        return icone;
    }

    private static StackPane champAvecIcone(javafx.scene.Node champ, String chemin) {
        javafx.scene.shape.SVGPath symbole = icone(chemin);
        symbole.getStyleClass().add("connexion-icone-champ");
        StackPane conteneur = new StackPane(champ, symbole);
        conteneur.getStyleClass().add("connexion-champ-icone");
        StackPane.setAlignment(symbole, Pos.CENTER_LEFT);
        StackPane.setMargin(symbole, new javafx.geometry.Insets(0, 0, 0, 17));
        return conteneur;
    }

    /**
     * Le message d'état reste près du bouton principal. Le symbole et la couleur
     * doublent le texte ; aucun des deux ne remplace l'explication complète.
     */
    private void actualiserPresentationEtat(String message) {
        String texte = message == null ? "" : message;
        String minuscules = texte.toLowerCase(java.util.Locale.ROOT);
        boolean affichable = !texte.isBlank() && !texte.startsWith("version ");
        bandeauEtat.setVisible(affichable);
        bandeauEtat.setManaged(affichable);
        boolean chargement = texte.endsWith("…");
        String classe;
        String symbole;
        String nature;
        if (chargement) {
            classe = "etat-chargement";
            symbole = "↻";
            nature = "Chargement";
        } else if (minuscules.contains("impossible") || minuscules.contains("indisponible")
                || minuscules.contains("inaccessible") || minuscules.contains("invalide")
                || minuscules.contains("expir") || minuscules.contains("interromp")
                || minuscules.contains("annulée") || minuscules.contains("illisible")
                || minuscules.contains("incomplète") || minuscules.contains("n'a pas répondu")
                || minuscules.contains("réservée") || minuscules.contains("refus")
                || minuscules.contains("associé au rôle") || minuscules.contains("n'a pas pu")) {
            classe = "etat-erreur";
            symbole = "✕";
            nature = "Erreur";
        } else if (minuscules.startsWith("compte activé")
                || minuscules.startsWith("poste de confiance oublié")
                || minuscules.startsWith("demande de compte")
                || minuscules.startsWith("un code")
                || minuscules.contains("demande envoyée")) {
            classe = "etat-succes";
            symbole = "✓";
            nature = "Succès";
        } else if (minuscules.startsWith("saisissez") || minuscules.startsWith("attendez")
                || minuscules.startsWith("le nom") || minuscules.startsWith("les mots")
                || minuscules.startsWith("le mot de passe doit")
                || minuscules.startsWith("aucun poste")
                || minuscules.startsWith("après acceptation")
                || minuscules.startsWith("votre demande sera")
                || minuscules.startsWith("vérification annulée")
                || minuscules.startsWith("poste oublié sur cet ordinateur")
                || minuscules.startsWith("poste révoqué sur pc1, mais")
                || minuscules.startsWith("fichier de confiance local supprimé")) {
            classe = "etat-avertissement";
            symbole = "⚠";
            nature = "À vérifier";
        } else {
            classe = "etat-information";
            symbole = "ℹ";
            nature = "Information";
        }
        bandeauEtat.getStyleClass().removeAll("etat-information", "etat-chargement",
                "etat-succes", "etat-avertissement", "etat-erreur");
        bandeauEtat.getStyleClass().add(classe);
        symboleEtat.setText(symbole);
        symboleEtat.setAccessibleText(nature);
        etat.setAccessibleText(texte.isBlank() ? nature : nature + " : " + texte);
        indicateurChargement.setVisible(chargement);
        indicateurChargement.setManaged(chargement);
        if (chargement || "etat-erreur".equals(classe) || "etat-succes".equals(classe)) {
            javafx.application.Platform.runLater(this::rendreEtatVisible);
        }
    }

    private static void actualiserPresentationReseau(Label etiquette, String message) {
        String texte = message == null ? "" : message;
        String minuscules = texte.toLowerCase(java.util.Locale.ROOT);
        String classe;
        String nature;
        if (texte.endsWith("…")) {
            classe = "etat-chargement";
            nature = "Recherche réseau en cours";
        } else if (minuscules.startsWith("plateforme sélectionnée")
                || minuscules.startsWith("adresse manuelle conservée")
                || minuscules.startsWith("windows gère")) {
            classe = "etat-succes";
            nature = "Plateforme prête";
        } else if (minuscules.startsWith("aucun serveur") || minuscules.contains("impossible")) {
            classe = "etat-erreur";
            nature = "Plateforme introuvable";
        } else if (minuscules.startsWith("plusieurs plateformes")
                || minuscules.startsWith("ouvrez les paramètres")) {
            classe = "etat-avertissement";
            nature = "Choix réseau à vérifier";
        } else {
            classe = "etat-information";
            nature = "État du réseau";
        }
        etiquette.getStyleClass().removeAll("etat-information", "etat-chargement",
                "etat-succes", "etat-avertissement", "etat-erreur");
        etiquette.getStyleClass().add(classe);
        etiquette.setAccessibleText(texte.isBlank() ? nature : nature + " : " + texte);
    }

    private void rendreEtatVisible() {
        if (defilementConnexion == null || bandeauEtat.getScene() == null) {
            return;
        }
        javafx.scene.Node contenu = defilementConnexion.getContent();
        if (contenu == null || contenu.getScene() == null) {
            return;
        }
        double hauteurContenu = contenu.getBoundsInLocal().getHeight();
        double hauteurVisible = defilementConnexion.getViewportBounds().getHeight();
        double defilable = hauteurContenu - hauteurVisible;
        if (defilable <= 0) {
            return;
        }
        double hautBandeau = bandeauEtat.localToScene(0, 0).getY()
                - contenu.localToScene(0, 0).getY();
        defilementConnexion.setVvalue(Math.max(0, Math.min(1, (hautBandeau - 16) / defilable)));
    }

    /** Écran d'accueil du rôle : c'est le seul endroit où le rôle choisit une destination. */
    public static String ecranDuRole(Session.Role role) {
        return switch (role) {
            case ENSEIGNANT -> Router.RESULTATS;
            case ADMINISTRATEUR -> Router.COMPTES;
            default -> Router.TABLEAU_BORD;
        };
    }

    private String ecranDuRole() {
        return ecranDuRole(role);
    }

    private void seConnecter() {
        if (connecter.isDisabled()) {
            return; // Entrée ne doit pas lancer une seconde requête pendant le traitement.
        }
        if (modeActivation) {
            activerCompte();
            return;
        }
        if (modeInscription) {
            sInscrire();
            return;
        }
        if (attenteCodeConnexion) {
            confirmerConnexion();
            return;
        }
        String adresse = adresseServeur.getText();
        if (adresse == null || adresse.isBlank()) {
            etat.setText("Attendez la détection de la plateforme, cliquez sur Réessayer ou utilisez les options avancées.");
            return;
        }
        String identifiant = email.getText();
        char[] secret = motDePasse.getText().toCharArray();
        if (identifiant == null || identifiant.isBlank() || secret.length == 0) {
            java.util.Arrays.fill(secret, '\0');
            if (identifiant == null || identifiant.isBlank()) {
                etat.setText("Saisissez votre adresse e-mail."); email.requestFocus();
            } else {
                etat.setText("Saisissez votre mot de passe."); motDePasse.requestFocus();
            }
            return;
        }
        motDePasse.clear();
        activation.setDisable(true);
        connecter.setDisable(true);
        inscription.setDisable(true);
        email.setDisable(true);
        motDePasse.setDisable(true);
        adresseServeur.setDisable(true);
        boolean utiliserConfiance = memoriserAppareil.isSelected();
        memoriserAppareil.setDisable(true);
        oublierAppareil.setDisable(true);
        motDePasseOublie.setDisable(true);
        etat.setText("Connexion au serveur central…");
        TaskRunner.run(() -> {
            try {
                String hote = ClientReseau.choisirHote(adresse, IdentitePoste.port());
                int port = portHttpsPour(hote);
                var confiance = utiliserConfiance
                        ? MemoireAppareilConfiance.lire(identifiant, role)
                        : java.util.Optional.<MemoireAppareilConfiance.Confiance>empty();
                var debut = ClientAuthentificationHttps.commencerConnexion(
                        hote, port, identifiant, secret,
                        confiance.map(MemoireAppareilConfiance.Confiance::jeton).orElse(null));
                if (!debut.codeRequis()) {
                    return new ResultatDebutConnexion(hote, port,
                            preparerSession(debut.session(), hote, false), null,
                            confiance.isPresent());
                }
                return new ResultatDebutConnexion(hote, port, null, debut.challenge(),
                        confiance.isPresent());
            } finally {
                java.util.Arrays.fill(secret, '\0');
            }
        }, demande -> {
            mascottes.reagirAuthentification(true);
            if (demande.sessionDirecte() != null) {
                terminerConnexion(demande.sessionDirecte());
                return;
            }
            if (demande.confianceEnvoyee()) {
                // L'ancien jeton est expiré/révoqué ; la case reste cochée afin que
                // le code sur le point d'être validé ouvre une nouvelle fenêtre de 48 h.
                MemoireAppareilConfiance.oublier(identifiant, role);
            }
            hoteServeur = demande.hote();
            portChallenge = demande.port();
            identifiantChallenge = demande.challenge().identifiant();
            attenteCodeConnexion = true;
            prochainCodeConnexion=java.time.Instant.now().plusSeconds(60);
            renvoyerConnexion.setVisible(true);renvoyerConnexion.setManaged(true);renvoyerConnexion.setDisable(true);
            delaiCodeConnexion.playFromStart();
            codeConnexion.setVisible(true);
            codeConnexion.setManaged(true);
            etiquetteCodeConnexion.setVisible(true);
            etiquetteCodeConnexion.setManaged(true);
            connecter.setText("Valider le code");
            inscription.setText("Changer d’adresse / Annuler");
            inscription.setVisible(true);
            inscription.setManaged(true);
            oublierAppareil.setVisible(false);
            oublierAppareil.setManaged(false);
            motDePasseOublie.setVisible(false);
            motDePasseOublie.setManaged(false);
            definirChampsActifs(true);
            adresseServeur.setDisable(true);
            email.setDisable(true);
            motDePasse.setDisable(true);
            codeConnexion.setDisable(false);
            etat.setText(demande.challenge().message() + " Saisissez-le pour terminer la connexion.");
            codeConnexion.requestFocus();
        }, erreur -> {
            definirChampsActifs(true);
            signalerRefusIdentifiants(erreur);
            etat.setText(erreur instanceof ClientReseau.ErreurReseau
                    || erreur instanceof ClientAuthentificationHttps.ErreurAuthentification
                    ? erreur.getMessage()
                    : "Connexion impossible : " + erreur.getMessage());
            email.requestFocus();
        });
    }

    private void renvoyerCodeConnexion() {
        if(!attenteCodeConnexion || connecter.isDisabled() || java.time.Instant.now().isBefore(prochainCodeConnexion))return;
        String identifiant=email.getText().strip();
        Dialog<ButtonType> verification=new Dialog<>();
        verification.initOwner(getScene().getWindow());verification.setTitle("Confirmer le renvoi du code");
        verification.setHeaderText("Pour votre sécurité, confirmez votre mot de passe.");
        PasswordField motDePasseRenvoi=new PasswordField();motDePasseRenvoi.setAccessibleText("Mot de passe pour renvoyer le code de connexion");
        verification.getDialogPane().setContent(ChampSecret.envelopper(motDePasseRenvoi));
        verification.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        verification.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(motDePasseRenvoi.textProperty().isEmpty());
        Dialogue.appliquerTheme(verification.getDialogPane(),getScene().getWindow());
        if(verification.showAndWait().filter(ButtonType.OK::equals).isEmpty()){motDePasseRenvoi.clear();return;}
        char[] secret=motDePasseRenvoi.getText().toCharArray();motDePasseRenvoi.clear();
        String hote=hoteServeur;int port=portChallenge;
        connecter.setDisable(true);inscription.setDisable(true);codeConnexion.setDisable(true);renvoyerConnexion.setDisable(true);
        etat.setText("Envoi d’un nouveau code de connexion à "+identifiant.replaceFirst("(^.).*(@.*$)","$1***$2")+"…");
        TaskRunner.run(() -> {
            try {return ClientAuthentificationHttps.demanderCodeConnexion(hote,port,identifiant,secret);}
            finally {java.util.Arrays.fill(secret,'\0');}
        },challenge -> {
            identifiantChallenge=challenge.identifiant();
            prochainCodeConnexion=java.time.Instant.now().plusSeconds(60);
            connecter.setDisable(false);inscription.setDisable(false);codeConnexion.setDisable(false);codeConnexion.clear();
            etat.setText(challenge.message()+" Utilisez le dernier code de connexion reçu (six chiffres), pas le PIN d’activation.");codeConnexion.requestFocus();
        },erreur -> {
            prochainCodeConnexion=java.time.Instant.now().plusSeconds(60);
            connecter.setDisable(false);inscription.setDisable(false);codeConnexion.setDisable(false);
            etat.setText("Nouvel envoi non confirmé. Le précédent code peut ne plus être valable. Patientez avant de réessayer ou changez d’adresse. "+erreur.getMessage());codeConnexion.requestFocus();
        });
    }

    private void confirmerConnexion() {
        String code = codeConnexion.getText();
        if (code == null || !code.strip().matches("[0-9]{6}")) {
            etat.setText("Saisissez le code de sécurité à six chiffres reçu par e-mail.");
            return;
        }
        boolean memoriser = memoriserAppareil.isSelected();
        activation.setDisable(true);
        connecter.setDisable(true);
        inscription.setDisable(true);
        codeConnexion.setDisable(true);
        memoriserAppareil.setDisable(true);
        oublierAppareil.setDisable(true);
        etat.setText("Vérification du code de sécurité…");
        TaskRunner.run(() -> {
            ClientAuthentificationHttps session = ClientAuthentificationHttps.confirmerCodeConnexion(
                    hoteServeur, portChallenge,
                    identifiantChallenge, code.strip(), memoriser, IdentitePoste.libelle());
            return preparerSession(session, hoteServeur, true);
        }, session -> {
            mascottes.reagirAuthentification(true);
            terminerConnexion(session);
        }, erreur -> {
            signalerRefusIdentifiants(erreur);
            inscription.setDisable(false);
            memoriserAppareil.setDisable(false);
            oublierAppareil.setDisable(false);
            if (erreur instanceof CodeConsommeException) {
                attenteCodeConnexion = false;
                identifiantChallenge = null;
                hoteServeur = null;
                actualiserModeInscription();
                definirChampsActifs(true);
                codeConnexion.clear();
                etat.setText(erreur.getMessage() + " Recommencez la connexion pour recevoir un nouveau code.");
                motDePasse.requestFocus();
                return;
            }
            connecter.setDisable(false);
            codeConnexion.setDisable(false);
            codeConnexion.clear();
            etat.setText(erreur instanceof ClientReseau.ErreurReseau
                    || erreur instanceof ClientAuthentificationHttps.ErreurAuthentification
                    ? erreur.getMessage()
                    : "Connexion impossible : " + erreur.getMessage());
            codeConnexion.requestFocus();
        });
    }

    private void signalerRefusIdentifiants(Throwable erreur){
        // Une panne réseau, une erreur TLS ou serveur ne signifie pas « mauvais mot de passe ».
        if(erreur instanceof ClientAuthentificationHttps.ErreurAuthentification refus && refus.codeHttp()==401)
            mascottes.reagirAuthentification(false);
    }

    /** Le code a été consommé : une nouvelle authentification est nécessaire. */
    private static final class CodeConsommeException extends RuntimeException {
        private CodeConsommeException(String message) {
            super(message);
        }
    }

    private ClientAuthentificationHttps preparerSession(ClientAuthentificationHttps session,
            String hote, boolean apresCode) {
        if (session.compte().role() != role) {
            String message = "Ce compte est associé au rôle « "
                    + session.compte().role().label() + " », pas au rôle « "
                    + role.label() + " » de ce poste.";
            session.close();
            if (apresCode) {
                throw new CodeConsommeException(message);
            }
            throw new ClientAuthentificationHttps.ErreurAuthentification(message);
        }
        try {
            Reseau.connecter(hote + ":" + IdentitePoste.port(), role);
            return session;
        } catch (RuntimeException ex) {
            session.close();
            if (apresCode) {
                throw new CodeConsommeException(ex.getMessage());
            }
            throw ex;
        }
    }

    private void terminerConnexion(ClientAuthentificationHttps session) {
        delaiCodeConnexion.stop();
        session.appareilConfiance().ifPresent(confiance -> MemoireAppareilConfiance.ecrire(
                session.compte().email(), role, confiance.jeton(), confiance.expireLe()));
        Reseau.installerAuthentification(session);
        Session.setRole(session.compte().role());
        router.go(ecranDuRole());
    }

    private void commencerReinitialisation() {
        String adresse = adresseServeur.getText();
        String identifiant = email.getText() == null ? "" : email.getText().strip();
        if (adresse == null || adresse.isBlank() || identifiant.isBlank()) {
            etat.setText("Saisissez votre e-mail et vérifiez la connexion au serveur PC1.");
            return;
        }
        var dialogue = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
        if (getScene() != null && getScene().getWindow() != null) dialogue.initOwner(getScene().getWindow());
        dialogue.setTitle("Mot de passe oublié");
        dialogue.setHeaderText("Réinitialiser le mot de passe");
        dialogue.setContentText("Demandez un code par e-mail ou saisissez un code déjà reçu pour " + identifiant + ".");
        var demander = new javafx.scene.control.ButtonType("Envoyer un code");
        var saisir = new javafx.scene.control.ButtonType("J’ai déjà un code");
        dialogue.getButtonTypes().setAll(demander, saisir, javafx.scene.control.ButtonType.CANCEL);
        var choix = dialogue.showAndWait();
        if (choix.isEmpty() || choix.get() == javafx.scene.control.ButtonType.CANCEL) return;
        if (choix.get() == saisir) { saisirCodeReinitialisation(adresse, identifiant); return; }
        definirChampsActifs(false);
        etat.setText("Envoi du code par PC1… Veuillez patienter (jusqu’à 90 secondes).");
        TaskRunner.run(() -> {
            String hote = ClientReseau.choisirHote(adresse, IdentitePoste.port());
            ClientAuthentificationHttps.demanderReinitialisation(hote, portHttpsPour(hote), identifiant);
            return true;
        }, ok -> {
            definirChampsActifs(true);
            etat.setText("Si le compte est éligible, le code a été transmis au serveur e-mail. Vérifiez aussi les courriers indésirables.");
            saisirCodeReinitialisation(adresse, identifiant);
        }, erreur -> {
            definirChampsActifs(true);
            etat.setText("Demande impossible : " + erreur.getMessage());
        });
    }

    private void saisirCodeReinitialisation(String adresse, String identifiant) {
        javafx.scene.control.Dialog<Void> dialogue = new javafx.scene.control.Dialog<>();
        if (getScene() != null && getScene().getWindow() != null) dialogue.initOwner(getScene().getWindow());
        dialogue.setTitle("Réinitialiser mon mot de passe");
        String destination = identifiant.replaceFirst("(^.).*(@.*$)", "$1***$2");
        dialogue.setHeaderText("Code de réinitialisation envoyé à " + destination);
        TextField code = new TextField(); code.setPromptText("Code à 8 chiffres");
        code.setAccessibleText("Code de réinitialisation du mot de passe, huit chiffres, valable dix minutes");
        PasswordField secret = new PasswordField(); secret.setPromptText("Nouveau mot de passe");
        secret.setAccessibleText("Nouveau mot de passe");
        PasswordField confirmation = new PasswordField(); confirmation.setPromptText("Confirmer le mot de passe");
        confirmation.setAccessibleText("Confirmation du nouveau mot de passe");
        Label message = new Label("Utilisez le code de réinitialisation, valable 10 minutes. Ce n’est ni le PIN d’activation ni le code de connexion.");
        message.setWrapText(true);
        message.setFocusTraversable(true);
        Label exigences = new Label("Au moins 12 caractères. Évitez un mot de passe déjà utilisé.");
        exigences.setWrapText(true);
        secret.textProperty().addListener((o, avant, texte) -> {
            int caracteres = texte.codePointCount(0, texte.length());
            exigences.setText(caracteres + " caractère(s) sur 12 minimum. "
                    + (texte.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                    ? "Trop long : certains caractères accentués ou symboles occupent plus de place. Raccourcissez le mot de passe."
                    : "La confirmation doit être identique."));
        });
        var contenu = new VBox(10, message, new Label("Code reçu par e-mail"), code,
                new Label("Nouveau mot de passe"), ChampSecret.envelopper(secret), exigences,
                new Label("Confirmation"), ChampSecret.envelopper(confirmation));
        dialogue.getDialogPane().setContent(contenu);
        var validerType = new javafx.scene.control.ButtonType("Modifier le mot de passe", javafx.scene.control.ButtonBar.ButtonData.OTHER);
        var renvoyerType = new javafx.scene.control.ButtonType("Renvoyer le code", javafx.scene.control.ButtonBar.ButtonData.OTHER);
        dialogue.getDialogPane().getButtonTypes().addAll(validerType, renvoyerType, javafx.scene.control.ButtonType.CANCEL);
        Dialogue.appliquerTheme(dialogue.getDialogPane(), getScene() == null ? null : getScene().getWindow());
        Button valider = (Button) dialogue.getDialogPane().lookupButton(validerType);
        Button renvoyer = (Button) dialogue.getDialogPane().lookupButton(renvoyerType);
        boolean[] occupe = {false};
        int[] attente = {0};
        javafx.animation.Timeline delai = new javafx.animation.Timeline(new javafx.animation.KeyFrame(
                javafx.util.Duration.seconds(1), e -> {
                    if (attente[0] > 0) attente[0]--;
                    renvoyer.setText(attente[0] > 0 ? "Renvoyer dans " + attente[0] + " s" : "Renvoyer le code");
                    renvoyer.setDisable(occupe[0] || attente[0] > 0);
                }));
        delai.setCycleCount(javafx.animation.Animation.INDEFINITE);
        Runnable reactiver = () -> {
            occupe[0] = false;
            contenu.setDisable(false); valider.setDisable(false);
            renvoyer.setDisable(attente[0] > 0);
        };
        dialogue.setOnCloseRequest(e -> { if (occupe[0]) e.consume(); });
        dialogue.setOnHidden(e -> { delai.stop(); secret.clear(); confirmation.clear(); code.clear(); });
        renvoyer.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            e.consume();
            if (occupe[0] || attente[0] > 0) return;
            occupe[0] = true; contenu.setDisable(true); valider.setDisable(true); renvoyer.setDisable(true);
            message.setText("Demande d’un nouveau code pour " + destination + "… Veuillez patienter.");
            TaskRunner.run(() -> {
                String hote = ClientReseau.choisirHote(adresse, IdentitePoste.port());
                ClientAuthentificationHttps.demanderReinitialisation(hote, portHttpsPour(hote), identifiant);
                return true;
            }, ok -> {
                attente[0] = 60; delai.playFromStart(); reactiver.run();
                message.setText("Si le compte est éligible, un nouveau code a été envoyé à " + destination
                        + ". Utilisez le dernier reçu, valable 10 minutes. Vérifiez les indésirables.");
                code.clear(); code.requestFocus();
            }, erreur -> {
                reactiver.run();
                message.setText("Nouvel envoi non confirmé. Votre saisie est conservée. Réessayez ou demandez de l’aide au responsable de la plateforme. " + erreur.getMessage());
            });
        });
        valider.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            e.consume();
            if (occupe[0]) return;
            if (!code.getText().strip().matches("[0-9]{8}")) {
                message.setText("Code attendu : exactement 8 chiffres. Vous pouvez coller le code reçu."); code.requestFocus(); return;
            }
            String valeur = secret.getText();
            if (valeur.codePointCount(0, valeur.length()) < 12) {
                message.setText("Le nouveau mot de passe doit contenir au moins 12 caractères."); secret.requestFocus(); return;
            }
            if (valeur.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
                message.setText("Mot de passe trop long : raccourcissez-le, notamment s’il contient beaucoup de symboles."); secret.requestFocus(); return;
            }
            if (!valeur.equals(confirmation.getText())) {
                message.setText("La confirmation ne correspond pas au nouveau mot de passe."); confirmation.requestFocus(); return;
            }
            char[] nouveau = valeur.toCharArray();
            String codeSaisi = code.getText().strip();
            occupe[0] = true; contenu.setDisable(true); valider.setDisable(true); renvoyer.setDisable(true);
            message.setText("Modification du mot de passe en cours…");
            TaskRunner.run(() -> {
                try {
                    String hote = ClientReseau.choisirHote(adresse, IdentitePoste.port());
                    ClientAuthentificationHttps.confirmerReinitialisation(hote, portHttpsPour(hote), identifiant, codeSaisi, nouveau);
                    return true;
                } finally { java.util.Arrays.fill(nouveau, '\0'); }
            }, ok -> {
                occupe[0] = false;
                MemoireAppareilConfiance.oublier(identifiant, role);
                email.setText(identifiant); motDePasse.clear(); memoriserAppareil.setSelected(false);
                dialogue.close();
                etat.setText("Mot de passe modifié. Connectez-vous avec le nouveau mot de passe.");
                motDePasse.requestFocus();
            }, erreur -> {
                reactiver.run();
                message.setText("Modification non confirmée. Vérifiez le code et son expiration ou demandez un nouveau code. Vos champs sont conservés. " + erreur.getMessage());
                code.requestFocus();
            });
        });
        dialogue.setOnShown(e -> code.requestFocus());
        dialogue.showAndWait();
    }

    private void oublierAppareilConfiance() {
        if (modeActivation || modeInscription || attenteCodeConnexion) {
            return;
        }
        String identifiant = email.getText();
        if (identifiant == null || identifiant.isBlank()) {
            etat.setText("Saisissez d'abord l'adresse e-mail du compte dont ce poste doit être oublié.");
            email.requestFocus();
            return;
        }
        var confiance = MemoireAppareilConfiance.lire(identifiant, role);
        var suppression = MemoireAppareilConfiance.oublier(identifiant, role);
        boolean localSupprime = suppression != MemoireAppareilConfiance.ResultatOubli.ECHEC;
        memoriserAppareil.setSelected(false);
        if (confiance.isEmpty()) {
            if (!localSupprime) {
                etat.setText("Impossible de lire ou supprimer le poste de confiance local. "
                        + "Vérifiez les permissions du profil et réessayez ; la révocation sur PC1 n'est pas confirmée.");
            } else if (suppression == MemoireAppareilConfiance.ResultatOubli.SUPPRIME) {
                etat.setText("Fichier de confiance local supprimé, mais son jeton était illisible ou expiré : "
                        + "la révocation sur PC1 n'a pas pu être confirmée.");
            } else {
                etat.setText("Aucun poste de confiance n'est enregistré localement pour ce compte.");
            }
            return;
        }
        String adresse = adresseServeur.getText();
        if (adresse == null || adresse.isBlank()) {
            etat.setText(localSupprime
                    ? "Poste oublié sur cet ordinateur, mais la révocation sur PC1 n'est pas confirmée. "
                            + "Le jeton serveur expirera au plus tard après 48 heures."
                    : "Impossible de supprimer le jeton local et aucune adresse de PC1 n'est disponible. "
                            + "Vérifiez les permissions du profil et la connexion, puis réessayez.");
            return;
        }
        String jeton = confiance.get().jeton();
        definirChampsActifs(false);
        etat.setText("Oubli du poste de confiance…");
        TaskRunner.run(() -> {
            String hote = ClientReseau.choisirHote(adresse, IdentitePoste.port());
            ClientAuthentificationHttps.oublierAppareilConfiance(
                    hote, portHttpsPour(hote), jeton);
            return true;
        }, ok -> {
            definirChampsActifs(true);
            etat.setText(localSupprime
                    ? "Poste de confiance oublié. Un code e-mail sera demandé à la prochaine connexion."
                    : "Poste révoqué sur PC1, mais le fichier local n'a pas pu être supprimé. "
                            + "Vérifiez les permissions du profil ; un code e-mail sera demandé à la prochaine connexion.");
        }, erreur -> {
            definirChampsActifs(true);
            etat.setText(localSupprime
                    ? "Poste oublié sur cet ordinateur, mais la révocation n'a pas pu être "
                            + "confirmée par le serveur. Le jeton expirera au plus tard après 48 heures."
                    : "Impossible de supprimer le jeton local et la révocation sur PC1 n'a pas été confirmée. "
                            + "Vérifiez les permissions et la connexion, puis réessayez.");
        });
    }

    private void activerCompte() {
        String adresse = adresseServeur.getText();
        if (adresse == null || adresse.isBlank()) {
            etat.setText("Attendez la détection de la plateforme, cliquez sur Réessayer ou utilisez les options avancées.");
            return;
        }
        String emailSaisi = email.getText().strip();
        String pin = codeInvitation.getText().strip();
        if (emailSaisi.isBlank() || !pin.matches("[0-9]{8}")) {
            etat.setText("Saisissez votre e-mail et le PIN d'activation à 8 chiffres reçu après acceptation. Ce n’est pas le code de connexion à 6 chiffres.");
            if(emailSaisi.isBlank())email.requestFocus();else codeInvitation.requestFocus();
            return;
        }
        definirChampsActifs(false);
        etat.setText("Activation du compte…");
        TaskRunner.run(() -> {
            String hote = ClientReseau.choisirHote(adresse, IdentitePoste.port());
            ClientAuthentificationHttps.activerCompte(hote, portHttpsPour(hote),
                    emailSaisi, pin, role);
            return true;
        }, resultat -> {
            modeActivation = false;
            codeInvitation.clear();
            definirChampsActifs(true);
            actualiserModeInscription();
            etat.setText("Compte activé. Connectez-vous avec votre e-mail et votre mot de passe.");
            motDePasse.requestFocus();
        }, erreur -> {
            definirChampsActifs(true);
            etat.setText("Activation non confirmée : "+erreur.getMessage()+" Vérifiez l’adresse et le PIN à 8 chiffres. S’il a expiré, demandez un nouveau PIN à l’administrateur ; seul le dernier reçu est utilisable.");
            codeInvitation.requestFocus();
        });
    }

    private void sInscrire() {
        String adresse = adresseServeur.getText();
        if (adresse == null || adresse.isBlank()) {
            etat.setText("Attendez la détection de la plateforme, cliquez sur Réessayer ou utilisez les options avancées.");
            return;
        }
        String nomSaisi = nom.getText();
        String emailSaisi = email.getText();
        char[] secret = motDePasse.getText().toCharArray();
        char[] confirmation = confirmationMotDePasse.getText().toCharArray();
        motDePasse.clear();
        confirmationMotDePasse.clear();
        if (nomSaisi == null || nomSaisi.isBlank() || emailSaisi == null || emailSaisi.isBlank()) {
            java.util.Arrays.fill(secret, '\0');
            java.util.Arrays.fill(confirmation, '\0');
            etat.setText("Le nom et l'e-mail sont obligatoires.");
            return;
        }
        if (!java.util.Arrays.equals(secret, confirmation)) {
            java.util.Arrays.fill(secret, '\0');
            java.util.Arrays.fill(confirmation, '\0');
            etat.setText("Les mots de passe ne correspondent pas.");
            return;
        }
        java.util.Arrays.fill(confirmation, '\0');
        int octetsUtf8 = java.nio.charset.StandardCharsets.UTF_8
                .encode(java.nio.CharBuffer.wrap(secret)).remaining();
        if (Character.codePointCount(secret, 0, secret.length) < 12 || octetsUtf8 > 72) {
            java.util.Arrays.fill(secret, '\0');
            etat.setText("Le mot de passe doit contenir au moins 12 caractères et au plus 72 octets UTF-8.");
            return;
        }
        activation.setDisable(true);
        connecter.setDisable(true);
        inscription.setDisable(true);
        codeInvitation.setDisable(true);
        nom.setDisable(true);
        email.setDisable(true);
        motDePasse.setDisable(true);
        confirmationMotDePasse.setDisable(true);
        adresseServeur.setDisable(true);
        etat.setText("Envoi de la demande au serveur central…");
        TaskRunner.run(() -> {
            try {
                String hote = ClientReseau.choisirHote(adresse, IdentitePoste.port());
                return ClientAuthentificationHttps.inscrireCompte(
                        hote, portHttpsPour(hote),
                        nomSaisi, emailSaisi, secret, role);
            } finally {
                java.util.Arrays.fill(secret, '\0');
            }
        }, compte -> {
            definirChampsActifs(true);
            modeInscription = false;
            email.setText(compte.email());
            codeInvitation.clear();
            actualiserModeInscription();
            etat.setText(compte.message() != null && !compte.message().isBlank()
                    ? compte.message()
                    : "Demande de compte " + role.label()
                            + " envoyée. Elle doit être traitée avant votre première connexion.");
        }, erreur -> {
            definirChampsActifs(true);
            etat.setText(erreur instanceof ClientReseau.ErreurReseau
                    || erreur instanceof ClientAuthentificationHttps.ErreurAuthentification
                    ? erreur.getMessage()
                    : "Inscription impossible : " + erreur.getMessage());
        });
    }

    private void actualiserModeInscription() {
        titreFormulaire.setText(modeInscription ? "Demander un compte " + role.label().toLowerCase(java.util.Locale.FRENCH)
                : modeActivation ? "Activer mon compte" : "Connexion");
        sousTitreFormulaire.setText(modeInscription ? "Demande → acceptation → activation par e-mail. L’accès à une formation se demande ensuite."
                : modeActivation ? "Après acceptation, utilisez le dernier PIN à 8 chiffres (valable 48 h). PIN absent ou expiré ? Demandez son renvoi à l’administrateur. Le code de connexion à 6 chiffres est une autre étape."
                : "Retrouvez votre espace d'apprentissage.");
        inscription.setVisible(role != Session.Role.ADMINISTRATEUR || attenteCodeConnexion || modeActivation);
        inscription.setManaged(inscription.isVisible());
        etiquetteInvitation.setVisible(modeActivation);
        etiquetteInvitation.setManaged(modeActivation);
        codeInvitation.setVisible(modeActivation);
        codeInvitation.setManaged(modeActivation);
        motDePasse.setVisible(!modeActivation);
        motDePasse.setManaged(!modeActivation);
        etiquetteMotDePasse.setVisible(!modeActivation);
        etiquetteMotDePasse.setManaged(!modeActivation);
        activation.setText(modeActivation ? "Retour à la connexion" : "Activer avec le PIN");
        // Le lien d'inscription devient déjà « Retour à la connexion » en mode activation.
        activation.setVisible(!modeActivation);
        activation.setManaged(activation.isVisible());
        nom.setVisible(modeInscription);
        nom.setManaged(modeInscription);
        etiquetteNom.setVisible(modeInscription);
        etiquetteNom.setManaged(modeInscription);
        confirmationMotDePasse.setVisible(modeInscription);
        confirmationMotDePasse.setManaged(modeInscription);
        etiquetteConfirmation.setVisible(modeInscription);
        etiquetteConfirmation.setManaged(modeInscription);
        etiquetteCodeConnexion.setVisible(attenteCodeConnexion && !modeInscription);
        etiquetteCodeConnexion.setManaged(attenteCodeConnexion && !modeInscription);
        codeConnexion.setVisible(attenteCodeConnexion && !modeInscription);
        codeConnexion.setManaged(attenteCodeConnexion && !modeInscription);
        renvoyerConnexion.setVisible(attenteCodeConnexion && !modeInscription && !modeActivation);
        renvoyerConnexion.setManaged(renvoyerConnexion.isVisible());
        if (!attenteCodeConnexion) delaiCodeConnexion.stop();
        boolean connexionCompte = !modeActivation && !modeInscription;
        memoriserAppareil.setVisible(connexionCompte);
        memoriserAppareil.setManaged(connexionCompte);
        oublierAppareil.setVisible(connexionCompte && !attenteCodeConnexion);
        oublierAppareil.setManaged(connexionCompte && !attenteCodeConnexion);
        motDePasseOublie.setVisible(connexionCompte && !attenteCodeConnexion);
        motDePasseOublie.setManaged(motDePasseOublie.isVisible());
        inscription.setText(modeActivation ? "Retour à la connexion" : modeInscription ? "J'ai déjà un compte" : "Créer un compte");
        if (attenteCodeConnexion) {
            inscription.setText("Changer d’adresse / Annuler");
        }
        connecter.setText(modeActivation ? "Activer mon compte" : modeInscription ? "Envoyer ma demande"
                : attenteCodeConnexion ? "Valider le code" : "Se connecter");
        connecter.setDefaultButton(true);
        etat.setText(modeActivation ? "Après acceptation : saisissez votre e-mail et le PIN reçu (48 heures)." : modeInscription
                ? "Votre demande sera traitée selon la politique du serveur : pré-acceptation possible pour certains apprenants, sinon décision d'un administrateur."
                : "version " + fr.ihm2026.core.Config.VERSION + " · poste " + IdentitePoste.nom()
                        + " · rôle fixé : " + role.label());
    }

    private void definirChampsActifs(boolean actifs) {
        adresseServeur.setDisable(!actifs);
        connecter.setDisable(!actifs);
        inscription.setDisable(!actifs);
        activation.setDisable(!actifs || attenteCodeConnexion);
        codeInvitation.setDisable(!actifs);
        nom.setDisable(!actifs);
        email.setDisable(!actifs);
        motDePasse.setDisable(!actifs);
        confirmationMotDePasse.setDisable(!actifs);
        codeConnexion.setDisable(!actifs);
        memoriserAppareil.setDisable(!actifs);
        oublierAppareil.setDisable(!actifs);
        motDePasseOublie.setDisable(!actifs);
        inscription.setDisable(!actifs);
    }

    private record ResultatDebutConnexion(String hote, int port,
            ClientAuthentificationHttps sessionDirecte,
            ClientAuthentificationHttps.ChallengeConnexion challenge,
            boolean confianceEnvoyee) {
    }

    /** Résumé affiché après coup par d'autres écrans : « PC3 → 192.168.1.10:7777 (3 postes) ». */
    public static String resume(EtatReseau.Sante sante) {
        if (sante == null) {
            return "hors ligne";
        }
        return Reseau.adresseProposee() + " · " + sante.postes() + " poste(s) · version "
                + sante.version();
    }
}
