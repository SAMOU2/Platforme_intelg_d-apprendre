package fr.ihm2026.ui.apprenant;

import com.fasterxml.jackson.databind.JsonNode;
import fr.ihm2026.core.TaskRunner;
import fr.ihm2026.reseau.Reseau;
import fr.ihm2026.ui.commun.*;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

/** Une réponse privée par exercice. Une erreur n'efface jamais la saisie locale. */
final class ExerciceSauvegarde extends VBox {
    private final TextArea reponse;
    private final Label etat=new Label();
    private final long niveau,exercice;
    private final String langage;
    private final fr.ihm2026.api.service.ClientAuthentificationHttps client=Reseau.sessionAuthentification();
    private long version,revision;
    private boolean sale,occupe;
    private final javafx.animation.PauseTransition delai=new javafx.animation.PauseTransition(javafx.util.Duration.seconds(1));
    ExerciceSauvegarde(long niveau,String langage,JsonNode donnees,java.util.function.Consumer<java.util.function.Supplier<String>> selection) {
        super(8);this.niveau=niveau;this.langage=langage;exercice=donnees.path("id").asLong();version=donnees.path("version").asLong();
        Label enonce=new Label(donnees.path("enonce").asText());enonce.setWrapText(true);
        reponse=new TextArea(donnees.path("reponse").isTextual()?donnees.path("reponse").asText():donnees.path("code_depart").asText());
        reponse.setAccessibleText("Réponse privée à l’exercice : "+enonce.getText());reponse.setPrefRowCount(12);reponse.setWrapText(true);reponse.getStyleClass().add("reponse-redaction");enonce.setLabelFor(reponse);
        reponse.focusedProperty().addListener((o,a,b)->{if(b)selection.accept(reponse::getText);});selection.accept(reponse::getText);
        reponse.textProperty().addListener((o,a,b)->{sale=true;revision++;etat.setText("Modifications non enregistrées…");delai.playFromStart();});
        delai.setOnFinished(e->sauver());
        Button sauver=new Button("Enregistrer / Réessayer"),copier=new Button("Copier ma réponse");
        sauver.setOnAction(e->sauver());copier.setOnAction(e->{ClipboardContent contenu=new ClipboardContent();contenu.putString(reponse.getText());Clipboard.getSystemClipboard().setContent(contenu);etat.setText("Réponse copiée. Vérifiez toujours son état de sauvegarde.");});
        etat.setWrapText(true);etat.setFocusTraversable(true);etat.setText(version>0?"Réponse restaurée du serveur — non notée.":"Code de départ — votre réponse sera sauvegardée après modification.");
        getChildren().addAll(new Label("Votre réponse — entraînement privé"),ReponseEtendue.bouton(reponse,enonce.getText()),enonce,reponse,new javafx.scene.layout.FlowPane(8,8,sauver,copier),etat);
        getStyleClass().add("card");
        getProperties().put("autoriser-sortie",(java.util.function.BooleanSupplier)()->{
            if(!nonEnregistre())return true;
            Dialogue.info(getScene()==null?null:getScene().getWindow(),"Réponse à enregistrer","Attendez la confirmation de sauvegarde ou réessayez. En cas d’échec, utilisez Copier ma réponse.");return false;
        });
    }
    boolean nonEnregistre(){return sale||occupe;}
    private void sauver(){
        if(occupe||!sale)return;
        long instant=revision;String texte=reponse.getText();occupe=true;etat.setText("Enregistrement sur PC1…");
        var demande=SuiviPedagogique.demande("sauver-exercice").put("niveau",niveau).put("langage",langage).put("exercice",exercice).put("version",version).put("reponse",texte);
        TaskRunner.run(()->client.pedagogie(demande),ok->{version=ok.path("version").asLong();occupe=false;sale=revision!=instant;etat.setText("Enregistré sur PC1 à "+java.time.LocalTime.now().withNano(0)+" — non noté.");if(sale)sauver();},erreur->{occupe=false;etat.setText("Échec : saisie conservée ici. Réessayez ou copiez votre réponse. "+erreur.getMessage());});
    }
}
