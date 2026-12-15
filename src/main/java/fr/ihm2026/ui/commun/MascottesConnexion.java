package fr.ihm2026.ui.commun;

import fr.ihm2026.core.Animations;
import javafx.animation.*;
import javafx.scene.Group;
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
    private final List<Group> mains=new ArrayList<>();
    private Timeline couverture;
    private final List<Circle> pupilles=new ArrayList<>();
    private final List<Group> personnages=new ArrayList<>();
    private final List<javafx.scene.transform.Rotate> inclinaisons=new ArrayList<>();
    private final List<javafx.scene.transform.Scale> expressions=new ArrayList<>();
    private final List<javafx.beans.property.DoubleProperty> formesBouches=new ArrayList<>();
    private final List<Double> reposBouches=new ArrayList<>(),ouverturesBouches=new ArrayList<>();
    private Timeline danse,reaction;
    private boolean secret;
    // La propriété conserve fortement la liaison, contrairement à un binding local
    // observé seulement par ses dépendances (listeners faibles JavaFX).
    private final javafx.beans.property.BooleanProperty secretRevele=new javafx.beans.property.SimpleBooleanProperty(this,"secretRevele",false);
    javafx.beans.property.BooleanProperty secretReveleProperty(){return secretRevele;}
    private final javafx.event.EventHandler<javafx.scene.input.MouseEvent> regard=e->{
        if(secret||!Animations.actives()||!isVisible())return;
        for(Circle pupille:pupilles){var point=pupille.getParent().sceneToLocal(e.getSceneX(),e.getSceneY());double longueur=Math.max(1,Math.hypot(point.getX(),point.getY()));pupille.setTranslateX(3*point.getX()/longueur);pupille.setTranslateY(2*point.getY()/longueur);}
    };
    private final Timeline rythme=new Timeline(new KeyFrame(Duration.seconds(4),e->cligner()));
    private final List<Animation> gestes=new ArrayList<>();
    MascottesConnexion(){
        super(12);
        secretRevele.addListener((o,a,b)->protegerSaisie(b));
        getStyleClass().add("connexion-mascottes");setPrefWidth(300);setMinWidth(300);setMaxWidth(300);
        Pane dessin=new Pane();dessin.setPrefSize(284,300);dessin.setMinHeight(300);dessin.setMouseTransparent(true);dessin.setFocusTraversable(false);
        // Silhouettes géométriques originales inspirées de la référence : même ligne de sol.
        personnage(dessin,new Polygon(42,260,64,45,144,45,128,260),"mascotte-violette",100,75,9);
        personnage(dessin,new Polygon(126,260,136,100,198,100,190,260),"mascotte-noire",166,123,8);
        Arc orange=new Arc(87,260,84,79,0,180);orange.setType(ArcType.ROUND);
        personnage(dessin,orange,"mascotte-orange",122,211,7);
        Rectangle jaune=new Rectangle(188,135,64,125);jaune.setArcWidth(64);jaune.setArcHeight(64);
        Rectangle piedJaune=new Rectangle(188,198,64,62);piedJaune.getStyleClass().add("mascotte-jaune");
        Group personnageJaune=personnage(dessin,jaune,"mascotte-jaune",221,158,6);personnageJaune.getChildren().add(1,piedJaune);
        getChildren().add(dessin);rythme.setCycleCount(Animation.INDEFINITE);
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
    private Group personnage(Pane dessin,Shape corps,String couleur,double x,double y,double espacement){
        corps.getStyleClass().add(couleur);Group personnage=new Group(corps);
        for(double position:new double[]{x-espacement,x+espacement}){
            Circle blanc=new Circle(5.5);blanc.getStyleClass().add("mascotte-oeil");Circle pupille=new Circle(2.5);pupille.getStyleClass().add("mascotte-pupille");pupilles.add(pupille);
            Group oeil=new Group(blanc,pupille);oeil.getStyleClass().add("mascotte-yeux");oeil.setLayoutX(position);oeil.setLayoutY(y);yeux.add(oeil);personnage.getChildren().add(oeil);
        }
        // Expressions lisibles et propres à chaque silhouette, sous la ligne des yeux.
        Shape bouche;
        if("mascotte-violette".equals(couleur)){
            Rectangle surprise=new Rectangle(x-2.5,y+9,5,10);surprise.setArcWidth(5);surprise.setArcHeight(5);bouche=surprise;
        }else if("mascotte-jaune".equals(couleur)){
            bouche=new javafx.scene.shape.QuadCurve(x-5,y+10,x,y+10,x+5,y+10);
        }else{
            Arc sourire=new Arc(x,y+9,5,4,180,180);sourire.setType(ArcType.OPEN);bouche=sourire;
        }
        if(bouche instanceof Rectangle rectangle){
            formesBouches.add(rectangle.heightProperty());reposBouches.add(10.0);ouverturesBouches.add(3.0);
        }else if(bouche instanceof Arc arc){
            formesBouches.add(arc.radiusYProperty());reposBouches.add(4.0);ouverturesBouches.add(1.0);
        }else if(bouche instanceof javafx.scene.shape.QuadCurve courbe){
            formesBouches.add(courbe.controlYProperty());reposBouches.add(y+10);ouverturesBouches.add(y+18);
        }
        bouche.getStyleClass().addAll("mascotte-bouche",couleur+"-bouche");
        // Pivot stable : seule la bouche se déforme, pas les yeux ni toute la tête.
        var expression=new javafx.scene.transform.Scale(1,1,x,y+10);
        bouche.getTransforms().add(expression);expressions.add(expression);
        personnage.getChildren().add(bouche);
        if("mascotte-orange".equals(couleur)){
            for(double joue:new double[]{x-10,x+10}){
                Circle fossette=new Circle(joue,y+6,1.5);fossette.getStyleClass().add("mascotte-fossette");personnage.getChildren().add(fossette);
            }
        }
        // Deux mains au premier plan ; chaque paume couvre entièrement un œil.
        for(double position:new double[]{x-espacement,x+espacement}){
            Rectangle bras=new Rectangle(-4,0,8,24);bras.setArcWidth(8);bras.setArcHeight(8);bras.getStyleClass().addAll(couleur,"mascotte-bras-contour");
            Circle paume=new Circle(8);paume.getStyleClass().addAll(couleur,"mascotte-paume-contour");
            Group main=new Group(bras);main.getStyleClass().add("mascotte-main");
            double cote=position<x?-1:1;
            // Silhouette pleine : doigts courts se chevauchant à la base, sans traits de squelette.
            for(int doigt=0;doigt<4;doigt++){
                double longueur=doigt==0?7:doigt==3?6:9;
                double base=-5.4+doigt*3.6;
                Rectangle phalange=new Rectangle(base-2.1,-5-longueur,4.2,longueur+6);
                phalange.setArcWidth(4.2);phalange.setArcHeight(4.2);
                phalange.getStyleClass().addAll(couleur,"mascotte-doigt");
                javafx.scene.transform.Rotate flexion=new javafx.scene.transform.Rotate(0,base,-3);
                // La flexion suit la pose de la main, même lors d’une inversion rapide.
                flexion.angleProperty().bind(main.translateYProperty().multiply((doigt-1.5)*.10));
                phalange.getTransforms().add(flexion);main.getChildren().add(phalange);
            }
            main.getChildren().add(paume);
            Rectangle pouce=new Rectangle(cote<0?-10:5,-2,5,10);
            pouce.setArcWidth(5);pouce.setArcHeight(5);pouce.getStyleClass().addAll(couleur,"mascotte-doigt","mascotte-pouce");
            javafx.scene.transform.Rotate pliPouce=new javafx.scene.transform.Rotate(cote*15,cote*7,5);
            pliPouce.angleProperty().bind(main.translateYProperty().multiply(cote*.28).add(cote*15));
            pouce.getTransforms().add(pliPouce);main.getChildren().add(pouce);
            // Pivot explicite au poignet, sans centre dépendant des doigts animés.
            javafx.scene.transform.Rotate poignet=new javafx.scene.transform.Rotate(0,0,14);
            poignet.angleProperty().bind(main.translateYProperty().multiply(cote*.25));
            main.getTransforms().add(poignet);
            // Les mains décoratives ne participent pas aux mesures de mise en page à chaque frame.
            main.setManaged(false);
            main.setLayoutX(position);main.setLayoutY(y);main.setTranslateY(42);main.setVisible(false);
            mains.add(main);personnage.getChildren().add(main);
        }
        // Pivot au sol pour que le personnage se penche sans tourner autour de ses yeux.
        javafx.scene.transform.Rotate inclinaison=new javafx.scene.transform.Rotate(0,x,260);
        personnage.getTransforms().add(inclinaison);inclinaisons.add(inclinaison);personnages.add(personnage);
        dessin.getChildren().add(personnage);return personnage;
    }
    private boolean peutBouger(){
        return !secret&&Animations.actives()&&isVisible()&&getScene()!=null&&fenetre!=null&&fenetre.isShowing();
    }
    private void reinitialiserCorps(){
        personnages.forEach(p->{p.setTranslateY(0);p.setTranslateX(0);});inclinaisons.forEach(r->r.setAngle(0));
        expressions.forEach(e->{e.setX(1);e.setY(1);});
        for(int i=0;i<formesBouches.size();i++)formesBouches.get(i).set(reposBouches.get(i));
    }
    private void danser(){
        if(!peutBouger())return;
        // Cycle fini revenant à zéro : terminerTout() et mouvement réduit restaurent
        // un état neutre, au lieu de figer un personnage au milieu d’un rebond.
        danse=new Timeline();
        for(int i=0;i<personnages.size();i++){
            Group corps=personnages.get(i);var rotation=inclinaisons.get(i);double sens=i%2==0?1:-1;
            double depart=100.0*i;
            danse.getKeyFrames().addAll(
                new KeyFrame(Duration.ZERO,new KeyValue(corps.translateYProperty(),0),new KeyValue(rotation.angleProperty(),0)),
                new KeyFrame(Duration.millis(depart+360),new KeyValue(corps.translateYProperty(),-4-i,Interpolator.EASE_BOTH),new KeyValue(rotation.angleProperty(),sens*2,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(depart+720),new KeyValue(corps.translateYProperty(),0,Interpolator.EASE_BOTH),new KeyValue(rotation.angleProperty(),0,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(depart+1400),new KeyValue(corps.translateYProperty(),-2,Interpolator.EASE_BOTH),new KeyValue(rotation.angleProperty(),-sens*1.5,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(2400),new KeyValue(corps.translateYProperty(),0,Interpolator.EASE_BOTH),new KeyValue(rotation.angleProperty(),0,Interpolator.EASE_BOTH)));
        }
        danse.getKeyFrames().addAll(creerAnimationBouches(2400,false).getKeyFrames());
        danse.setOnFinished(e->{reinitialiserCorps();danser();});Animations.suivre(danse);danse.play();
    }
    /** Retour du serveur uniquement ; ne change ni les yeux ni la décision d’accès. */
    void reagirAuthentification(boolean acceptee){
        Animations.arreter(reaction);Animations.arreter(danse);reinitialiserCorps();
        if(!Animations.actives()||!isVisible()||getScene()==null||fenetre==null||!fenetre.isShowing())return;
        reaction=new Timeline();
        for(Group corps:personnages){
            var axe=acceptee?corps.translateYProperty():corps.translateXProperty();
            reaction.getKeyFrames().addAll(
                new KeyFrame(Duration.ZERO,new KeyValue(axe,0)),
                new KeyFrame(Duration.millis(70),new KeyValue(axe,acceptee?4:-5,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(140),new KeyValue(axe,acceptee?0:5,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(210),new KeyValue(axe,acceptee?4:-4,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(280),new KeyValue(axe,0,Interpolator.EASE_BOTH)));
        }
        reaction.getKeyFrames().addAll(creerAnimationBouches(280,acceptee).getKeyFrames());
        reaction.setOnFinished(e->{reinitialiserCorps();danser();});Animations.suivre(reaction);reaction.play();
    }
    /** Ouverture, étirement du sourire puis retour neutre, sans nouvelle boucle concurrente. */
    Timeline creerAnimationBouches(double duree,boolean sourire){
        Timeline animation=new Timeline();
        for(int i=0;i<expressions.size();i++){
            var bouche=expressions.get(i);
            double pic=duree*(.32+i*.08);
            var forme=formesBouches.get(i);double repos=reposBouches.get(i),ouverte=ouverturesBouches.get(i);
            // Deux articulations par cycle : fermeture puis réouverture, pas un simple zoom.
            double decalage=i*.025;
            animation.getKeyFrames().addAll(
                new KeyFrame(Duration.ZERO,new KeyValue(forme,repos)),
                new KeyFrame(Duration.millis(duree*(.16+decalage)),new KeyValue(forme,ouverte,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(duree*(.32+decalage)),new KeyValue(forme,repos,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(duree*(.53+decalage)),new KeyValue(forme,ouverte,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(duree*(.72+decalage)),new KeyValue(forme,repos,Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(duree),new KeyValue(forme,repos)));

            animation.getKeyFrames().addAll(
                new KeyFrame(Duration.ZERO,new KeyValue(bouche.xProperty(),1),new KeyValue(bouche.yProperty(),1)),
                new KeyFrame(Duration.millis(pic),
                    new KeyValue(bouche.xProperty(),sourire?1.3:(i%2==0?.85:1.15),Interpolator.EASE_BOTH),
                    new KeyValue(bouche.yProperty(),sourire?.85:(i%2==0?1.5:.6),Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(duree),new KeyValue(bouche.xProperty(),1,Interpolator.EASE_BOTH),
                    new KeyValue(bouche.yProperty(),1,Interpolator.EASE_BOTH)));
        }
        return animation;
    }
    void protegerSaisie(boolean proteger){
        if(secret==proteger)return;
        // Capturer la pose AVANT le nettoyage : un clic rapide inverse le geste sans saut.
        double[] depart=mains.stream().mapToDouble(Group::getTranslateY).toArray();
        secret=proteger;synchroniser();
        if(Animations.actives() && isVisible() && getScene()!=null && fenetre!=null && fenetre.isShowing()){
            couverture=creerCouverture(depart,proteger);
            couverture.setOnFinished(e->{
                mains.forEach(m->m.setVisible(secret));
            });
            Animations.suivre(couverture);couverture.play();
        }
    }
    /** Une timeline commune, uniquement des translations ; accélération et freinage progressifs. */
    Timeline creerCouverture(double[] depart,boolean proteger){
        Timeline animation=new Timeline();
        for(int i=0;i<mains.size();i++){
            Group main=mains.get(i);main.setVisible(true);main.setTranslateY(depart[i]);
            animation.getKeyFrames().addAll(
                new KeyFrame(Duration.ZERO,new KeyValue(main.translateYProperty(),depart[i])),
                new KeyFrame(Duration.millis(560),new KeyValue(main.translateYProperty(),proteger?0:42,
                        Interpolator.SPLINE(.4,0,.2,1))));
        }
        return animation;
    }
    private void synchroniser(){
        Animations.arreter(couverture);
        mains.forEach(m->{m.setVisible(secret);m.setTranslateY(secret?0:42);});
        Animations.arreter(reaction);Animations.arreter(danse);reinitialiserCorps();
        pupilles.forEach(p->{p.setTranslateX(0);p.setTranslateY(0);});
        rythme.stop();gestes.forEach(Animations::arreter);gestes.clear();yeux.forEach(o->{o.setScaleY(secret?0:1);o.setVisible(!secret);});
        if(!secret&&Animations.actives()&&isVisible()&&getScene()!=null&&fenetre!=null&&fenetre.isShowing()){
            Animations.suivre(rythme);rythme.playFromStart();danser();
        }else Animations.arreter(rythme);
    }
    private void cligner(){
        if(secret||!Animations.actives()){synchroniser();return;}
        gestes.forEach(Animations::arreter);gestes.clear();
        for(Group oeil:yeux){ScaleTransition clignement=new ScaleTransition(Duration.millis(130),oeil);clignement.setFromY(1);clignement.setToY(.12);clignement.setAutoReverse(true);clignement.setCycleCount(2);clignement.setOnFinished(e->oeil.setScaleY(1));Animations.suivre(clignement);gestes.add(clignement);clignement.play();}
    }
}
