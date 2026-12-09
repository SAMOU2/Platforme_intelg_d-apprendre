package fr.ihm2026.ui.apprenant;

import com.fasterxml.jackson.databind.JsonNode;
import fr.ihm2026.core.*;
import fr.ihm2026.reseau.Reseau;
import fr.ihm2026.ui.commun.*;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Catalogue des contenus publiés des formations auxquelles le compte est inscrit. */
public final class BanqueExercicesView extends VBox {
    private final ComboBox<String> langue=new ComboBox<>(),type=new ComboBox<>();
    private final TextField theme=new TextField(),recherche=new TextField();
    private final TableView<JsonNode> table=new TableView<>();
    private final Label etat=new Label();
    private final TextArea detail=new TextArea();
    private final Button appliquer=new Button("Appliquer les filtres"),precedent=new Button("Page précédente"),suivant=new Button("Page suivante"),ouvrir=new Button("Ouvrir les exercices du niveau");
    private int page=1;
    private boolean occupe;
    public BanqueExercicesView(Router router){
        super(10);
        appliquer.getStyleClass().add("btn-primary");ouvrir.getStyleClass().add("btn-primary");
        precedent.getStyleClass().add("btn-secondaire");suivant.getStyleClass().add("btn-secondaire");
        getChildren().add(new EnteteVue("Exercices de mes formations","Entraînements et accès aux évaluations QCM des formations auxquelles vous êtes inscrit. Les prérequis des niveaux restent applicables."));
        langue.getItems().addAll("Toutes les langues","C++","Java","Python");langue.setValue("Toutes les langues");langue.setAccessibleText("Filtrer par langue");
        type.getItems().addAll("Tous les types","QCM (évaluation)","Exercice pratique","Théorique","Non classé");type.setValue("Tous les types");type.setAccessibleText("Filtrer par type d’exercice");
        theme.setPromptText("Thème : boucles, tableaux…");theme.setAccessibleText("Thème, contient le texte saisi");
        recherche.setPromptText("Rechercher un cours, un enseignant, un énoncé…");recherche.setAccessibleText("Recherche d’exercices");
        Button reset=new Button("Réinitialiser");reset.getStyleClass().add("btn-secondaire");reset.setOnAction(e->{langue.setValue("Toutes les langues");type.setValue("Tous les types");theme.clear();recherche.clear();page=1;charger();});
        reset.disableProperty().bind(appliquer.disableProperty());langue.disableProperty().bind(appliquer.disableProperty());type.disableProperty().bind(appliquer.disableProperty());theme.disableProperty().bind(appliquer.disableProperty());recherche.disableProperty().bind(appliquer.disableProperty());
        appliquer.setOnAction(e->{page=1;charger();});recherche.setOnAction(e->appliquer.fire());theme.setOnAction(e->appliquer.fire());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);table.setPrefHeight(300);table.setPlaceholder(new Label("Aucun exercice. Vérifiez vos filtres et vos inscriptions acceptées."));
        for(String[] c:new String[][]{{"langage","Langue"},{"type","Type"},{"theme","Thème"},{"cours","Cours / niveau"},{"enseignant","Enseignant"},{"accessible","Accès"}}){
            TableColumn<JsonNode,String> col=new TableColumn<>(c[1]);col.setCellValueFactory(v->new ReadOnlyStringWrapper(afficher(v.getValue(),c[0])));table.getColumns().add(col);
        }
        detail.setEditable(false);detail.setWrapText(true);detail.setPrefRowCount(5);detail.setAccessibleText("Aperçu de l’exercice sélectionné");
        table.getSelectionModel().selectedItemProperty().addListener((o,a,b)->{
            detail.setText(b==null?"Sélectionnez un exercice.":afficher(b,"langage")+" · Niveau "+b.path("rang").asInt()+" · "+b.path("cours").asText()+"\n"+b.path("apercu").asText());
            ouvrir.setText(b!=null&&"QCM".equals(b.path("type").asText())?"Préparer l’évaluation QCM":"Ouvrir les exercices du niveau");ouvrir.setDisable(occupe||b==null||!b.path("accessible").asBoolean());
        });
        ouvrir.setDisable(true);ouvrir.setOnAction(e->{var n=table.getSelectionModel().getSelectedItem();if(n==null||!n.path("accessible").asBoolean())return;
            Session.setLangage(switch(n.path("langage").asText()){case "cpp"->Session.Langage.CPP;case "java"->Session.Langage.JAVA;default->Session.Langage.PYTHON;});
            Session.setNiveauServeurId(n.path("niveau_id").asLong());Session.setRangNiveauCourant(n.path("rang").asInt());
            Session.setEtapeAtelier("QCM".equals(n.path("type").asText())?Session.EtapeAtelier.TEST:Session.EtapeAtelier.EXERCICES);router.go(Router.ATELIER);
        });
        precedent.setOnAction(e->{page--;charger();});suivant.setOnAction(e->{page++;charger();});etat.setWrapText(true);etat.setFocusTraversable(true);
        FlowPane filtres=new FlowPane(8,8,langue,type,theme,recherche,appliquer,reset);
        getChildren().addAll(filtres,etat,table,detail,new FlowPane(8,8,precedent,suivant,ouvrir));VBox.setVgrow(table,Priority.ALWAYS);
        if(Reseau.sessionCompteInstallee())charger();else{filtres.setDisable(true);precedent.setDisable(true);suivant.setDisable(true);etat.setText("Connectez-vous au serveur avec votre compte apprenant pour retrouver les exercices de vos inscriptions.");}
        var elements=new java.util.ArrayList<>(getChildren());getChildren().clear();VBox formations=new VBox(10);formations.getChildren().setAll(elements);
        Tab cours=new Tab("Mes formations",formations),revision=new Tab("Révision rapide — 54 exercices",new RevisionRapideView());cours.setClosable(false);revision.setClosable(false);
        TabPane onglets=new TabPane(cours,revision);onglets.setAccessibleText("Exercices des formations et révisions rapides libres");getChildren().add(onglets);VBox.setVgrow(onglets,Priority.ALWAYS);
    }
    private static String afficher(JsonNode n,String champ){return switch(champ){
        case "accessible"->n.path(champ).asBoolean()?"Disponible":"Niveau précédent à valider";
        case "langage"->switch(n.path(champ).asText()){case "cpp"->"C++";case "java"->"Java";default->"Python";};
        case "type"->switch(n.path(champ).asText()){case "QCM"->"QCM (évaluation)";case "PRATIQUE"->"Pratique";case "THEORIQUE"->"Théorique";default->"Non classé";};
        default->n.path(champ).asText();};}
    private void charger(){
        if(occupe)return;occupe=true;appliquer.setDisable(true);precedent.setDisable(true);suivant.setDisable(true);ouvrir.setDisable(true);etat.setText("Chargement des exercices…");
        var d=SuiviPedagogique.demande("catalogue-exercices").put("page",page).put("theme",theme.getText()).put("recherche",recherche.getText())
            .put("langage",switch(langue.getValue()){case "C++"->"cpp";case "Java"->"java";case "Python"->"python";default->"TOUS";})
            .put("type",switch(type.getValue()){case "QCM (évaluation)"->"QCM";case "Exercice pratique"->"PRATIQUE";case "Théorique"->"THEORIQUE";case "Non classé"->"NON_CLASSE";default->"TOUS";});
        TaskRunner.run(()->SuiviPedagogique.appeler(d),resultat->{
            occupe=false;page=resultat.path("page").asInt(1);table.getItems().clear();resultat.path("exercices").forEach(table.getItems()::add);
            appliquer.setDisable(false);precedent.setDisable(page<=1);suivant.setDisable(page>=resultat.path("pages").asInt(1));
            etat.setText(resultat.path("total").asLong()+" élément(s) · Page "+page+" / "+resultat.path("pages").asInt(1)+". Les exercices anciens restent « Non classé » jusqu’au classement par l’enseignant.");
            Router.contenuCharge(this);
        },erreur->{occupe=false;appliquer.setDisable(false);etat.setText("Catalogue indisponible, aucun résultat actualisé confirmé. Réessayez avec Appliquer les filtres. "+erreur.getMessage());});
    }
}
