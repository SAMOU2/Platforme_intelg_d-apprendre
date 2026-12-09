package fr.ihm2026.core;

import fr.ihm2026.ui.commun.BarreLaterale;
import fr.ihm2026.ui.commun.BarreTitre;
import fr.ihm2026.reseau.IdentitePoste;
import fr.ihm2026.reseau.Reseau;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Navigation de l'application : une route = une fabrique de vue.
 *
 * <p>Depuis la v0.10.0, la fenêtre est composée comme une application macOS : une <b>barre de
 * titre unifiée</b> en haut ({@link BarreTitre}), une <b>barre latérale</b> de navigation à gauche
 * ({@link BarreLaterale}), et la vue au centre. L'écran de connexion échappe à cette composition :
 * il occupe toute la fenêtre, comme une feuille d'ouverture.</p>
 *
 * <p>La navigation garde une histoire dans les deux sens : les chevrons de la barre de titre
 * reviennent en arrière et avancent, avec la même sémantique qu'un navigateur macOS.</p>
 */
public final class Router {

    public static final String LOGIN = "login";
    public static final String RESEAU = "reseau";
    public static final String PARCOURS = "parcours";
    public static final String BANQUE_EXERCICES = "banque-exercices";
    public static final String OFFRES = "offres";
    public static final String ATELIER = "atelier";
    public static final String COURS = "cours";
    public static final String EXERCICE = "exercice";
    public static final String TEST = "test";
    public static final String RESULTAT = "resultat";
    public static final String TABLEAU_BORD = "tableau-bord";
    public static final String CONDITIONS = "conditions";
    public static final String RESULTATS = "resultats";
    public static final String COMPTES = "comptes";

    /** Titre affiché dans la barre de la fenêtre, écran par écran (comme un document macOS). */
    private static final Map<String, String> TITRES = Map.ofEntries(
            Map.entry(LOGIN, "Connexion"),
            Map.entry(RESEAU, "Connexion au serveur"),
            Map.entry(PARCOURS, "Parcours"),
            Map.entry(BANQUE_EXERCICES, "Exercices de mes formations"),
            Map.entry(OFFRES, "Enseignants et inscriptions"),
            Map.entry(ATELIER, "Cours, exercices et test"),
            Map.entry(COURS, "Cours"),
            Map.entry(EXERCICE, "Exercice"),
            Map.entry(TEST, "Test de validation"),
            Map.entry(RESULTAT, "Résultat du test"),
            Map.entry(TABLEAU_BORD, "Tableau de bord"),
            Map.entry(CONDITIONS, "Mes niveaux et contenus"),
            Map.entry(RESULTATS, "Mes apprenants et corrections"),
            Map.entry(COMPTES, "Comptes et rôles"));

    private final Map<String, Supplier<Parent>> routes = new LinkedHashMap<>();
    private record Contexte(String route, Session.Langage langage, long niveau, int rang,
                            Session.EtapeAtelier etape, java.util.List<Double> defilements) {}
    private final Deque<Contexte> precedent = new ArrayDeque<>();
    private final Deque<Contexte> suivant = new ArrayDeque<>();
    private Contexte contexteAffiche;
    private java.util.List<Double> defilementsARestaurer = java.util.List.of();

    private Scene scene;
    private Stage stage;
    private BorderPane root;
    private BarreTitre barreTitre;
    private BarreLaterale barreLaterale;
    private StackPane contenu;
    private String current;
    private boolean retour = false;
    private boolean lateraleReduite = false;
    private boolean lateraleADroite = true;
    private boolean deplacementLaterale;

    public void init(Stage stage, Scene scene, BorderPane root) {
        this.stage = stage;
        this.scene = scene;
        this.root = root;
        this.contenu = new StackPane();
        this.contenu.getStyleClass().add("contenu-fenetre");
        this.barreTitre = new BarreTitre(this, stage);
        fr.ihm2026.ui.commun.Accessibilite.region(barreTitre, "Commandes de la fenêtre");
        fr.ihm2026.ui.commun.Accessibilite.installer(scene, () -> {
            java.util.List<javafx.scene.Node> regions = new java.util.ArrayList<>();
            regions.add(barreTitre);
            if (barreLaterale != null && (root.getLeft() == barreLaterale || root.getRight() == barreLaterale))
                regions.add(barreLaterale);
            if (!contenu.getChildren().isEmpty())
                regions.add(contenu.getChildren().get(contenu.getChildren().size() - 1));
            return regions;
        });
    }

    public void register(String route, Supplier<Parent> view) {
        routes.put(route, view);
    }

    public String current() {
        return current;
    }

    public Scene scene() {
        return scene;
    }

    public Stage stage() {
        return stage;
    }

    /** La barre de titre sert aussi de poignée de déplacement de la fenêtre. */
    public BarreTitre barreTitre() {
        return barreTitre;
    }

    public boolean peutReculer() {
        return !precedent.isEmpty();
    }

    public boolean peutAvancer() {
        return !suivant.isEmpty();
    }

    /** Les vues de travail peuvent empêcher une sortie avant confirmation de sauvegarde. */
    public boolean peutQuitterVue() {
        return autoriserSortie(contenu);
    }
    private boolean autoriserSortie(javafx.scene.Node noeud) {
        Object controle = noeud.getProperties().get("autoriser-sortie");
        if (controle instanceof java.util.function.BooleanSupplier garde && !garde.getAsBoolean()) return false;
        if (noeud instanceof javafx.scene.Parent parent) {
            for (var enfant : parent.getChildrenUnmodifiable()) if (!autoriserSortie(enfant)) return false;
        }
        return true;
    }

    public void go(String route) {
        if (!peutQuitterVue()) return;
        String destination = routeSecurisee(route);
        boolean memeContexte = contexteAffiche != null && contexteAffiche.route().equals(destination)
                && contexteAffiche.langage() == Session.langage() && contexteAffiche.niveau() == Session.niveauServeurId()
                && contexteAffiche.etape() == Session.etapeAtelier();
        if (memeContexte) return;
        if (current != null) {
            precedent.push(capturerContexte());
            if (precedent.size() > 30) precedent.removeLast();
            suivant.clear();   // une nouvelle destination efface l'avenir, comme un navigateur
        }
        if (!route.equals(destination) && Session.role() != null && Reseau.connecte()
                && !autorise(Session.role(), route)) {
            javafx.scene.control.Alert alerte = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.ERROR);
            alerte.setTitle("Accès refusé");
            alerte.setHeaderText("Cette fonction n'est pas autorisée pour ce rôle.");
            alerte.setContentText("Le rôle « " + Session.role().label()
                    + " » ne peut pas ouvrir cet écran.");
            if (stage != null) {
                alerte.initOwner(stage);
            }
            alerte.showAndWait();
        }
        afficher(destination);
    }

    /** Chevron « retour » : recule d'un écran et empile l'écran quitté dans l'avenir. */
    public void back() {
        if (!peutQuitterVue()) return;
        if (precedent.isEmpty()) {
            return;
        }
        Contexte cible = precedent.pop();
        if (current != null) {
            suivant.push(capturerContexte());
        }
        retour = true;
        restaurerContexte(cible);
    }

    /** Chevron « avance » : revient sur l'écran quitté par un retour. */
    public void avancer() {
        if (!peutQuitterVue()) return;
        if (suivant.isEmpty()) {
            return;
        }
        Contexte cible = suivant.pop();
        if (current != null) {
            precedent.push(capturerContexte());
            if (precedent.size() > 30) precedent.removeLast();
        }
        restaurerContexte(cible);
    }

    private Contexte capturerContexte() {
        if (contexteAffiche == null) return new Contexte(current, Session.langage(), Session.niveauServeurId(),
                Session.rangNiveauCourant(), Session.etapeAtelier(), java.util.List.of());
        var positions = new java.util.ArrayList<Double>();
        parcourirDefilements(contenu, scroll -> positions.add(scroll.getVvalue()));
        Session.EtapeAtelier etape = contexteAffiche.etape();
        if (Session.langage() == contexteAffiche.langage() && Session.niveauServeurId() == contexteAffiche.niveau())
            etape = Session.etapeAtelier();
        return new Contexte(current, contexteAffiche.langage(), contexteAffiche.niveau(), contexteAffiche.rang(), etape, positions);
    }
    private void restaurerContexte(Contexte cible) {
        Session.setLangage(cible.langage());
        Session.setNiveauServeurId(cible.niveau());
        Session.setRangNiveauCourant(cible.rang());
        Session.setEtapeAtelier(cible.etape());
        defilementsARestaurer = cible.defilements();
        afficher(cible.route());
    }
    /** Une vue asynchrone signale sa première lecture réussie, après construction du contenu. */
    public static void contenuCharge(javafx.scene.Node vue) {
        vue.getProperties().put("chargement-en-cours", false);
        Object restauration = vue.getProperties().remove("restaurer-defilement");
        if (restauration instanceof Runnable action) javafx.application.Platform.runLater(action);
    }

    private static void parcourirDefilements(javafx.scene.Node noeud,
            java.util.function.Consumer<javafx.scene.control.ScrollPane> action) {
        if (noeud instanceof javafx.scene.control.ScrollPane scroll) {
            action.accept(scroll);
            if (scroll.getContent() != null) parcourirDefilements(scroll.getContent(), action);
            return;
        }
        if (noeud instanceof Parent parent) for (var enfant : parent.getChildrenUnmodifiable()) parcourirDefilements(enfant, action);
    }

    /** Affiche une route sans toucher à l'histoire (utilisé par back/avancer/go). */
    private void afficher(String route) {
        String destination = routeSecurisee(route);
        if (!route.equals(destination)) {
            precedent.clear();
            suivant.clear();
            retour = false;
            route = destination;
        }
        Supplier<Parent> fabrique = routes.get(route);
        if (fabrique == null) {
            throw new IllegalArgumentException("Route inconnue : " + route);
        }
        boolean premierAffichage = current == null;
        boolean ancienEcranPublic = LOGIN.equals(current) || RESEAU.equals(current);
        current = route;
        // Quitter l'écran de test referme la fenêtre d'évaluation, quel que soit le chemin
        // (résultat, parcours, déconnexion) : la règle ne dépend pas des boutons de la vue.
        if (!TEST.equals(route)) {
            Session.terminerEvaluation();
        }

        // Ces deux écrans précèdent l'accès métier : configuration du poste et connexion serveur.
        boolean public_ = LOGIN.equals(route) || RESEAU.equals(route);
        if (premierAffichage || ancienEcranPublic != public_) {
            // La préférence du reste de l'application reste inchangée ; seule la palette
            // affichée est temporairement sombre sur les écrans publics.
            ThemeManager.appliquerPourEcran(scene, public_);
        }
        root.getStyleClass().remove("racine--login");
        if (public_) {
            precedent.clear(); suivant.clear(); contexteAffiche = null;
            defilementsARestaurer = java.util.List.of();
            fr.ihm2026.ui.commun.Notifications.effacer(stage);
            // Ne pas réutiliser le profil d'une précédente session, même si le prochain
            // compte a le même rôle. La nouvelle barre lira le nom authentifié après connexion.
            root.getStyleClass().add("racine--login");
            root.setLeft(null);
            root.setRight(null);
            barreLaterale = null;
        } else {
            boolean nouvelle = barreLaterale == null || barreLaterale.role() != Session.role();
            if (nouvelle) {
                barreLaterale = new BarreLaterale(this);
                fr.ihm2026.ui.commun.Accessibilite.region(barreLaterale, "Navigation du rôle " + Session.role().label());
                barreLaterale.setReduite(lateraleReduite);
                double largeur = lateraleReduite
                        ? Animations.LATERALE_LARGEUR_REDUITE : Animations.LATERALE_LARGEUR;
                barreLaterale.setMinWidth(largeur);
                barreLaterale.setPrefWidth(largeur);
                barreLaterale.setMaxWidth(largeur);
                barreLaterale.setVisible(true);
                barreLaterale.setManaged(true);
            }
            barreLaterale.setActive(route);
            placerLaterale();
        }
        barreTitre.afficherBoutonLaterale(!public_);
        barreTitre.afficherBoutonTheme(!public_);
        root.setTop(barreTitre);

        // Changement de contenu animé : l'ancien s'efface, le nouveau arrive du bon côté.
        javafx.scene.Node ancien = contenu.getChildren().isEmpty() ? null
                : contenu.getChildren().get(contenu.getChildren().size() - 1);
        javafx.scene.Parent vue = fabrique.get();
        contexteAffiche = new Contexte(route, Session.langage(), Session.niveauServeurId(),
                Session.rangNiveauCourant(), Session.etapeAtelier(), java.util.List.of());
        var positions = defilementsARestaurer;
        defilementsARestaurer = java.util.List.of();
        if (!positions.isEmpty()) {
            vue.getProperties().put("restaurer-defilement", (Runnable) () -> {
                if (vue.getScene() != scene) return;
                vue.applyCss(); vue.layout();
                int[] index = {0};
                parcourirDefilements(vue, scroll -> {
                    if (index[0] < positions.size()) scroll.setVvalue(positions.get(index[0]++));
                });
            });
            if (!Boolean.TRUE.equals(vue.getProperties().get("chargement-en-cours"))) contenuCharge(vue);
        }
        fr.ihm2026.ui.commun.Accessibilite.region(vue, "Écran : " + TITRES.getOrDefault(route, Config.APP_NAME));
        contenu.getChildren().add(vue);
        if (StyleVisuel.estRetro()) {
            // Rétro : changement de chaîne (secousse + scintillements), pas de fondu.
            Animations.balayer(ancien, vue);
        } else {
            Animations.changerEcran(ancien, vue, !retour);
        }
        if (ancien != null) {
            contenu.getChildren().remove(ancien);
        }
        retour = false;
        root.setCenter(contenu);
        javafx.application.Platform.runLater(() -> {
            if (vue.getScene() == scene && contenu.getChildren().contains(vue)) vue.requestFocus();
        });

        barreTitre.rafraichir(TITRES.getOrDefault(route, ""), peutReculer(), peutAvancer());
        if (stage != null) {
            stage.setTitle(TITRES.getOrDefault(route, Config.APP_NAME) + " — " + Config.APP_NAME);
        }
    }

    /** Déplace la navigation et son bouton ensemble, sans masquer les libellés. */
    public void basculerLaterale() {
        if (barreLaterale == null || deplacementLaterale) return;
        double ancienX = barreLaterale.localToScene(0, 0).getX();
        lateraleADroite = !lateraleADroite;
        placerLaterale();
        root.applyCss();
        root.layout();
        barreTitre.rafraichirLaterale(lateraleReduite);
        if (!Animations.actives()) return;
        deplacementLaterale = true;
        var panneau = barreLaterale;
        var mouvement = new javafx.animation.TranslateTransition(javafx.util.Duration.millis(360), panneau);
        mouvement.setFromX(ancienX - panneau.localToScene(0, 0).getX());
        mouvement.setToX(0);
        mouvement.setInterpolator(javafx.animation.Interpolator.EASE_BOTH);
        mouvement.setOnFinished(e -> {
            panneau.setTranslateX(0);
            deplacementLaterale = false;
        });
        mouvement.play();
    }

    private void placerLaterale() {
        root.setLeft(null);
        root.setRight(null);
        barreLaterale.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("a-gauche"), !lateraleADroite);
        if (lateraleADroite) root.setRight(barreLaterale);
        else root.setLeft(barreLaterale);
    }

    public boolean lateraleADroite() {
        return lateraleADroite;
    }

    public boolean lateraleReduite() {
        return lateraleReduite;
    }

    /** Retour à l'écran d'accueil du rôle courant. */
    public void home() {
        if (IdentitePoste.role() == null) {
            go(LOGIN);
            return;
        }
        switch (Session.role()) {
            case ENSEIGNANT -> go(RESULTATS);
            case ADMINISTRATEUR -> go(COMPTES);
            default -> go(TABLEAU_BORD);
        }
    }

    /** Vérifie les droits d'écran indépendamment de la barre latérale. */
    public static boolean autorise(Session.Role role, String route) {
        if (LOGIN.equals(route) || RESEAU.equals(route)) {
            return true;
        }
        if (role == null) {
            return false;
        }
        return switch (role) {
            case APPRENANT -> switch (route) {
                case PARCOURS, BANQUE_EXERCICES, OFFRES, ATELIER, COURS, EXERCICE, TEST, RESULTAT, TABLEAU_BORD -> true;
                default -> false;
            };
            case ENSEIGNANT -> CONDITIONS.equals(route) || RESULTATS.equals(route);
            case ADMINISTRATEUR -> COMPTES.equals(route);
        };
    }

    private String routeSecurisee(String route) {
        if (!routes.containsKey(route)) {
            throw new IllegalArgumentException("Route inconnue : " + route);
        }
        if (LOGIN.equals(route)) {
            return LOGIN;
        }
        Session.Role rolePoste = IdentitePoste.role();
        if (rolePoste == null) {
            return LOGIN;
        }
        if (Session.role() != rolePoste) {
            Session.setRole(rolePoste);
        }
        if (RESEAU.equals(route)) {
            return RESEAU;
        }
        if (!Reseau.connecte()
                || (!Reseau.authentifie() && !SmokeTest.actif())) {
            if (Reseau.connecte() && !SmokeTest.actif()) {
                Reseau.deconnecter();
            }
            return RESEAU;
        }
        if (!autorise(rolePoste, route)) {
            return switch (rolePoste) {
                case ENSEIGNANT -> RESULTATS;
                case ADMINISTRATEUR -> COMPTES;
                case APPRENANT -> PARCOURS;
            };
        }
        return route;
    }
}
