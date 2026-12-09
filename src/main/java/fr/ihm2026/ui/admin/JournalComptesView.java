package fr.ihm2026.ui.admin;

import com.fasterxml.jackson.databind.JsonNode;
import fr.ihm2026.core.TaskRunner;
import fr.ihm2026.ui.commun.SuiviPedagogique;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Journal serveur paginé. Le diagnostic IA reste une fonction distincte. */
final class JournalComptesView extends VBox {
    private int page=1;
    private boolean occupe;
    private final TextField recherche=new TextField();
    private final Label etat=new Label();
    private final TableView<JsonNode> table=new TableView<>();
    private final Button avant=new Button("Page précédente"),apres=new Button("Page suivante"),charger=new Button("Rechercher / Actualiser");
    JournalComptesView(){
        super(10);recherche.setPromptText("Acteur, compte cible ou action");recherche.setAccessibleText("Rechercher dans le journal serveur");
        for(String cle:new String[]{"cree_le","acteur","action","cible"}){
            TableColumn<JsonNode,String> col=new TableColumn<>(cle);col.setCellValueFactory(v->new ReadOnlyStringWrapper(v.getValue().path(cle).asText("—")));table.getColumns().add(col);
        }
        TextArea details=new TextArea();details.setEditable(false);details.setWrapText(true);details.setPrefRowCount(5);details.setAccessibleText("Détails de l’événement sélectionné");
        table.getSelectionModel().selectedItemProperty().addListener((o,a,b)->details.setText(b==null?"":b.path("details").asText("")));
        avant.setOnAction(e->lire(page-1));apres.setOnAction(e->lire(page+1));charger.setOnAction(e->lire(1));recherche.setOnAction(e->lire(1));
        getChildren().addAll(new Label("Journal serveur — actions enregistrées ; une décision ne prouve pas la réception d’un e-mail."),new FlowPane(8,8,recherche,charger,avant,apres),etat,table,details);VBox.setVgrow(table,Priority.ALWAYS);lire(1);
    }
    private void lire(int cible){
        if(occupe)return;occupe=true;avant.setDisable(true);apres.setDisable(true);charger.setDisable(true);recherche.setDisable(true);
        var demande=SuiviPedagogique.demande("journal-comptes").put("page",cible).put("recherche",recherche.getText());
        TaskRunner.run(()->SuiviPedagogique.appeler(demande),ok->{
            occupe=false;charger.setDisable(false);recherche.setDisable(false);page=ok.path("page").asInt(1);
            table.getItems().clear();ok.path("evenements").forEach(table.getItems()::add);
            etat.setText("Page "+page+" / "+ok.path("pages").asInt()+" · "+ok.path("total").asLong()+" événement(s)");
            avant.setDisable(page<=1);apres.setDisable(page>=ok.path("pages").asInt());
        },erreur->{occupe=false;charger.setDisable(false);recherche.setDisable(false);etat.setText("Lecture échouée — données précédentes conservées. "+erreur.getMessage());});
    }
}
