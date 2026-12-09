package fr.ihm2026.ui.commun;

import fr.ihm2026.core.Animations;
import javafx.animation.*;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Shape;
import javafx.util.Duration;
import java.util.*;

/** Personnages décoratifs vectoriels, sans lecture des données saisies. */
final class MascottesConnexion extends VBox {
    private final List<Group> yeux=new ArrayList<>();
    private final List<Circle> pupilles=new ArrayList<>();
    private boolean pause,secret;
    private final javafx.event.EventHandler<javafx.scene.input.MouseEvent> regard=e->{
        if(pause||secret||!Animations.actives()||!isVisible())return;
        for(Circle pupille:pupilles){var point=pupille.getParent().sceneToLocal(e.getSceneX(),e.getSceneY());double longueur=Math.max(1,Math.hypot(point.getX(),point.getY()));pupille.setTranslateX(3*point.getX()/longueur);pupille.setTranslateY(2*point.getY()/longueur);}
    };
    private final Timeline rythme=new Timeline(new KeyFrame(Duration.seconds(4),e->cligner()));
    private final List<Animation> gestes=new ArrayList<>();
    MascottesConnexion(){
        super(12);getStyleClass().add("connexion-mascottes");setPrefWidth(300);setMinWidth(300);setMaxWidth(300);
        Pane dessin=new Pane();dessin.setPrefSize(284,300);dessin.setMinHeight(300);dessin.setMouseTransparent(true);dessin.setFocusTraversable(false);
        // Silhouettes géométriques originales inspirées de la référence : même ligne de sol.
        personnage(dessin,new Polygon(42,260,64,45,144,45,128,260),"mascotte-violette",100,75,9);
        personnage(dessin,new Polygon(126,260,136,100,198,100,190,260),"mascotte-noire",166,123,8);
        Arc orange=new Arc(87,260,84,79,0,180);orange.setType(ArcType.ROUND);
        personnage(dessin,orange,"mascotte-orange",122,211,7);
        Rectangle jaune=new Rectangle(188,135,64,125);jaune.setArcWidth(64);jaune.setArcHeight(64);
        Rectangle piedJaune=new Rectangle(188,198,64,62);piedJaune.getStyleClass().add("mascotte-jaune");
        personnage(dessin,jaune,"mascotte-jaune",221,158,6);dessin.getChildren().add(piedJaune);
        Button mouvement=new Button("Mettre l’animation en pause");mouvement.setWrapText(true);mouvement.setMaxWidth(280);
        mouvement.setOnAction(e->{pause=!pause;mouvement.setText(pause?"Reprendre l’animation":"Mettre l’animation en pause");synchroniser();});
        getChildren().addAll(dessin,mouvement);rythme.setCycleCount(Animation.INDEFINITE);
        sceneProperty().addListener((o,a,b)->{
            if(a!=null){a.windowProperty().removeListener(fenetreChangee);a.removeEventHandler(javafx.scene.input.MouseEvent.MOUSE_MOVED,regard);}
            if(b!=null){b.windowProperty().addListener(fenetreChangee);b.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_MOVED,regard);}
            observer(b==null?null:b.getWindow());
        });
        visibleProperty().addListener((o,a,b)->synchroniser());
    }
    private final javafx.beans.value.ChangeListener<Boolean> affichage=(o,a,b)->synchroniser();
    private final javafx.beans.value.ChangeListener<javafx.stage.Window> fenetreChangee=(o,a,b)->observer(b);
    private javafx.stage.Window fenetre;
    private void observer(javafx.stage.Window nouvelle){if(fenetre!=null)fenetre.showingProperty().removeListener(affichage);fenetre=nouvelle;if(fenetre!=null)fenetre.showingProperty().addListener(affichage);synchroniser();}
    private void personnage(Pane dessin,Shape corps,String couleur,double x,double y,double espacement){
        corps.getStyleClass().add(couleur);Group personnage=new Group(corps);
        for(double position:new double[]{x-espacement,x+espacement}){
            Circle blanc=new Circle(5.5);blanc.getStyleClass().add("mascotte-oeil");Circle pupille=new Circle(2.5);pupille.getStyleClass().add("mascotte-pupille");pupilles.add(pupille);
            Group oeil=new Group(blanc,pupille);oeil.setLayoutX(position);oeil.setLayoutY(y);yeux.add(oeil);personnage.getChildren().add(oeil);
        }
        dessin.getChildren().add(personnage);
    }
    void protegerSaisie(boolean proteger){secret=proteger;synchroniser();}
    private void synchroniser(){
        pupilles.forEach(p->{p.setTranslateX(0);p.setTranslateY(0);});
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
