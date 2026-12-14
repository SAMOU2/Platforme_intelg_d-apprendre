package fr.ihm2026.api.service;

import com.sun.net.httpserver.Headers;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Jeton d’appareil uniquement : cookie hôte, inaccessible au JavaScript, jamais une session. */
final class ConfianceNavigateur {
    static final String NOM = "__Host-ihm_mobile_confiance";
    private ConfianceNavigateur() { }
    static String lire(Headers headers) {
        String trouve=null;
        for(String ligne:headers.getOrDefault("Cookie",List.of())){
            if(ligne.length()>8192)return null;
            for(String partie:ligne.split(";")){
                String[] paire=partie.strip().split("=",2);
                if(paire.length==2 && NOM.equals(paire[0])){
                    if(trouve!=null || !paire[1].matches("[A-Za-z0-9_-]{43}"))return null;
                    trouve=paire[1];
                }
            }
        }
        return trouve;
    }
    static void definir(Headers headers,String jeton,Instant expiration) {
        if(jeton==null || !jeton.matches("[A-Za-z0-9_-]{43}"))throw new IllegalArgumentException("Jeton de confiance invalide.");
        long secondes=Math.max(0,Math.min(172800,Duration.between(Instant.now(),expiration).getSeconds()));
        headers.add("Set-Cookie",NOM+"="+jeton+"; Path=/; Max-Age="+secondes+"; Secure; HttpOnly; SameSite=Strict");
    }
    static void oublier(Headers headers) {
        headers.add("Set-Cookie",NOM+"=; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Strict");
    }
}
