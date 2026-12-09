package fr.ihm2026.ui.commun;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

/** Lecture/saisie spacieuse sans remplacer la réponse ni sa logique de sauvegarde. */
public final class ReponseEtendue {
    private ReponseEtendue() { }
    public static Button bouton(TextArea source,String contexte){
        Button agrandir=new Button(source.isEditable()?"Agrandir ma réponse":"Lire la réponse en grand");
        agrandir.getStyleClass().add("btn-secondaire");agrandir.setAccessibleText(agrandir.getText()+" — "+contexte);
        agrandir.disableProperty().bind(source.disabledProperty());
        agrandir.setOnAction(e->ouvrir(source,contexte));return agrandir;
    }
    public static void ouvrir(TextArea source,String contexte){
        Window owner=source.getScene()==null?null:source.getScene().getWindow();
        Dialog<ButtonType> dialogue=new Dialog<>();if(owner!=null)dialogue.initOwner(owner);
        dialogue.setTitle(source.isEditable()?"Ma réponse — espace de rédaction":"Réponse — lecture détaillée");dialogue.setResizable(true);
        TextArea grand=new TextArea();grand.setEditable(source.isEditable());grand.setWrapText(source.isWrapText());grand.getStyleClass().add("reponse-etendue");
        grand.setAccessibleText(contexte);grand.textProperty().bindBidirectional(source.textProperty());
        Label titre=new Label(contexte);titre.setWrapText(true);titre.setMaxWidth(Double.MAX_VALUE);titre.getStyleClass().add("enonce-copie");
        TitledPane enonce=new TitledPane("Afficher / masquer l’énoncé et le contexte",titre);enonce.setExpanded(false);
        Label aide=new Label(source.isEditable()?"Vous modifiez la même réponse. La sauvegarde et les éventuelles erreurs restent gérées par l’écran d’origine. Fermer cette fenêtre ne soumet pas votre travail.":"Réponse en lecture seule. Sélectionnez le texte pour le copier.");aide.setWrapText(true);
        VBox contenu=new VBox(12,enonce,aide,grand);VBox.setVgrow(grand,Priority.ALWAYS);contenu.setMinSize(0,0);
        dialogue.getDialogPane().setContent(contenu);dialogue.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        double largeur=owner==null?950:Math.min(1100,owner.getWidth()*.9),hauteur=owner==null?650:owner.getHeight()*.86;
        dialogue.getDialogPane().setPrefSize(largeur,hauteur);Dialogue.appliquerTheme(dialogue.getDialogPane(),owner);
        dialogue.setOnShown(e->grand.requestFocus());
        try{dialogue.showAndWait();}finally{grand.textProperty().unbindBidirectional(source.textProperty());source.requestFocus();}
    }
    public static void lire(Window owner,String contexte,String reponse){
        // Une source en lecture seule n'est jamais connectée à une copie modifiable.
        TextArea source=new TextArea(reponse);source.setEditable(false);source.setWrapText(true);
        Dialog<ButtonType> dialogue=new Dialog<>();if(owner!=null)dialogue.initOwner(owner);dialogue.setResizable(true);dialogue.setTitle("Réponse de la copie — lecture détaillée");
        Label titre=new Label(contexte);titre.setWrapText(true);titre.getStyleClass().add("enonce-copie");
        TitledPane enonce=new TitledPane("Énoncé et contexte",titre);enonce.setExpanded(false);
        source.getStyleClass().add("reponse-etendue");source.setAccessibleText("Réponse de la copie, en lecture seule");
        VBox contenu=new VBox(12,enonce,source);VBox.setVgrow(source,Priority.ALWAYS);
        dialogue.getDialogPane().setContent(contenu);dialogue.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialogue.getDialogPane().setPrefSize(owner==null?950:Math.min(1100,owner.getWidth()*.9),owner==null?650:owner.getHeight()*.86);
        Dialogue.appliquerTheme(dialogue.getDialogPane(),owner);dialogue.showAndWait();
    }
}
