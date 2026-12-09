package fr.ihm2026.ui.commun;

import fr.ihm2026.core.Animations;
import javafx.animation.*;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import java.util.*;

/** Personnages décoratifs vectoriels, sans lecture des données saisies. */
final class MascottesConnexion extends VBox {
    private final List<Group> yeux=new ArrayList<>();
    private final Timeline rythme=new Timeline(new KeyFrame(Duration.seconds(4),e->cligner()));
    private final List<Animation> gestes=new ArrayList<>();
    private boolean pause,secret;
    MascottesConnexion(){
        super(12);getStyleClass().add("connexion-mascottes");setPrefWidth(240);setMinWidth(240);setMaxWidth(240);
        Pane dessin=new Pane();dessin.setPrefSize(240,300);dessin.setMinHeight(300);dessin.setMouseTransparent(true);dessin.setFocusTraversable(false);
        personnage(dessin,12,62,85,205,"mascotte-rose");personnage(dessin,82,120,66,147,"mascotte-turquoise");
        personnage(dessin,139,160,63,107,"mascotte-bleue");personnage(dessin,190,95,49,172,"mascotte-jaune");
        Button mouvement=new Button("Mettre l’animation en pause");mouvement.setWrapText(true);mouvement.setMaxWidth(240);
        mouvement.setOnAction(e->{pause=!pause;mouvement.setText(pause?"Reprendre l’animation":"Mettre l’animation en pause");synchroniser();});
        getChildren().addAll(dessin,mouvement);rythme.setCycleCount(Animation.INDEFINITE);
        sceneProperty().addListener((o,a,b)->{if(a!=null)a.windowProperty().removeListener(fenetreChangee);if(b!=null)b.windowProperty().addListener(fenetreChangee);observer(b==null?null:b.getWindow());});
        visibleProperty().addListener((o,a,b)->synchroniser());
    }
    private final javafx.beans.value.ChangeListener<Boolean> affichage=(o,a,b)->synchroniser();
    private final javafx.beans.value.ChangeListener<javafx.stage.Window> fenetreChangee=(o,a,b)->observer(b);
    private javafx.stage.Window fenetre;
    private void observer(javafx.stage.Window nouvelle){if(fenetre!=null)fenetre.showingProperty().removeListener(affichage);fenetre=nouvelle;if(fenetre!=null)fenetre.showingProperty().addListener(affichage);synchroniser();}
    private void personnage(Pane dessin,double x,double y,double largeur,double hauteur,String couleur){
        Rectangle corps=new Rectangle(largeur,hauteur);corps.setArcWidth(largeur);corps.setArcHeight(largeur);corps.getStyleClass().add(couleur);
        Group personnage=new Group(corps);personnage.setLayoutX(x);personnage.setLayoutY(y);
        for(double position:new double[]{largeur*.33,largeur*.70}){
            Circle blanc=new Circle(8);blanc.getStyleClass().add("mascotte-oeil");Circle pupille=new Circle(3.5);pupille.setTranslateX(2);pupille.getStyleClass().add("mascotte-pupille");
            Group oeil=new Group(blanc,pupille);oeil.setLayoutX(position);oeil.setLayoutY(largeur*.55);yeux.add(oeil);personnage.getChildren().add(oeil);
        }
        dessin.getChildren().add(personnage);
    }
    void protegerSaisie(boolean proteger){secret=proteger;synchroniser();}
    private void synchroniser(){
        rythme.stop();gestes.forEach(Animations::arreter);gestes.clear();yeux.forEach(o->o.setScaleY(secret?.12:1));
        if(!pause&&!secret&&Animations.actives()&&isVisible()&&getScene()!=null&&fenetre!=null&&fenetre.isShowing()){
            Animations.suivre(rythme);rythme.playFromStart();
        }else Animations.arreter(rythme);
    }
    private void cligner(){
        if(!Animations.actives()){synchroniser();return;}
        gestes.forEach(Animations::arreter);gestes.clear();
        for(Group oeil:yeux){ScaleTransition clignement=new ScaleTransition(Duration.millis(130),oeil);clignement.setFromY(1);clignement.setToY(.12);clignement.setAutoReverse(true);clignement.setCycleCount(2);clignement.setOnFinished(e->oeil.setScaleY(1));Animations.suivre(clignement);gestes.add(clignement);clignement.play();}
    }
}
