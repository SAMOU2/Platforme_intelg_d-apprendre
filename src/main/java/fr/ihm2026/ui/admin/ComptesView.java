package fr.ihm2026.ui.admin;

import fr.ihm2026.api.service.AdminApi;
import fr.ihm2026.api.service.ClientAuthentificationHttps;
import fr.ihm2026.core.Session;
import fr.ihm2026.core.TaskRunner;
import fr.ihm2026.model.UtilisateurVM;
import fr.ihm2026.ui.commun.Dialogue;
import fr.ihm2026.ui.commun.EnteteVue;
import fr.ihm2026.ui.commun.EtatVide;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.TitledPane;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** AD1 — administrer les comptes et les rôles (un seul rôle par compte, confirmation avant suppression). */
public class ComptesView extends BorderPane {

    private static final int TAILLE_PAGE = 50;

    private boolean operationCompteEnCours;
    private final TableView<UtilisateurVM> table =
            new TableView<>(FXCollections.observableArrayList());
    private final Label resumeInscriptions = new Label("Chargement des comptes…");
    private final TextField recherche = new TextField();
    private final TextField domaine = new TextField();
    private final ComboBox<String> filtreStatut = new ComboBox<>();
    private final ComboBox<String> filtreRole = new ComboBox<>();
    private final ComboBox<String> filtreActif = new ComboBox<>();
    private final Label etatPagination = new Label();
    private final Button pagePrecedente = new Button("Page précédente");
    private final Button pageSuivante = new Button("Page suivante");
    private final Button accepterLot = new Button("Accepter la sélection");
    private final Button supprimerLot = new Button("Supprimer la sélection");
    private final Button refuserLot = new Button("Refuser la sélection");
    private final Label symboleEtatListe = new Label("ℹ");
    private final Label etatListe = new Label("Chargement des comptes…");
    private final ProgressIndicator indicateurListe = new ProgressIndicator();
    private final Button reessayerListe = new Button("↻ Réessayer");
    private final HBox bandeauEtatListe = new HBox(8, symboleEtatListe, etatListe,
            indicateurListe, reessayerListe);
    private final PauseTransition delaiRecherche = new PauseTransition(Duration.millis(400));
    private boolean chargementListeEnCours;
    private boolean rechargementListeEnAttente;
    private boolean reinitialisationFiltres;
    private final Set<String> emailsCoches = new LinkedHashSet<>();
    private int pageCourante = 1;
    private long totalComptesFiltres;

    public ComptesView() {
        getStyleClass().add("vue");
        setTop(new EnteteVue("Comptes et rôles",
                "Filtrez la file, contrôlez l'avis du bot, puis validez les demandes restantes."));

        // Les colonnes se partagent la largeur : plus de colonne vide en bout de tableau.
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.getStyleClass().add("table-comptes");
        table.setPlaceholder(new EtatVide("Chargement des comptes…"));

        TableColumn<UtilisateurVM, Boolean> cSelection = new TableColumn<>("Lot");
        cSelection.setPrefWidth(52);
        cSelection.setCellValueFactory(d -> new ReadOnlyBooleanWrapper(
                emailsCoches.contains(d.getValue().getEmail())));
        cSelection.setCellFactory(colonne -> new TableCell<>() {
            private final CheckBox caseCocher = new CheckBox();
            private UtilisateurVM compteCourant;

            {
                caseCocher.setOnAction(e -> {
                    if (compteCourant == null) {
                        return;
                    }
                    if (caseCocher.isSelected()) {
                        emailsCoches.add(compteCourant.getEmail());
                    } else {
                        emailsCoches.remove(compteCourant.getEmail());
                    }
                    actualiserBoutonsLot();
                });
            }

            @Override
            protected void updateItem(Boolean valeur, boolean vide) {
                super.updateItem(valeur, vide);
                compteCourant = vide || getTableRow() == null ? null : getTableRow().getItem();
                if (compteCourant == null) {
                    setGraphic(null);
                    return;
                }
                caseCocher.setSelected(emailsCoches.contains(compteCourant.getEmail()));
                caseCocher.setDisable(operationCompteEnCours);
                caseCocher.setAccessibleText(
                        "Sélectionner le compte de " + compteCourant.getEmail());
                setGraphic(caseCocher);
            }
        });

        TableColumn<UtilisateurVM, String> cNom = new TableColumn<>("Nom");
        cNom.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().getNom()));
        cNom.setPrefWidth(200);

        TableColumn<UtilisateurVM, String> cEmail = new TableColumn<>("E-mail");
        cEmail.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().getEmail()));
        cEmail.setPrefWidth(260);

        TableColumn<UtilisateurVM, String> cRole = new TableColumn<>("Rôle");
        cRole.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().getRole()));
        cRole.setPrefWidth(150);

        TableColumn<UtilisateurVM, String> cEtat = new TableColumn<>("État");
        cEtat.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().getEtatCompte()));
        cEtat.setPrefWidth(120);

        TableColumn<UtilisateurVM, String> cCreeLe = new TableColumn<>("Créé le");
        cCreeLe.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().getCreeLe()));
        cCreeLe.setPrefWidth(130);

        TableColumn<UtilisateurVM, String> cBot = new TableColumn<>("Avis du bot de tri");
        cBot.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().getAvisBot()));
        cBot.setPrefWidth(210);
        cBot.setCellFactory(colonne -> new TableCell<>() {
            @Override
            protected void updateItem(String valeur, boolean vide) {
                super.updateItem(valeur, vide);
                if (vide || valeur == null) {
                    setText(null);
                    setTooltip(null);
                    return;
                }
                setText(valeur);
                UtilisateurVM compte = getTableRow() == null ? null : getTableRow().getItem();
                setTooltip(compte == null || compte.getMotifBot().isBlank()
                        ? null
                        : new Tooltip(compte.getMotifBot()));
            }
        });

        table.getColumns().addAll(cSelection, cNom, cEmail, cRole, cEtat, cCreeLe, cBot);
        VBox.setVgrow(table, Priority.ALWAYS);

        bandeauEtatListe.getStyleClass().addAll("etat-formulaire", "etat-chargement");
        bandeauEtatListe.setId("comptes-bandeau-etat");
        bandeauEtatListe.setAlignment(Pos.CENTER_LEFT);
        bandeauEtatListe.setMaxWidth(Double.MAX_VALUE);
        symboleEtatListe.getStyleClass().add("etat-symbole");
        symboleEtatListe.setText("↻");
        symboleEtatListe.setFocusTraversable(false);
        symboleEtatListe.setAccessibleText("Chargement");
        etatListe.getStyleClass().add("etat-texte");
        etatListe.setWrapText(true);
        etatListe.setMaxWidth(Double.MAX_VALUE);
        etatListe.setFocusTraversable(true);
        etatListe.setAccessibleText("Chargement : chargement des comptes");
        etatListe.setAccessibleHelp("État du chargement de la liste des comptes.");
        HBox.setHgrow(etatListe, Priority.ALWAYS);
        indicateurListe.getStyleClass().add("indicateur-chargement");
        indicateurListe.setPrefSize(16, 16);
        indicateurListe.setAccessibleText("Chargement de la liste en cours");
        reessayerListe.setVisible(false);
        reessayerListe.setManaged(false);
        reessayerListe.setAccessibleText("Réessayer le chargement de la liste des comptes");
        reessayerListe.setOnAction(e -> chargerComptes());

        Label etiquetteRecherche = new Label("Recherche");
        etiquetteRecherche.setLabelFor(recherche);
        recherche.setPromptText("Nom ou e-mail");
        recherche.getStyleClass().add("champ");
        recherche.setAccessibleText("Rechercher un compte par nom ou e-mail");
        recherche.setOnAction(e -> appliquerFiltres());

        Label etiquetteDomaine = new Label("Domaine");
        etiquetteDomaine.setLabelFor(domaine);
        domaine.setPromptText("ex. univ.dz");
        domaine.getStyleClass().add("champ");
        domaine.setAccessibleText("Filtrer par domaine e-mail, par exemple univ.dz");
        domaine.setOnAction(e -> appliquerFiltres());

        Label etiquetteStatut = new Label("Statut");
        etiquetteStatut.setLabelFor(filtreStatut);
        filtreStatut.getItems().setAll("Tous les statuts", "En attente", "Acceptés", "Refusés");
        filtreStatut.setValue("Tous les statuts");
        filtreStatut.setAccessibleText("Filtrer par statut d'inscription");

        Label etiquetteRole = new Label("Rôle");
        etiquetteRole.setLabelFor(filtreRole);
        filtreRole.getItems().setAll("Tous les rôles", "Apprenant", "Enseignant", "Administrateur");
        filtreRole.setValue("Tous les rôles");
        filtreRole.setAccessibleText("Filtrer par rôle de compte");

        Label etiquetteActif = new Label("État");
        etiquetteActif.setLabelFor(filtreActif);
        filtreActif.getItems().setAll("Tous les états", "Actifs seulement", "Inactifs seulement");
        filtreActif.setValue("Tous les états");
        filtreActif.setAccessibleText("Filtrer par compte actif ou inactif");

        // Les listes déroulantes s'appliquent immédiatement ; la saisie attend
        // une courte pause pour éviter une requête serveur à chaque caractère.
        recherche.textProperty().addListener((obs, ancien, nouveau) -> planifierApplicationFiltres());
        domaine.textProperty().addListener((obs, ancien, nouveau) -> planifierApplicationFiltres());
        delaiRecherche.setOnFinished(e -> appliquerFiltres());
        sceneProperty().addListener((obs, ancienneScene, nouvelleScene) -> {
            if (nouvelleScene == null) delaiRecherche.stop();
        });
        filtreStatut.valueProperty().addListener((obs, ancien, nouveau) -> {
            if (!Objects.equals(ancien, nouveau)) appliquerFiltres();
        });
        filtreRole.valueProperty().addListener((obs, ancien, nouveau) -> {
            if (!Objects.equals(ancien, nouveau)) appliquerFiltres();
        });
        filtreActif.valueProperty().addListener((obs, ancien, nouveau) -> {
            if (!Objects.equals(ancien, nouveau)) appliquerFiltres();
        });

        Button filtrer = new Button("Filtrer");
        filtrer.getStyleClass().add("btn-primary");
        filtrer.setTooltip(new Tooltip("Appliquer maintenant les filtres et recharger la liste"));
        filtrer.setAccessibleText("Appliquer maintenant les filtres et recharger la liste");
        filtrer.setOnAction(e -> appliquerFiltres());
        Button boutonReinitialiserFiltres = new Button("Réinitialiser les filtres");
        boutonReinitialiserFiltres.setOnAction(e -> reinitialiserFiltres());
        FlowPane filtres = new FlowPane(8, 8, etiquetteRecherche, recherche,
                etiquetteDomaine, domaine, etiquetteStatut, filtreStatut,
                etiquetteRole, filtreRole, etiquetteActif, filtreActif,
                filtrer, boutonReinitialiserFiltres);
        filtres.getStyleClass().addAll("barre-actions", "barre-filtres");

        etatPagination.getStyleClass().add("texte-secondaire");
        etatPagination.setFocusTraversable(true);
        pagePrecedente.setDisable(true);
        pagePrecedente.setAccessibleText("Page précédente des comptes");
        pagePrecedente.setOnAction(e -> {
            if (pageCourante > 1) {
                pageCourante--;
                chargerComptes();
            }
        });
        pageSuivante.setDisable(true);
        pageSuivante.setAccessibleText("Page suivante des comptes");
        pageSuivante.setOnAction(e -> {
            if (pageCourante < nombrePages(totalComptesFiltres, TAILLE_PAGE)) {
                pageCourante++;
                chargerComptes();
            }
        });
        HBox pagination = new HBox(10, pagePrecedente, etatPagination, pageSuivante);
        pagination.getStyleClass().add("barre-actions");

        Button creer = new Button("Créer un compte");
        creer.getStyleClass().add("btn-primary");
        creer.setOnAction(e -> creerCompte());

        Button genererInvitation = new Button("Renvoyer le PIN d'activation");
        genererInvitation.setOnAction(e -> creerInvitation());

        Button desactiver = new Button("Désactiver");
        desactiver.setDisable(true);
        desactiver.setOnAction(e -> definirActif(false));

        Button activer = new Button("Activer");
        activer.setDisable(true);
        activer.setOnAction(e -> definirActif(true));
        Button accepter = new Button("Accepter");
        accepter.setDisable(true);
        accepter.getStyleClass().add("btn-primary");
        accepter.setOnAction(e -> deciderInscription(true));
        Button refuser = new Button("Refuser");
        refuser.setDisable(true);
        refuser.setOnAction(e -> deciderInscription(false));
        accepterLot.getStyleClass().add("btn-primary");
        accepterLot.setDisable(true);
        accepterLot.setAccessibleText("Accepter toutes les demandes cochées dans cette page");
        accepterLot.setOnAction(e -> deciderSelection(true));
        refuserLot.setDisable(true);
        refuserLot.setAccessibleText("Refuser toutes les demandes cochées dans cette page");
        refuserLot.setOnAction(e -> deciderSelection(false));
        supprimerLot.setDisable(true);
        supprimerLot.setAccessibleText("Supprimer définitivement les comptes cochés de cette page");
        supprimerLot.setOnAction(e -> supprimerSelection());
        table.getSelectionModel().selectedItemProperty().addListener((obs, ancienne, selection) -> {
            boolean enAttente = selection != null && selection.isEnAttente();
            accepter.setDisable(!enAttente);
            refuser.setDisable(!enAttente);
            boolean accepte = selection != null && "ACCEPTE".equals(selection.getStatutInscription());
            desactiver.setDisable(!accepte || !selection.isActif());
            activer.setDisable(!accepte || selection.isActif());
        });

        Button actualiser = new Button("Actualiser");
        actualiser.setOnAction(e -> actualiserComptes());
        Button journal=new Button("Journal des actions serveur");
        journal.setOnAction(e->{javafx.scene.control.Dialog<ButtonType> dialogue=new javafx.scene.control.Dialog<>();dialogue.initOwner(fenetre());dialogue.setTitle("Journal des comptes et actions serveur");
            dialogue.getDialogPane().setContent(new JournalComptesView());dialogue.getDialogPane().setPrefSize(950,650);dialogue.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);Dialogue.appliquerTheme(dialogue.getDialogPane(),fenetre());dialogue.setResizable(true);dialogue.showAndWait();});
        Button audit = new Button("Diagnostic IA");
        audit.setOnAction(e -> Dialogue.info(getScene().getWindow(), "Diagnostic IA de cette session",
                journalTexte()));

        FlowPane barre = new FlowPane(8, 8, creer, genererInvitation, accepter, refuser,
                accepterLot, refuserLot, activer, desactiver, actualiser, journal, audit);
        barre.getStyleClass().add("barre-actions");

        resumeInscriptions.getStyleClass().add("texte-secondaire");
        resumeInscriptions.setFocusTraversable(true);
        Label note = new Label("Les comptes en attente ne peuvent pas se connecter. Le bot ne pré-accepte que des apprenants ; les cas particuliers se valident ici. Toute décision est journalisée.");
        note.getStyleClass().add("texte-secondaire");
        note.setWrapText(true);
        Label danger = new Label("Privilégiez Désactiver : les notes et contenus restent conservés. La suppression définitive est réservée aux comptes sans historique pédagogique ; elle est refusée sinon pour tout le lot.");
        danger.setWrapText(true);
        TitledPane suppressions = new TitledPane("Zone sensible — suppression des comptes cochés", new VBox(10, danger, supprimerLot));
        suppressions.setExpanded(false);
        Button transfert=new Button("Transférer un professeur…"),archiver=new Button("Archiver un compte…"),restaurer=new Button("Restaurer une archive…");
        transfert.setOnAction(e->conserverSelection("transfert"));archiver.setOnAction(e->conserverSelection("archiver"));restaurer.setOnAction(e->conserverSelection("restaurer"));
        TitledPane conservation=new TitledPane("Transfert et archives — un compte coché à la fois",new FlowPane(8,8,transfert,archiver,restaurer));
        conservation.setExpanded(false);
        VBox contenu = new VBox(12, resumeInscriptions, filtres, bandeauEtatListe, table, pagination, barre,
                note, conservation, suppressions);
        contenu.getStyleClass().add("colonne");
        setCenter(contenu);
        BorderPane.setMargin(contenu, new Insets(4, 0, 0, 0));
        chargerComptes();
    }

    private void deciderInscription(boolean acceptee) {
        if (operationCompteEnCours) return;
        UtilisateurVM selection = table.getSelectionModel().getSelectedItem();
        if (selection == null || !selection.isEnAttente()) {
            Dialogue.erreur(getScene().getWindow(), "Aucune demande en attente",
                    "Sélectionnez une inscription en attente.");
            return;
        }
        String decision = acceptee ? "Accepter" : "Refuser";
        String question = acceptee
                ? "Accepter et envoyer un PIN d’activation à " + selection.getNom() + " pour le rôle "
                        + selection.getRole() + " ?"
                : "Refuser définitivement la demande de " + selection.getNom() + " ?";
        if (Dialogue.confirmer(getScene().getWindow(), decision + " l'inscription ?", question, decision)) {
            operationCompteEnCours = true;
            table.setDisable(true);
            TaskRunner.run(() -> AdminApi.deciderInscription(selection.getEmail(), acceptee), resultat -> {
                operationCompteEnCours = false;
                table.setDisable(false);
                emailsCoches.remove(resultat.getEmail());
                if (acceptee) Dialogue.info(getScene().getWindow(), "Demande acceptée",
                        "Le PIN a été envoyé par e-mail. Le compte reste inactif jusqu'à son activation.");
                chargerComptes();
            }, erreur -> {
                operationCompteEnCours = false;
                table.setDisable(false);
                Dialogue.erreur(getScene().getWindow(), "Décision / notification", erreur.getMessage());
            });
        }
    }

    private void actualiserComptes() {
        chargerComptes();
    }

    private void appliquerFiltres() {
        if (reinitialisationFiltres) {
            return;
        }
        delaiRecherche.stop();
        pageCourante = 1;
        chargerComptes();
    }

    private void planifierApplicationFiltres() {
        if (!reinitialisationFiltres) {
            delaiRecherche.playFromStart();
        }
    }

    private void reinitialiserFiltres() {
        delaiRecherche.stop();
        reinitialisationFiltres = true;
        try {
            recherche.clear();
            domaine.clear();
            filtreStatut.setValue("Tous les statuts");
            filtreRole.setValue("Tous les rôles");
            filtreActif.setValue("Tous les états");
        } finally {
            reinitialisationFiltres = false;
        }
        pageCourante = 1;
        chargerComptes();
    }

    private void afficherEtatListe(String message, String classe, String symbole, String nature,
            boolean chargement, boolean afficherReessayer) {
        bandeauEtatListe.getStyleClass().removeAll("etat-information", "etat-chargement",
                "etat-succes", "etat-avertissement", "etat-erreur");
        bandeauEtatListe.getStyleClass().add(classe);
        symboleEtatListe.setText(symbole);
        symboleEtatListe.setAccessibleText(nature);
        etatListe.setText(message);
        etatListe.setAccessibleText(nature + " : " + message);
        indicateurListe.setVisible(chargement);
        indicateurListe.setManaged(chargement);
        reessayerListe.setVisible(afficherReessayer);
        reessayerListe.setManaged(afficherReessayer);
    }

    private boolean reprendreChargementPlusRecent(AdminApi.FiltreComptes filtreDemande) {
        AdminApi.FiltreComptes filtreActuel = filtreCourant();
        if (!rechargementListeEnAttente && filtreDemande.equals(filtreActuel)) {
            return false;
        }
        boolean criteresDifferents = !Objects.equals(filtreDemande.recherche(), filtreActuel.recherche())
                || !Objects.equals(filtreDemande.role(), filtreActuel.role())
                || !Objects.equals(filtreDemande.statut(), filtreActuel.statut())
                || !Objects.equals(filtreDemande.actif(), filtreActuel.actif())
                || !Objects.equals(filtreDemande.domaine(), filtreActuel.domaine());
        if (criteresDifferents) {
            pageCourante = 1;
        }
        rechargementListeEnAttente = false;
        chargerComptes();
        return true;
    }

    private static boolean filtreUtilisateurActif(AdminApi.FiltreComptes filtre) {
        return filtre.recherche() != null || filtre.role() != null || filtre.statut() != null
                || filtre.actif() != null || filtre.domaine() != null;
    }

    private void actualiserPlaceholderListe(AdminApi.PageComptes page,
            AdminApi.FiltreComptes filtre) {
        String texte = page.total() > 0
                ? "Aucun compte à afficher dans cette page."
                : filtreUtilisateurActif(filtre)
                        ? "Aucun compte ne correspond aux filtres. Modifiez un critère ou réinitialisez les filtres."
                        : "Aucun compte enregistré pour le moment.";
        EtatVide vide = new EtatVide(texte);
        vide.setAccessibleText(texte);
        table.setPlaceholder(vide);
    }

    private void chargerComptes() {
        if (operationCompteEnCours) {
            // Un filtre peut changer pendant la requête : garder la demande la
            // plus récente au lieu de perdre silencieusement ce changement.
            rechargementListeEnAttente = true;
            if (chargementListeEnCours) {
                afficherEtatListe("Actualisation en cours… Les derniers filtres seront appliqués juste après.",
                        "etat-chargement", "↻", "Chargement", true, false);
            }
            return;
        }
        rechargementListeEnAttente = false;
        operationCompteEnCours = true;
        chargementListeEnCours = true;
        table.setDisable(true);
        actualiserBoutonsLot();
        if (table.getItems().isEmpty()) {
            table.setPlaceholder(new EtatVide("Chargement des comptes…"));
            afficherEtatListe("Chargement des comptes…", "etat-chargement", "↻",
                    "Chargement", true, false);
        } else {
            afficherEtatListe("Actualisation en cours… Les lignes affichées sont encore celles du chargement précédent.",
                    "etat-chargement", "↻", "Chargement", true, false);
        }
        AdminApi.FiltreComptes filtre = filtreCourant();
        TaskRunner.run(() -> AdminApi.comptes(filtre), page -> {
            operationCompteEnCours = false;
            chargementListeEnCours = false;
            table.setDisable(false);
            if (reprendreChargementPlusRecent(filtre)) {
                return;
            }
            int pages = nombrePages(page.total(), page.taille());
            if (page.total() > 0 && pageCourante > pages) {
                pageCourante = pages;
                chargerComptes();
                return;
            }
            totalComptesFiltres = page.total();
            pageCourante = page.page();
            emailsCoches.clear();
            table.getItems().setAll(page.comptes());
            actualiserPlaceholderListe(page, filtre);
            actualiserResumeInscriptions(page);
            actualiserPagination(page);
            actualiserBoutonsLot();
            if (page.total() == 0) {
                afficherEtatListe(filtreUtilisateurActif(filtre)
                                ? "Aucun compte ne correspond aux filtres. Modifiez un critère ou réinitialisez les filtres."
                                : "Aucun compte enregistré pour le moment.",
                        "etat-avertissement", "⚠", "Aucun résultat", false, false);
            } else {
                afficherEtatListe("Liste à jour · " + page.total() + " résultat(s) filtré(s), page "
                                + page.page() + "/" + pages + ".",
                        "etat-succes", "✓", "Succès", false, false);
            }
        }, erreur -> {
            operationCompteEnCours = false;
            chargementListeEnCours = false;
            table.setDisable(false);
            if (reprendreChargementPlusRecent(filtre)) {
                return;
            }
            actualiserBoutonsLot();
            boolean anciennesLignes = !table.getItems().isEmpty();
            if (!anciennesLignes) {
                EtatVide vide = new EtatVide(
                        "Aucune ligne n'a pu être chargée. Vérifiez le service, puis réessayez.");
                vide.setAccessibleText(vide.getText());
                table.setPlaceholder(vide);
            }
            afficherEtatListe("Actualisation impossible : " + messageErreur(erreur)
                            + (anciennesLignes
                                    ? " Les lignes ci-dessous sont celles du chargement précédent."
                                    : " Aucune ligne n'a pu être chargée."),
                    "etat-erreur", "✕", "Erreur", false, true);
        });
    }

    private AdminApi.FiltreComptes filtreCourant() {
        String statut = switch (filtreStatut.getValue() == null ? "" : filtreStatut.getValue()) {
            case "En attente" -> "EN_ATTENTE";
            case "Acceptés" -> "ACCEPTE";
            case "Refusés" -> "REFUSE";
            default -> null;
        };
        Session.Role role = switch (filtreRole.getValue() == null ? "" : filtreRole.getValue()) {
            case "Apprenant" -> Session.Role.APPRENANT;
            case "Enseignant" -> Session.Role.ENSEIGNANT;
            case "Administrateur" -> Session.Role.ADMINISTRATEUR;
            default -> null;
        };
        Boolean actif = switch (filtreActif.getValue() == null ? "" : filtreActif.getValue()) {
            case "Actifs seulement" -> Boolean.TRUE;
            case "Inactifs seulement" -> Boolean.FALSE;
            default -> null;
        };
        return new AdminApi.FiltreComptes(recherche.getText(), role, statut, actif,
                domaine.getText(), pageCourante, TAILLE_PAGE);
    }

    private void deciderSelection(boolean acceptee) {
        if (operationCompteEnCours) {
            return;
        }
        List<String> emails = table.getItems().stream()
                .filter(UtilisateurVM::isEnAttente)
                .filter(compte -> emailsCoches.contains(compte.getEmail()))
                .map(UtilisateurVM::getEmail)
                .toList();
        if (emails.isEmpty()) {
            Dialogue.erreur(fenetre(), "Aucune demande cochée",
                    "Cochez au moins une demande en attente dans la page affichée.");
            return;
        }
        String decision = acceptee ? "Accepter" : "Refuser";
        String question = acceptee
                ? "Accepter " + emails.size() + " demande(s) cochée(s) et envoyer un PIN "
                        + "individuel à chacune ? Vérifiez le rôle et l'avis du bot avant de confirmer."
                : "Refuser définitivement " + emails.size() + " demande(s) cochée(s) ?";
        if (!Dialogue.confirmer(fenetre(), decision + " la sélection ?", question, decision)) {
            return;
        }
        operationCompteEnCours = true;
        table.setDisable(true);
        actualiserBoutonsLot();
        TaskRunner.run(() -> AdminApi.deciderInscriptions(emails, acceptee), resultat -> {
            operationCompteEnCours = false;
            table.setDisable(false);
            StringBuilder message = new StringBuilder();
            message.append(resultat.traites().size()).append(" demande(s) traitée(s).");
            if (!resultat.erreurs().isEmpty()) {
                message.append("\n").append(resultat.erreurs().size())
                        .append(" demande(s) ignorée(s) ou en erreur :")
                        .append("\n- ").append(String.join("\n- ", resultat.erreurs()));
            }
            if (resultat.emailsNonEnvoyes() > 0) {
                message.append("\n").append(resultat.emailsNonEnvoyes())
                        .append(" e-mail(s) n'a/n'ont pas pu être envoyé(s). ")
                        .append("Les décisions restent enregistrées ; renvoyez les PIN si nécessaire.");
            }
            Dialogue.info(fenetre(), "Traitement par lot terminé", message.toString());
            chargerComptes();
        }, erreur -> {
            operationCompteEnCours = false;
            table.setDisable(false);
            Dialogue.erreur(fenetre(), "Traitement par lot impossible", messageErreur(erreur));
            chargerComptes();
        });
    }

    private void conserverSelection(String action) {
        if(operationCompteEnCours)return;
        List<String> emails=table.getItems().stream().filter(c->emailsCoches.contains(c.getEmail())).map(UtilisateurVM::getEmail).toList();
        if(emails.size()!=1){Dialogue.info(fenetre(),"Un compte requis","Cochez exactement un compte visible sur cette page.");return;}
        String email=emails.getFirst();
        TextInputDialog saisie=new TextInputDialog();saisie.initOwner(fenetre());saisie.setTitle(action.equals("transfert")?"Transfert pédagogique intégral":"Archive du compte");saisie.setHeaderText(email);
        saisie.setContentText(action.equals("transfert")?"E-mail du professeur destinataire actif :":"Motif obligatoire (5 à 1000 caractères) :");
        Dialogue.appliquerTheme(saisie.getDialogPane(),fenetre());var reponse=saisie.showAndWait();if(reponse.isEmpty())return;
        String valeur=reponse.get().strip();if(valeur.isEmpty())return;
        var client=fr.ihm2026.reseau.Reseau.sessionAuthentification();
        operationCompteEnCours=true;table.setDisable(true);actualiserBoutonsLot();
        if(action.equals("transfert")) {
            TaskRunner.run(()->client.conserverCompte(action,email,valeur,"",true),bilan->{
                operationCompteEnCours=false;table.setDisable(false);actualiserBoutonsLot();
                StringBuilder impact=new StringBuilder(email+" → "+valeur+"\n");
                bilan.fields().forEachRemaining(champ->impact.append(champ.getKey()).append(" : ").append(champ.getValue().asInt()).append("\n"));
                impact.append("\nTransfert intégral, sans fusion de parcours. Les copies non publiées passent au destinataire ; les notes publiées conservent leur correcteur. Les brouillons privés ne sont pas transférés. Le compte source reste actif.\nLes comptes et conflits seront revérifiés lors du transfert.");
                if(Dialogue.confirmer(fenetre(),"Confirmer le transfert pédagogique ?",impact.toString(),"Transférer")) executerConservation(action,email,valeur,"");
            },erreur->{operationCompteEnCours=false;table.setDisable(false);actualiserBoutonsLot();Dialogue.erreur(fenetre(),"Transfert impossible",messageErreur(erreur));});
        }else {
            operationCompteEnCours=false;table.setDisable(false);actualiserBoutonsLot();
            String effet=action.equals("archiver")?"Le compte sera fermé et marqué comme archivé, avec date, auteur et motif. Les données restent conservées ; les apprenants ne sont pas automatiquement transférés.":"Le marquage d’archive sera retiré. Le compte restera inactif ; une réactivation distincte sera nécessaire.";
            if(Dialogue.confirmer(fenetre(),"Confirmer : "+action,email+"\n"+effet+"\nMotif : "+valeur,"Confirmer"))executerConservation(action,email,"",valeur);
        }
    }
    private void executerConservation(String action,String email,String destination,String motif) {
        operationCompteEnCours=true;table.setDisable(true);actualiserBoutonsLot();
        var client=fr.ihm2026.reseau.Reseau.sessionAuthentification();
        TaskRunner.run(()->client.conserverCompte(action,email,destination,motif,false),resultat->{
            operationCompteEnCours=false;table.setDisable(false);emailsCoches.clear();
            Dialogue.info(fenetre(),"Opération confirmée",action.equals("transfert")?"Transfert pédagogique effectué vers "+destination:resultat.path("message").asText());chargerComptes();
        },erreur->{operationCompteEnCours=false;table.setDisable(false);actualiserBoutonsLot();Dialogue.erreur(fenetre(),"Opération non confirmée",messageErreur(erreur)+"\nActualisez avant de réessayer.");chargerComptes();});
    }

    private void supprimerSelection() {
        if (operationCompteEnCours) return;
        List<String> emails = table.getItems().stream()
                .filter(compte -> emailsCoches.contains(compte.getEmail()))
                .map(UtilisateurVM::getEmail).toList();
        if (emails.isEmpty()) return;
        operationCompteEnCours = true; table.setDisable(true); actualiserBoutonsLot();
        var client=fr.ihm2026.reseau.Reseau.sessionAuthentification();
        TaskRunner.run(() -> client.apercuSuppression(emails), impact -> {
            operationCompteEnCours=false; table.setDisable(false); actualiserBoutonsLot();
            StringBuilder details=new StringBuilder("État actuel, revérifié par le serveur lors de la suppression.\n");
            boolean possible=true;
            for(var ligne:impact) {
                possible &= ligne.path("suppressionPossible").asBoolean();
                details.append("\n").append(ligne.path("nom").asText()).append(" <").append(ligne.path("email").asText()).append(">\n");
                for(String champ:List.of("copies","niveaux","progressions","affectations","parcours","reponses_exercices")) details.append(champ).append(" : ").append(ligne.path(champ).asLong()).append(" · ");
                if(!ligne.path("archiveLe").isNull())details.append("\nARCHIVÉ le ").append(ligne.path("archiveLe").asText()).append(" — ").append(ligne.path("motifArchive").asText());
                details.append("\nApprenants concernés (50 premiers maximum) :\n");
                for(var personne:ligne.path("apprenantsAffectes"))details.append("• ").append(personne.asText()).append("\n");
            }
            javafx.scene.control.Alert choix=new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
            choix.initOwner(fenetre());choix.setTitle("Impact des comptes cochés");
            choix.setHeaderText(possible?"Aucun historique pédagogique détecté":"Suppression interdite : données pédagogiques à conserver");
            javafx.scene.control.TextArea lectureImpact=new javafx.scene.control.TextArea(details.toString());
            lectureImpact.setEditable(false);lectureImpact.setWrapText(true);lectureImpact.setPrefSize(680,380);
            choix.getDialogPane().setContent(lectureImpact);
            ButtonType archiver=new ButtonType("Désactiver et conserver les données",javafx.scene.control.ButtonBar.ButtonData.OTHER);
            ButtonType supprimer=new ButtonType("Continuer vers la suppression",javafx.scene.control.ButtonBar.ButtonData.OTHER);
            choix.getButtonTypes().setAll(ButtonType.CANCEL,archiver);
            if(possible)choix.getButtonTypes().add(supprimer);
            Dialogue.appliquerTheme(choix.getDialogPane(),fenetre());
            var resultat=choix.showAndWait();
            if(resultat.isEmpty() || resultat.get()==ButtonType.CANCEL)return;
            if(resultat.get()==supprimer){confirmerSuppression(emails);return;}
            if(!Dialogue.confirmer(fenetre(),"Désactiver ces comptes ?",String.join("\n",emails)
                    +"\nL’accès sera fermé. Les copies, notes, cours et affectations seront conservés. Il ne s’agit pas d’un transfert vers un autre professeur.","Désactiver"))return;
            operationCompteEnCours=true;table.setDisable(true);actualiserBoutonsLot();
            TaskRunner.run(()->{
                StringBuilder bilan=new StringBuilder();
                for(String email:emails){try{client.definirCompteActif(email,false);bilan.append(email).append(" : désactivé\n");}
                    catch(RuntimeException erreur){bilan.append(email).append(" : échec — ").append(erreur.getMessage()).append("\n");}}
                return bilan.toString();
            },bilan->{operationCompteEnCours=false;table.setDisable(false);Dialogue.info(fenetre(),"Résultat des désactivations",bilan);chargerComptes();},
              erreur->{operationCompteEnCours=false;table.setDisable(false);Dialogue.erreur(fenetre(),"Désactivation non confirmée",messageErreur(erreur));chargerComptes();});
        },erreur->{operationCompteEnCours=false;table.setDisable(false);actualiserBoutonsLot();Dialogue.erreur(fenetre(),"Impact indisponible — aucune suppression",messageErreur(erreur));});
    }

    private void confirmerSuppression(List<String> emails) {
        TextInputDialog confirmation = new TextInputDialog();
        confirmation.initOwner(fenetre());
        confirmation.setTitle("Suppression définitive — comptes cochés uniquement");
        confirmation.setHeaderText("Vérifiez les " + emails.size() + " compte(s) ciblé(s)");
        confirmation.setContentText(String.join("\n", emails)
                + "\n\nLe serveur refusera tout le lot si un compte est lié à un historique pédagogique."
                + "\nPour confirmer cette action irréversible, saisissez SUPPRIMER :");
        Dialogue.appliquerTheme(confirmation.getDialogPane(), fenetre());
        confirmation.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(
                confirmation.getEditor().textProperty().isNotEqualTo("SUPPRIMER"));
        if (confirmation.showAndWait().filter("SUPPRIMER"::equals).isEmpty()) return;
        operationCompteEnCours = true;
        table.setDisable(true);
        actualiserBoutonsLot();
        TaskRunner.run(() -> AdminApi.supprimerComptes(emails), nombre -> {
            operationCompteEnCours = false;
            table.setDisable(false);
            emailsCoches.clear();
            Dialogue.info(fenetre(), "Suppression terminée", nombre + " compte(s) supprimé(s).");
            chargerComptes();
        }, erreur -> {
            operationCompteEnCours = false;
            table.setDisable(false);
            Dialogue.erreur(fenetre(), "Suppression non confirmée",
                    messageErreur(erreur) + "\nActualisez la liste pour vérifier le résultat.");
            chargerComptes();
        });
    }

    private void actualiserBoutonsLot() {
        long selection = table.getItems().stream()
                .filter(UtilisateurVM::isEnAttente)
                .filter(compte -> emailsCoches.contains(compte.getEmail()))
                .count();
        boolean disponible = selection > 0 && !operationCompteEnCours;
        long comptesSelectionnes = table.getItems().stream()
                .filter(compte -> emailsCoches.contains(compte.getEmail())).count();
        supprimerLot.setDisable(comptesSelectionnes == 0 || operationCompteEnCours);
        supprimerLot.setText(comptesSelectionnes > 0 ? "Supprimer la sélection (" + comptesSelectionnes + ")" : "Supprimer la sélection");
        accepterLot.setDisable(!disponible);
        refuserLot.setDisable(!disponible);
        accepterLot.setText(selection > 0
                ? "Accepter la sélection (" + selection + ")"
                : "Accepter la sélection");
        refuserLot.setText(selection > 0
                ? "Refuser la sélection (" + selection + ")"
                : "Refuser la sélection");
    }

    private void actualiserResumeInscriptions(AdminApi.PageComptes page) {
        resumeInscriptions.setText(page.enAttente() + " demande(s) en attente · "
                + page.acceptes() + " compte(s) accepté(s) · "
                + page.refuses() + " refusé(s) · "
                + page.total() + " résultat(s) filtré(s)");
    }

    private void actualiserPagination(AdminApi.PageComptes page) {
        int pages = nombrePages(page.total(), page.taille());
        etatPagination.setText("Page " + page.page() + "/" + pages
                + " · " + page.comptes().size() + " ligne(s) affichée(s)");
        pagePrecedente.setDisable(operationCompteEnCours || page.page() <= 1);
        pageSuivante.setDisable(operationCompteEnCours || page.page() >= pages);
    }

    private static int nombrePages(long total, int taille) {
        if (total <= 0 || taille <= 0) {
            return 1;
        }
        return (int) Math.min(Integer.MAX_VALUE, (total + taille - 1) / taille);
    }

    private javafx.stage.Window fenetre() {
        return getScene() == null ? null : getScene().getWindow();
    }

    private static String messageErreur(Throwable erreur) {
        return erreur == null || erreur.getMessage() == null || erreur.getMessage().isBlank()
                ? "Opération impossible."
                : erreur.getMessage();
    }

    private void creerCompte() {
        TextField nom = new TextField();
        nom.setPromptText("Nom et prénom");
        TextField email = new TextField();
        email.setPromptText("prenom.nom@univ.dz");
        PasswordField motDePasse = new PasswordField();
        motDePasse.setPromptText("Au moins 12 caractères");
        ComboBox<Session.Role> role = new ComboBox<>();
        role.getItems().setAll(Session.Role.values());
        role.setValue(Session.Role.APPRENANT);
        CheckBox actif = new CheckBox("Compte actif");
        actif.setSelected(true);

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.addRow(0, new Label("Nom"), nom);
        form.addRow(1, new Label("E-mail"), email);
        form.addRow(2, new Label("Mot de passe temporaire"), fr.ihm2026.ui.commun.ChampSecret.envelopper(motDePasse));
        form.addRow(3, new Label("Rôle"), role);
        form.addRow(4, new Label("État"), actif);

        Label retour=new Label();retour.setWrapText(true);retour.setFocusTraversable(true);
        nom.setAccessibleText("Nom et prénom du nouveau compte");email.setAccessibleText("Adresse e-mail du nouveau compte");
        motDePasse.setAccessibleText("Mot de passe temporaire, au moins 12 caractères et au plus 72 octets UTF-8");
        role.setAccessibleText("Rôle du nouveau compte");
        javafx.scene.control.Dialog<ButtonType> dialogue=new javafx.scene.control.Dialog<>();
        dialogue.setTitle("Créer un compte");dialogue.setHeaderText("Un seul rôle par compte. Aucun e-mail d’invitation n’est envoyé par cette création.");
        dialogue.getDialogPane().setContent(new VBox(10,form,retour));
        ButtonType boutonCreer=new ButtonType("Créer",javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialogue.getDialogPane().getButtonTypes().addAll(boutonCreer,ButtonType.CANCEL);
        Button confirmer=Dialogue.bouton(dialogue.getDialogPane(),boutonCreer);
        boolean[] envoi={false};
        dialogue.setOnCloseRequest(e->{if(envoi[0])e.consume();});
        confirmer.addEventFilter(javafx.event.ActionEvent.ACTION,e->{
            e.consume();if(envoi[0])return;
            String nomSaisi=nom.getText().strip(),emailSaisi=email.getText().strip();
            if(nomSaisi.isEmpty()){retour.setText("Le nom est obligatoire.");nom.requestFocus();return;}
            if(!emailSaisi.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")){retour.setText("Saisissez une adresse e-mail valide.");email.requestFocus();return;}
            if(role.getValue()==null){retour.setText("Sélectionnez un rôle.");role.requestFocus();return;}
            char[] secret=motDePasse.getText().toCharArray();
            if(Character.codePointCount(secret,0,secret.length)<12
                    ||java.nio.charset.StandardCharsets.UTF_8.encode(java.nio.CharBuffer.wrap(secret)).remaining()>72){
                java.util.Arrays.fill(secret,'\0');retour.setText("Mot de passe : au moins 12 caractères et au plus 72 octets UTF-8.");motDePasse.requestFocus();return;
            }
            Session.Role roleSaisi=role.getValue();boolean actifSaisi=actif.isSelected();
            envoi[0]=true;form.setDisable(true);confirmer.setDisable(true);Dialogue.bouton(dialogue.getDialogPane(),ButtonType.CANCEL).setDisable(true);
            retour.setText("Création du compte en cours…");
            TaskRunner.run(()->AdminApi.creerCompte(nomSaisi,emailSaisi,secret,roleSaisi,actifSaisi),compte->{
                java.util.Arrays.fill(secret,'\0');envoi[0]=false;motDePasse.clear();dialogue.close();chargerComptes();
                Dialogue.info(fenetre(),"Compte créé",emailSaisi+" — "+roleSaisi+" — "+(actifSaisi?"actif":"inactif")+". Aucun e-mail envoyé ; utiliser l’action d’invitation si nécessaire.");
            },erreur->{
                java.util.Arrays.fill(secret,'\0');envoi[0]=false;form.setDisable(false);confirmer.setDisable(false);Dialogue.bouton(dialogue.getDialogPane(),ButtonType.CANCEL).setDisable(false);
                retour.setText("Création non confirmée ; saisies conservées dans cette fenêtre. Si la réponse réseau a été perdue, vérifiez l’annuaire avant de réessayer. "+erreur.getMessage());
                retour.requestFocus();
            });
        });
        dialogue.initOwner(fenetre());Dialogue.appliquerTheme(dialogue.getDialogPane(),fenetre());
        try{dialogue.showAndWait();}finally{motDePasse.clear();}
    }

    private void creerInvitation() {
        TextField email = new TextField();
        email.setPromptText("prenom.nom@univ.dz");
        ComboBox<Session.Role> role = new ComboBox<>();
        role.getItems().setAll(Session.Role.values());
        role.setValue(Session.Role.APPRENANT);

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.addRow(0, new Label("E-mail destinataire"), email);
        form.addRow(1, new Label("Rôle autorisé"), role);

        javafx.scene.control.Dialog<ButtonTypeResultatInvitation> dialogue =
                new javafx.scene.control.Dialog<>();
        dialogue.setTitle("Renvoyer le PIN d’activation");
        dialogue.setHeaderText("Compte déjà accepté uniquement. Un nouveau PIN invalide le précédent, valable 48 heures.");
        dialogue.getDialogPane().setContent(form);
        var boutonCreer = new javafx.scene.control.ButtonType("Générer",
                javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialogue.getDialogPane().getButtonTypes().addAll(boutonCreer,
                new javafx.scene.control.ButtonType("Annuler",
                        javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE));
        dialogue.setResultConverter(b -> b == boutonCreer
                ? new ButtonTypeResultatInvitation(email.getText(), role.getValue()) : null);
        dialogue.initOwner(getScene().getWindow());
        Dialogue.appliquerTheme(dialogue.getDialogPane(), getScene().getWindow());
        dialogue.showAndWait().ifPresent(resultat -> {
            if (resultat.email() == null || resultat.email().isBlank() || resultat.role() == null) {
                Dialogue.erreur(getScene().getWindow(), "Informations manquantes",
                        "Saisissez l'adresse e-mail et choisissez le rôle de l'invitation.");
                return;
            }
            if (operationCompteEnCours) return;
            operationCompteEnCours = true;
            TaskRunner.run(() -> AdminApi.creerInvitation(resultat.email(), resultat.role()), invitation -> {
                operationCompteEnCours = false;
                Dialogue.info(getScene().getWindow(), "Invitation envoyée",
                        invitation.message()
                                + "\nDestinataire : " + invitation.email()
                                + "\nRôle : " + invitation.role().label()
                                + "\nValable jusqu'au : " + invitation.expireLe());
            }, erreur -> {
                operationCompteEnCours = false;
                Dialogue.erreur(getScene().getWindow(), "Renvoi du PIN impossible", erreur.getMessage());
            });
        });
    }

    private void definirActif(boolean actif) {
        UtilisateurVM selection = table.getSelectionModel().getSelectedItem();
        if (selection == null) {
            Dialogue.erreur(getScene().getWindow(), "Aucune sélection",
                    "Sélectionnez d'abord un compte dans la liste.");
            return;
        }
        String action = actif ? "Activer" : "Désactiver";
        String message = actif
                ? "Autoriser à nouveau " + selection.getNom() + " à utiliser son compte ?"
                : "Le compte de " + selection.getNom() + " ne pourra plus se connecter. "
                        + "Ses tentatives et ses notes sont conservées.";
        if (Dialogue.confirmer(getScene().getWindow(), action + " ce compte ?", message, action)) {
            try {
                AdminApi.definirCompteActif(selection.getEmail(), actif);
                chargerComptes();
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException
                    | ClientAuthentificationHttps.ErreurAuthentification e) {
                Dialogue.erreur(getScene().getWindow(), action + " impossible", e.getMessage());
            }
        }
    }

    private record ButtonTypeResultat(String nom, String email, char[] motDePasse,
            Session.Role role, boolean actif) {
    }

    private record ButtonTypeResultatInvitation(String email, Session.Role role) {
    }

    /** Journal réel des échanges avec l'assistant (étape 11 : traçabilité). */
    private static String journalTexte() {
        var echanges = fr.ihm2026.api.service.AideIaApi.journal();
        StringBuilder b = new StringBuilder();
        b.append("Assistance IA — ").append(echanges.size()).append(" échange(s) cette session · ")
         .append(fr.ihm2026.api.service.AideIaApi.appelsDuJour()).append("/")
         .append(fr.ihm2026.api.service.AideIaApi.quota()).append(" appels facturés\n")
         .append("Modèle : ").append(fr.ihm2026.api.service.AideIaApi.identifiantModele())
         .append("\n\n");
        if (echanges.isEmpty()) {
            b.append("Aucun échange avec l'assistant sur cette session.");
        }
        for (var e : echanges) {
            b.append("• ").append(e.question()).append("\n   → ").append(e.motif())
             .append(" · ").append(e.dureeMs()).append(" ms")
             .append(e.citations().isEmpty() ? " · sans citation" : " · cite : " + e.citations().get(0))
             .append("\n");
        }
        b.append("\nAucune note n'est attribuée par l'assistant : les refus sont journalisés comme les réponses.");
        return b.toString();
    }
}
