package fr.ihm2026.api.service;

import com.sun.net.httpserver.*;
import javax.net.ssl.SSLSession;
import java.net.*;
import java.io.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PortailMobileHttpsTest {
    private static final class Echange extends HttpsExchange {
        final Headers requete=new Headers(),reponse=new Headers();
        final ByteArrayOutputStream sortie=new ByteArrayOutputStream();
        final String chemin,methode;int statut;boolean ferme;
        Echange(String chemin,String methode){this.chemin=chemin;this.methode=methode;}
        public SSLSession getSSLSession(){return null;}
        public Headers getRequestHeaders(){return requete;}public Headers getResponseHeaders(){return reponse;}
        public URI getRequestURI(){return URI.create(chemin);}public String getRequestMethod(){return methode;}
        public HttpContext getHttpContext(){return null;}public void close(){ferme=true;}
        public InputStream getRequestBody(){return InputStream.nullInputStream();}public OutputStream getResponseBody(){return sortie;}
        public void sendResponseHeaders(int statut,long longueur){this.statut=statut;}
        public InetSocketAddress getRemoteAddress(){return new InetSocketAddress("127.0.0.1",1);}
        public InetSocketAddress getLocalAddress(){return new InetSocketAddress("127.0.0.1",8443);}
        public int getResponseCode(){return statut;}public String getProtocol(){return "HTTP/1.1";}
        public Object getAttribute(String nom){return null;}public void setAttribute(String nom,Object valeur){}
        public void setStreams(InputStream i,OutputStream o){}public HttpPrincipal getPrincipal(){return null;}
    }
    @Test void toutesLesRessourcesSontEmbarqueesEtProtegees() throws Exception {
        for(String route:PortailMobileHttps.FICHIERS.keySet()){
            var e=new Echange(route,"GET");new PortailMobileHttps().handle(e);
            assertEquals(200,e.statut,route);assertTrue(e.sortie.size()>0);assertTrue(e.ferme);
            assertEquals("no-store",e.reponse.getFirst("Cache-Control"));
            assertEquals("nosniff",e.reponse.getFirst("X-Content-Type-Options"));
            assertTrue(e.reponse.getFirst("Content-Security-Policy").contains("frame-ancestors 'none'"));
        }
    }
    @Test void aucuneLectureArbitraireNiEcriture() throws Exception {
        for(String chemin:new String[]{"/mobile/../pom.xml","/mobile/%2e%2e/pom.xml","/mobile/app.js/inconnu","/mobile/secret"}){
            var e=new Echange(chemin,"GET");new PortailMobileHttps().handle(e);assertEquals(404,e.statut);
        }
        var e=new Echange("/mobile/","POST");new PortailMobileHttps().handle(e);assertEquals(405,e.statut);
    }
}
