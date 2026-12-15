package fr.ihm2026.ui.apprenant;

import fr.ihm2026.api.service.CoursApi;
import fr.ihm2026.core.Router;
import fr.ihm2026.core.Session;
import fr.ihm2026.model.NiveauVM;
import fr.ihm2026.ui.commun.EnteteVue;
import fr.ihm2026.ui.commun.KpiCard;
import java.util.List;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** A4 — tableau de bord : deux vues (par langage / par niveau) et remédiation. */
public class TableauBordView extends BorderPane {

    public TableauBordView(Router router) {
        getStyleClass().add("vue");
        setTop(new EnteteVue("Mon tableau de bord", "Suivez votre progression dans les trois parcours."));

        TabPane onglets = new TabPane();
        onglets.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        for (Session.Langage langage : Session.Langage.values()) {
            onglets.getTabs().add(new Tab(langage.label(), vueLangage(langage, router)));
        }
        onglets.getSelectionModel().select(Session.langage().ordinal());

        setCenter(onglets);
        BorderPane.setMargin(onglets, new Insets(4, 0, 0, 0));
    }

    /** Aucun accès au backend de démonstration pour un compte connecté. */
    private VBox vueConnectee(Session.Langage langage, Router router) {
        VBox contenu = new VBox(12);
        contenu.setPadding(new Insets(14));
        Label etat = new Label("Chargement de votre progression personnelle…");
        etat.setWrapText(true);
        Button relire = new Button("Actualiser / Réessayer");
        relire.getStyleClass().add("btn-secondaire");
        VBox niveaux = new VBox(10);
        javafx.scene.control.ScrollPane lecture = new javafx.scene.control.ScrollPane(niveaux);
        lecture.setFitToWidth(true);
        VBox.setVgrow(lecture, javafx.scene.layout.Priority.ALWAYS);
        contenu.getChildren().addAll(etat, relire, lecture);
        Runnable charger = () -> {
            relire.setDisable(true);
            fr.ihm2026.core.TaskRunner.run(() -> fr.ihm2026.ui.commun.SuiviPedagogique.appeler(
                    fr.ihm2026.ui.commun.SuiviPedagogique.demande("bilan-parcours").put("langage", langage.code())), bilan -> {
                var liste=bilan.path("niveaux");
                relire.setDisable(false);
                niveaux.getChildren().clear();
                if(bilan.path("termine").asBoolean()){
                    Label fin=new Label("Tous les niveaux actuellement publiés de ce parcours sont validés. Consultez vos résultats et revenez sur les cours pour réviser.");fin.setWrapText(true);niveaux.getChildren().add(fin);
                }
                JsonNodeReprise: {
                    var reprise=bilan.path("reprise");
                    if(reprise.isMissingNode()||reprise.isNull())break JsonNodeReprise;
                    for(var niveau:liste)if(niveau.path("id").asLong()==reprise.path("niveau_id").asLong()){
                        Button reprendre=new Button("Reprendre ma dernière consultation — niveau "+niveau.path("rang").asInt());
                        reprendre.getStyleClass().add("btn-primary");
                        reprendre.setOnAction(e->{Session.setLangage(langage);Session.setNiveauServeurId(niveau.path("id").asLong());Session.setRangNiveauCourant(niveau.path("rang").asInt());
                            Session.setEtapeAtelier("EXERCICES".equals(reprise.path("etape").asText())?Session.EtapeAtelier.EXERCICES:Session.EtapeAtelier.COURS);router.go(Router.ATELIER);});
                        niveaux.getChildren().add(reprendre);break;
                    }
                }
                int valides = 0;
                java.math.BigDecimal meilleure = null;
                for (var n : liste) {
                    if ("VALIDE".equals(n.path("etat").asText())) valides++;
                    if (n.path("meilleure_note").isNumber()) {
                        var note = n.path("meilleure_note").decimalValue();
                        meilleure = meilleure == null ? note : meilleure.max(note);
                    }
                    Label titre = new Label("Niveau " + n.path("rang").asInt() + " — " + n.path("titre").asText());
                    titre.setWrapText(true);
                    String statut = switch (n.path("etat").asText()) {
                        case "VALIDE" -> "Validé";
                        case "VERROUILLE" -> "Validez d’abord le niveau " + (n.path("rang").asInt() - 1);
                        default -> "Accessible — consultez vos copies pour les décisions publiées";
                    };
                    Label decision = new Label(statut);
                    decision.setWrapText(true);
                    Button ouvrir = new Button("Ouvrir le cours de ce niveau");
                    ouvrir.getStyleClass().add("btn-primary");
                    ouvrir.setDisable("VERROUILLE".equals(n.path("etat").asText()) || !n.path("cours_pret").asBoolean());
                    ouvrir.setOnAction(e -> {
                        Session.setLangage(langage);
                        Session.setNiveauServeurId(n.path("id").asLong());
                        Session.setRangNiveauCourant(n.path("rang").asInt());
                        Session.setEtapeAtelier(Session.EtapeAtelier.COURS);
                        router.go(Router.ATELIER);
                    });
                    VBox carte = new VBox(8, titre, decision, ouvrir);
                    carte.getStyleClass().add("card");
                    niveaux.getChildren().add(carte);
                }
                etat.setText(valides + " / " + liste.size() + " niveaux validés · "
                        + (meilleure == null ? "Aucune note publiée" : "Meilleure note publiée : " + meilleure.toPlainString() + "/20")
                        + " · Lecture à " + java.time.LocalTime.now().withNano(0));
                if (liste.isEmpty()) {
                    Label vide = new Label("Aucun niveau publié accessible dans ce langage. Consultez votre inscription et les formations disponibles.");
                    vide.setWrapText(true);
                    Button offres = new Button("Voir mon inscription et les formations");
                    offres.getStyleClass().add("btn-secondaire");
                    offres.setOnAction(e -> { Session.setLangage(langage); router.go(Router.OFFRES); });
                    niveaux.getChildren().addAll(vide, offres);
                }
            }, erreur -> {
                relire.setDisable(false);
                etat.setText("Lecture impossible. Les éventuelles données affichées sont celles de la dernière lecture réussie. Réessayez. " + erreur.getMessage());
            });
        };
        relire.setOnAction(e -> charger.run());
        charger.run();
        return contenu;
    }

    private VBox vueLangage(Session.Langage langage, Router router) {
        if (fr.ihm2026.reseau.Reseau.sessionCompteInstallee()) return vueConnectee(langage, router);
        List<NiveauVM> niveaux = CoursApi.niveaux(langage);
        long valides = niveaux.stream().filter(n -> n.getEtat() == fr.ihm2026.model.EtatNiveau.VALIDE).count();
        long enCours = niveaux.stream().filter(n -> n.getEtat() == fr.ihm2026.model.EtatNiveau.EN_COURS).count();
        int noteMax = niveaux.stream().mapToInt(NiveauVM::getNote).max().orElse(0);

        HBox kpis = new HBox(12,
                new KpiCard(String.valueOf(valides), "niveaux validés", "kpi-succes"),
                new KpiCard(String.valueOf(enCours), "niveau en cours", "kpi-accent"),
                new KpiCard(noteMax + "/20", "meilleure note", null));

        Label titre = new Label("Ce qui vous bloque");
        titre.getStyleClass().add("titre-bloc");
        VBox blocages = new VBox(4);
        niveaux.stream().filter(n -> n.getEtat() != fr.ihm2026.model.EtatNiveau.VALIDE)
                .forEach(n -> {
                    Label l = new Label("• Niveau " + n.getRang() + " — " + n.getTitre() + " : " + n.getExplication());
                    l.setWrapText(true);
                    l.getStyleClass().add("texte-secondaire");
                    blocages.getChildren().add(l);
                });

        Button revoir = new Button("Revoir le cours du niveau en cours");
        revoir.getStyleClass().add("btn-secondaire");
        revoir.setOnAction(e -> router.go(Router.COURS));
        Button refaire = new Button("Repasser le test");
        refaire.getStyleClass().add("btn-primary");
        refaire.setOnAction(e -> router.go(Router.TEST));

        VBox contenu = new VBox(12, new Label("DÉMONSTRATION — données fictives, aucune progression personnelle"),
                kpis, titre, blocages, new HBox(10, revoir, refaire));
        contenu.getStyleClass().add("colonne");
        contenu.setPadding(new Insets(14));
        return contenu;
    }
}
