package fr.ihm2026.ui.apprenant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;

/** Révision libre locale : aucun test noté, aucune exécution de code, aucune écriture en base. */
final class RevisionRapideView extends VBox {
    private final List<JsonNode> exercices=new ArrayList<>();
    private final Map<String,String> brouillons=new HashMap<>();
    private final Map<String,Integer> choixPrives=new HashMap<>();
    private final ComboBox<String> langue=new ComboBox<>(),type=new ComboBox<>();
    private final TextField recherche=new TextField();
    private final TableView<JsonNode> table=new TableView<>();
    private final VBox question=new VBox(10);
    private final Label total=new Label();
    RevisionRapideView(){
        super(10);
        Label aide=new Label("54 révisions rapides : par langue, 6 QCM, 6 pratiques et 6 théoriques. QCM : une question, 4 propositions, une seule bonne réponse. Sans note ni effet sur votre progression. Les saisies restent uniquement dans cette vue ; elles ne sont pas sauvegardées après sa fermeture. Le code n’est pas exécuté.");aide.setWrapText(true);
        langue.getItems().addAll("Toutes les langues","C++","Java","Python");langue.setValue("Toutes les langues");langue.setAccessibleText("Langue des révisions");
        type.getItems().addAll("Tous les types","QCM","Pratique","Théorique");type.setValue("Tous les types");type.setAccessibleText("Type de révision");
        recherche.setPromptText("Thème ou mot-clé…");recherche.setAccessibleText("Rechercher une révision par thème, titre ou énoncé");
        Button reset=new Button("Réinitialiser les filtres");reset.setOnAction(e->{langue.setValue("Toutes les langues");type.setValue("Tous les types");recherche.clear();});
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);table.setPrefHeight(210);table.setPlaceholder(new Label("Aucune révision pour ces filtres."));
        for(String[] c:new String[][]{{"langage","Langue"},{"type","Type"},{"theme","Thème"},{"titre","Exercice"},{"dureeMinutes","Minutes conseillées"}}){
            TableColumn<JsonNode,String> col=new TableColumn<>(c[1]);col.setCellValueFactory(v->new ReadOnlyStringWrapper(libelle(v.getValue(),c[0])));table.getColumns().add(col);
        }
        ScrollPane contenu=new ScrollPane(question);contenu.setFitToWidth(true);contenu.setPrefViewportHeight(330);VBox.setVgrow(contenu,Priority.ALWAYS);
        getChildren().addAll(aide,new FlowPane(8,8,langue,type,recherche,reset),total,table,contenu);
        table.getSelectionModel().selectedItemProperty().addListener((o,a,b)->afficher(b));
        langue.valueProperty().addListener((o,a,b)->filtrer());type.valueProperty().addListener((o,a,b)->filtrer());recherche.textProperty().addListener((o,a,b)->filtrer());
        try(var in=RevisionRapideView.class.getResourceAsStream("/fr/ihm2026/revision/exercices.json")){
            if(in==null)throw new IllegalStateException("Ressource de révision absente");
            new ObjectMapper().readTree(in).forEach(exercices::add);filtrer();
        }catch(Exception e){total.setText("Révisions indisponibles : "+e.getMessage());}
    }
    private static String libelle(JsonNode n,String cle){return switch(cle){
        case "langage"->switch(n.path(cle).asText()){case "cpp"->"C++";case "java"->"Java";default->"Python";};
        case "type"->switch(n.path(cle).asText()){case "PRATIQUE"->"Pratique";case "THEORIQUE"->"Théorique";default->"QCM";};default->n.path(cle).asText();};}
    private void filtrer(){
        JsonNode selection=table.getSelectionModel().getSelectedItem();String id=selection==null?"":selection.path("id").asText();
        String terme=recherche.getText().strip().toLowerCase(Locale.ROOT);
        table.getItems().setAll(exercices.stream().filter(n->("Toutes les langues".equals(langue.getValue())||langue.getValue().equals(libelle(n,"langage")))
            &&("Tous les types".equals(type.getValue())||type.getValue().equals(libelle(n,"type")))
            &&(n.path("theme").asText()+" "+n.path("titre").asText()+" "+n.path("enonce").asText()).toLowerCase(Locale.ROOT).contains(terme)).toList());
        total.setText(table.getItems().size()+" révision(s) sur "+exercices.size());
        var reprise=table.getItems().stream().filter(n->id.equals(n.path("id").asText())).findFirst();
        if(reprise.isPresent())table.getSelectionModel().select(reprise.get());else if(!table.getItems().isEmpty())table.getSelectionModel().selectFirst();else afficher(null);
    }
    private void afficher(JsonNode n){
        question.getChildren().clear();if(n==null){question.getChildren().add(new Label("Sélectionnez une révision."));return;}
        String id=n.path("id").asText();
        Label titre=new Label(libelle(n,"langage")+" · "+libelle(n,"type")+" · "+n.path("titre").asText());titre.getStyleClass().add("titre-bloc");titre.setWrapText(true);
        Label enonce=new Label(n.path("enonce").asText());enonce.setWrapText(true);
        Label resultat=new Label();resultat.setWrapText(true);resultat.setFocusTraversable(true);
        Button verifier=new Button("QCM".equals(n.path("type").asText())?"Vérifier ma réponse":"Voir une proposition de corrigé");
        TextArea corrige=new TextArea();corrige.setEditable(false);corrige.setWrapText(true);corrige.setPrefRowCount(7);corrige.setAccessibleText("Corrigé expliqué de la révision");corrige.setVisible(false);corrige.setManaged(false);
        question.getChildren().addAll(titre,enonce);
        if("QCM".equals(n.path("type").asText())){
            ToggleGroup groupe=new ToggleGroup();int index=0;
            for(var proposition:n.path("propositions")){
                int numero=index++;RadioButton option=new RadioButton((numero+1)+". "+proposition.asText());option.setWrapText(true);option.setToggleGroup(groupe);option.setUserData(numero);
                option.setSelected(choixPrives.getOrDefault(id,-1)==numero);option.setAccessibleText("Proposition "+(numero+1)+" sur 4 : "+proposition.asText());question.getChildren().add(option);
            }
            groupe.selectedToggleProperty().addListener((o,a,b)->{if(b!=null)choixPrives.put(id,(Integer)b.getUserData());resultat.setText("");corrige.setVisible(false);corrige.setManaged(false);});
            verifier.setOnAction(e->{if(groupe.getSelectedToggle()==null){resultat.setText("Choisissez une des quatre propositions avant de vérifier.");resultat.requestFocus();return;}
                int correcte=n.path("correcte").asInt();boolean juste=(Integer)groupe.getSelectedToggle().getUserData()==correcte;
                resultat.setText((juste?"Bonne réponse.":"À revoir. La bonne réponse est la proposition "+(correcte+1)+" : "+n.path("propositions").path(correcte).asText())+" Révision libre, aucune note enregistrée.");
                corrige.setText(n.path("corrige").asText());corrige.setVisible(true);corrige.setManaged(true);resultat.requestFocus();});
        }else{
            TextArea reponse=new TextArea(brouillons.getOrDefault(id,""));reponse.setWrapText(true);reponse.setPrefRowCount(6);reponse.setAccessibleText("Votre essai pour "+n.path("titre").asText());reponse.setPromptText("Écrivez votre essai avant de consulter le corrigé…");
            if("PRATIQUE".equals(n.path("type").asText()))reponse.setStyle("-fx-font-family: monospace;");
            reponse.textProperty().addListener((o,a,b)->brouillons.put(id,b));question.getChildren().add(reponse);
            verifier.setOnAction(e->{if(reponse.getText().isBlank()){resultat.setText("Essayez d’abord de répondre, même brièvement.");reponse.requestFocus();return;}
                corrige.setText(n.path("corrige").asText());corrige.setVisible(true);corrige.setManaged(true);resultat.setText("Comparez votre réponse : d’autres solutions peuvent être correctes. Aucune exécution ni notation automatique.");resultat.requestFocus();});
        }
        question.getChildren().addAll(verifier,resultat,corrige);
    }
}
