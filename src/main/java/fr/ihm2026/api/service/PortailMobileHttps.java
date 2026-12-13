package fr.ihm2026.api.service;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpsExchange;
import java.io.IOException;
import java.util.Map;

/** Ressources publiques uniquement ; toutes les données restent derrière les API authentifiées. */
public final class PortailMobileHttps implements HttpHandler {
    static final Map<String,String> FICHIERS = Map.of(
        "/mobile/", "index.html", "/mobile/index.html", "index.html",
        "/mobile/app.js", "app.js", "/mobile/style.css", "style.css",
        "/mobile/manifest.webmanifest", "manifest.webmanifest", "/mobile/icon.svg", "icon.svg");

    @Override public void handle(HttpExchange exchange) throws IOException {
        try {
            var h=exchange.getResponseHeaders();
            h.set("Cache-Control","no-store");h.set("X-Content-Type-Options","nosniff");
            h.set("Referrer-Policy","no-referrer");
            h.set("Content-Security-Policy","default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self'; connect-src 'self'; manifest-src 'self'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'");
            h.set("Permissions-Policy","camera=(), microphone=(), geolocation=()");
            if(!(exchange instanceof HttpsExchange)){exchange.sendResponseHeaders(426,-1);return;}
            if(!"GET".equals(exchange.getRequestMethod())){h.set("Allow","GET");exchange.sendResponseHeaders(405,-1);return;}
            String fichier=FICHIERS.get(exchange.getRequestURI().getPath());
            if(fichier==null){exchange.sendResponseHeaders(404,-1);return;}
            try(var source=PortailMobileHttps.class.getResourceAsStream("/fr/ihm2026/mobile/"+fichier)){
                if(source==null){exchange.sendResponseHeaders(404,-1);return;}
                String type=fichier.endsWith(".js")?"text/javascript":fichier.endsWith(".css")?"text/css":
                    fichier.endsWith(".svg")?"image/svg+xml":fichier.endsWith(".webmanifest")?"application/manifest+json":"text/html";
                h.set("Content-Type",type+"; charset=utf-8");byte[] corps=source.readAllBytes();
                exchange.sendResponseHeaders(200,corps.length);exchange.getResponseBody().write(corps);
            }
        } finally { exchange.close(); }
    }
}
