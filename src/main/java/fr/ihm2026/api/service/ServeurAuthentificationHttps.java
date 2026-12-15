package fr.ihm2026.api.service;

import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import fr.ihm2026.api.persistence.PostgresAuthentificationService;
import fr.ihm2026.api.persistence.PostgresCompteRepository;
import fr.ihm2026.api.persistence.PostgresConfiguration;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.util.Set;

/** Point d'entrée explicite du service d'authentification TLS ; aucun repli vers HTTP. */
public final class ServeurAuthentificationHttps implements AutoCloseable {

    private final HttpsServer serveur;
    private final ExecutorService executants;
    private IdentiteTlsReseau identiteReseau;

    private ServeurAuthentificationHttps(int port, SSLContext tls,
            PostgresAuthentificationService authentification,
            PostgresCompteRepository comptes) throws IOException {
        AideIaApi.utiliserModele(new fr.ihm2026.api.ia.ModeleNvidia());
        String cleNvidia = System.getenv("NVIDIA_API_KEY");
        System.out.println("[ia-nvidia] Configuration : cle "
                + (cleNvidia == null || cleNvidia.isBlank() ? "ABSENTE" : "PRESENTE (validite non verifiee)"));
        serveur = ouvrirPort(port);
        serveur.setHttpsConfigurator(new HttpsConfigurator(tls));
        serveur.createContext("/api/", new AuthentificationApiHttps(authentification, comptes));
        serveur.createContext("/mobile/", new PortailMobileHttps());
        executants = Executors.newFixedThreadPool(8);
        serveur.setExecutor(executants);
        serveur.start();
        prechaufferMoteur(tls);
    }

    /**
     * Force l'initialisation de JSSE et le semis de l'aléa cryptographique au démarrage,
     * pas au premier handshake d'un poste : sans cela, la toute première connexion paie
     * seule ce coût et dépasse souvent le délai du client.
     */
    private static void prechaufferMoteur(SSLContext tls) {
        long debut = System.nanoTime();
        try {
            SSLEngine moteur = tls.createSSLEngine();
            moteur.setUseClientMode(false);
            moteur.beginHandshake();
            System.out.println("[auth-https] moteur TLS initialise en "
                    + java.time.Duration.ofNanos(System.nanoTime() - debut).toMillis() + " ms.");
        } catch (Exception ex) {
            System.out.println("[auth-https] moteur TLS : initialisation au premier handshake ("
                    + ex.getClass().getSimpleName() + ").");
        }
    }

    /**
     * Établit une première connexion TLS complète vers soi-même, sur les adresses du
     * certificat. Le serveur négocie donc son premier handshake au démarrage : quand un
     * poste se connecte, la pile est déjà chaude et la demande aboutit du premier coup.
     * Aucun repli : l'échec du préchauffage est seulement journalisé.
     */
    public void prechauffer(java.util.Set<String> adresses) {
        if (adresses == null || adresses.isEmpty()) {
            return;
        }
        int port = port();
        Thread.ofVirtual().name("prechauffage-tls").start(() -> {
            for (String adresse : adresses) {
                long debut = System.nanoTime();
                try {
                    HttpsURLConnection connexion = (HttpsURLConnection)
                            new URL("https://" + adresse + ":" + port + "/api/auth/ping").openConnection();
                    var confiance = ConfiancePlateforme.depuisJdk();
                    if (confiance.isPresent()) {
                        connexion.setSSLSocketFactory(confiance.get().getSocketFactory());
                    }
                    connexion.setConnectTimeout(10000);
                    connexion.setReadTimeout(30000);
                    int statut = connexion.getResponseCode();
                    System.out.println("[auth-https] prechauffage TLS vers " + adresse + ":" + port
                            + " -> HTTP " + statut + " en "
                            + java.time.Duration.ofNanos(System.nanoTime() - debut).toMillis() + " ms.");
                    return;
                } catch (Exception ex) {
                    System.out.println("[auth-https] prechauffage TLS impossible vers " + adresse
                            + " : " + ex.getClass().getSimpleName());
                }
            }
        });
    }

    static HttpsServer ouvrirPort(int prefere) throws IOException {
        try { return HttpsServer.create(new InetSocketAddress(prefere),0); }
        catch(java.net.BindException ex) {
            if(prefere==0)throw ex;
            System.out.println("[INFO] Port HTTPS prefere indisponible : selection automatique d'un port libre.");
            return HttpsServer.create(new InetSocketAddress(0),0);
        }
    }

    public static ServeurAuthentificationHttps demarrerDepuisEnvironnement() throws Exception {
        if("1".equals(System.getenv("IHM_TLS_RESEAU_AUTO"))) {
            var configuration=PostgresConfiguration.depuisEnvironnement();
            var service=new PostgresAuthentificationService(configuration);
            var comptes=new PostgresCompteRepository(configuration);comptes.assurerAdministrateurInitialDepuisEnvironnement();
            int prefere;
            try {prefere=Integer.parseInt(System.getenv().getOrDefault("IHM_AUTH_PORT","0").strip());}
            catch(NumberFormatException ex){throw new IllegalStateException("IHM_AUTH_PORT invalide");}
            if(prefere<0 || prefere>65535)throw new IllegalStateException("IHM_AUTH_PORT doit être entre 0 et 65535.");
            var identite=new IdentiteTlsReseau();
            try {
                var resultat=new ServeurAuthentificationHttps(prefere,identite.contexte(),service,comptes);
                resultat.identiteReseau=identite;
                resultat.prechauffer(identite.adressesCertifiees());
                return resultat;
            } catch(Exception ex){identite.close();throw ex;}
        }
        String fichierMagasin = variableObligatoire("IHM_TLS_KEYSTORE");
        String secretMagasin = variableObligatoire("IHM_TLS_PASSWORD");
        String typeMagasin = System.getenv().getOrDefault("IHM_TLS_KEYSTORE_TYPE", "PKCS12");
        int port;
        try {
            port = Integer.parseInt(System.getenv().getOrDefault("IHM_AUTH_PORT", "0").strip());
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("IHM_AUTH_PORT doit être un nombre entre 0 et 65535.");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalStateException("IHM_AUTH_PORT doit être entre 0 et 65535.");
        }

        char[] motDePasseMagasin = secretMagasin.toCharArray();
        try {
            KeyStore magasin = KeyStore.getInstance(typeMagasin);
            try (var entree = java.nio.file.Files.newInputStream(Path.of(fichierMagasin))) {
                magasin.load(entree, motDePasseMagasin);
            }
            boolean cleServeur = false;
            var alias = magasin.aliases();
            while (alias.hasMoreElements()) {
                String nom = alias.nextElement();
                if (magasin.isKeyEntry(nom)) {
                    var certificat = magasin.getCertificate(nom);
                    if (certificat instanceof java.security.cert.X509Certificate x509) {
                        x509.checkValidity();
                        cleServeur = true;
                    }
                }
            }
            if (!cleServeur) {
                throw new IllegalStateException("IHM_TLS_KEYSTORE doit contenir une clé privée "
                        + "et son certificat serveur, pas seulement un certificat de confiance.");
            }
            KeyManagerFactory gestionnaireCles = KeyManagerFactory.getInstance(
                    KeyManagerFactory.getDefaultAlgorithm());
            gestionnaireCles.init(magasin, motDePasseMagasin);
            SSLContext tls = SSLContext.getInstance("TLS");
            tls.init(gestionnaireCles.getKeyManagers(), null, null);
            PostgresConfiguration configuration = PostgresConfiguration.depuisEnvironnement();
            PostgresAuthentificationService service =
                    new PostgresAuthentificationService(configuration);
            PostgresCompteRepository comptes = new PostgresCompteRepository(configuration);
            comptes.assurerAdministrateurInitialDepuisEnvironnement();
            return new ServeurAuthentificationHttps(port, tls, service, comptes);
        } finally {
            Arrays.fill(motDePasseMagasin, '\0');
        }
    }

    public int port() {
        return serveur.getAddress().getPort();
    }

    public static void main(String[] args) {
        // Types explicites et fermeture manuelle : un try-with-resources sur « var » produit des
        // classes synthetiques que certains compilateurs (dont ECJ, utilisé par les IDE) laissent
        // derriere eux en cas d'echec. La console affichait alors « Unresolved compilation
        // problems » au demarrage, avec une classe compilee par l'IDE au lieu de Maven.
        fr.ihm2026.reseau.InstanceHttpsLocale instance = null;
        ServeurAuthentificationHttps serveur = null;
        try {
            instance = new fr.ihm2026.reseau.InstanceHttpsLocale();
            if (!instance.acquise()) {
                System.out.println("[INFO] Le serveur HTTPS de ce projet est deja lance ou en cours de demarrage. Conservez sa fenetre ouverte ; aucun doublon cree.");
                return;
            }
            serveur = demarrerDepuisEnvironnement();
            instance.publier(serveur.port());
            System.out.println("API d'authentification HTTPS prête sur le port " + serveur.port() + ".");
            Thread.currentThread().join();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            // Ne pas afficher les paramètres JDBC, secrets ou détails internes dans la console.
            System.err.println("[ERREUR] " + diagnosticDemarrage(ex));
            System.exit(1);
        } finally {
            fermer(serveur);
            fermer(instance);
        }
    }

    /** Ferme une ressource sans masquer l'erreur de demarrage deja affichee. */
    private static void fermer(AutoCloseable ressource) {
        if (ressource == null) {
            return;
        }
        try {
            ressource.close();
        } catch (Exception ignore) {
            // Un echec de fermeture ne doit pas remplacer le diagnostic de demarrage.
        }
    }

    static String diagnosticDemarrage(Exception erreur) {
        for (Throwable cause = erreur; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.net.BindException) {
                return "Le port HTTPS est déjà utilisé ou interdit. Arrêter l'autre service "
                        + "ou modifier IHM_AUTH_PORT (et ihm.auth.port sur les clients).";
            }
            if (cause instanceof java.security.cert.CertificateExpiredException
                    || cause instanceof java.security.cert.CertificateNotYetValidException) {
                return "Le certificat serveur est expiré ou pas encore valide. Vérifier l'horloge "
                        + "et renouveler le certificat dans IHM_TLS_KEYSTORE.";
            }
            if (cause instanceof java.nio.file.NoSuchFileException) {
                return "Magasin TLS introuvable. Vérifier le chemin IHM_TLS_KEYSTORE (ou IHM_TLS_CA_KEYSTORE en mode réseau) "
                        + "depuis le dossier racine du projet, ou utiliser un chemin absolu.";
            }
            if (cause instanceof java.nio.file.AccessDeniedException) {
                return "Le compte serveur ne peut pas lire le magasin TLS/CA. Vérifier IHM_TLS_KEYSTORE ou IHM_TLS_CA_KEYSTORE et ses permissions.";
            }
            if (cause instanceof java.security.UnrecoverableKeyException) {
                return "Mot de passe du magasin ou de la clé privée incorrect. Vérifier IHM_TLS_PASSWORD.";
            }
            if (cause instanceof java.sql.SQLException sql) {
                String etat = sql.getSQLState();
                if ("28P01".equals(etat) || "28000".equals(etat)) {
                    return "Connexion PostgreSQL refusée. Vérifier IHM_DB_USER et IHM_DB_PASSWORD.";
                }
                if ("3D000".equals(etat)) {
                    return "Base PostgreSQL inexistante. Créer la base indiquée par IHM_DB_URL.";
                }
                if ("42P01".equals(etat) || "42703".equals(etat) || "42883".equals(etat)) {
                    return "Schéma d'authentification incomplet. Appliquer dans l'ordre les scripts "
                            + "db/01-schema.sql, 02-seed.sql (démo seulement), 07-auth.sql, "
                            + "08-auth-sessions.sql et 09-inscriptions-et-codes.sql. "
                            + "Un volume Docker existant n'applique pas les nouveaux scripts automatiquement.";
                }
                return "PostgreSQL indisponible ou mal configuré. Vérifier le service, IHM_DB_URL "
                        + "et les migrations (voir db/README-db.md).";
            }
        }
        if (erreur instanceof IllegalStateException || erreur instanceof IllegalArgumentException) {
            return erreur.getMessage() == null ? "Configuration serveur invalide." : erreur.getMessage();
        }
        return "Impossible de démarrer le service HTTPS. Vérifier le format du magasin "
                + "IHM_TLS_KEYSTORE, son type IHM_TLS_KEYSTORE_TYPE et IHM_TLS_PASSWORD.";
    }

    @Override
    public void close() {
        serveur.stop(0);
        executants.shutdownNow();
        if(identiteReseau!=null)identiteReseau.close();
    }

    private static String variableObligatoire(String nom) {
        String valeur = System.getenv(nom);
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalStateException("La variable d'environnement " + nom + " est obligatoire.");
        }
        return valeur;
    }
}
