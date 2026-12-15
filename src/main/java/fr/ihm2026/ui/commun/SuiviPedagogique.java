package fr.ihm2026.ui.commun;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import fr.ihm2026.core.*;
import fr.ihm2026.reseau.Reseau;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.collections.FXCollections;
import javafx.beans.property.ReadOnlyStringWrapper;

/** Écrans communs de copies réelles ; jamais de données de démonstration. */
public final class SuiviPedagogique extends VBox {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final TableView<JsonNode> table = new TableView<>();
    private final javafx.collections.ObservableList<JsonNode> historique=FXCollections.observableArrayList();
    private final javafx.collections.transformation.FilteredList<JsonNode> copiesFiltrees=new javafx.collections.transformation.FilteredList<>(historique);
    private final ComboBox<String> filtreStatut=new ComboBox<>(),filtreLangue=new ComboBox<>();
    private final TextField rechercheCopie=new TextField();
    private final FlowPane filtres=new FlowPane(8,8);
    private final Label nombreCopies=new Label();
    private final TableView<JsonNode> apprenants=new TableView<>();
    private int pageCopies=1;
    private long apprenantFiltre;
    private final Button pageAvant=new Button("Page précédente"),pageApres=new Button("Page suivante");

    private final Label detail = new Label();
    private final Label identiteCopie = new Label("Sélectionnez une copie pour lire les réponses.");
    private final FlowPane accesQuestions = new FlowPane(6, 6);
    private final Button questionAvant=new Button("← Précédente"),questionApres=new Button("Suivante →");
    private final Label positionQuestion=new Label("Sélectionnez une copie");
    private int questionLue;
    private final ScrollPane lecture = new ScrollPane();
    private final SplitPane espaceCopies=new SplitPane();
    private final VBox lecteurCopie=new VBox(10);
    private final VBox cartesReponses = new VBox(10);
    private final Label etat = new Label();
    private final Button actualiser = new Button("Actualiser");
    private final TextField note = new TextField();
    private final TextArea commentaire = new TextArea();
    private final CheckBox valide = new CheckBox("Valider le niveau (note au moins égale au seuil)");
    private final VBox correction = new VBox(8);
    private final Button enregistrer = new Button("Enregistrer le brouillon");
    private final Button publier = new Button("Publier la note et la décision");
    private boolean charge;
    private boolean correctionModifiee, chargementCorrection, retourSelection;
    private final Label etatBrouillon = new Label("Sélectionnez une copie à corriger.");
    private final javafx.animation.PauseTransition delaiCorrection =
            new javafx.animation.PauseTransition(javafx.util.Duration.seconds(2));
    private final fr.ihm2026.api.service.ClientAuthentificationHttps client = Reseau.sessionAuthentification();
    public static ObjectNode demande(String action) { return JSON.createObjectNode().put("action",action); }
    public static JsonNode appeler(JsonNode d) { return Reseau.sessionAuthentification().pedagogie(d); }
    public SuiviPedagogique(boolean enseignant) {
        super(10);
        if (enseignant) {
            Button contenus = new Button("Publier cours et entraînement (mes niveaux)");
            contenus.setOnAction(e -> publierContenus(getScene().getWindow()));
            Button sujet = new Button("Préparer le test final (mes niveaux)");
            sujet.setOnAction(e -> preparerTest(getScene().getWindow()));
            getChildren().add(new HBox(8, contenus, sujet));
        }
        getChildren().add(new Label(enseignant ? "Mes apprenants et leurs copies" : "Mes copies et décisions publiées"));
        filtreStatut.getItems().addAll("Toutes","EN_COURS","SOUMISE","CORRIGEE","ANNULEE");
        filtreStatut.setValue(enseignant?"SOUMISE":"Toutes");filtreStatut.setAccessibleText("Filtrer les copies par statut");
        filtreLangue.getItems().addAll("Toutes","java","python","cpp");filtreLangue.setValue("Toutes");filtreLangue.setAccessibleText("Filtrer les copies par langage");
        rechercheCopie.setPromptText("Nom, niveau ou numéro de copie");rechercheCopie.setAccessibleText("Rechercher dans tout l’historique autorisé des copies");
        filtres.getChildren().addAll(new Label("Statut"),filtreStatut,new Label("Langage"),filtreLangue,rechercheCopie,nombreCopies);
        Button appliquer=new Button("Appliquer les filtres");appliquer.setOnAction(e->{apprenantFiltre=0;charger(enseignant,1);});
        pageAvant.setOnAction(e->charger(enseignant,pageCopies-1));pageApres.setOnAction(e->charger(enseignant,pageCopies+1));
        pageAvant.setDisable(true);pageApres.setDisable(true);
        filtres.getChildren().addAll(appliquer,pageAvant,pageApres);
        table.setItems(copiesFiltrees);
        if(enseignant){
            for(String cle:new String[]{"nom","email","derniere_consultation","derniere_lecture","derniere_copie","a_corriger","niveaux_valides","derniere_activite"}) {
                TableColumn<JsonNode,String> colonne=new TableColumn<>(cle);
                colonne.setCellValueFactory(v->new ReadOnlyStringWrapper(v.getValue().path(cle).isNull()?"—":v.getValue().path(cle).asText()));apprenants.getColumns().add(colonne);
            }
            apprenants.setPrefHeight(180);apprenants.setPlaceholder(new Label("Aucun apprenant inscrit."));
            Button voirCopies=new Button("Voir les copies de l’apprenant sélectionné");
            voirCopies.setOnAction(e->{if(charge||correctionModifiee){etatBrouillon.setText("Enregistrez la correction avant de changer d’apprenant.");return;}
                JsonNode eleve=apprenants.getSelectionModel().getSelectedItem();if(eleve==null)return;
                apprenantFiltre=eleve.path("id").asLong();rechercheCopie.setText(eleve.path("nom").asText());filtreStatut.setValue("Toutes");filtreLangue.setValue("Toutes");charger(true,1);});
            TitledPane suiviApprenants=new TitledPane("Suivi des apprenants — consultations et évaluations",new VBox(8,apprenants,voirCopies));suiviApprenants.setExpanded(false);getChildren().add(suiviApprenants);
        }
        etat.setWrapText(true);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        // Trois colonnes utiles, pas huit colonnes comprimées dans le volet latéral.
        TableColumn<JsonNode,String> qui=new TableColumn<>(enseignant?"Apprenant / copie":"Formation / copie");
        qui.setCellValueFactory(v->{var n=v.getValue();return new ReadOnlyStringWrapper((enseignant?n.path("apprenant").asText():n.path("langage").asText()+" · Niveau "+n.path("rang").asText())+"\nCopie #"+n.path("id").asText());});
        TableColumn<JsonNode,String> contexte=new TableColumn<>(enseignant?"Niveau":"État");
        contexte.setCellValueFactory(v->{var n=v.getValue();return new ReadOnlyStringWrapper(enseignant?n.path("langage").asText()+"\nNiveau "+n.path("rang").asText():statutLisible(n));});
        TableColumn<JsonNode,String> decision=new TableColumn<>(enseignant?"État":"Note publiée");
        decision.setCellValueFactory(v->new ReadOnlyStringWrapper(enseignant?statutLisible(v.getValue()):v.getValue().path("note").isNull()?"En attente":v.getValue().path("note").asText()+" / 20"));
        qui.setMinWidth(130);contexte.setMinWidth(95);decision.setMinWidth(105);
        table.getColumns().addAll(qui,contexte,decision);table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        qui.setPrefWidth(160);contexte.setPrefWidth(110);decision.setPrefWidth(120);
        table.setRowFactory(t->{TableRow<JsonNode> ligne=new TableRow<>();ligne.itemProperty().addListener((o,a,n)->ligne.setTooltip(n==null?null:new Tooltip(details(n))));return ligne;});
        table.getStyleClass().add("copies-lisibles");
        table.setPlaceholder(new Label("Aucune copie. Cliquez sur Actualiser."));
        table.setPrefHeight(220);
        detail.setWrapText(true);
        detail.setMaxWidth(Double.MAX_VALUE);
        detail.setMinHeight(Region.USE_PREF_SIZE);
        detail.getStyleClass().add("resume-copie");
        identiteCopie.setWrapText(true);
        identiteCopie.getStyleClass().add("enonce-copie");
        note.setPromptText("Note sur 20 (ex. 14.5)");
        commentaire.setPromptText("Correction et commentaire pour l'apprenant (obligatoire)");
        commentaire.setPrefRowCount(4);commentaire.setWrapText(true);
        correction.getChildren().addAll(new Label("Correction humaine"),etatBrouillon,note,commentaire,valide,new HBox(8,enregistrer,publier));
        correction.setVisible(enseignant);correction.setManaged(enseignant);correction.setDisable(true);
        table.getSelectionModel().selectedItemProperty().addListener((o,a,copie) -> {
            if (retourSelection) return;
            if (correctionModifiee) {
                retourSelection = true;
                table.getSelectionModel().select(a);
                retourSelection = false;
                etatBrouillon.setText("Enregistrez la correction en cours avant de changer de copie. En cas d’échec, réessayez.");
                return;
            }
            chargementCorrection = true;
            if(copie==null){detail.setText("");cartesReponses.getChildren().clear();accesQuestions.getChildren().clear();
            identiteCopie.setText("Sélectionnez une copie pour lire les réponses.");questionAvant.setDisable(true);questionApres.setDisable(true);positionQuestion.setText("Sélectionnez une copie");correction.setDisable(true);chargementCorrection=false;return;}
            detail.setText(details(copie));
            afficherReponses(copie);
            correction.setDisable(charge || !"SOUMISE".equals(copie.path("statut").asText()));
            note.setText(copie.path("note_brouillon").isNull()?"":copie.path("note_brouillon").asText(""));
            commentaire.setText(copie.path("commentaire_brouillon").asText(""));
            valide.setSelected(copie.path("decision_brouillon").asBoolean());
            chargementCorrection = false;
            etatBrouillon.setText("SOUMISE".equals(copie.path("statut").asText())
                    ? "Brouillon de la copie #" + copie.path("id").asText() + " — invisible pour l’apprenant"
                    : "Correction publiée — lecture seule");
        });
        if (enseignant) {
            note.textProperty().addListener((o,a,b) -> modifierCorrection());
            commentaire.textProperty().addListener((o,a,b) -> modifierCorrection());
            valide.selectedProperty().addListener((o,a,b) -> modifierCorrection());
            delaiCorrection.setOnFinished(e -> corriger(false, true));
            getProperties().put("autoriser-sortie", (java.util.function.BooleanSupplier) () -> {
                if (!correctionModifiee && !charge) return true;
                if (getScene() != null) Dialogue.info(getScene().getWindow(), "Correction à enregistrer",
                        "Attendez l’enregistrement. En cas d’échec, cliquez sur Enregistrer le brouillon avant de quitter.");
                return false;
            });
        }
        actualiser.setOnAction(e -> charger(enseignant));
        enregistrer.setOnAction(e -> corriger(false,enseignant));
        publier.setOnAction(e -> corriger(true,enseignant));
        lecture.setContent(new VBox(12, cartesReponses, detail));
        lecture.setFitToWidth(true);
        lecture.setPrefViewportHeight(460);lecture.setMinWidth(0);lecteurCopie.setMinWidth(230);
        Button lectureLarge=new Button("Lecture des réponses en grand");lectureLarge.getStyleClass().add("btn-primary");
        lectureLarge.setOnAction(e->{var copie=table.getSelectionModel().getSelectedItem();if(copie==null){etat.setText("Sélectionnez une copie avant de lire ses réponses.");return;}
            // Déplace la zone de lecture, pas les données : correction/brouillon restent attachés à la même copie.
            Dialog<ButtonType> dialogue=new Dialog<>();dialogue.initOwner(getScene().getWindow());dialogue.setResizable(true);dialogue.setTitle(identiteCopie.getText());
            espaceCopies.getItems().remove(lecteurCopie);
            dialogue.getDialogPane().setContent(lecteurCopie);dialogue.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dialogue.getDialogPane().setPrefSize(getScene().getWindow().getWidth()*.92,getScene().getWindow().getHeight()*.88);
            Dialogue.appliquerTheme(dialogue.getDialogPane(),getScene().getWindow());
            try{dialogue.showAndWait();}finally{dialogue.getDialogPane().setContent(null);espaceCopies.getItems().add(Math.min(1,espaceCopies.getItems().size()),lecteurCopie);}
        });
        questionAvant.getStyleClass().add("btn-secondaire");questionApres.getStyleClass().add("btn-primary");
        questionAvant.setOnAction(e->afficherQuestionLue(questionLue-1));questionApres.setOnAction(e->afficherQuestionLue(questionLue+1));
        questionAvant.setDisable(true);questionApres.setDisable(true);positionQuestion.setWrapText(true);
        lecteurCopie.getChildren().addAll(identiteCopie,new FlowPane(8,8,questionAvant,positionQuestion,questionApres),accesQuestions,lecture);VBox.setVgrow(lecture,Priority.ALWAYS);
        VBox listeCopies=new VBox(8,new Label("Copies — sélectionnez un apprenant"),table);listeCopies.setMinWidth(300);VBox.setVgrow(table,Priority.ALWAYS);
        espaceCopies.getItems().addAll(listeCopies,lecteurCopie);
        if(enseignant){ScrollPane formulaire=new ScrollPane(correction);formulaire.setFitToWidth(true);formulaire.setMinWidth(230);espaceCopies.getItems().add(formulaire);}
        espaceCopies.setDividerPositions(.32,.78);espaceCopies.setMinHeight(300);
        getChildren().addAll(new FlowPane(8,8,actualiser,lectureLarge),filtres,etat,espaceCopies);VBox.setVgrow(espaceCopies,Priority.ALWAYS);
        widthProperty().addListener((o,a,b)->{boolean compact=b.doubleValue()<1050;var orientation=compact?javafx.geometry.Orientation.VERTICAL:javafx.geometry.Orientation.HORIZONTAL;if(espaceCopies.getOrientation()!=orientation){espaceCopies.setOrientation(orientation);espaceCopies.setDividerPositions(compact?.23:.32,compact?.73:.78);}});
        charger(enseignant);
    }
    private void modifierCorrection() {
        if (chargementCorrection || charge) return;
        JsonNode selection = table.getSelectionModel().getSelectedItem();
        if (selection == null || !"SOUMISE".equals(selection.path("statut").asText())) return;
        correctionModifiee = true;
        filtres.setDisable(true);
        etatBrouillon.setText("Modifications à enregistrer sur la copie #" + selection.path("id").asText() + "…");
        delaiCorrection.playFromStart();
    }
    private void occupe(boolean oui) {
        charge=oui;actualiser.setDisable(oui);table.setDisable(oui);filtres.setDisable(oui || correctionModifiee);
        var copie=table.getSelectionModel().getSelectedItem();
        correction.setDisable(oui || copie==null || !"SOUMISE".equals(copie.path("statut").asText()));
    }
    private void charger(boolean enseignant) {charger(enseignant,pageCopies);}
    private void charger(boolean enseignant,int pageDemandee) {
        if(charge)return;
        if (correctionModifiee) {
            etatBrouillon.setText("Enregistrez le brouillon avant d’actualiser la liste.");
            return;
        }
        long copieSelectionnee=table.getSelectionModel().getSelectedItem()==null?0:table.getSelectionModel().getSelectedItem().path("id").asLong();
        occupe(true);etat.setText("Chargement depuis PC1…");
        ObjectNode requete=demande("copies-page").put("page",pageDemandee).put("taille",25)
                .put("statut",filtreStatut.getValue()).put("langage",filtreLangue.getValue()).put("recherche",rechercheCopie.getText()).put("apprenant",apprenantFiltre);
        TaskRunner.run(() -> {
            JsonNode copies=appeler(requete);
            JsonNode eleves=enseignant?appeler(demande("mes-apprenants")):JSON.createArrayNode();
            return new JsonNode[]{copies,eleves};
        }, resultat -> {
            java.util.List<JsonNode> lignes=new java.util.ArrayList<>();resultat[0].path("copies").forEach(lignes::add);historique.setAll(lignes);
            pageCopies=resultat[0].path("page").asInt(1);
            nombreCopies.setText("Page "+pageCopies+" / "+resultat[0].path("pages").asInt(1)+" · "+resultat[0].path("total").asLong()+" copie(s)");
            pageAvant.setDisable(pageCopies<=1);pageApres.setDisable(pageCopies>=resultat[0].path("pages").asInt(1));
            table.setPlaceholder(new Label(resultat[0].path("total").asLong()==0?"Aucune copie ne correspond aux filtres.":"Aucune copie sur cette page."));
            apprenants.getItems().clear();resultat[1].forEach(apprenants.getItems()::add);
            StringBuilder noms=new StringBuilder();resultat[1].forEach(u -> noms.append(u.path("nom").asText()).append(" · "));
            etat.setText(enseignant ? "Apprenants inscrits à vos cours : " + (noms.isEmpty()?"aucun pour l'instant — les apprenants s'inscrivent depuis leur interface, acceptez leurs demandes ci-dessus":noms)
                    : "Les notes ne sont visibles qu'après publication par l'enseignant. Les copies en attente ne sont pas notées automatiquement.");
            detail.setText("");cartesReponses.getChildren().clear();accesQuestions.getChildren().clear();
            identiteCopie.setText("Sélectionnez une copie pour lire les réponses.");occupe(false);
            copiesFiltrees.stream().filter(c->c.path("id").asLong()==copieSelectionnee).findFirst().ifPresent(c->table.getSelectionModel().select(c));
        }, erreur -> {occupe(false);etat.setText(erreur.getMessage());});
    }
    private void corriger(boolean publication,boolean enseignant) {
        if(charge)return;
        JsonNode copie=table.getSelectionModel().getSelectedItem();if(copie==null)return;
        delaiCorrection.stop();
        java.math.BigDecimal valeur = null;
        if (!note.getText().isBlank()) {
            try {valeur=new java.math.BigDecimal(note.getText().strip().replace(',','.'));}
            catch(NumberFormatException ex){etatBrouillon.setText("Note invalide : saisissez un nombre de 0 à 20 ou laissez le champ vide pour le brouillon.");note.requestFocus();return;}
        }
        if (valeur != null && (valeur.signum()<0 || valeur.compareTo(java.math.BigDecimal.valueOf(20))>0 || valeur.scale()>2)) {
            etatBrouillon.setText("Note attendue : de 0 à 20, deux décimales au maximum.");note.requestFocus();return;
        }
        if (commentaire.getText().length()>4000) { etatBrouillon.setText("Commentaire trop long : 4000 caractères maximum.");return; }
        if (publication && (valeur == null || commentaire.getText().isBlank()
                || (valide.isSelected() && valeur.compareTo(copie.path("seuil").decimalValue())<0))) {
            etatBrouillon.setText("Pour publier : renseignez une note, un commentaire et une décision compatible avec le seuil.");return;
        }
        if(publication && !Dialogue.confirmer(getScene().getWindow(),"Publier la correction ?",
                "Apprenant : " + copie.path("apprenant").asText() + "\nCopie #" + copie.path("id").asText()
                        + " · " + copie.path("langage").asText() + " · Niveau " + copie.path("rang").asText()
                        + "\nNote : " + valeur.toPlainString() + "/20 · Seuil : " + copie.path("seuil").asText()
                        + "\nDécision : " + (valide.isSelected() ? "Niveau validé" : "Niveau non validé")
                        + "\nCommentaire publié :\n" + commentaire.getText()
                        + "\n\nCette publication sera visible par cet apprenant et est définitive.","Publier"))return;
        ObjectNode d=demande(publication?"publier":"corriger").put("id",copie.path("id").asLong()).put("note",valeur)
                .put("commentaire",commentaire.getText()).put("valide",valide.isSelected());
        occupe(true);
        etatBrouillon.setText("Enregistrement de la copie #" + copie.path("id").asText() + "…");
        TaskRunner.run(() -> client.pedagogie(d), ok -> {
            correctionModifiee = false;
            filtres.setDisable(false);
            if (copie instanceof ObjectNode ligne) {
                ligne.set("note_brouillon", d.path("note"));
                ligne.put("commentaire_brouillon", d.path("commentaire").asText());
                ligne.put("decision_brouillon", d.path("valide").asBoolean());
                if (publication) {
                    ligne.put("statut", "CORRIGEE");
                    ligne.set("note", d.path("note"));
                    ligne.put("commentaire", d.path("commentaire").asText());
                    ligne.put("valide", d.path("valide").asBoolean());
                    ligne.put("publie_le", java.time.Instant.now().toString());
                }
            }
            occupe(false);
            table.refresh();
            detail.setText(details(copie));
            identiteCopie.setText("Copie #" + copie.path("id").asText() + " · " + copie.path("apprenant").asText()
                    + " · " + copie.path("langage").asText() + " · Niveau " + copie.path("rang").asText()
                    + " · " + copie.path("statut").asText());
            etatBrouillon.setText((publication ? "Correction publiée" : "Brouillon enregistré — invisible pour l’apprenant")
                    + " · Copie #" + copie.path("id").asText() + " · " + java.time.LocalTime.now().withNano(0));
        },erreur -> {
            occupe(false);
            etatBrouillon.setText("Échec : correction non enregistrée. Vos champs sont conservés sur cette copie. Réessayez. " + erreur.getMessage());
        });
    }
    private void afficherReponses(JsonNode copie) {
        cartesReponses.getChildren().clear();
        accesQuestions.getChildren().clear();questionLue=0;questionAvant.setDisable(true);questionApres.setDisable(true);positionQuestion.setText("Aucune question");
        identiteCopie.setText("Copie #" + copie.path("id").asText() + " · " + copie.path("apprenant").asText("Étudiant")
                + " · " + copie.path("langage").asText() + " · Niveau " + copie.path("rang").asText()
                + " · " + copie.path("statut").asText());
        lecture.setVvalue(0);
        try {
            JsonNode sujet = JSON.readTree(copie.path("sujet").asText("[]"));
            JsonNode reponses = JSON.readTree(copie.path("reponses").asText("{}"));
            int numero = 0;
            for (JsonNode q : sujet) {
                numero++;
                JsonNode valeur = reponses.get(q.path("id").asText());
                String texte = "";
                if (valeur != null && !valeur.isNull()) {
                    if ("QCM".equals(q.path("type").asText())) {
                        for (JsonNode proposition : q.path("propositions")) {
                            if (valeur.isIntegralNumber() && proposition.path("id").asLong() == valeur.asLong())
                                texte = proposition.path("texte").asText();
                        }
                    } else texte = valeur.asText();
                }
                boolean manquante = texte.isBlank();
                Label numeroLabel = new Label("QUESTION " + numero);
                numeroLabel.getStyleClass().add("badge-question-copie");
                Label type = new Label("QCM".equals(q.path("type").asText()) ? "Choix multiple" : "Réponse libre");
                HBox entete = new HBox(12, numeroLabel, type);
                entete.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                Label enonce = new Label(q.path("enonce").asText());
                enonce.setWrapText(true);
                enonce.getStyleClass().add("enonce-copie");
                Label statut = new Label(manquante ? "Réponse non renseignée" : "CORRIGEE".equals(copie.path("statut").asText())?"Réponse soumise — copie corrigée":"Réponse soumise — correction en attente");
                statut.setWrapText(true);
                statut.getStyleClass().add("statut-reponse-copie");
                Label reponse = new Label(manquante ? "Aucune réponse soumise pour cette question." : texte);
                reponse.setWrapText(true);
                reponse.setMaxWidth(Double.MAX_VALUE);
                reponse.setMinHeight(Region.USE_PREF_SIZE);
                reponse.setFocusTraversable(true);
                Button copier = new Button("Copier la réponse");
                copier.getStyleClass().add("btn-secondaire");
                copier.setAccessibleText("Copier la réponse à la question " + numero);
                copier.setDisable(manquante);
                String contenuReponse = texte;
                copier.setOnAction(e -> {
                    var contenu = new javafx.scene.input.ClipboardContent();
                    contenu.putString(contenuReponse);
                    javafx.scene.input.Clipboard.getSystemClipboard().setContent(contenu);
                });
                reponse.setAccessibleText("Réponse de l’étudiant à la question " + numero);
                reponse.getStyleClass().add("reponse-etudiant");
                if("CODE".equals(q.path("type").asText()))reponse.getStyleClass().add("reponse-code");
                Button agrandir=new Button("Lire cette réponse en grand");agrandir.getStyleClass().add("btn-primary");
                String contexte="Copie #"+copie.path("id").asText()+" · Question "+numero+" — "+q.path("enonce").asText();
                agrandir.setOnAction(e->ReponseEtendue.lire(getScene().getWindow(),contexte,contenuReponse));
                TitledPane sujetRepliable=new TitledPane("Énoncé de la question",enonce);sujetRepliable.setExpanded(true);
                VBox carte = new VBox(12, entete,sujetRepliable,statut,reponse,new FlowPane(8,8,agrandir,copier));
                carte.setMinHeight(Region.USE_PREF_SIZE);
                carte.getStyleClass().addAll("card", "carte-reponse");
                carte.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("manquante"), manquante);
                cartesReponses.getChildren().add(carte);
                Button acces = new Button("Q" + numero + (manquante ? " ○" : " ✓"));
                acces.getStyleClass().add("btn-secondaire");
                acces.setAccessibleText("Lire la question " + numero + (manquante ? ", sans réponse" : ", réponse saisie"));
                int indexQuestion=numero-1;acces.setOnAction(e->afficherQuestionLue(indexQuestion));
                accesQuestions.getChildren().add(acces);
            }
            afficherQuestionLue(0);
        } catch (Exception ex) {
            cartesReponses.getChildren().add(new Label("Impossible de lire les réponses de cette copie."));
        }
    }

    private void afficherQuestionLue(int index){
        int total=cartesReponses.getChildren().size();if(total==0)return;
        questionLue=Math.max(0,Math.min(index,total-1));
        for(int i=0;i<total;i++){var carte=cartesReponses.getChildren().get(i);carte.setVisible(i==questionLue);carte.setManaged(i==questionLue);}
        positionQuestion.setText("Question "+(questionLue+1)+" / "+total);
        questionAvant.setDisable(questionLue==0);questionApres.setDisable(questionLue==total-1);
        for(int i=0;i<accesQuestions.getChildren().size();i++)accesQuestions.getChildren().get(i).pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("question-active"),i==questionLue);
        lecture.setVvalue(0);
    }
    private static String statutLisible(JsonNode copie){return switch(copie.path("statut").asText()){
        case "CORRIGEE"->"Corrigée";case "SOUMISE"->"À corriger";case "EN_COURS"->"En cours";case "ANNULEE"->"Abandonnée";default->copie.path("statut").asText();};}

    private static String details(JsonNode copie) {
        StringBuilder b=new StringBuilder("Copie #"+copie.path("id").asText()+" — "+copie.path("statut").asText()+"\n");
        b.append("\nCode :\n").append(copie.path("code_source").asText(""));
        if(!copie.path("publie_le").isNull()) b.append("\n\nNote : ").append(copie.path("note").asText())
                .append("/20\nDécision : ").append(copie.path("valide").asBoolean()?"VALIDÉ":"NON VALIDÉ")
                .append("\nCorrection : ").append(copie.path("commentaire").asText());
        return b.toString();
    }
    private static boolean catalogueVide(javafx.stage.Window owner, JsonNode niveaux) {
        if (!niveaux.isEmpty()) return false;
        Dialogue.info(owner, "Aucun niveau disponible",
                "Aucun niveau modifiable n'est disponible pour ce compte. Si vous êtes enseignant, fermez cette fenêtre, puis ouvrez « Mes niveaux et contenus » → « 1 · Créer un niveau ». Le niveau créé en brouillon pourra ensuite recevoir son cours, son entraînement et son test. Les niveaux des autres enseignants ne sont pas modifiables.");
        return true;
    }

    public static void publierContenus(javafx.stage.Window owner) {
        choisirEditeur(owner, false);
    }
    public static void preparerTest(javafx.stage.Window owner) {
        choisirEditeur(owner, true);
    }
    public static void publierContenus(javafx.stage.Window owner, JsonNode niveau) {
        if (niveau != null) EditeurStructure.ouvrir(owner, niveau, false);
    }
    public static void preparerTest(javafx.stage.Window owner, JsonNode niveau) {
        if (niveau != null) EditeurStructure.ouvrir(owner, niveau, true);
    }
    private static void choisirEditeur(javafx.stage.Window owner, boolean test) {
        TaskRunner.run(() -> appeler(demande("catalogue-tests")), niveaux -> {
            if (catalogueVide(owner, niveaux)) return;
            ComboBox<JsonNode> choix = new ComboBox<>();
            niveaux.forEach(choix.getItems()::add);
            if (choix.getItems().size() == 1) choix.getSelectionModel().selectFirst();
            choix.setConverter(new javafx.util.StringConverter<>() {
                public String toString(JsonNode n) { return n == null ? "" : n.path("langage").asText()
                        + " · Niveau " + n.path("rang").asText() + " — " + n.path("titre").asText(); }
                public JsonNode fromString(String texte) { return null; }
            });
            choix.setMaxWidth(Double.MAX_VALUE);
            Dialog<ButtonType> selection = new Dialog<>();
            selection.initOwner(owner);
            selection.setTitle("Choisir le niveau à modifier");
            selection.getDialogPane().setContent(choix);
            selection.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            selection.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(choix.valueProperty().isNull());
            Dialogue.appliquerTheme(selection.getDialogPane(), owner);
            selection.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b -> EditeurStructure.ouvrir(owner, choix.getValue(), test));
        }, erreur -> Dialogue.erreur(owner, "Catalogue inaccessible", erreur.getMessage()));
    }
}
