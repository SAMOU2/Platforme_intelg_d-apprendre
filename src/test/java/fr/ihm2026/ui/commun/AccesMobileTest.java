package fr.ihm2026.ui.commun;

import fr.ihm2026.core.Session;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccesMobileTest {
    @Test void adresseLocaleEtRoleSansSecret(){
        assertEquals("https://192.168.1.10:8443/mobile/?role=APPRENANT",
            AccesMobile.adresse(null,"192.168.1.10",8443,Session.Role.APPRENANT).toString());
    }
    @Test void origineExterieurePrioritaire(){
        assertEquals("https://etudes.example/mobile/?role=ENSEIGNANT",
            AccesMobile.adresse("https://etudes.example",null,0,Session.Role.ENSEIGNANT).toString());
    }
    @Test void pasDeHttpIdentifiantsOuJetonsDansLeQr(){
        for(String origine:new String[]{"http://pc1.example","https://user:secret@pc1.example",
            "https://pc1.example/?jeton=secret","https://pc1.example/#secret","https://pc1.example/api/"}){
            assertThrows(IllegalArgumentException.class,()->AccesMobile.adresse(origine,"192.168.1.10",8443,Session.Role.APPRENANT));
        }
    }
    @Test void telephoneNeDoitPasViserSonPropreLocalhost(){
        for(String hote:new String[]{"localhost","127.0.0.1","::1","0.0.0.0",""})
            assertThrows(IllegalArgumentException.class,()->AccesMobile.adresse(null,hote,8443,Session.Role.APPRENANT));
    }
}
