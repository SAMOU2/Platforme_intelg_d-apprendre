package fr.ihm2026.ui.apprenant;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import fr.ihm2026.core.*;
import fr.ihm2026.ui.commun.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;
import java.util.function.Supplier;

/** Capture et transmission des réponses brutes, sans calcul de note sur le client. */
final class TestServeurView extends BorderPane {
    private static final ObjectMapper JSON=new ObjectMapper();
    private final Label etat=new Label("Chargement du sujet depuis PC1…");
    private final VBox liste=new VBox(12);
    private final Button soumettre=new Button("Soumettre à mon enseignant");
    private final Button abandonner=new Button("Abandonner cette tentative");
    private final TextArea code=new TextArea();
    private final Map<String,Supplier<JsonNode>> reponses=new LinkedHashMap<>();
    private final List<VBox> cartes = new ArrayList<>();
    private final List<Button> numeros = new ArrayList<>();
    private final FlowPane raccourcis = new FlowPane(6, 6);
    private final Label progression = new Label();
    private final Button precedente = new Button("← Précédente");
    private final Button suivante = new Button("Suivante →");
    private final Button manquante = new Button("Première sans réponse");
    private final StackPane questionCourante = new StackPane();
    private final ScrollPane scroll = new ScrollPane(liste);
    private final Label tempsRestant = new Label("Durée du test en cours de chargement…");
    private javafx.animation.Timeline horloge;
    private long secondesInitiales;
    private long departHorloge;
    private int indexQuestion;
    private long copie;
    private boolean occupe;
    TestServeurView(Router router) {
        tempsRestant.getStyleClass().add("temps-test");
        tempsRestant.setWrapText(true);
        tempsRestant.setAccessibleText("Temps restant indicatif du test");
        setTop(new VBox(8, new EnteteVue("Test — niveau "+Session.rangNiveauCourant(),
                "Votre travail sera corrigé par votre enseignant. L'IA est bloquée pendant cette tentative."), tempsRestant));
        sceneProperty().addListener((o, avant, apres) -> {
            if (horloge != null) {
                if (apres == null) horloge.stop();
                else { actualiserTemps(); horloge.play(); }
            }
        });
        etat.setFocusTraversable(true);
        code.setAccessibleText("Code complémentaire du test, facultatif et non exécuté");
        etat.setWrapText(true);liste.getChildren().add(etat);
        scroll.setFitToWidth(true);setCenter(scroll);
        progression.setWrapText(true);
        progression.setAccessibleText("Progression du test");
        progression.getStyleClass().add("progression-test");
        precedente.getStyleClass().add("btn-secondaire");
        suivante.getStyleClass().add("btn-primary");
        manquante.getStyleClass().add("btn-secondaire");
        soumettre.getStyleClass().add("btn-primary");
        abandonner.getStyleClass().add("btn-danger-visible");
        precedente.setOnAction(e -> afficherQuestion(indexQuestion - 1));
        suivante.setOnAction(e -> afficherQuestion(indexQuestion + 1));
        manquante.setOnAction(e -> {
            int i = 0;
            for (var lire : reponses.values()) {
                if (!estRenseignee(lire.get())) { afficherQuestion(i); break; }
                i++;
            }
        });
        Button retour=new Button("Mes copies");retour.setOnAction(e -> router.go(Router.RESULTAT));
        FlowPane commandes = new FlowPane(10, 8, retour, abandonner, soumettre);
        setBottom(commandes);soumettre.setDisable(true);abandonner.setDisable(true);
        occupe=true;
        TaskRunner.run(() -> SuiviPedagogique.appeler(SuiviPedagogique.demande("commencer")
                .put("niveau",Session.niveauServeurId()).put("langage",Session.langage().code()).put("rang",Session.rangNiveauCourant())),sujet -> {
            copie=sujet.path("id").asLong();Session.demarrerEvaluation();
            demarrerHorloge(sujet);
            sujet.path("questions").forEach(q -> {
                int numero = cartes.size() + 1;
                Label enonce=new Label("Question " + numero + " — " + q.path("enonce").asText());enonce.setWrapText(true);
                enonce.setFocusTraversable(true);
                VBox carte=new VBox(6,enonce);carte.getStyleClass().add("card");
                if("QCM".equals(q.path("type").asText())) {
                    ToggleGroup groupe=new ToggleGroup();
                    q.path("propositions").forEach(p -> {
                        RadioButton choix=new RadioButton(p.path("texte").asText());choix.setWrapText(true);
                        choix.setAccessibleText(enonce.getText() + " — " + p.path("texte").asText());
                        choix.setToggleGroup(groupe);choix.setUserData(p.path("id").asLong());carte.getChildren().add(choix);
                    });
                    reponses.put(q.path("id").asText(),() -> groupe.getSelectedToggle()==null?JSON.nullNode():JSON.getNodeFactory().numberNode((Long)groupe.getSelectedToggle().getUserData()));
                    groupe.selectedToggleProperty().addListener((o, avant, apres) -> rafraichirProgression());
                } else {
                    TextArea texte=new TextArea();
                    texte.setAccessibleText("Votre réponse : " + enonce.getText());
                    enonce.setLabelFor(texte);
                    texte.setPrefRowCount(4);carte.getChildren().add(texte);
                    reponses.put(q.path("id").asText(),() -> JSON.getNodeFactory().textNode(texte.getText()));
                    texte.textProperty().addListener((o, avant, apres) -> rafraichirProgression());
                }
                cartes.add(carte);
                Button acces = new Button(String.valueOf(numero));
                acces.getStyleClass().add("numero-question");
                acces.setOnAction(e -> afficherQuestion(numero - 1));
                numeros.add(acces);
                raccourcis.getChildren().add(acces);
            });
            Label legende = new Label("● Actuelle · ✓ Réponse saisie · ○ Sans réponse (ne signifie pas incorrecte)");
            legende.setWrapText(true);
            FlowPane pagination = new FlowPane(8, 8, precedente, suivante, manquante);
            liste.getChildren().addAll(progression, legende, raccourcis, questionCourante, pagination);
            if (cartes.isEmpty()) {
                questionCourante.getChildren().setAll(new Label("Aucune question reçue. Contactez votre enseignant."));
            } else afficherQuestion(0);
            code.setPromptText("Code complémentaire à corriger (facultatif, non exécuté)");code.setPrefRowCount(6);
            liste.getChildren().addAll(new Label("Code complémentaire"),code);
            etat.setText("Copie #"+copie+" · Les réponses ne seront enregistrées qu'à la soumission. Quitter cet écran ne termine pas la tentative : reprenez-la ou abandonnez-la explicitement.");
            occupe=false;soumettre.setDisable(cartes.isEmpty());abandonner.setDisable(false);
        },erreur -> {occupe=false;etat.setText(erreur.getMessage());});
        soumettre.setOnAction(e -> envoyer(router,false));
        abandonner.setOnAction(e -> envoyer(router,true));
    }
    private void demarrerHorloge(JsonNode sujet) {
        if (horloge != null) horloge.stop();
        if (!sujet.has("secondesRestantes")) {
            tempsRestant.setText("Temps restant indisponible : mettez à jour PC1. Vous pouvez terminer le test.");
            return;
        }
        secondesInitiales = Math.max(0, sujet.path("secondesRestantes").asLong());
        departHorloge = System.nanoTime();
        actualiserTemps();
        horloge = new javafx.animation.Timeline(new javafx.animation.KeyFrame(
                javafx.util.Duration.seconds(1), e -> actualiserTemps()));
        horloge.setCycleCount(javafx.animation.Animation.INDEFINITE);
        if (getScene() != null) horloge.play();
    }
    private void actualiserTemps() {
        long secondes = Math.max(0, secondesInitiales - (System.nanoTime() - departHorloge) / 1_000_000_000L);
        tempsRestant.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("urgent"), secondes <= 300);
        tempsRestant.setText(secondes == 0
                ? "Temps indicatif écoulé — terminez les questions manquantes avant de soumettre. Aucun envoi automatique."
                : String.format("Temps restant : %02d:%02d — durée indicative", secondes / 60, secondes % 60));
        if (secondes == 0 && horloge != null) horloge.stop();
    }

    private static boolean estRenseignee(JsonNode valeur) {
        return valeur != null && !valeur.isNull() && (!valeur.isTextual() || !valeur.asText().isBlank());
    }
    private int nombreRenseignees() {
        return (int) reponses.values().stream().filter(lire -> estRenseignee(lire.get())).count();
    }
    private String numerosManquants() {
        var manquants = new ArrayList<String>();
        int numero = 1;
        for (var lire : reponses.values()) {
            if (!estRenseignee(lire.get())) manquants.add(String.valueOf(numero));
            numero++;
        }
        return String.join(", ", manquants);
    }
    private void afficherQuestion(int index) {
        if (index < 0 || index >= cartes.size()) return;
        indexQuestion = index;
        questionCourante.getChildren().setAll(cartes.get(index));
        rafraichirProgression();
        scroll.setVvalue(0);
        cartes.get(index).getChildren().getFirst().requestFocus();
    }
    private void rafraichirProgression() {
        int total = cartes.size(), remplies = nombreRenseignees();
        progression.setText(total == 0 ? "Aucune question" : "Question " + (indexQuestion + 1) + " / " + total
                + " · " + remplies + " réponse(s) saisie(s) · " + (total - remplies) + " sans réponse"
                + (remplies < total ? " — À compléter : " + numerosManquants() : " — Prêt à soumettre"));
        precedente.setDisable(indexQuestion == 0 || total == 0);
        suivante.setDisable(indexQuestion >= total - 1);
        manquante.setDisable(remplies == total);
        soumettre.setDisable(occupe || total == 0);
        soumettre.setText(remplies < total ? "Vérifier les réponses manquantes" : "Soumettre à mon enseignant");
        progression.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("complete"), total > 0 && remplies == total);
        int i = 0;
        for (var lire : reponses.values()) {
            if (i >= numeros.size()) break;
            Button bouton = numeros.get(i);
            boolean remplie = estRenseignee(lire.get()), active = i == indexQuestion;
            bouton.setText((active ? "● " : remplie ? "✓ " : "○ ") + (i + 1));
            bouton.setAccessibleText("Question " + (i + 1) + (active ? ", actuelle" : "")
                    + (remplie ? ", réponse saisie" : ", sans réponse"));
            bouton.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("actuelle"), active);
            bouton.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("renseignee"), remplie);
            i++;
        }
    }
    private void envoyer(Router router,boolean abandon) {
        if(occupe || copie==0)return;
        int manquantes = reponses.size() - nombreRenseignees();
        if (!abandon && (reponses.isEmpty() || manquantes > 0)) {
            Dialogue.info(getScene().getWindow(), "Copie incomplète", "Complétez les questions : " + numerosManquants()
                    + ". Toutes les questions sont obligatoires avant soumission.");
            int index = 0;
            for (var lire : reponses.values()) {
                if (!estRenseignee(lire.get())) { afficherQuestion(index); break; }
                index++;
            }
            return;
        }
        if(!Dialogue.confirmer(getScene().getWindow(),abandon?"Abandonner ?":"Soumettre la copie ?",
                abandon?"Vos réponses non soumises seront perdues.":(manquantes > 0 ? "Attention : " + manquantes + " question(s) sans réponse.\n" : "")
                        + "Après envoi, vous ne pourrez plus modifier les réponses. Aucune note ne sera calculée automatiquement.",abandon?"Abandonner":"Soumettre"))return;
        ObjectNode d=SuiviPedagogique.demande(abandon?"abandonner":"soumettre").put("id",copie).put("code",code.getText());
        ObjectNode choix=d.putObject("reponses");reponses.forEach((id,lire) -> choix.set(id,lire.get()));
        occupe=true;soumettre.setDisable(true);abandonner.setDisable(true);liste.setDisable(true);
        TaskRunner.run(() -> SuiviPedagogique.appeler(d),ok -> {
            if (horloge != null) horloge.stop();
            Session.terminerEvaluation();router.go(Router.RESULTAT);
        },erreur -> {occupe=false;abandonner.setDisable(false);liste.setDisable(false);rafraichirProgression();etat.setText(erreur.getMessage());});
    }
}
