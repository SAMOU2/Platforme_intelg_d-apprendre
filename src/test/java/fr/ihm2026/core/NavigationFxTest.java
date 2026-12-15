package fr.ihm2026.core;

import fr.ihm2026.reseau.Reseau;
import fr.ihm2026.reseau.ServeurLocal;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

/** Vraie scène JavaFX ; pas une recette humaine clavier/NVDA ni une simulation du réseau pédagogique. */
@EnabledIfEnvironmentVariable(named="IHM_TEST_FX",matches="1")
class NavigationFxTest {
    private static void fx(Runnable action) throws Exception {
        var travail=new FutureTask<Void>(action,null);Platform.runLater(travail);travail.get(20,TimeUnit.SECONDS);
    }
    @Test void historiqueContexteEtDefilementApresChargement() throws Exception {
        var pret=new CountDownLatch(1);
        try{Platform.startup(pret::countDown);}catch(IllegalStateException dejaDemarre){pret.countDown();}
        assertTrue(pret.await(20,TimeUnit.SECONDS));
        Platform.setImplicitExit(false);
        String role=System.getProperty("ihm.role"),smoke=System.getProperty("ihm.smoketest");
        var stage=new Stage[1];var router=new Router();var lectures=new AtomicInteger();
        var vue=new VBox[1];var scroll=new ScrollPane[1];
        try(var serveur=new ServeurLocal(0)) {
            System.setProperty("ihm.role","apprenant");System.setProperty("ihm.smoketest","1");
            Reseau.connecter("127.0.0.1:"+serveur.port(),Session.Role.APPRENANT);
            fx(()->{
                Animations.desactiver();Session.setRole(Session.Role.APPRENANT);Session.setLangage(Session.Langage.PYTHON);
                Session.setNiveauServeurId(101);Session.setRangNiveauCourant(2);Session.setEtapeAtelier(Session.EtapeAtelier.EXERCICES);
                stage[0]=new Stage();var racine=new BorderPane();var scene=new Scene(racine,1100,700);stage[0].setScene(scene);router.init(stage[0],scene,racine);
                router.register(Router.LOGIN,VBox::new);router.register(Router.RESEAU,VBox::new);
                router.register(Router.ATELIER,()->{
                    lectures.incrementAndGet();vue[0]=new VBox();vue[0].getProperties().put("chargement-en-cours",true);
                    scroll[0]=new ScrollPane(new Label("Chargement"));scroll[0].setPrefViewportHeight(350);vue[0].getChildren().add(scroll[0]);return vue[0];
                });
                router.register(Router.PARCOURS,VBox::new);
                router.go(Router.ATELIER);stage[0].show();
                var texte=new Label("Ligne\n".repeat(200));scroll[0].setContent(texte);Router.contenuCharge(vue[0]);
            });
            fx(()->{vue[0].applyCss();vue[0].layout();scroll[0].setVvalue(.73);router.go(Router.ATELIER);assertEquals(1,lectures.get(),"Un clic actif ne recrée pas la vue");
                Session.setLangage(Session.Langage.JAVA);Session.setNiveauServeurId(202);Session.setRangNiveauCourant(1);router.go(Router.PARCOURS);router.back();
                assertEquals(Session.Langage.PYTHON,Session.langage());assertEquals(101,Session.niveauServeurId());assertEquals(2,Session.rangNiveauCourant());assertEquals(Session.EtapeAtelier.EXERCICES,Session.etapeAtelier());
                assertEquals(2,lectures.get());assertTrue(vue[0].getProperties().containsKey("restaurer-defilement"),"Restauration différée tant que le contenu charge");
                scroll[0].setContent(new Label("Ligne\n".repeat(200)));Router.contenuCharge(vue[0]);
            });
            fx(()->{assertEquals(.73,scroll[0].getVvalue(),.01);router.avancer();assertEquals(Session.Langage.JAVA,Session.langage());assertEquals(202,Session.niveauServeurId());});
        }finally {
            fx(()->{if(stage[0]!=null)stage[0].close();});Reseau.deconnecter();
            if(role==null)System.clearProperty("ihm.role");else System.setProperty("ihm.role",role);
            if(smoke==null)System.clearProperty("ihm.smoketest");else System.setProperty("ihm.smoketest",smoke);
        }
    }
}
