package fr.ihm2026.ui.commun;

import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.transform.Scale;

/** Connexion sans défilement : mesure non transformée, puis ajustement uniforme. */
final class ConteneurConnexionAjuste extends Pane {
    private final Region contenu;
    private final Scale ajustement = new Scale(1, 1, 0, 0);

    ConteneurConnexionAjuste(Region contenu) {
        this.contenu = contenu;
        setId("connexion-ajustement");
        setMinSize(0, 0);
        contenu.getTransforms().add(ajustement);
        getChildren().add(contenu);
    }

    @Override protected double computePrefWidth(double height) { return 1100; }
    @Override protected double computePrefHeight(double width) { return 780; }

    @Override protected void layoutChildren() {
        double largeur = getWidth(), hauteur = getHeight();
        if (largeur <= 0 || hauteur <= 0) return;
        // Largeur minimale de composition ; ne jamais écraser les champs sur un petit écran.
        double largeurNaturelle = Math.max(560, largeur);
        double hauteurNaturelle = Math.max(1, contenu.prefHeight(largeurNaturelle));
        double facteur = Math.min(1, Math.min(largeur / largeurNaturelle, hauteur / hauteurNaturelle));
        double hauteurContenu = Math.max(hauteurNaturelle, hauteur / facteur);
        contenu.resize(largeurNaturelle, hauteurContenu);
        ajustement.setX(facteur);
        ajustement.setY(facteur);
        contenu.relocate((largeur - largeurNaturelle * facteur) / 2, 0);
    }
}
