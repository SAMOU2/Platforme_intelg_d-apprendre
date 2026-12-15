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
    private String revisionServeur;
    private boolean occupe;
    private boolean restauration = true, sauvegardeEnCours, modifie;
    private final Label etatSauvegarde = new Label("Chargement des réponses enregistrées…");
    private final Button sauvegarder = new Button("Enregistrer / Réessayer");
    private final javafx.animation.PauseTransition delaiSauvegarde =
            new javafx.animation.PauseTransition(javafx.util.Duration.seconds(1));
    private final fr.ihm2026.api.service.ClientAuthentificationHttps client = fr.ihm2026.reseau.Reseau.sessionAuthentification();
    private long revision;

    TestServeurView(Router router) {
        getProperties().put("autoriser-sortie", (java.util.function.BooleanSupplier) () -> {
            if (!modifie && !sauvegardeEnCours && !occupe) return true;
            if (getScene() != null) Dialogue.info(getScene().getWindow(), "Enregistrement nécessaire",
                    "Attendez la fin du chargement ou de l’enregistrement. En cas d’échec, cliquez sur Enregistrer / Réessayer avant de quitter.");
            return false;
        });
        tempsRestant.getStyleClass().add("temps-test");
        tempsRestant.setWrapText(true);
        tempsRestant.setAccessibleText("Temps restant indicatif du test");
        setTop(new VBox(8, new EnteteVue("Test — niveau "+Session.rangNiveauCourant(),
                "Votre travail sera corrigé par votre enseignant. L'IA est bloquée pendant cette tentative."), tempsRestant, etatSauvegarde));
        sceneProperty().addListener((o, avant, apres) -> {
            if (horloge != null) {
                if (apres == null) { horloge.stop(); delaiSauvegarde.stop(); enregistrer(null); }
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
        etatSauvegarde.setWrapText(true);
        sauvegarder.setOnAction(e -> enregistrer(null));
        delaiSauvegarde.setOnFinished(e -> enregistrer(null));
        code.textProperty().addListener((o, a, b) -> modifierReponse());
        Button retour=new Button("Enregistrer et reprendre plus tard");
        retour.setOnAction(e -> {if(copie==0)router.go(Router.PARCOURS);else enregistrer(() -> router.go(Router.RESULTAT));});
        FlowPane commandes = new FlowPane(10, 8, sauvegarder, retour, abandonner, soumettre);
        setBottom(commandes);soumettre.setDisable(true);abandonner.setDisable(true);
        long niveauSelectionne=Session.niveauServeurId();String langueSelectionnee=Session.langage().code();int rangSelectionne=Session.rangNiveauCourant();
        var preparation=SuiviPedagogique.demande("preparation-test").put("niveau",niveauSelectionne).put("langage",langueSelectionnee);
        sauvegarder.setDisable(true);
        Button commencer=new Button("Commencer ma tentative");commencer.setDisable(true);
        liste.getChildren().add(commencer);
        TaskRunner.run(()->client.pedagogie(preparation),infos->{
            var regles=infos.path("regles").path(0);int utilisees=0;boolean ouverte=false,pending=false;
            for(var tentative:infos.path("historique")) {
                String statut=tentative.path("statut").asText();
                if(!"ANNULEE".equals(statut))utilisees++;
                ouverte |= "EN_COURS".equals(statut);pending |= "SOUMISE".equals(statut);
            }
            Label consignes=new Label("Niveau "+rangSelectionne+" · "+infos.path("niveau").path("titre").asText()
                    +"\nDurée conseillée : "+regles.path("duree_minutes").asInt()+" minutes. Dépassement autorisé : avertissement uniquement."
                    +"\nTentatives utilisées : "+utilisees+" / "+regles.path("tentatives_max").asInt()
                    +"\nCorrection par votre enseignant ; toutes les réponses sont obligatoires. Le code complémentaire est facultatif. L’IA est suspendue pendant la tentative."
                    +"\nLire cet écran ne démarre aucune tentative.");consignes.setWrapText(true);
            liste.getChildren().add(0,consignes);
            commencer.setText(ouverte?"Reprendre ma tentative":"Commencer ma tentative");
            boolean pret=infos.path("niveau").path("cours_pret").asBoolean() && infos.path("niveau").path("exercice_pret").asBoolean()
                    && infos.path("niveau").path("test_pret").asBoolean() && infos.path("niveau").path("periode_ouverte").asBoolean();
            commencer.setDisable(pending || !pret || (!ouverte && utilisees>=regles.path("tentatives_max").asInt()));
            etat.setText(pending?"Votre copie est en correction. Consultez Mes copies.":"Vérifiez les consignes puis démarrez explicitement.");
            tempsRestant.setText("Préparation — aucune nouvelle tentative commencée.");
            etatSauvegarde.setText("Aucune réponse à enregistrer avant le démarrage explicite.");
            commencer.setOnAction(e->{commencer.setDisable(true);sauvegarder.setDisable(false);liste.getChildren().clear();liste.getChildren().add(etat);demarrer(router,niveauSelectionne,langueSelectionnee,rangSelectionne);});
            Router.contenuCharge(this);
        },erreur->{etat.setText("Préparation indisponible : "+erreur.getMessage());});
        soumettre.setOnAction(e -> envoyer(router,false));
        abandonner.setOnAction(e -> envoyer(router,true));
    }
    private void demarrer(Router router,long niveauSelectionne,String langueSelectionnee,int rangSelectionne) {
        occupe=true;
        TaskRunner.run(() -> client.pedagogie(SuiviPedagogique.demande("commencer")
                .put("niveau",niveauSelectionne).put("langage",langueSelectionnee).put("rang",rangSelectionne)),sujet -> {
            copie=sujet.path("id").asLong();revisionServeur=sujet.path("revision").asText(null);Session.demarrerEvaluation();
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
                    JsonNode valeur = sujet.path("reponses").path(q.path("id").asText());
                    if (valeur.isIntegralNumber()) for (var choix : groupe.getToggles()) {
                        if (((Long) choix.getUserData()).longValue() == valeur.asLong()) groupe.selectToggle(choix);
                    }
                    groupe.selectedToggleProperty().addListener((o, avant, apres) -> { rafraichirProgression(); modifierReponse(); });
                } else {
                    TextArea texte=new TextArea();
                    texte.setAccessibleText("Votre réponse : " + enonce.getText());
                    enonce.setLabelFor(texte);
                    texte.setPrefRowCount(10);texte.setWrapText(true);texte.getStyleClass().add("reponse-redaction");
                    carte.getChildren().addAll(ReponseEtendue.bouton(texte,enonce.getText()),texte);
                    reponses.put(q.path("id").asText(),() -> JSON.getNodeFactory().textNode(texte.getText()));
                    texte.setText(sujet.path("reponses").path(q.path("id").asText()).asText(""));
                    texte.textProperty().addListener((o, avant, apres) -> { rafraichirProgression(); modifierReponse(); });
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
            code.setText(sujet.path("code").asText(""));
            restauration = false;
            Router.contenuCharge(this);
            etatSauvegarde.setText("Réponses restaurées depuis le serveur. Les modifications seront enregistrées automatiquement.");
            etat.setText("Copie #"+copie+" · Vérifiez l’état de sauvegarde avant de quitter. Enregistrer ne soumet pas la copie à l’enseignant.");
            occupe=false;soumettre.setDisable(cartes.isEmpty());abandonner.setDisable(false);
        },erreur -> {occupe=false;etat.setText(erreur.getMessage());
            Button reessayer=new Button("Réessayer le démarrage / la reprise");
            reessayer.setOnAction(e->{reessayer.setDisable(true);demarrer(router,niveauSelectionne,langueSelectionnee,rangSelectionne);});liste.getChildren().add(reessayer);
        });
    }
    private void modifierReponse() {
        if (restauration || occupe) return;
        revision++;
        modifie = true;
        etatSauvegarde.setText("Modifications à enregistrer… Ne fermez pas l’application.");
        delaiSauvegarde.playFromStart();
    }
    private ObjectNode instantane() {
        ObjectNode demande = SuiviPedagogique.demande("sauvegarder-tentative").put("id", copie).put("code", code.getText());
        if(revisionServeur!=null)demande.put("revision",revisionServeur);
        ObjectNode valeurs = demande.putObject("reponses");
        reponses.forEach((id, lire) -> valeurs.set(id, lire.get()));
        return demande;
    }
    private void enregistrer(Runnable apres) {
        if (restauration || occupe || copie == 0) return;
        if (sauvegardeEnCours) {
            if (apres != null) etatSauvegarde.setText("Enregistrement en cours. Attendez sa fin puis cliquez pour quitter.");
            return;
        }
        if (!modifie) { if (apres != null) apres.run(); return; }
        long version = revision;
        ObjectNode demande = instantane();
        sauvegardeEnCours = true;
        sauvegarder.setDisable(true);
        soumettre.setDisable(true);
        abandonner.setDisable(true);
        etatSauvegarde.setText("Enregistrement sur le serveur…");
        TaskRunner.run(() -> client.pedagogie(demande), ok -> {
            revisionServeur=ok.path("revision").asText(revisionServeur);
            sauvegardeEnCours = false;
            sauvegarder.setDisable(false);
            abandonner.setDisable(false);
            modifie = revision != version;
            rafraichirProgression();
            if (modifie) { enregistrer(apres); return; }
            etatSauvegarde.setText("Enregistré sur le serveur à " + java.time.LocalTime.now().withNano(0));
            if (apres != null) apres.run();
        }, erreur -> {
            sauvegardeEnCours = false;
            sauvegarder.setDisable(false);
            abandonner.setDisable(false);
            rafraichirProgression();
            etatSauvegarde.setText("Échec de sauvegarde : vos dernières saisies restent ici uniquement. Ne quittez pas ; cliquez sur Enregistrer / Réessayer. " + erreur.getMessage());
        });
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
        soumettre.setDisable(occupe || sauvegardeEnCours || total == 0);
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
        if(occupe || sauvegardeEnCours || copie==0)return;
        delaiSauvegarde.stop();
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
        if(revisionServeur!=null)d.put("revision",revisionServeur);
        ObjectNode choix=d.putObject("reponses");reponses.forEach((id,lire) -> choix.set(id,lire.get()));
        occupe=true;soumettre.setDisable(true);abandonner.setDisable(true);liste.setDisable(true);
        TaskRunner.run(() -> client.pedagogie(d),ok -> {
            modifie = false;
            occupe = false;
            if (horloge != null) horloge.stop();
            Session.terminerEvaluation();router.go(Router.RESULTAT);
        },erreur -> {occupe=false;abandonner.setDisable(false);liste.setDisable(false);rafraichirProgression();etat.setText(erreur.getMessage());});
    }
}
