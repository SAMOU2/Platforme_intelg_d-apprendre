package fr.ihm2026.ui.commun;

import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.transform.Scale;

/** Ancre les personnages sur le symbole du fond, avec le même recadrage « cover » que le CSS. */
final class DecorCodingConnexion extends Pane {
    private final Region mascottes;
    private final Image fond = new Image(java.util.Objects.requireNonNull(
            DecorCodingConnexion.class.getResource("/fr/ihm2026/images/connexion-code.jpg")).toExternalForm());
    private final Scale taille = new Scale(1, 1, 0, 0);

    DecorCodingConnexion(Region mascottes) {
        this.mascottes = mascottes;
        setId("connexion-decor-coding");
        setMouseTransparent(true);
        setMinSize(0, 0);
        mascottes.getTransforms().add(taille);
        getChildren().add(mascottes);
    }

    @Override protected double computePrefWidth(double height) { return 0; }
    @Override protected double computePrefHeight(double width) { return 0; }

    @Override protected void layoutChildren() {
        if (getWidth() <= 0 || getHeight() <= 0 || !mascottes.isVisible()) return;
        double couverture = Math.max(getWidth() / fond.getWidth(), getHeight() / fond.getHeight());
        // Centre du symbole </> dans l’image fournie (pas le centre de l’image entière).
        double centreX = getWidth() / 2 + (.30 - .5) * fond.getWidth() * couverture;
        double centreY = getHeight() / 2 + (.49 - .5) * fond.getHeight() * couverture;
        // Agrandissement de 40 %, tout en restant proportionnel sur les petits écrans.
        double facteur = 1.4 * Math.min(1, getHeight() / 700);
        mascottes.resize(300, 300);
        taille.setX(facteur);taille.setY(facteur);
        // Centre visuel des silhouettes : x 3..252, y 45..260 dans le dessin.
        mascottes.relocate(centreX - 128 * facteur, centreY - 153 * facteur);
    }
}
