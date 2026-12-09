package fr.ihm2026;

import fr.ihm2026.api.service.ClientAuthentificationHttps.ErreurAuthentification;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RefusAuthentificationTest {
    @Test void statutHttpDistingueRefusEtErreurTechnique(){
        assertEquals(401,new ErreurAuthentification("Refus",401).codeHttp());
        assertEquals(503,new ErreurAuthentification("Indisponible",503).codeHttp());
        assertEquals(0,new ErreurAuthentification("Erreur réseau").codeHttp());
        assertEquals(0,new ErreurAuthentification("TLS",new IllegalStateException()).codeHttp());
    }
}
