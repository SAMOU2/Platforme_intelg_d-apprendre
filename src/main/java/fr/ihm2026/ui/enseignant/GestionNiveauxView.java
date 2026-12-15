package fr.ihm2026.ui.enseignant;

import com.fasterxml.jackson.databind.JsonNode;
import fr.ihm2026.core.*;
import fr.ihm2026.ui.commun.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Gestion connectée des niveaux réels de l'enseignant, sans accès aux contenus des collègues. */
final class GestionNiveauxView extends VBox {
    private final ListView<JsonNode> niveaux=new ListView<>();
    private final Label etat=new Label();
    private final Button actualiser=new Button("Actualiser");
    GestionNiveauxView() {
        super(12);
        getChildren().add(new EnteteVue("Mes niveaux et contenus pédagogiques",
                "Les apprenants ne voient que ce qui est publié."));
        etat.setWrapText(true);
        niveaux.setCellFactory(v -> new ListCell<>() {
            @Override protected void updateItem(JsonNode n,boolean vide){super.updateItem(n,vide);
                setText(vide || n==null?null:n.path("langage").asText()+" · Niveau "+n.path("rang").asInt()+" — "+n.path("titre").asText()+" · "+n.path("statut").asText()+(n.path("archive_le").isNull()?"":" · ARCHIVÉ"));}
        });
        Button creer=new Button("1 · Créer un niveau");creer.setOnAction(e -> creer());
        Button contenus=new Button("2 · Publier cours et entraînement");
        contenus.setOnAction(e -> SuiviPedagogique.publierContenus(getScene().getWindow(), niveaux.getSelectionModel().getSelectedItem()));
        Button test=new Button("3 · Préparer le test final");test.setOnAction(e -> SuiviPedagogique.preparerTest(getScene().getWindow(), niveaux.getSelectionModel().getSelectedItem()));
        contenus.disableProperty().bind(niveaux.getSelectionModel().selectedItemProperty().isNull());
        test.disableProperty().bind(niveaux.getSelectionModel().selectedItemProperty().isNull());
        Button publier=new Button("4 · Publier le niveau sélectionné");
        publier.disableProperty().bind(niveaux.getSelectionModel().selectedItemProperty().isNull());
        publier.setOnAction(e -> {
            JsonNode choix=niveaux.getSelectionModel().getSelectedItem();
            Alert confirmation=new Alert(Alert.AlertType.CONFIRMATION,
                    "Ce niveau sera visible par vos apprenants affectés. À la première publication de ce langage, votre parcours remplacera les niveaux historiques dans leur parcours actif. Les anciennes notes/copies restent conservées, mais ne valident pas vos nouveaux niveaux. Continuer ?",
                    ButtonType.OK,ButtonType.CANCEL);
            confirmation.initOwner(getScene().getWindow());Dialogue.appliquerTheme(confirmation.getDialogPane(),getScene().getWindow());
            confirmation.showAndWait().filter(b -> b==ButtonType.OK).ifPresent(b -> {
                publier.disableProperty().unbind();publier.setDisable(true);
                TaskRunner.run(() -> SuiviPedagogique.appeler(SuiviPedagogique.demande("publier-niveau").put("niveau",choix.path("id").asLong())),
                    ok -> {publier.disableProperty().unbind();publier.disableProperty().bind(niveaux.getSelectionModel().selectedItemProperty().isNull());charger();},
                    erreur -> {publier.disableProperty().unbind();publier.disableProperty().bind(niveaux.getSelectionModel().selectedItemProperty().isNull());etat.setText(erreur.getMessage());});
            });
        });
        actualiser.setOnAction(e -> charger());
        Button modifier=new Button("Modifier / planifier"),archiver=new Button("Archiver / restaurer");
        modifier.disableProperty().bind(niveaux.getSelectionModel().selectedItemProperty().isNull());archiver.disableProperty().bind(niveaux.getSelectionModel().selectedItemProperty().isNull());
        modifier.setOnAction(e->gerer(false));archiver.setOnAction(e->gerer(true));
        FlowPane actions=new FlowPane(8,8,creer,contenus,test,publier,modifier,archiver,actualiser);
        // L'offre est ce que les apprenants lisent avant de s'inscrire eux-mêmes ; repliée par
        // défaut pour laisser la place à la liste des niveaux.
        TitledPane offre=new TitledPane("Mon offre de formation (catalogue des apprenants)",new OffreEnseignantView());
        offre.setExpanded(false);
        getChildren().addAll(actions,offre,etat,niveaux);VBox.setVgrow(niveaux,Priority.ALWAYS);charger();
    }
    private void charger(){
        long selection=niveaux.getSelectionModel().getSelectedItem()==null?0:niveaux.getSelectionModel().getSelectedItem().path("id").asLong();
        actualiser.setDisable(true);
        TaskRunner.run(() -> SuiviPedagogique.appeler(SuiviPedagogique.demande("catalogue-tests")),liste -> {
            niveaux.getItems().clear();liste.forEach(niveaux.getItems()::add);actualiser.setDisable(false);
            niveaux.getItems().stream().filter(n->n.path("id").asLong()==selection).findFirst().ifPresent(n->niveaux.getSelectionModel().select(n));
            etat.setText(liste.isEmpty()?"Vous n'avez pas encore de niveau. Créez votre niveau 1 dans le langage souhaité.":"Les brouillons restent invisibles aux apprenants. Sélectionnez un niveau : ses éditeurs ouvriront exactement ce niveau avec ses contenus existants.");
        },erreur -> {actualiser.setDisable(false);etat.setText(erreur.getMessage());});
    }
    private void gerer(boolean archive){
        JsonNode selection=niveaux.getSelectionModel().getSelectedItem();if(selection==null)return;
        TaskRunner.run(()->SuiviPedagogique.appeler(SuiviPedagogique.demande("impact-niveau").put("niveau",selection.path("id").asLong())),impact->{
            Dialog<ButtonType> dialogue=new Dialog<>();dialogue.initOwner(getScene().getWindow());dialogue.setTitle(archive?"Archiver / restaurer un niveau":"Modifier et planifier le niveau");
            dialogue.setHeaderText(selection.path("langage").asText()+" · Niveau "+impact.path("rang").asText()+" — "+impact.path("titre").asText());
            TextField titre=new TextField(impact.path("titre").asText()),motif=new TextField();
            Spinner<Integer> seuil=new Spinner<>(0,20,impact.path("seuil").asInt()),essais=new Spinner<>(1,10,impact.path("tentatives_max").asInt());
            DatePicker debut=new DatePicker(),fin=new DatePicker();
            if(!impact.path("periode_debut").isNull())debut.setValue(java.time.LocalDate.parse(impact.path("periode_debut").asText()));
            if(!impact.path("periode_fin").isNull())fin.setValue(java.time.LocalDate.parse(impact.path("periode_fin").asText()));
            debut.setEditable(false);fin.setEditable(false);
            Button sansDates=new Button("Retirer les dates");sansDates.setOnAction(e->{debut.setValue(null);fin.setValue(null);});
            Label resultat=new Label();resultat.setWrapText(true);
            boolean estArchive=!impact.path("archive_le").isNull();
            Label explication=new Label(impact.path("apprenants").asLong()+" apprenant(s) inscrit(s), "+impact.path("copies").asLong()+" copie(s), dont "+impact.path("copies_ouvertes").asLong()+" en cours/en correction.\n"
                    +(archive?(estArchive?"Restaurer rendra le niveau publié de nouveau visible selon ses dates.":"Archiver masque le niveau sans effacer copies, notes ni réponses. Les niveaux suivants publiés doivent être archivés d’abord.")
                    :"Le seuil et le quota s’appliquent aux prochaines tentatives. Les copies existantes gardent leur seuil initial. Les dates bornent l’accès au test, pas la visibilité du cours. Aucune publication automatique."));explication.setWrapText(true);explication.setMaxWidth(620);
            VBox formulaire=archive?new VBox(10,explication,new Label("Motif obligatoire"),motif):new VBox(10,explication,new Label("Titre"),titre,new Label("Seuil /20"),seuil,new Label("Tentatives maximum"),essais,new Label("Début (inclus)"),debut,new Label("Fin (incluse)"),fin,sansDates);
            dialogue.getDialogPane().setContent(new VBox(10,formulaire,resultat));
            var action=new ButtonType(archive?(estArchive?"Restaurer ce niveau":"Archiver ce niveau"):"Enregistrer les règles",ButtonBar.ButtonData.OK_DONE);
            dialogue.getDialogPane().getButtonTypes().addAll(action,ButtonType.CANCEL);boolean[] occupe={false};
            dialogue.setOnCloseRequest(e->{if(occupe[0])e.consume();});
            dialogue.getDialogPane().lookupButton(action).addEventFilter(javafx.event.ActionEvent.ACTION,e->{e.consume();if(occupe[0])return;
                String operation=archive?(estArchive?"restaurer-niveau":"archiver-niveau"):"modifier-niveau";
                var requete=SuiviPedagogique.demande(operation).put("niveau",selection.path("id").asLong()).put("revisionEdition",impact.path("revision_edition").asLong())
                        .put("titre",titre.getText()).put("seuil",seuil.getValue()).put("tentatives",essais.getValue()).put("motif",motif.getText())
                        .put("debut",debut.getValue()==null?"":debut.getValue().toString()).put("fin",fin.getValue()==null?"":fin.getValue().toString());
                occupe[0]=true;formulaire.setDisable(true);resultat.setText("Enregistrement…");
                TaskRunner.run(()->SuiviPedagogique.appeler(requete),ok->{occupe[0]=false;dialogue.close();charger();},erreur->{occupe[0]=false;formulaire.setDisable(false);resultat.setText("Aucune réussite confirmée ; champs conservés. "+erreur.getMessage());});
            });
            Dialogue.appliquerTheme(dialogue.getDialogPane(),getScene().getWindow());dialogue.showAndWait();
        },erreur->etat.setText(erreur.getMessage()));
    }
    private void creer(){
        Dialog<ButtonType> dialogue=new Dialog<>();dialogue.initOwner(getScene().getWindow());dialogue.setTitle("Créer un niveau réel");
        ComboBox<String> langue=new ComboBox<>();langue.getItems().addAll("python","java","cpp");langue.setValue(Session.langage().code());
        TextField titre=new TextField();titre.setPromptText("Exemple : Variables et types");
        Spinner<Integer> seuil=new Spinner<>(0,20,12),tentatives=new Spinner<>(1,10,3);
        Label aide=new Label("Le rang suivant est attribué automatiquement dans votre parcours de ce langage. Le niveau reste en brouillon jusqu'à publication explicite.");aide.setWrapText(true);aide.setMaxWidth(460);
        dialogue.getDialogPane().setContent(new VBox(10,aide,new Label("Langage"),langue,new Label("Titre"),titre,new Label("Seuil /20"),seuil,new Label("Tentatives maximum"),tentatives));
        dialogue.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        dialogue.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(titre.textProperty().isEmpty());
        Dialogue.appliquerTheme(dialogue.getDialogPane(),getScene().getWindow());
        dialogue.showAndWait().filter(b -> b==ButtonType.OK).ifPresent(b -> {
            var d=SuiviPedagogique.demande("creer-niveau").put("langage",langue.getValue()).put("titre",titre.getText()).put("seuil",seuil.getValue()).put("tentatives",tentatives.getValue());
            TaskRunner.run(() -> SuiviPedagogique.appeler(d),ok -> charger(),erreur -> etat.setText(erreur.getMessage()));
        });
    }
}
