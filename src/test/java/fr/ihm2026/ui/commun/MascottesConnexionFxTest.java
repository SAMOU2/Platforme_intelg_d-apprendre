package fr.ihm2026.ui.commun;

import fr.ihm2026.core.Animations;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="IHM_TEST_FX",matches="1")
class MascottesConnexionFxTest {
    @Test void yeuxFermesTantQuUnSecretEstRevele() throws Exception {
        var pret=new CountDownLatch(1);
        try{Platform.startup(pret::countDown);}catch(IllegalStateException e){pret.countDown();}
        assertTrue(pret.await(20,TimeUnit.SECONDS));Platform.setImplicitExit(false);
        var travail=new FutureTask<Void>(()->{
            boolean actives=Animations.actives();Animations.desactiver();
            try{
                PasswordField motDePasse=new PasswordField(),confirmation=new PasswordField();
                var champ=ChampSecret.envelopper(motDePasse,true);var champConfirmation=ChampSecret.envelopper(confirmation,true);
                var mascottes=new MascottesConnexion();
                mascottes.secretReveleProperty().bind(ChampSecret.reveleProperty(motDePasse).or(ChampSecret.reveleProperty(confirmation)));
                var racine=new VBox(champ,champConfirmation,mascottes);new Scene(racine);
                var bouches=mascottes.lookupAll(".mascotte-bouche");assertEquals(4,bouches.size());
                java.util.function.Function<javafx.scene.Node,Double> geometrie=b-> {
                    if(b instanceof javafx.scene.shape.Rectangle r)return r.getHeight();
                    if(b instanceof javafx.scene.shape.Arc a)return a.getRadiusY();
                    return ((javafx.scene.shape.QuadCurve)b).getControlY();
                };
                var repos=new java.util.HashMap<javafx.scene.Node,Double>();
                bouches.forEach(b->repos.put(b,geometrie.apply(b)));
                var expression=mascottes.creerAnimationBouches(4000,false);
                expression.play();expression.pause();expression.jumpTo(javafx.util.Duration.millis(1800));
                bouches.forEach(b->{
                    var forme=(javafx.scene.transform.Scale)b.getTransforms().getFirst();
                    assertNotEquals(1,forme.getY(),.01,"La bouche bouge indépendamment du corps");
                    assertNotEquals(repos.get(b),geometrie.apply(b),.01,"La géométrie s’articule, pas seulement l’échelle");
                });
                expression.jumpTo(javafx.util.Duration.millis(4000));
                bouches.forEach(b->{var forme=(javafx.scene.transform.Scale)b.getTransforms().getFirst();assertEquals(1,forme.getY(),.001);});
                expression.stop();
                var yeux=mascottes.lookupAll(".mascotte-yeux");assertEquals(8,yeux.size());
                var afficher=(ToggleButton)champ.getChildren().get(1);var afficherConfirmation=(ToggleButton)champConfirmation.getChildren().get(1);
                yeux.forEach(o->assertEquals(1,o.getScaleY(),.001));
                // Vérifier le trajet réel sans attente ni dépendance au débit d’images.
                double[] depart=new double[8];java.util.Arrays.fill(depart,42);
                var geste=mascottes.creerCouverture(depart,true);
                assertEquals(560,geste.getTotalDuration().toMillis(),.001);
                assertEquals(40,mascottes.lookupAll(".mascotte-doigt").size());
                assertEquals(8,mascottes.lookupAll(".mascotte-pouce").size());
                var doigt=mascottes.lookupAll(".mascotte-doigt").stream()
                        .filter(n->!n.getStyleClass().contains("mascotte-pouce")).findFirst().orElseThrow();
                var flexion=(javafx.scene.transform.Rotate)doigt.getTransforms().getFirst();
                double angleDepart=flexion.getAngle();assertTrue(Math.abs(angleDepart)>0);
                geste.play();geste.pause();geste.jumpTo(javafx.util.Duration.millis(280));
                assertTrue(Math.abs(flexion.getAngle())<Math.abs(angleDepart),"Les doigts se resserrent pendant la montée");
                var mains=mascottes.lookupAll(".mascotte-main");
                mains.forEach(m->{assertTrue(m.isVisible());assertTrue(m.getTranslateY()>0 && m.getTranslateY()<42);assertFalse(m.isManaged());});
                double[] milieu=mains.stream().mapToDouble(javafx.scene.Node::getTranslateY).toArray();
                geste.stop();
                var retour=mascottes.creerCouverture(milieu,false);
                retour.play();retour.pause();retour.jumpTo(javafx.util.Duration.millis(560));
                mains.forEach(m->assertEquals(42,m.getTranslateY(),.001));retour.stop();
                afficher.setSelected(true);
                assertEquals(8,mascottes.lookupAll(".mascotte-main").size());
                mascottes.lookupAll(".mascotte-main").forEach(m->{assertTrue(m.isVisible());assertEquals(0,m.getTranslateY(),.001);});
                yeux.forEach(o->assertFalse(o.isVisible()));yeux.forEach(o->assertEquals(0,o.getScaleY(),.001));
                mascottes.reagirAuthentification(false);yeux.forEach(o->assertEquals(0,o.getScaleY(),.001));
                mascottes.reagirAuthentification(true);yeux.forEach(o->assertEquals(0,o.getScaleY(),.001));
                // Perdre le focus ne doit pas rouvrir les yeux.
                confirmation.requestFocus();yeux.forEach(o->assertEquals(0,o.getScaleY(),.001));
                afficherConfirmation.setSelected(true);afficher.setSelected(false);
                yeux.forEach(o->assertEquals(0,o.getScaleY(),.001));
                afficherConfirmation.setSelected(false);yeux.forEach(o->assertEquals(1,o.getScaleY(),.001));
                afficher.setSelected(true);motDePasse.setVisible(false);yeux.forEach(o->assertEquals(1,o.getScaleY(),.001));
                assertTrue(mascottes.secretReveleProperty().isBound());
            }finally{if(actives)Animations.activer();}
            return null;
        });Platform.runLater(travail);travail.get(20,TimeUnit.SECONDS);
    }
}
