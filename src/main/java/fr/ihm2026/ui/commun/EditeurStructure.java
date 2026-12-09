package fr.ihm2026.ui.commun;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import fr.ihm2026.core.TaskRunner;
import fr.ihm2026.reseau.Reseau;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import java.util.*;

/** Édition visuelle ordonnée, sans aplatir les blocs ni les choix des QCM. */
final class EditeurStructure {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Window owner;
    private final JsonNode niveau;
    private final boolean test;
    private final fr.ihm2026.api.service.ClientAuthentificationHttps client;
    private final List<ObjectNode> blocs = new ArrayList<>(), exercices = new ArrayList<>(), questions = new ArrayList<>();
    private final Label etat = new Label();
    private final VBox cartes = new VBox(12);
    private final Spinner<Integer> duree = new Spinner<>(1,480,45);
    private final Dialog<ButtonType> dialogue = new Dialog<>();
    private final VBox formulaire = new VBox(10);
    private long revision, version;
    private boolean sale, occupe;
    private String section = "blocs";

    private EditeurStructure(Window owner, JsonNode niveau, boolean test) {
        this.owner=owner; this.niveau=niveau; this.test=test;
        client=Reseau.sessionAuthentification();
    }
    static void ouvrir(Window owner, JsonNode niveau, boolean test) {
        EditeurStructure editeur = new EditeurStructure(owner,niveau,test);
        TaskRunner.run(() -> editeur.client.pedagogie(SuiviPedagogique.demande("edition-niveau")
                .put("niveau",niveau.path("id").asLong())), editeur::afficher,
                erreur -> Dialogue.erreur(owner,"Éditeur inaccessible",erreur.getMessage()));
    }
    private String cible() { return niveau.path("langage").asText()+" · Niveau "+niveau.path("rang").asText()+" — "+niveau.path("titre").asText(); }
    private void chargerListe(List<ObjectNode> liste, JsonNode valeurs) {
        liste.clear(); for(var valeur:valeurs) liste.add(((ObjectNode)valeur).deepCopy());
    }
    private void afficher(JsonNode donnees) {
        revision=donnees.path("revision").path(0).path("revision_edition").asLong();
        chargerListe(blocs,donnees.path("blocs")); chargerListe(exercices,donnees.path("exercices")); chargerListe(questions,donnees.path("questions"));
        if(donnees.path("tests").size()>0) duree.getValueFactory().setValue(donnees.path("tests").path(0).path("duree_minutes").asInt(45));
        for(var brouillon:donnees.path("brouillons")) {
            if(!(test?"test":"contenus").equals(brouillon.path("type_editeur").asText())) continue;
            version=brouillon.path("version").asLong();
            if(!Dialogue.confirmer(owner,"Reprendre le brouillon privé ?",cible()+"\nEnregistré le "+brouillon.path("modifie_le").asText()+". Il peut différer de la version publiée.","Reprendre")) continue;
            try {
                JsonNode contenu=JSON.readTree(brouillon.path("contenu").asText());
                if(contenu.path("structure").isObject()) {
                    JsonNode structure=contenu.path("structure");
                    chargerListe(blocs,structure.path("blocs")); chargerListe(exercices,structure.path("exercices")); chargerListe(questions,structure.path("questions"));
                } else {
                    blocs.clear(); exercices.clear(); questions.clear();
                    if(!contenu.path("cours").asText().isBlank()) blocs.add(JSON.createObjectNode().put("type","TEXTE").put("contenu",contenu.path("cours").asText()));
                    if(!contenu.path("exercice").asText().isBlank()) exercices.add(JSON.createObjectNode().put("enonce",contenu.path("exercice").asText()).put("code_depart",contenu.path("code").asText()));
                    contenu.path("questions").asText().lines().filter(l -> !l.isBlank()).forEach(l -> questions.add(JSON.createObjectNode().put("type","REPONSE_COURTE").put("enonce",l).put("bareme",1)));
                }
                duree.getValueFactory().setValue(contenu.path("dureeMinutes").asInt(45));
            } catch(Exception erreur) { Dialogue.erreur(owner,"Brouillon illisible","Aucun enregistrement effectué. Fermez cet éditeur et conservez le brouillon pour diagnostic."); return; }
        }
        etat.setWrapText(true); etat.setFocusTraversable(true);
        etat.setText("Contenu chargé — les corrections du QCM restent réservées au professeur. Aucune notation automatique.");
        dialogue.initOwner(owner); dialogue.setTitle(test?"Éditer le test structuré":"Éditer le cours et les exercices"); dialogue.setHeaderText(cible());
        if(test) {
            section="questions";
            formulaire.getChildren().addAll(new Label("Durée indicative (minutes)"),duree);
            duree.setAccessibleText("Durée indicative du test en minutes");
            duree.valueProperty().addListener((o,a,b)->modifier());
        } else {
            ToggleGroup sections=new ToggleGroup();
            RadioButton cours=new RadioButton("Blocs du cours"), pratique=new RadioButton("Exercices");
            cours.setToggleGroup(sections); pratique.setToggleGroup(sections); cours.setSelected(true);
            cours.setOnAction(e->{section="blocs";dessiner();}); pratique.setOnAction(e->{section="exercices";dessiner();});
            formulaire.getChildren().add(new FlowPane(10,8,cours,pratique));
        }
        Button ajouter=new Button(test?"Ajouter une question":"Ajouter un élément dans cette section");
        ajouter.setOnAction(e->{
            List<ObjectNode> liste=courante();
            int max=section.equals("blocs")?40:20;
            if(liste.size()>=max){etat.setText("Limite atteinte : "+max+" éléments.");return;}
            ObjectNode element=JSON.createObjectNode();
            if(section.equals("blocs"))element.put("type","TEXTE").put("contenu","").put("langage",niveau.path("langage").asText("python"));
            else if(section.equals("exercices"))element.put("enonce","").put("code_depart","");
            else element.put("type","REPONSE_COURTE").put("enonce","").put("bareme",1).putArray("propositions");
            liste.add(element);modifier();dessiner();
        });
        formulaire.getChildren().addAll(ajouter,cartes);
        ScrollPane scroll=new ScrollPane(formulaire);scroll.setFitToWidth(true);scroll.setPrefViewportWidth(740);scroll.setPrefViewportHeight(480);
        dialogue.getDialogPane().setContent(new VBox(10,etat,scroll));
        var sauverType=new ButtonType("Enregistrer le brouillon privé",ButtonBar.ButtonData.OTHER);
        var apercuType=new ButtonType("Prévisualiser",ButtonBar.ButtonData.OTHER);
        var publierType=new ButtonType("Publier",ButtonBar.ButtonData.OTHER);
        dialogue.getDialogPane().getButtonTypes().addAll(sauverType,apercuType,publierType,ButtonType.CLOSE);
        dialogue.getDialogPane().lookupButton(sauverType).addEventFilter(javafx.event.ActionEvent.ACTION,e->{e.consume();enregistrer(false);});
        dialogue.getDialogPane().lookupButton(publierType).addEventFilter(javafx.event.ActionEvent.ACTION,e->{e.consume();enregistrer(true);});
        dialogue.getDialogPane().lookupButton(apercuType).addEventFilter(javafx.event.ActionEvent.ACTION,e->{e.consume();previsualiser();});
        dialogue.setOnCloseRequest(e->{
            if(occupe || (sale && !Dialogue.confirmer(owner,"Fermer sans enregistrer ?",cible()+"\nLes dernières modifications non enregistrées seront perdues.","Fermer sans enregistrer")))e.consume();
        });
        Dialogue.appliquerTheme(dialogue.getDialogPane(),owner);dessiner();dialogue.showAndWait();
    }
    private List<ObjectNode> courante(){return section.equals("blocs")?blocs:section.equals("questions")?questions:exercices;}
    private void modifier(){sale=true;etat.setText("Modifications non enregistrées — brouillon privé ou publication explicite requis.");}
    private TextArea texte(ObjectNode objet,String champ,String nom,int lignes) {
        TextArea zone=new TextArea(objet.path(champ).asText("")); zone.setWrapText(true);zone.setPrefRowCount(lignes);zone.setAccessibleText(nom);
        if(champ.equals("code_depart") || (champ.equals("contenu") && "CODE".equals(objet.path("type").asText()))) zone.setStyle("-fx-font-family: monospace;");
        zone.textProperty().addListener((o,a,b)->{objet.put(champ,b);modifier();});return zone;
    }
    private void dessiner(){
        cartes.getChildren().clear(); List<ObjectNode> liste=courante();
        for(int i=0;i<liste.size();i++){
            int index=i;ObjectNode element=liste.get(i);VBox carte=new VBox(8);carte.getStyleClass().add("card");
            Button haut=new Button("↑ Monter"),bas=new Button("↓ Descendre"),supprimer=new Button("Retirer");
            haut.setDisable(i==0);bas.setDisable(i==liste.size()-1);
            haut.setOnAction(e->{Collections.swap(liste,index,index-1);modifier();dessiner();});
            bas.setOnAction(e->{Collections.swap(liste,index,index+1);modifier();dessiner();});
            supprimer.setOnAction(e->{if(Dialogue.confirmer(owner,"Retirer cet élément ?","Élément "+(index+1)+" de "+cible()+". La modification restera locale jusqu’à publication.","Retirer")){liste.remove(index);modifier();dessiner();}});
            carte.getChildren().add(new FlowPane(8,8,new Label((section.equals("questions")?"Question ":"Élément ")+(i+1)),haut,bas,supprimer));
            if(section.equals("blocs")){
                ComboBox<String> type=new ComboBox<>();type.getItems().addAll("TEXTE","CODE","IMAGE");type.setValue(element.path("type").asText("TEXTE"));type.setAccessibleText("Type du bloc "+(i+1));
                type.setOnAction(e->{element.put("type",type.getValue());modifier();dessiner();});carte.getChildren().add(type);
                if("CODE".equals(type.getValue())){
                    ComboBox<String> langue=new ComboBox<>();langue.getItems().addAll("java","python","cpp");langue.setValue(element.path("langage").asText(niveau.path("langage").asText("python")));
                    element.put("langage",langue.getValue());langue.setAccessibleText("Langage du bloc de code");langue.setOnAction(e->{element.put("langage",langue.getValue());modifier();});carte.getChildren().add(langue);
                }
                carte.getChildren().addAll(new Label("IMAGE".equals(type.getValue())?"Adresse HTTPS de l’image":"Contenu du bloc"),texte(element,"contenu","Contenu du bloc "+(i+1),5));
            }else{
                if(section.equals("questions")){
                    ComboBox<String> type=new ComboBox<>();type.getItems().addAll("QCM","REPONSE_COURTE","CODE");type.setValue(element.path("type").asText("REPONSE_COURTE"));type.setAccessibleText("Type de la question "+(i+1));
                    type.setOnAction(e->{element.put("type",type.getValue());modifier();dessiner();});
                    TextField bareme=new TextField(element.path("bareme").asText("1"));bareme.setAccessibleText("Barème de la question "+(i+1));
                    bareme.textProperty().addListener((o,a,b)->{try{element.put("bareme",new java.math.BigDecimal(b.replace(',','.')));}catch(NumberFormatException erreur){element.put("bareme",b);}modifier();});
                    carte.getChildren().addAll(type,new Label("Barème positif (deux décimales maximum)"),bareme);
                }
                carte.getChildren().addAll(new Label("Énoncé"),texte(element,"enonce","Énoncé "+(i+1),4));
                if(section.equals("exercices")){
                    ComboBox<String> categorie=new ComboBox<>();categorie.getItems().addAll("NON_CLASSE","PRATIQUE","THEORIQUE");categorie.setValue(element.path("categorie").asText("NON_CLASSE"));categorie.setAccessibleText("Catégorie de l’exercice "+(i+1));
                    categorie.setOnAction(e->{element.put("categorie",categorie.getValue());modifier();});
                    TextField theme=new TextField(element.path("theme").asText(""));theme.setPromptText("Ex. boucles, tableaux, programmation objet (120 caractères maximum)");theme.setAccessibleText("Thème de l’exercice "+(i+1));
                    theme.textProperty().addListener((o,a,b)->{element.put("theme",b);modifier();});
                    carte.getChildren().addAll(new Label("Catégorie (les QCM sont définis dans le test)"),categorie,new Label("Thème — vide : titre du niveau"),theme,new Label("Code de départ"),texte(element,"code_depart","Code de départ "+(i+1),5));
                }
                else if("QCM".equals(element.path("type").asText())) propositions(carte,element);
            }
            cartes.getChildren().add(carte);
        }
        if(liste.isEmpty())cartes.getChildren().add(new Label("Aucun élément. Utilisez Ajouter pour commencer."));
    }
    private void propositions(VBox carte,ObjectNode question){
        if(!question.path("propositions").isArray())question.putArray("propositions");
        ArrayNode choix=(ArrayNode)question.path("propositions");ToggleGroup groupe=new ToggleGroup();
        carte.getChildren().add(new Label("2 à 8 propositions · une seule réponse correcte (réservée au professeur)"));
        for(int i=0;i<choix.size();i++){
            int index=i;ObjectNode proposition=(ObjectNode)choix.get(i);
            RadioButton correcte=new RadioButton("Correcte");correcte.setToggleGroup(groupe);correcte.setSelected(proposition.path("correcte").asBoolean());correcte.setAccessibleText("Proposition correcte "+(i+1));
            correcte.setOnAction(e->{for(var p:choix)((ObjectNode)p).put("correcte",p==proposition);modifier();});
            Button retirer=new Button("Retirer le choix "+(i+1));retirer.setOnAction(e->{choix.remove(index);modifier();dessiner();});
            carte.getChildren().addAll(new FlowPane(8,8,new Label("Choix "+(i+1)),correcte,retirer),texte(proposition,"texte","Proposition "+(i+1),2));
        }
        Button ajouter=new Button("Ajouter une proposition");ajouter.setDisable(choix.size()>=8);
        ajouter.setOnAction(e->{choix.addObject().put("texte","").put("correcte",false);modifier();dessiner();});carte.getChildren().add(ajouter);
    }
    private ObjectNode structure(){ObjectNode resultat=JSON.createObjectNode();resultat.putArray("blocs").addAll(blocs);resultat.putArray("exercices").addAll(exercices);resultat.putArray("questions").addAll(questions);return resultat;}
    private void enregistrer(boolean publier){
        if(occupe)return;
        ObjectNode structure=structure();ObjectNode demande;
        if(publier){
            if(!Dialogue.confirmer(owner,"Publier ces modifications ?",cible()+"\n"+(test?questions.size()+" question(s)":blocs.size()+" bloc(s), "+exercices.size()+" exercice(s)")+"\nLes apprenants autorisés verront cette version. Les anciennes copies restent conservées.","Publier"))return;
            demande=SuiviPedagogique.demande(test?"preparer-test":"publier-contenus").put("niveau",niveau.path("id").asLong()).put("revisionEdition",revision).put("dureeMinutes",duree.getValue());
            if(test)demande.set("questions",structure.path("questions"));else{demande.set("blocs",structure.path("blocs"));demande.set("exercices",structure.path("exercices"));}
        }else{
            demande=SuiviPedagogique.demande("enregistrer-brouillon-contenu").put("niveau",niveau.path("id").asLong()).put("typeEditeur",test?"test":"contenus").put("version",version);
            demande.putObject("contenu").put("cours","").put("exercice","").put("code","").put("questions","").put("dureeMinutes",duree.getValue()).set("structure",structure);
        }
        if (demande.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>60000) {
            etat.setText("Contenu trop volumineux pour un envoi : réduisez la taille des blocs, du code ou des questions (60 Ko par requête). Aucun enregistrement effectué.");return;
        }
        ObjectNode instantane=demande.deepCopy();occupe=true;formulaire.setDisable(true);etat.setText(publier?"Publication en cours…":"Enregistrement du brouillon privé…");
        TaskRunner.run(()->client.pedagogie(instantane),ok->{
            occupe=false;sale=false;formulaire.setDisable(false);
            if(publier)revision=ok.path("revisionEdition").asLong();else version=ok.path("version").asLong();
            etat.setText((publier?"Publication confirmée":"Brouillon privé enregistré — non publié")+" · "+cible()+" · "+java.time.LocalTime.now().withNano(0));
        },erreur->{occupe=false;formulaire.setDisable(false);etat.setText("Échec : vos saisies sont conservées dans cette fenêtre. "+erreur.getMessage());});
    }
    private void previsualiser(){
        VBox vue=new VBox(12);
        if(test){int i=0;for(var q:questions){Label enonce=new Label("Question "+(++i)+" · "+q.path("type").asText()+" · "+q.path("bareme").asText()+" point(s)\n"+q.path("enonce").asText());enonce.setWrapText(true);vue.getChildren().add(enonce);if("QCM".equals(q.path("type").asText()))for(var p:q.path("propositions")){Label option=new Label("○ "+p.path("texte").asText());option.setWrapText(true);vue.getChildren().add(option);}}}
        else{for(var bloc:blocs){Label texte=new Label(bloc.path("type").asText()+"\n"+bloc.path("contenu").asText());texte.setWrapText(true);if("CODE".equals(bloc.path("type").asText()))texte.setStyle("-fx-font-family: monospace;");vue.getChildren().add(texte);}for(var exercice:exercices){Label texte=new Label("ENTRAÎNEMENT\n"+exercice.path("enonce").asText()+"\n"+exercice.path("code_depart").asText());texte.setWrapText(true);vue.getChildren().add(texte);}}
        ScrollPane scroll=new ScrollPane(vue);scroll.setFitToWidth(true);scroll.setPrefViewportWidth(680);scroll.setPrefViewportHeight(450);
        Dialog<ButtonType> preview=new Dialog<>();preview.initOwner(dialogue.getDialogPane().getScene().getWindow());preview.setTitle("Aperçu de lecture — "+cible());preview.getDialogPane().setContent(scroll);preview.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);Dialogue.appliquerTheme(preview.getDialogPane(),owner);preview.showAndWait();
    }
}
