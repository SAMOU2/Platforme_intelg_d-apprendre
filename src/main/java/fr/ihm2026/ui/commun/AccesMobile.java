package fr.ihm2026.ui.commun;

import fr.ihm2026.core.Session;
import java.net.URI;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.VBox;

/** QR d’adresse, jamais un jeton de session ou un mot de passe. */
final class AccesMobile {
    private AccesMobile() { }
    static URI adresse(String origineConfiguree,String hote,int port,Session.Role role) {
        try {
            URI origine;
            if(origineConfiguree!=null && !origineConfiguree.isBlank()){
                origine=URI.create(origineConfiguree.strip());
                if(!"https".equalsIgnoreCase(origine.getScheme()) || origine.getHost()==null
                    || origine.getUserInfo()!=null || origine.getQuery()!=null || origine.getFragment()!=null
                    || !(origine.getPath().isEmpty()||"/".equals(origine.getPath())))
                    throw new IllegalArgumentException("IHM_MOBILE_URL doit être une origine HTTPS, sans chemin ni identifiants.");
            }else{
                if(hote==null||hote.isBlank()||port<1||port>65535)throw new IllegalArgumentException("Attendez la détection de PC1.");
                origine=new URI("https",null,hote.strip(),port,null,null,null);
            }
            String nom=origine.getHost();
            if(nom==null||nom.equalsIgnoreCase("localhost")||nom.equals("::1")||nom.equals("[::1]")||nom.startsWith("127.")||nom.equals("0.0.0.0"))
                throw new IllegalArgumentException("Utilisez l’adresse réseau de PC1, pas localhost.");
            return origine.resolve("/mobile/?role="+role.name());
        }catch(java.net.URISyntaxException ex){throw new IllegalArgumentException("Adresse réseau de PC1 invalide.",ex);}
    }
    static void afficher(javafx.stage.Window parent,String hote,int port,Session.Role role){
        try{
            String config=System.getProperty("ihm.mobile.url",System.getenv("IHM_MOBILE_URL"));
            URI url=adresse(config,hote,port,role);
            var matrice=new com.google.zxing.qrcode.QRCodeWriter().encode(url.toString(),com.google.zxing.BarcodeFormat.QR_CODE,260,260);
            WritableImage image=new WritableImage(260,260);var pixels=image.getPixelWriter();
            for(int y=0;y<260;y++)for(int x=0;x<260;x++)pixels.setArgb(x,y,matrice.get(x,y)?0xff000000:0xffffffff);
            TextField lien=new TextField(url.toString());lien.setEditable(false);lien.setAccessibleText("Adresse mobile de PC1 à copier");
            Label aide=new Label("Scannez avec votre téléphone puis connectez-vous avec votre compte. Le QR ne donne aucun droit. Hors réseau local : VPN ou adresse HTTPS publique configurée. PC1 doit rester allumé ; son certificat doit être reconnu par le téléphone.");aide.setWrapText(true);
            Dialog<Void> dialogue=new Dialog<>();dialogue.setTitle("Continuer sur téléphone");if(parent!=null)dialogue.initOwner(parent);
            dialogue.getDialogPane().setContent(new VBox(12,new ImageView(image),lien,aide));dialogue.getDialogPane().setPrefWidth(440);
            dialogue.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);dialogue.showAndWait();
        }catch(Exception ex){Alert alerte=new Alert(Alert.AlertType.WARNING,"Accès mobile indisponible : "+ex.getMessage(),ButtonType.OK);if(parent!=null)alerte.initOwner(parent);alerte.showAndWait();}
    }
}
