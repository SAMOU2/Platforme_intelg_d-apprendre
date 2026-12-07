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
    private final Label detail = new Label();
    private final Label identiteCopie = new Label("Sélectionnez une copie pour lire les réponses.");
    private final FlowPane accesQuestions = new FlowPane(6, 6);
    private final ScrollPane lecture = new ScrollPane();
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
        etat.setWrapText(true);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        for(String cle:new String[]{"apprenant","enseignant","langage","rang","statut","note"}) {
            TableColumn<JsonNode,String> col=new TableColumn<>(cle);
            col.setCellValueFactory(v -> new ReadOnlyStringWrapper(v.getValue().path(cle).isNull()?"—":v.getValue().path(cle).asText("—")));
            table.getColumns().add(col);
        }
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
        correction.getChildren().addAll(new Label("Correction humaine"),note,commentaire,valide,new HBox(8,enregistrer,publier));
        correction.setVisible(enseignant);correction.setManaged(enseignant);correction.setDisable(true);
        table.getSelectionModel().selectedItemProperty().addListener((o,a,copie) -> {
            if(copie==null){detail.setText("");cartesReponses.getChildren().clear();accesQuestions.getChildren().clear();
            identiteCopie.setText("Sélectionnez une copie pour lire les réponses.");correction.setDisable(true);return;}
            detail.setText(details(copie));
            afficherReponses(copie);
            correction.setDisable(charge || !"SOUMISE".equals(copie.path("statut").asText()));
            note.setText(copie.path("note_brouillon").isNull()?"":copie.path("note_brouillon").asText(""));
            commentaire.setText(copie.path("commentaire_brouillon").asText(""));
            valide.setSelected(copie.path("decision_brouillon").asBoolean());
        });
        actualiser.setOnAction(e -> charger(enseignant));
        enregistrer.setOnAction(e -> corriger(false,enseignant));
        publier.setOnAction(e -> corriger(true,enseignant));
        lecture.setContent(new VBox(12, cartesReponses, detail));
        lecture.setFitToWidth(true);
        lecture.setPrefViewportHeight(340);
        getChildren().addAll(actualiser,etat,table,identiteCopie,accesQuestions,lecture,correction);
        VBox.setVgrow(lecture,Priority.ALWAYS);
        charger(enseignant);
    }
    private void occupe(boolean oui) {
        charge=oui;actualiser.setDisable(oui);table.setDisable(oui);
        var copie=table.getSelectionModel().getSelectedItem();
        correction.setDisable(oui || copie==null || !"SOUMISE".equals(copie.path("statut").asText()));
    }
    private void charger(boolean enseignant) {
        if(charge)return;occupe(true);etat.setText("Chargement depuis PC1…");
        TaskRunner.run(() -> {
            JsonNode copies=appeler(demande("copies"));
            JsonNode eleves=enseignant?appeler(demande("mes-apprenants")):JSON.createArrayNode();
            return new JsonNode[]{copies,eleves};
        }, resultat -> {
            table.getItems().clear();resultat[0].forEach(table.getItems()::add);
            StringBuilder noms=new StringBuilder();resultat[1].forEach(u -> noms.append(u.path("nom").asText()).append(" · "));
            etat.setText(enseignant ? "Apprenants inscrits à vos cours : " + (noms.isEmpty()?"aucun pour l'instant — les apprenants s'inscrivent depuis leur interface, acceptez leurs demandes ci-dessus":noms)
                    : "Les notes ne sont visibles qu'après publication par l'enseignant. Les copies en attente ne sont pas notées automatiquement.");
            detail.setText("");cartesReponses.getChildren().clear();accesQuestions.getChildren().clear();
            identiteCopie.setText("Sélectionnez une copie pour lire les réponses.");occupe(false);
        }, erreur -> {occupe(false);etat.setText(erreur.getMessage());});
    }
    private void corriger(boolean publication,boolean enseignant) {
        if(charge)return;
        JsonNode copie=table.getSelectionModel().getSelectedItem();if(copie==null)return;
        java.math.BigDecimal valeur;
        try {valeur=new java.math.BigDecimal(note.getText().strip().replace(',','.'));}
        catch(NumberFormatException ex){etat.setText("Saisissez une note numérique de 0 à 20.");return;}
        if(valeur.signum()<0 || valeur.compareTo(java.math.BigDecimal.valueOf(20))>0 || valeur.scale()>2
                || commentaire.getText().isBlank() || (valide.isSelected() && valeur.doubleValue()<copie.path("seuil").asDouble())) {
            etat.setText("Vérifiez la note (0–20), le commentaire et le seuil pour valider.");return;
        }
        if(publication && !Dialogue.confirmer(getScene().getWindow(),"Publier la correction ?",
                "La note, le commentaire et la décision seront visibles par l'apprenant. Cette publication est définitive.","Publier"))return;
        ObjectNode d=demande(publication?"publier":"corriger").put("id",copie.path("id").asLong()).put("note",valeur)
                .put("commentaire",commentaire.getText()).put("valide",valide.isSelected());
        occupe(true);
        TaskRunner.run(() -> appeler(d), ok -> {
            occupe(false);Notifications.afficher(getScene().getWindow(),Notifications.Type.SUCCES,
                    publication?"Correction publiée.":"Brouillon enregistré (invisible pour l'apprenant).");charger(enseignant);
        },erreur -> {occupe(false);etat.setText(erreur.getMessage());});
    }
    private void afficherReponses(JsonNode copie) {
        cartesReponses.getChildren().clear();
        accesQuestions.getChildren().clear();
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
                Label statut = new Label(manquante ? "○ Réponse non renseignée" : "✓ Réponse de l’étudiant (non évaluée)");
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
                VBox carte = new VBox(12, entete, enonce, new Separator(), statut, reponse, copier);
                carte.setMinHeight(Region.USE_PREF_SIZE);
                carte.getStyleClass().addAll("card", "carte-reponse");
                carte.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("manquante"), manquante);
                cartesReponses.getChildren().add(carte);
                Button acces = new Button("Q" + numero + (manquante ? " ○" : " ✓"));
                acces.getStyleClass().add("btn-secondaire");
                acces.setAccessibleText("Lire la question " + numero + (manquante ? ", sans réponse" : ", réponse saisie"));
                acces.setOnAction(e -> {
                    lecture.applyCss();
                    lecture.layout();
                    double hauteur = lecture.getContent().getBoundsInLocal().getHeight() - lecture.getViewportBounds().getHeight();
                    lecture.setVvalue(hauteur <= 0 ? 0 : Math.min(1, Math.max(0, carte.getBoundsInParent().getMinY() / hauteur)));
                    reponse.requestFocus();
                });
                accesQuestions.getChildren().add(acces);
            }
        } catch (Exception ex) {
            cartesReponses.getChildren().add(new Label("Impossible de lire les réponses de cette copie."));
        }
    }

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
        TaskRunner.run(() -> appeler(demande("catalogue-tests")), niveaux -> {
            if (catalogueVide(owner, niveaux)) return;
            ComboBox<JsonNode> choix=new ComboBox<>();niveaux.forEach(choix.getItems()::add);
            choix.setConverter(new javafx.util.StringConverter<>() {
                public String toString(JsonNode n){return n==null?"":n.path("langage").asText()+" · Niveau "+n.path("rang").asText()+" · "+n.path("titre").asText()+" · "+n.path("statut").asText();}
                public JsonNode fromString(String s){return null;}
            });
            choix.setPromptText("Sélectionnez le niveau à préparer");
            choix.setMaxWidth(Double.MAX_VALUE);
            choix.setPrefWidth(620);
            if (choix.getItems().size() == 1) choix.getSelectionModel().selectFirst();
            TextArea cours=new TextArea(),exercice=new TextArea(),code=new TextArea();
            cours.setPrefRowCount(6);exercice.setPrefRowCount(4);code.setPrefRowCount(4);
            cours.setWrapText(true);exercice.setWrapText(true);
            Label avertissement=new Label("Publication pour tous les apprenants de ce niveau. Remplace les contenus actifs, sans supprimer leurs anciennes versions. Les copies et tests sont conservés.");avertissement.setWrapText(true);
            VBox form=new VBox(8,avertissement,new Label("Niveau à préparer"),choix,new Label("Cours et explications"),cours,new Label("Énoncé d'entraînement"),exercice,new Label("Code de départ (facultatif)"),code);
            ScrollPane scroll=new ScrollPane(form);scroll.setFitToWidth(true);scroll.setPrefViewportHeight(500);scroll.setPrefViewportWidth(620);
            Dialog<ButtonType> dialogue=new Dialog<>();dialogue.initOwner(owner);dialogue.setTitle("Publier le cours et l'entraînement");
            dialogue.getDialogPane().setContent(scroll);dialogue.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
            Dialogue.appliquerTheme(dialogue.getDialogPane(),owner);
            dialogue.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(choix.valueProperty().isNull().or(cours.textProperty().isEmpty()).or(exercice.textProperty().isEmpty()));
            dialogue.showAndWait().filter(b -> b==ButtonType.OK).ifPresent(b -> {
                ObjectNode d=demande("publier-contenus").put("niveau",choix.getValue().path("id").asLong())
                        .put("cours",cours.getText()).put("exercice",exercice.getText()).put("code",code.getText());
                TaskRunner.run(() -> appeler(d),ok -> Notifications.afficher(owner,Notifications.Type.SUCCES,"Cours et entraînement publiés. Actualisez le parcours apprenant."),
                        erreur -> Dialogue.erreur(owner,"Publication impossible",erreur.getMessage()));
            });
        },erreur -> Dialogue.erreur(owner,"Catalogue inaccessible",erreur.getMessage()));
    }

    public static void preparerTest(javafx.stage.Window owner) {
        TaskRunner.run(() -> appeler(demande("catalogue-tests")), niveaux -> {
            if (catalogueVide(owner, niveaux)) return;
            ComboBox<JsonNode> choix=new ComboBox<>();niveaux.forEach(choix.getItems()::add);
            choix.setConverter(new javafx.util.StringConverter<>() {
                public String toString(JsonNode n){return n==null?"":n.path("langage").asText()+" · Niveau "+n.path("rang").asText()+" · "+n.path("titre").asText()+" · "+n.path("statut").asText();}
                public JsonNode fromString(String s){return null;}
            });
            choix.setPromptText("Sélectionnez le niveau à préparer");
            choix.setMaxWidth(Double.MAX_VALUE);
            choix.setPrefWidth(620);
            if (choix.getItems().size() == 1) choix.getSelectionModel().selectFirst();
            Spinner<Integer> duree = new Spinner<>(1, 480, 45);
            duree.setAccessibleText("Durée indicative du test en minutes, de 1 à 480");
            Label regleTemps = new Label("À la fin du temps : avertissement uniquement. L’étudiant peut compléter toutes les réponses avant de soumettre.");
            regleTemps.setWrapText(true);
            TextArea questions=new TextArea();questions.setPromptText("Une question à réponse libre par ligne (1 à 20). Pas de corrigé ici.");questions.setPrefRowCount(8);questions.setWrapText(true);
            Label aide=new Label("Ce sujet remplacera les questions actives du niveau pour les futures tentatives. Les anciennes copies restent conservées. Correction manuelle par l'enseignant affecté.");aide.setWrapText(true);
            Dialog<ButtonType> dialog=new Dialog<>();dialog.initOwner(owner);dialog.setTitle("Configurer un sujet de test");
            dialog.getDialogPane().setContent(new VBox(10,aide,new Label("Niveau à préparer"),choix,new Label("Durée indicative (minutes)"),duree,regleTemps,questions));dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
            Dialogue.appliquerTheme(dialog.getDialogPane(),owner);
            dialog.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(choix.valueProperty().isNull().or(questions.textProperty().isEmpty()));
            dialog.showAndWait().filter(b -> b==ButtonType.OK).ifPresent(b -> {
                ObjectNode d=demande("preparer-test").put("niveau",choix.getValue().path("id").asLong())
                        .put("dureeMinutes", duree.getValue());
                ArrayNode liste=d.putArray("questions");questions.getText().lines().filter(l -> !l.isBlank()).forEach(liste::add);
                TaskRunner.run(() -> appeler(d),ok -> Notifications.afficher(owner,Notifications.Type.SUCCES,"Sujet enregistré pour les prochaines tentatives."),
                        erreur -> Dialogue.erreur(owner,"Sujet non enregistré",erreur.getMessage()));
            });
        },erreur -> Dialogue.erreur(owner,"Catalogue inaccessible",erreur.getMessage()));
    }
}
