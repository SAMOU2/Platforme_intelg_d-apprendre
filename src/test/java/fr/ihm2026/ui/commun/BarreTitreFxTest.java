package fr.ihm2026.ui.commun;

import fr.ihm2026.core.*;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="IHM_TEST_FX",matches="1")
class BarreTitreFxTest {
    @Test void commandesVisiblesEtThemeCacheSeulementEnRetroOuConnexion() throws Exception {
        var pret=new CountDownLatch(1);try{Platform.startup(pret::countDown);}catch(IllegalStateException e){pret.countDown();}
        assertTrue(pret.await(20,TimeUnit.SECONDS));Platform.setImplicitExit(false);
        var travail=new FutureTask<Void>(()->{
            boolean retro=StyleVisuel.estRetro(),animations=Animations.actives();var stage=new Stage();
            try{
                Animations.desactiver();StyleVisuel.setRetro(false);
                var racine=new BorderPane();var scene=new Scene(racine,1100,700);stage.setScene(scene);
                var router=new Router();router.init(stage,scene,racine);var barre=new BarreTitre(router,stage);racine.setTop(barre);ThemeManager.apply(scene);stage.show();racine.applyCss();racine.layout();
                Button fermer=(Button)racine.lookup("#fenetre-fermer"),reduire=(Button)racine.lookup("#fenetre-reduire"),agrandir=(Button)racine.lookup("#fenetre-agrandir");
                assertEquals("×",fermer.getText());assertEquals("−",reduire.getText());assertEquals("□",agrandir.getText());
                Color rouge=(Color)fermer.getBackground().getFills().getFirst().getFill();assertTrue(rouge.getRed()>.8 && rouge.getGreen()<.6,"Fond rouge sans survol, pas un bouton blanc");
                assertTrue(((Color)fermer.getTextFill()).getOpacity()>.9);
                Button style=(Button)racine.lookup(".bouton-style"),theme=(Button)racine.lookup("#bouton-theme");
                barre.afficherBoutonTheme(true);assertTrue(theme.isVisible());
                style.fire();assertTrue(StyleVisuel.estRetro());assertFalse(theme.isVisible());assertFalse(theme.isManaged());
                style.fire();assertFalse(StyleVisuel.estRetro());assertTrue(theme.isVisible());assertTrue(theme.isManaged());
                barre.afficherBoutonTheme(false);style.fire();style.fire();assertFalse(theme.isVisible(),"Ne pas réafficher le réglage sur la connexion");
            }finally{stage.close();StyleVisuel.setRetro(retro);if(animations)Animations.activer();}
            return null;
        });Platform.runLater(travail);travail.get(30,TimeUnit.SECONDS);
    }
}
