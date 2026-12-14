package fr.ihm2026.api.service;

import com.sun.net.httpserver.Headers;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConfianceNavigateurTest {
    private static final String JETON = "a".repeat(43);

    @Test void cookieOpaqueSecuriseEtBorneADeuxJours() {
        Headers headers = new Headers();
        ConfianceNavigateur.definir(headers, JETON, Instant.now().plusSeconds(999999));
        String cookie = headers.getFirst("Set-Cookie");
        assertTrue(cookie.startsWith(ConfianceNavigateur.NOM + "=" + JETON));
        for (String attribut : new String[]{"Path=/", "Max-Age=172800", "Secure", "HttpOnly", "SameSite=Strict"})
            assertTrue(cookie.contains(attribut));
        assertFalse(cookie.contains("Domain="));
    }

    @Test void lectureRefuseAmbiguiteEtValeursInvalides() {
        Headers headers = new Headers();
        assertNull(ConfianceNavigateur.lire(headers));
        headers.set("Cookie", "autre=valeur; " + ConfianceNavigateur.NOM + "=" + JETON);
        assertEquals(JETON, ConfianceNavigateur.lire(headers));
        headers.add("Cookie", ConfianceNavigateur.NOM + "=" + JETON);
        assertNull(ConfianceNavigateur.lire(headers));
        headers.set("Cookie", ConfianceNavigateur.NOM + "=invalide");
        assertNull(ConfianceNavigateur.lire(headers));
        assertThrows(IllegalArgumentException.class,
                () -> ConfianceNavigateur.definir(new Headers(), "invalide", Instant.now()));
    }

    @Test void expirationEtOubliSupprimentLeCookie() {
        Headers headers = new Headers();
        ConfianceNavigateur.definir(headers, JETON, Instant.now().minusSeconds(1));
        assertTrue(headers.getFirst("Set-Cookie").contains("Max-Age=0"));
        headers.clear();
        ConfianceNavigateur.oublier(headers);
        assertTrue(headers.getFirst("Set-Cookie").contains("=; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Strict"));
    }
}
