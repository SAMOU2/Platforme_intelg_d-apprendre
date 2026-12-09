package fr.ihm2026.api.persistence;

import fr.ihm2026.core.Session;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.security.SecureRandom;

/**
 * Stockage des comptes dans PostgreSQL. Les mots de passe sont hachés dans PostgreSQL par
 * pgcrypto ; aucun secret en clair n'est écrit dans la table utilisateurs.
 */
public final class PostgresCompteRepository {

    private static final SecureRandom ALEA = new SecureRandom();
    private final PostgresConfiguration configuration;

    public PostgresCompteRepository(PostgresConfiguration configuration) {
        this.configuration = Objects.requireNonNull(configuration, "configuration");
    }

    public static PostgresCompteRepository depuisEnvironnement() {
        return new PostgresCompteRepository(PostgresConfiguration.depuisEnvironnement());
    }

    public List<Compte> lister() throws SQLException {
        String sql = """
                SELECT id, nom, email, role::text AS role, actif, statut_inscription, cree_le
                FROM utilisateurs
                ORDER BY CASE statut_inscription WHEN 'EN_ATTENTE' THEN 0 ELSE 1 END, nom, email
                """;
        try (Connection connexion = ouvrir();
             PreparedStatement requete = connexion.prepareStatement(sql);
             ResultSet resultat = requete.executeQuery()) {
            List<Compte> comptes = new ArrayList<>();
            while (resultat.next()) {
                comptes.add(lireCompte(resultat));
            }
            return List.copyOf(comptes);
        }
    }

    /**
     * Liste d'administration scalable : filtrage et pagination sont exécutés dans PostgreSQL.
     * L'interface ne reçoit donc jamais les 100 000 comptes d'un seul coup.
     */
    public PageComptes lister(FiltreComptes filtre) throws SQLException {
        Objects.requireNonNull(filtre, "filtre");
        ClauseFiltre clauseBase = construireClause(filtre, false);
        ClauseFiltre clausePage = construireClause(filtre, true);
        try (Connection connexion = ouvrir()) {
            long total = compter(connexion, clausePage);
            Compteurs compteurs = compterParStatut(connexion, clauseBase);
            String sql = """
                    SELECT id, nom, email, role::text AS role, actif, statut_inscription, cree_le
                    FROM utilisateurs
                    """ + clausePage.sql() + "\n" + """
                    ORDER BY CASE statut_inscription WHEN 'EN_ATTENTE' THEN 0 ELSE 1 END,
                             cree_le ASC, id ASC
                    LIMIT ? OFFSET ?
                    """;
            try (PreparedStatement requete = connexion.prepareStatement(sql)) {
                int index = remplir(requete, clausePage.parametres(), 1);
                requete.setInt(index++, filtre.taille());
                requete.setLong(index, filtre.decalage());
                try (ResultSet resultat = requete.executeQuery()) {
                    List<Compte> comptes = new ArrayList<>();
                    while (resultat.next()) {
                        comptes.add(lireCompte(resultat));
                    }
                    return new PageComptes(List.copyOf(comptes), total, filtre.page(), filtre.taille(),
                            compteurs.enAttente(), compteurs.acceptes(), compteurs.refuses());
                }
            }
        }
    }

    private static ClauseFiltre construireClause(FiltreComptes filtre, boolean inclureStatut) {
        List<String> conditions = new ArrayList<>();
        List<Object> parametres = new ArrayList<>();
        if (filtre.recherche() != null) {
            String motif = "%" + echapperLike(filtre.recherche().toLowerCase(Locale.ROOT)) + "%";
            conditions.add("(lower(nom) LIKE ? ESCAPE '\\' OR lower(email) LIKE ? ESCAPE '\\')");
            parametres.add(motif);
            parametres.add(motif);
        }
        if (filtre.role() != null) {
            conditions.add("role = ?::role_utilisateur");
            parametres.add(filtre.role().name());
        }
        if (inclureStatut && filtre.statut() != null) {
            conditions.add("statut_inscription = ?");
            parametres.add(filtre.statut());
        }
        if (filtre.actif() != null) {
            conditions.add("actif = ?");
            parametres.add(filtre.actif());
        }
        if (filtre.domaine() != null) {
            conditions.add("lower(split_part(email, '@', 2)) = ?");
            parametres.add(filtre.domaine());
        }
        String sql = conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
        return new ClauseFiltre(sql, List.copyOf(parametres));
    }

    private static int remplir(PreparedStatement requete, List<Object> parametres, int debut)
            throws SQLException {
        int index = debut;
        for (Object parametre : parametres) {
            if (parametre instanceof Boolean booleen) {
                requete.setBoolean(index++, booleen);
            } else {
                requete.setString(index++, String.valueOf(parametre));
            }
        }
        return index;
    }

    private static long compter(Connection connexion, ClauseFiltre clause) throws SQLException {
        try (PreparedStatement requete = connexion.prepareStatement(
                "SELECT count(*) FROM utilisateurs" + clause.sql())) {
            remplir(requete, clause.parametres(), 1);
            try (ResultSet resultat = requete.executeQuery()) {
                if (!resultat.next()) {
                    throw new SQLException("Impossible de compter les comptes.");
                }
                return resultat.getLong(1);
            }
        }
    }

    private static Compteurs compterParStatut(Connection connexion, ClauseFiltre clause)
            throws SQLException {
        long enAttente = 0;
        long acceptes = 0;
        long refuses = 0;
        try (PreparedStatement requete = connexion.prepareStatement("""
                SELECT statut_inscription, count(*)
                FROM utilisateurs
                """ + clause.sql() + "\n" + """
                GROUP BY statut_inscription
                """)) {
            remplir(requete, clause.parametres(), 1);
            try (ResultSet resultat = requete.executeQuery()) {
                while (resultat.next()) {
                    switch (resultat.getString(1)) {
                        case "EN_ATTENTE" -> enAttente = resultat.getLong(2);
                        case "ACCEPTE" -> acceptes = resultat.getLong(2);
                        case "REFUSE" -> refuses = resultat.getLong(2);
                        default -> {
                        }
                    }
                }
            }
        }
        return new Compteurs(enAttente, acceptes, refuses);
    }

    private static String echapperLike(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private record ClauseFiltre(String sql, List<Object> parametres) {
    }

    private record Compteurs(long enAttente, long acceptes, long refuses) {
    }

    public Compte creer(String nom, String email, char[] motDePasse, Session.Role role, boolean actif)
            throws SQLException {
        return creer(nom, email, motDePasse, role, actif, null, null);
    }

    public Compte creer(String nom, String email, char[] motDePasse, Session.Role role, boolean actif,
            long acteurId) throws SQLException {
        return creer(nom, email, motDePasse, role, actif, Long.valueOf(acteurId), "CREATION_COMPTE");
    }

    /** Demande publique : aucun PIN avant la décision, jamais de rôle administrateur. */
    public Compte inscrireCompte(String nom, String email, char[] motDePasse, Session.Role role)
            throws SQLException {
        Objects.requireNonNull(motDePasse, "motDePasse");
        try {
            validerCompte(nom, email, motDePasse, role);
            if (role != Session.Role.APPRENANT && role != Session.Role.ENSEIGNANT) {
                throw new IllegalArgumentException("L'inscription publique est réservée aux apprenants et enseignants.");
            }
            return creer(nom, email, motDePasse, role, false, null, "INSCRIPTION_COMPTE", "EN_ATTENTE");
        } finally {
            Arrays.fill(motDePasse, '\0');
        }
    }

    /** Renvoi réservé à un compte accepté qui attend encore son activation. */
    public Invitation creerInvitation(String email, Session.Role role, long acteurId) throws SQLException {
        try (Connection connexion = ouvrir()) {
            connexion.setAutoCommit(false);
            try (PreparedStatement q = connexion.prepareStatement("""
                    SELECT id, nom, email, role::text AS role, actif, statut_inscription, cree_le
                    FROM utilisateurs WHERE lower(email) = ? FOR UPDATE
                    """)) {
                q.setString(1, normaliserEmail(email));
                try (ResultSet r = q.executeQuery()) {
                    if (!r.next()) throw new IllegalArgumentException("Compte introuvable.");
                    Compte compte = lireCompte(r);
                    if (compte.role() != role || compte.actif() || !"ACCEPTE".equals(compte.statutInscription())) {
                        throw new IllegalArgumentException("Le renvoi exige un compte accepté en attente d'activation.");
                    }
                    try(var archive=connexion.prepareStatement("SELECT archive_le FROM utilisateurs WHERE id=?")) {
                        archive.setLong(1,compte.id());try(var a=archive.executeQuery()){a.next();if(a.getObject(1)!=null)throw new IllegalStateException("Restaurez l’archive avant de renvoyer un PIN.");}
                    }
                    Invitation invitation = creerPinActivation(connexion, compte, acteurId);
                    connexion.commit();
                    return invitation;
                }
            } catch (SQLException | RuntimeException ex) {
                connexion.rollback();
                throw ex;
            }
        }
    }

    private Invitation creerPinActivation(Connection connexion, Compte compte, Long acteurId) throws SQLException {
        String pin = String.format(Locale.ROOT, "%08d", ALEA.nextInt(100_000_000));
        try (PreparedStatement q = connexion.prepareStatement("""
                UPDATE invitations_inscription SET utilise_le = now()
                WHERE lower(email_cible) = ? AND role_cible = ? AND utilise_le IS NULL
                """)) {
            q.setString(1, compte.email());
            q.setString(2, compte.role().name());
            q.executeUpdate();
        }
        try (PreparedStatement q = connexion.prepareStatement("""
                INSERT INTO invitations_inscription
                    (id, email_cible, role_cible, empreinte_pin, expire_le, cree_par)
                VALUES (?, ?, ?, crypt(?, gen_salt('bf', 12)), now() + interval '48 hours', ?)
                RETURNING expire_le
                """)) {
            q.setObject(1, UUID.randomUUID());
            q.setString(2, compte.email());
            q.setString(3, compte.role().name());
            q.setString(4, pin);
            if (acteurId == null) {
                q.setNull(5, java.sql.Types.BIGINT);
            } else {
                q.setLong(5, acteurId);
            }
            try (ResultSet r = q.executeQuery()) {
                if (!r.next()) throw new SQLException("Création du PIN impossible.");
                journaliser(connexion, acteurId, "CREATION_PIN_ACTIVATION", compte.email(), compte.role().name(), false);
                return new Invitation(compte.email(), compte.role(), pin, r.getTimestamp(1).toInstant());
            }
        }
    }

    public void activerCompte(String email, String pin, Session.Role role) throws SQLException {
        if (pin == null || !pin.matches("[0-9]{8}") || role == null) {
            throw new IllegalArgumentException("PIN d'activation invalide, expiré ou déjà utilisé.");
        }
        try (Connection c = ouvrir()) {
            c.setAutoCommit(false);
            try (PreparedStatement q = c.prepareStatement("""
                    SELECT u.id AS utilisateur_id, i.id, crypt(?, i.empreinte_pin) = i.empreinte_pin AS valide
                    FROM utilisateurs u JOIN invitations_inscription i
                      ON lower(i.email_cible) = lower(u.email) AND i.role_cible = u.role::text
                    WHERE lower(u.email) = ? AND u.role::text = ?
                      AND u.statut_inscription = 'ACCEPTE' AND NOT u.actif AND u.archive_le IS NULL
                      AND i.utilise_le IS NULL AND i.expire_le > now() AND i.echecs < 5
                    FOR UPDATE OF u, i
                    """)) {
                q.setString(1, pin);
                q.setString(2, normaliserEmail(email));
                q.setString(3, role.name());
                try (ResultSet r = q.executeQuery()) {
                    if (!r.next()) throw new IllegalArgumentException("PIN d'activation invalide, expiré ou déjà utilisé.");
                    UUID id = r.getObject("id", UUID.class);
                    if (!r.getBoolean("valide")) {
                        try (PreparedStatement e = c.prepareStatement("UPDATE invitations_inscription SET echecs = echecs + 1 WHERE id = ?")) {
                            e.setObject(1, id);
                            e.executeUpdate();
                        }
                        c.commit();
                        throw new IllegalArgumentException("PIN d'activation invalide, expiré ou déjà utilisé.");
                    }
                    try (PreparedStatement e = c.prepareStatement("UPDATE invitations_inscription SET utilise_le = now() WHERE id = ?")) {
                        e.setObject(1, id);
                        e.executeUpdate();
                    }
                    try (PreparedStatement e = c.prepareStatement("UPDATE utilisateurs SET actif = true WHERE id = ?")) {
                        e.setLong(1, r.getLong("utilisateur_id"));
                        e.executeUpdate();
                    }
                    journaliser(c, null, "ACTIVATION_PAR_PIN", normaliserEmail(email), role.name(), true);
                    c.commit();
                }
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    /** Crée le premier administrateur uniquement si aucun compte administrateur n'existe. */
    public void assurerAdministrateurInitialDepuisEnvironnement() throws SQLException {
            String nom = System.getenv("IHM_BOOTSTRAP_ADMIN_NAME");
            String email = System.getenv("IHM_BOOTSTRAP_ADMIN_EMAIL");
            String motDePasse = System.getenv("IHM_BOOTSTRAP_ADMIN_PASSWORD");
            boolean aucun = (nom == null || nom.isBlank())
                    && (email == null || email.isBlank())
                    && (motDePasse == null || motDePasse.isBlank());
            boolean complet = nom != null && !nom.isBlank()
                    && email != null && !email.isBlank()
                    && motDePasse != null && !motDePasse.isBlank();

            try (Connection connexion = ouvrir()) {
                connexion.setAutoCommit(false);
                try {
                    try (PreparedStatement verrou = connexion.prepareStatement(
                            "SELECT pg_advisory_xact_lock(20261031, 1)")) {
                        verrou.execute();
                    }
                    long admins;
                    try (PreparedStatement requete = connexion.prepareStatement("""
                            SELECT count(*) FROM utilisateurs
                            WHERE role = 'ADMINISTRATEUR'
                            """);
                         ResultSet resultat = requete.executeQuery()) {
                        resultat.next();
                        admins = resultat.getLong(1);
                    }
                    if (admins > 0) {
                        connexion.commit();
                        return;
                    }
                    // Les variables d'amorçage ne servent plus une fois l'admin créé.
                    if (!aucun && !complet) {
                        throw new IllegalStateException(
                                "Pour l'amorçage admin, définir ensemble IHM_BOOTSTRAP_ADMIN_NAME, "
                                        + "IHM_BOOTSTRAP_ADMIN_EMAIL et IHM_BOOTSTRAP_ADMIN_PASSWORD.");
                    }
                    if (aucun) {
                        throw new IllegalStateException(
                                "Aucun administrateur n'existe. Configurer les variables "
                                        + "IHM_BOOTSTRAP_ADMIN_* pour créer le premier compte.");
                    }
                    char[] secret = motDePasse.toCharArray();
                    try {
                        validerCompte(nom, email, secret, Session.Role.ADMINISTRATEUR);
                        try (PreparedStatement inserer = connexion.prepareStatement("""
                                INSERT INTO utilisateurs
                                    (nom, email, mot_de_passe, role, actif, statut_inscription)
                                VALUES (?, ?, crypt(?, gen_salt('bf', 12)),
                                        'ADMINISTRATEUR'::role_utilisateur, true, 'ACCEPTE')
                                RETURNING email
                                """)) {
                            inserer.setString(1, nom.strip());
                            inserer.setString(2, normaliserEmail(email));
                            inserer.setString(3, new String(secret));
                            try (ResultSet resultat = inserer.executeQuery()) {
                                resultat.next();
                                journaliser(connexion, null, "AMORCAGE_ADMINISTRATEUR",
                                        resultat.getString(1), "ADMINISTRATEUR", true);
                            }
                        }
                    } finally {
                        Arrays.fill(secret, '\0');
                    }
                    connexion.commit();
                } catch (SQLException | RuntimeException ex) {
                    connexion.rollback();
                    throw ex;
                }
            }
        }

    private Compte creer(String nom, String email, char[] motDePasse, Session.Role role, boolean actif,
            Long acteurId, String actionAudit) throws SQLException {
        return creer(nom, email, motDePasse, role, actif, acteurId, actionAudit, "ACCEPTE");
    }

    private Compte creer(String nom, String email, char[] motDePasse, Session.Role role, boolean actif,
            Long acteurId, String actionAudit, String statut) throws SQLException {
        Objects.requireNonNull(motDePasse, "motDePasse");
        try {
            validerCompte(nom, email, motDePasse, role);
            String sql = """
                    INSERT INTO utilisateurs
                        (nom, email, mot_de_passe, role, actif, statut_inscription)
                    VALUES (?, ?, crypt(?, gen_salt('bf', 12)), ?::role_utilisateur, ?, ?)
                    RETURNING id, nom, email, role::text AS role, actif, statut_inscription, cree_le
                    """;
            try (Connection connexion = ouvrir();
                 PreparedStatement requete = connexion.prepareStatement(sql)) {
                connexion.setAutoCommit(false);
                requete.setString(1, nom.strip());
                requete.setString(2, normaliserEmail(email));
                requete.setString(3, new String(motDePasse));
                requete.setString(4, role.name());
                requete.setBoolean(5, actif);
                requete.setString(6, statut);
                try (ResultSet resultat = requete.executeQuery()) {
                    if (!resultat.next()) {
                        throw new SQLException("PostgreSQL n'a retourné aucun compte après création.");
                    }
                    Compte compte = lireCompte(resultat);
                    if (actionAudit != null) {
                        journaliser(connexion, acteurId, actionAudit, compte.email(),
                                compte.role().name(), compte.actif());
                    }
                    connexion.commit();
                    return compte;
                } catch (SQLException | RuntimeException ex) {
                    connexion.rollback();
                    throw ex;
                }
            }
        } finally {
            java.util.Arrays.fill(motDePasse, '\0');
        }
    }

    /** Suppression atomique et irréversible ; les dépendances pédagogiques sont supprimées aussi. */
    /** Aperçu en lecture seule, réservé par l'API à l'administrateur authentifié. */
    public List<java.util.Map<String,Object>> apercuSuppression(List<String> emails) throws SQLException {
        if (emails == null || emails.isEmpty() || emails.size()>50) throw new IllegalArgumentException("Sélection invalide.");
        List<java.util.Map<String,Object>> resultat = new ArrayList<>();
        try (Connection c=ouvrir()) {
            for (String email:emails) try (PreparedStatement q=c.prepareStatement("""
                    SELECT u.id,u.nom,u.email,u.role::text,u.archive_le,u.motif_archive,
                     (SELECT count(*) FROM tentatives t WHERE t.apprenant_id=u.id OR t.enseignant_id=u.id) AS copies,
                     (SELECT count(*) FROM niveaux n WHERE n.cree_par=u.id) AS niveaux,
                     (SELECT count(*) FROM progressions p WHERE p.apprenant_id=u.id) AS progressions,
                     (SELECT count(*) FROM affectations_pedagogiques a WHERE a.apprenant_id=u.id OR a.enseignant_id=u.id) AS affectations,
                     (SELECT count(*) FROM parcours_enseignants pe WHERE pe.enseignant_id=u.id) AS parcours,
                     ((SELECT count(*) FROM reponses_entrainement r JOIN entrainements_niveaux e ON e.id=r.exercice_id WHERE r.apprenant_id=u.id OR e.cree_par=u.id)
                     +(SELECT count(*) FROM lectures_niveaux r JOIN niveaux n ON n.id=r.niveau_id WHERE r.apprenant_id=u.id OR n.cree_par=u.id)) AS reponses_exercices
                    FROM utilisateurs u WHERE lower(u.email)=?
                    """)) {
                q.setString(1,normaliserEmail(email));
                try(ResultSet r=q.executeQuery()) {
                    if(!r.next()) throw new IllegalStateException("Compte introuvable : "+email);
                    java.util.Map<String,Object> ligne=new java.util.LinkedHashMap<>();
                    for(String champ:List.of("nom","email","role")) ligne.put(champ,r.getString(champ));
                    long liens=0;
                    for(String champ:List.of("copies","niveaux","progressions","affectations","parcours","reponses_exercices")) {long valeur=r.getLong(champ);ligne.put(champ,valeur);liens+=valeur;}
                    ligne.put("archiveLe",r.getString("archive_le"));ligne.put("motifArchive",r.getString("motif_archive"));
                    ligne.put("suppressionPossible",liens==0 && r.getString("archive_le")==null);
                    List<String> personnes=new ArrayList<>();
                    try(var p=c.prepareStatement("""
                            SELECT DISTINCT u.nom,u.email FROM utilisateurs u WHERE u.id IN (
                              SELECT apprenant_id FROM affectations_pedagogiques WHERE enseignant_id=?
                              UNION SELECT apprenant_id FROM tentatives WHERE enseignant_id=?) ORDER BY u.email LIMIT 50
                            """)) {
                        p.setLong(1,r.getLong("id"));p.setLong(2,r.getLong("id"));
                        try(var apprenants=p.executeQuery()){while(apprenants.next())personnes.add(apprenants.getString(1)+" <"+apprenants.getString(2)+">");}
                    }
                    ligne.put("apprenantsAffectes",personnes);resultat.add(ligne);
                }
            }
        }
        return resultat;
    }

    public int supprimerComptes(List<String> emails, long acteurId) throws SQLException {
        if (emails == null || emails.isEmpty() || emails.size() > 50) {
            throw new IllegalArgumentException("Sélectionner entre 1 et 50 comptes.");
        }
        List<String> normalises = emails.stream().map(PostgresCompteRepository::normaliserEmail)
                .distinct().sorted().toList();
        if (normalises.size() != emails.size()) throw new IllegalArgumentException("Comptes en double.");
        try (Connection c = ouvrir()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement q = c.prepareStatement("SELECT pg_advisory_xact_lock(20261029, 1)")) { q.execute(); }
                try (PreparedStatement q = c.prepareStatement("""
                        SELECT 1 FROM utilisateurs WHERE id = ? AND role = 'ADMINISTRATEUR'
                        AND actif AND statut_inscription = 'ACCEPTE' FOR UPDATE
                        """)) {
                    q.setLong(1, acteurId);
                    try (ResultSet r = q.executeQuery()) {
                        if (!r.next()) throw new IllegalStateException("Session administrateur indisponible.");
                    }
                }
                java.sql.Array adresses = c.createArrayOf("text", normalises.toArray());
                List<Compte> selection = new ArrayList<>();
                try (PreparedStatement q = c.prepareStatement("""
                        SELECT id, nom, email, role::text AS role, actif, statut_inscription, cree_le, archive_le
                        FROM utilisateurs WHERE lower(email) = ANY (?) ORDER BY id FOR UPDATE
                        """)) {
                    q.setArray(1, adresses);
                    try (ResultSet r = q.executeQuery()) { while (r.next()) {
                        if(r.getObject("archive_le")!=null)throw new IllegalStateException("Un compte archivé ne peut pas être supprimé. Aucune suppression effectuée.");
                        selection.add(lireCompte(r));
                    } }
                }
                if (selection.size() != normalises.size()) throw new IllegalStateException("Un compte sélectionné n'existe plus : aucune suppression effectuée.");
                if (selection.stream().anyMatch(compte -> compte.id() == acteurId)) {
                    throw new IllegalStateException("Vous ne pouvez pas supprimer votre propre compte.");
                }
                long adminsSupprimes = selection.stream().filter(compte -> compte.actif()
                        && compte.role() == Session.Role.ADMINISTRATEUR).count();
                if (nombreAdministrateursActifs(c) <= adminsSupprimes) {
                    throw new IllegalStateException("Le dernier administrateur actif ne peut pas être supprimé.");
                }
                java.sql.Array ids = c.createArrayOf("int8", selection.stream().map(Compte::id).toArray());
                // Refuser la destruction d'un historique pédagogique, même via un client ancien/modifié.
                for (Compte compte : selection) {
                    try (PreparedStatement q = c.prepareStatement("""
                            SELECT
                             (SELECT count(*) FROM tentatives WHERE apprenant_id=? OR enseignant_id=?) AS copies,
                             (SELECT count(*) FROM niveaux WHERE cree_par=?) AS niveaux,
                             (SELECT count(*) FROM progressions WHERE apprenant_id=?) AS progressions,
                             (SELECT count(*) FROM affectations_pedagogiques WHERE apprenant_id=? OR enseignant_id=?) AS affectations,
                             (SELECT count(*) FROM parcours_enseignants WHERE enseignant_id=?) AS parcours,
                             ((SELECT count(*) FROM reponses_entrainement r JOIN entrainements_niveaux e ON e.id=r.exercice_id WHERE r.apprenant_id=? OR e.cree_par=?)
                             +(SELECT count(*) FROM lectures_niveaux r JOIN niveaux n ON n.id=r.niveau_id WHERE r.apprenant_id=? OR n.cree_par=?)) AS reponses_exercices
                            """)) {
                        for (int i=1; i<=11; i++) q.setLong(i, compte.id());
                        try (ResultSet r = q.executeQuery()) {
                            r.next();
                            if (r.getLong("copies") + r.getLong("niveaux") + r.getLong("progressions")
                                    + r.getLong("affectations") + r.getLong("parcours") + r.getLong("reponses_exercices") > 0)
                                throw new IllegalStateException("Suppression refusée pour " + compte.email()
                                        + " : " + r.getLong("copies") + " copie(s), " + r.getLong("niveaux") + " niveau(x), "
                                        + r.getLong("progressions") + " progression(s), " + r.getLong("affectations")
                                        + " affectation(s), " + r.getLong("reponses_exercices") + " réponse(s) d’exercice, " + r.getLong("parcours") + " parcours. Aucun compte du lot n’a été supprimé. "
                                        + "Désactivez ce compte pour préserver les données ; un transfert/archivage doit être traité séparément.");
                        }
                    }
                }
                // Les parcours des enseignants et les copies liées peuvent concerner d'autres apprenants.
                String[] suppressions = {
                    "DELETE FROM affectations_pedagogiques WHERE apprenant_id = ANY (?) OR enseignant_id = ANY (?) OR affecte_par = ANY (?)",
                    "DELETE FROM tentatives WHERE enseignant_id = ANY (?)",
                    "DELETE FROM entrainements_niveaux WHERE cree_par = ANY (?)",
                    "DELETE FROM niveaux WHERE cree_par = ANY (?)",
                    "DELETE FROM parcours WHERE id IN (SELECT parcours_id FROM parcours_enseignants WHERE enseignant_id = ANY (?))"
                };
                for (String sql : suppressions) {
                    try (PreparedStatement q = c.prepareStatement(sql)) {
                        for (int i = 1; i <= (sql.startsWith("DELETE FROM affectations") ? 3 : 1); i++) q.setArray(i, ids);
                        q.executeUpdate();
                    }
                }
                try (PreparedStatement q = c.prepareStatement("DELETE FROM invitations_inscription WHERE lower(email_cible) = ANY (?) OR cree_par = ANY (?)")) {
                    q.setArray(1, adresses); q.setArray(2, ids); q.executeUpdate();
                }
                for (Compte compte : selection) {
                    journaliser(c, acteurId, "SUPPRESSION_COMPTE", compte.email(), compte.role().name(), compte.actif());
                }
                try (PreparedStatement q = c.prepareStatement("DELETE FROM utilisateurs WHERE id = ANY (?)")) {
                    q.setArray(1, ids);
                    if (q.executeUpdate() != selection.size()) throw new SQLException("Suppression incomplète.");
                }
                c.commit();
                return selection.size();
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }

    public void archiverCompte(String email, String motif, boolean restaurer, long acteurId) throws SQLException {
        if (motif == null || motif.strip().length()<5 || motif.length()>1000) throw new IllegalArgumentException("Un motif de 5 à 1000 caractères est requis.");
        try(Connection c=ouvrir()) {
            c.setAutoCommit(false);
            try {
                try(var q=c.prepareStatement("SELECT pg_advisory_xact_lock(20261029, 1)")){q.execute();}
                try(var q=c.prepareStatement("SELECT id,role::text,actif FROM utilisateurs WHERE lower(email)=? FOR UPDATE")) {
                    q.setString(1,normaliserEmail(email));
                    try(var r=q.executeQuery()) {
                        if(!r.next())throw new IllegalArgumentException("Compte introuvable.");
                        long id=r.getLong("id");
                        if(!restaurer && r.getBoolean("actif") && "ADMINISTRATEUR".equals(r.getString("role")) && nombreAdministrateursActifs(c)<=1)
                            throw new IllegalStateException("Le dernier administrateur actif ne peut pas être archivé.");
                        try(var m=c.prepareStatement(restaurer
                                ? "UPDATE utilisateurs SET archive_le=NULL,archive_par=NULL,motif_archive=NULL WHERE id=? AND archive_le IS NOT NULL"
                                : "UPDATE utilisateurs SET actif=false,archive_le=now(),archive_par=?,motif_archive=? WHERE id=? AND archive_le IS NULL")) {
                            if(restaurer)m.setLong(1,id);else {m.setLong(1,acteurId);m.setString(2,motif.strip());m.setLong(3,id);}
                            if(m.executeUpdate()!=1)throw new IllegalStateException("Compte déjà archivé ou introuvable.");
                        }
                        if(!restaurer) {
                            revoquerAppareilsConfiance(c,id);
                            for(String table:List.of("sessions","codes_connexion"))try(var suppression=c.prepareStatement("DELETE FROM "+table+" WHERE utilisateur_id=?")){suppression.setLong(1,id);suppression.executeUpdate();}
                        }
                        journaliser(c,acteurId,restaurer?"RESTAURATION_ARCHIVE":"ARCHIVAGE_COMPTE",normaliserEmail(email),r.getString("role"),false);
                        // Le motif reste également dans le journal, après une éventuelle restauration.
                        try(var j=c.prepareStatement("INSERT INTO journal_audit(acteur_id,action,cible,details) VALUES (?, ?, ?, jsonb_build_object('motif',?))")) {
                            j.setLong(1,acteurId);j.setString(2,restaurer?"MOTIF_RESTAURATION":"MOTIF_ARCHIVAGE");j.setString(3,normaliserEmail(email));j.setString(4,motif.strip());j.executeUpdate();
                        }
                    }
                }
                c.commit();
            }catch(SQLException|RuntimeException e){c.rollback();throw e;}
        }
    }

    /** Transfert intégral et atomique : aucun écrasement d'un parcours existant chez le destinataire. */
    public java.util.Map<String,Integer> transfererEnseignant(String source, String destination, long acteurId, boolean apercu) throws SQLException {
        String depart=normaliserEmail(source),arrivee=normaliserEmail(destination);
        if(depart.equals(arrivee))throw new IllegalArgumentException("Choisissez deux professeurs différents.");
        try(Connection c=ouvrir()) {
            c.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            c.setAutoCommit(false);
            try {
                long de=0,vers=0;
                try(var q=c.prepareStatement("SELECT id,email,actif,archive_le FROM utilisateurs WHERE lower(email) IN (?,?) AND role='ENSEIGNANT' ORDER BY id FOR UPDATE")) {
                    q.setString(1,depart);q.setString(2,arrivee);
                    try(var r=q.executeQuery()){while(r.next()){
                        if(arrivee.equals(r.getString("email").toLowerCase(Locale.ROOT))){
                            if(!r.getBoolean("actif") || r.getObject("archive_le")!=null)throw new IllegalStateException("Le professeur destinataire doit être actif et non archivé.");
                            vers=r.getLong("id");
                        }else de=r.getLong("id");
                    }}
                }
                if(de==0 || vers==0)throw new IllegalArgumentException("Deux comptes enseignants existants sont requis.");
                try(var q=c.prepareStatement("SELECT 1 FROM parcours_enseignants a JOIN parcours_enseignants b USING(langage_id) WHERE a.enseignant_id=? AND b.enseignant_id=? UNION ALL SELECT 1 FROM offres_enseignants a JOIN offres_enseignants b USING(langage_id) WHERE a.enseignant_id=? AND b.enseignant_id=? LIMIT 1")) {
                    q.setLong(1,de);q.setLong(2,vers);q.setLong(3,de);q.setLong(4,vers);
                    try(var r=q.executeQuery()){if(r.next())throw new IllegalStateException("Conflit : le destinataire possède déjà un parcours ou une offre du même langage. Aucun transfert effectué.");}
                }
                // Les demandes historiques sont préservées ; un doublon en attente doit être traité avant le transfert.
                try(var q=c.prepareStatement("SELECT 1 FROM demandes_inscription a JOIN demandes_inscription b USING(apprenant_id) WHERE a.enseignant_id=? AND b.enseignant_id=? AND a.statut='EN_ATTENTE' AND b.statut='EN_ATTENTE' LIMIT 1")) {
                    q.setLong(1,de);q.setLong(2,vers);try(var r=q.executeQuery()){if(r.next())throw new IllegalStateException("Demandes en attente concurrentes : traitez-les avant le transfert.");}
                }
                java.util.Map<String,Integer> bilan=new java.util.LinkedHashMap<>();
                for(String table:List.of("affectations_pedagogiques","parcours_enseignants","offres_enseignants","demandes_inscription","tentatives")) {
                    String condition=table.equals("tentatives")?" AND publie_le IS NULL":"";
                    try(var q=c.prepareStatement("SELECT count(*) FROM "+table+" WHERE enseignant_id=?"+condition)) {
                        q.setLong(1,de);try(var r=q.executeQuery()){r.next();bilan.put(table,r.getInt(1));}
                    }

                }
                try(var q=c.prepareStatement("SELECT count(*) FROM niveaux WHERE cree_par=?")) {
                    q.setLong(1,de);try(var r=q.executeQuery()){r.next();bilan.put("niveaux",r.getInt(1));}
                }
                if(!apercu){
                    try(var q=c.prepareStatement("UPDATE niveaux SET cree_par=?,revision_edition=revision_edition+1 WHERE cree_par=?")) {q.setLong(1,vers);q.setLong(2,de);q.executeUpdate();}
                    for(String table:bilan.keySet()) if(!table.equals("niveaux"))try(var q=c.prepareStatement("UPDATE "+table+" SET enseignant_id=? WHERE enseignant_id=?"+(table.equals("tentatives")?" AND publie_le IS NULL":""))) {
                        q.setLong(1,vers);q.setLong(2,de);q.executeUpdate();
                    }
                    // Les notes publiées restent attribuées au correcteur initial ; la reprise de propriété est journalisée.
                    try(var q=c.prepareStatement("INSERT INTO journal_audit(acteur_id,action,cible,details) VALUES (?,'TRANSFERT_PEDAGOGIQUE',?,jsonb_build_object('destination',?,'perimetre',?))")) {
                        q.setLong(1,acteurId);q.setString(2,depart);q.setString(3,arrivee);q.setString(4,bilan.toString());q.executeUpdate();
                    }
                }
                c.commit();return bilan;
            }catch(SQLException|RuntimeException e){c.rollback();throw e;}
        }
    }

    public Compte definirActif(String email, boolean actif, long acteurId) throws SQLException {
        String normalise = normaliserEmail(email);
        try (Connection connexion = ouvrir()) {
            connexion.setAutoCommit(false);
            try {
                // Sérialise les désactivations concurrentes pour ne jamais perdre le dernier admin.
                try (PreparedStatement verrou = connexion.prepareStatement(
                        "SELECT pg_advisory_xact_lock(20261029, 1)")) {
                    verrou.execute();
                }

                Compte existant;
                try (PreparedStatement requete = connexion.prepareStatement("""
                        SELECT id, nom, email, role::text AS role, actif, statut_inscription, cree_le
                        FROM utilisateurs
                        WHERE lower(email) = ?
                        FOR UPDATE
                        """)) {
                    requete.setString(1, normalise);
                    try (ResultSet resultat = requete.executeQuery()) {
                        if (!resultat.next()) {
                            throw new IllegalArgumentException("Ce compte n'existe pas.");
                        }
                        existant = lireCompte(resultat);
                    }
                }

                if (actif) {
                    try(var q=connexion.prepareStatement("SELECT archive_le FROM utilisateurs WHERE id=?")) {
                        q.setLong(1,existant.id());try(var r=q.executeQuery()){r.next();if(r.getObject(1)!=null)throw new IllegalStateException("Restaurez l’archive avant toute réactivation.");}
                    }
                    if (!"ACCEPTE".equals(existant.statutInscription())) {
                        throw new IllegalStateException("Acceptez d'abord la demande d'inscription.");
                    }
                    try (PreparedStatement q = connexion.prepareStatement("""
                            SELECT 1 FROM invitations_inscription
                            WHERE lower(email_cible) = ? AND role_cible = ? AND utilise_le IS NULL
                            """)) {
                        q.setString(1, existant.email());
                        q.setString(2, existant.role().name());
                        try (ResultSet r = q.executeQuery()) {
                            if (r.next()) throw new IllegalStateException("Le compte doit être activé par son PIN.");
                        }
                    }
                }

                if (!actif && existant.actif()
                        && existant.role() == Session.Role.ADMINISTRATEUR
                        && nombreAdministrateursActifs(connexion) <= 1) {
                    throw new IllegalStateException(
                            "Le dernier compte administrateur actif ne peut pas être désactivé.");
                }

                try (PreparedStatement maj = connexion.prepareStatement("""
                        UPDATE utilisateurs
                        SET actif = ?
                        WHERE id = ?
                        RETURNING id, nom, email, role::text AS role, actif, statut_inscription, cree_le
                        """)) {
                    maj.setBoolean(1, actif);
                    maj.setLong(2, existant.id());
                    try (ResultSet resultat = maj.executeQuery()) {
                        if (!resultat.next()) {
                            throw new SQLException("Le compte n'a pas pu être mis à jour.");
                        }
                        Compte actualise = lireCompte(resultat);
                        if (!actif) {
                            revoquerAppareilsConfiance(connexion, actualise.id());
                        }
                        journaliser(connexion, acteurId,
                                actif ? "ACTIVATION_COMPTE" : "DESACTIVATION_COMPTE",
                                actualise.email(), actualise.role().name(), actualise.actif());
                        connexion.commit();
                        return actualise;
                    }
                }
            } catch (SQLException | RuntimeException ex) {
                connexion.rollback();
                throw ex;
            }
        }
    }

    private void revoquerAppareilsConfiance(Connection connexion, long utilisateurId)
            throws SQLException {
        var avantRevocation = connexion.setSavepoint();
        try (PreparedStatement requete = connexion.prepareStatement("""
                UPDATE appareils_confiance
                SET revoque_le = now()
                WHERE utilisateur_id = ? AND revoque_le IS NULL
                """)) {
            requete.setLong(1, utilisateurId);
            requete.executeUpdate();
        } catch (SQLException ex) {
            if (!"42P01".equals(ex.getSQLState())) {
                throw ex;
            }
            // Une base non encore migrée ne doit pas empêcher une désactivation urgente.
            connexion.rollback(avantRevocation);
        }
    }

    public DecisionInscription deciderInscription(String email, boolean acceptee, long acteurId) throws SQLException {
        return deciderInscription(email, acceptee, Long.valueOf(acteurId), false);
    }

    /**
     * Pré-acceptation par le bot de tri. La condition SQL limite cette voie aux apprenants
     * encore en attente : même en cas d'erreur d'appel, un enseignant ne peut pas passer par là.
     */
    public DecisionInscription accepterInscriptionParBot(String email) throws SQLException {
        return deciderInscription(email, true, null, true);
    }

    private DecisionInscription deciderInscription(String email, boolean acceptee, Long acteurId,
            boolean parBot) throws SQLException {
        String normalise = normaliserEmail(email);
        try (Connection connexion = ouvrir()) {
            connexion.setAutoCommit(false);
            try {
                String statut = acceptee ? "ACCEPTE" : "REFUSE";
                try (PreparedStatement requete = connexion.prepareStatement("""
                        UPDATE utilisateurs
                        SET statut_inscription = ?, actif = ?
                        WHERE lower(email) = ? AND statut_inscription = 'EN_ATTENTE'
                          AND (? = false OR role = 'APPRENANT'::role_utilisateur)
                        RETURNING id, nom, email, role::text AS role, actif, statut_inscription, cree_le
                        """)) {
                    requete.setString(1, statut);
                    requete.setBoolean(2, false);
                    requete.setString(3, normalise);
                    requete.setBoolean(4, parBot);
                    try (ResultSet resultat = requete.executeQuery()) {
                        if (!resultat.next()) {
                            throw new IllegalArgumentException(
                                    "Cette inscription est introuvable ou a déjà été traitée.");
                        }
                        Compte compte = lireCompte(resultat);
                        journaliser(connexion, acteurId,
                                parBot ? "ACCEPTATION_BOT_INSCRIPTION"
                                        : acceptee ? "ACCEPTATION_INSCRIPTION" : "REFUS_INSCRIPTION",
                                compte.email(), compte.role().name(), compte.actif());
                        Invitation activation = acceptee ? creerPinActivation(connexion, compte, acteurId) : null;
                        connexion.commit();
                        return new DecisionInscription(compte, activation);
                    }
                }
            } catch (SQLException | RuntimeException ex) {
                connexion.rollback();
                throw ex;
            }
        }
    }

    public record DecisionInscription(Compte compte, Invitation activation) {}

    public static String normaliserEmail(String email) {
        if (email == null) {
            throw new IllegalArgumentException("L'adresse e-mail est obligatoire.");
        }
        String normalise = email.strip().toLowerCase(Locale.ROOT);
        if (!normalise.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("L'adresse e-mail est invalide.");
        }
        return normalise;
    }

    static void validerCompte(String nom, String email, char[] motDePasse, Session.Role role) {
        if (nom == null || nom.isBlank()) {
            throw new IllegalArgumentException("Le nom est obligatoire.");
        }
        normaliserEmail(email);
        if (Character.codePointCount(motDePasse, 0, motDePasse.length) < 12) {
            throw new IllegalArgumentException("Le mot de passe doit contenir au moins 12 caractères.");
        }
        if (StandardCharsets.UTF_8.encode(CharBuffer.wrap(motDePasse)).remaining() > 72) {
            throw new IllegalArgumentException("Le mot de passe ne peut pas dépasser 72 octets en UTF-8.");
        }
        if (role == null) {
            throw new IllegalArgumentException("Le rôle est obligatoire.");
        }
    }

    private Connection ouvrir() throws SQLException {
        return DriverManager.getConnection(configuration.url(), configuration.utilisateur(),
                configuration.motDePasse());
    }

    private static long nombreAdministrateursActifs(Connection connexion) throws SQLException {
        try (PreparedStatement requete = connexion.prepareStatement("""
                SELECT count(*)
                FROM utilisateurs
                WHERE role = 'ADMINISTRATEUR' AND actif
                """);
             ResultSet resultat = requete.executeQuery()) {
            if (!resultat.next()) {
                throw new SQLException("Impossible de compter les administrateurs actifs.");
            }
            return resultat.getLong(1);
        }
    }

    private static void journaliser(Connection connexion, Long acteurId, String action,
            String emailCible, String role, boolean actif) throws SQLException {
        try (PreparedStatement requete = connexion.prepareStatement("""
                INSERT INTO journal_audit (acteur_id, action, cible, details)
                VALUES (?, ?, ?, jsonb_build_object('role', ?, 'actif', ?))
                """)) {
            if (acteurId == null) {
                requete.setNull(1, java.sql.Types.BIGINT);
            } else {
                requete.setLong(1, acteurId);
            }
            requete.setString(2, action);
            requete.setString(3, emailCible);
            requete.setString(4, role);
            requete.setBoolean(5, actif);
            requete.executeUpdate();
        }
    }

    private static Compte lireCompte(ResultSet resultat) throws SQLException {
        Timestamp creeLe = resultat.getTimestamp("cree_le");
        return new Compte(resultat.getLong("id"), resultat.getString("nom"),
                resultat.getString("email"), Session.Role.valueOf(resultat.getString("role")),
                resultat.getBoolean("actif"), resultat.getString("statut_inscription"),
                creeLe == null ? null : creeLe.toInstant());
    }

    private static String texteFiltreOuNull(String valeur, int longueurMax) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String texte = valeur.strip();
        if (texte.length() > longueurMax) {
            throw new IllegalArgumentException("Filtre de comptes trop long.");
        }
        return texte;
    }

    private static String normaliserStatutFiltre(String statut) {
        String texte = texteFiltreOuNull(statut, 30);
        if (texte == null) {
            return null;
        }
        String normalise = texte.toUpperCase(Locale.ROOT);
        if (!normalise.equals("EN_ATTENTE") && !normalise.equals("ACCEPTE")
                && !normalise.equals("REFUSE")) {
            throw new IllegalArgumentException("Statut d'inscription invalide.");
        }
        return normalise;
    }

    private static String normaliserDomaineFiltre(String domaine) {
        String texte = texteFiltreOuNull(domaine, 253);
        if (texte == null) {
            return null;
        }
        String normalise = texte.toLowerCase(Locale.ROOT);
        int arobase = normalise.lastIndexOf('@');
        if (arobase >= 0) {
            normalise = normalise.substring(arobase + 1);
        }
        while (normalise.startsWith("@")) {
            normalise = normalise.substring(1);
        }
        while (normalise.endsWith(".")) {
            normalise = normalise.substring(0, normalise.length() - 1);
        }
        if (!normalise.matches("^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+$")) {
            throw new IllegalArgumentException("Domaine e-mail invalide.");
        }
        return normalise;
    }

    public record FiltreComptes(String recherche, Session.Role role, String statut, Boolean actif,
            String domaine, int page, int taille) {

        public FiltreComptes {
            recherche = texteFiltreOuNull(recherche, 100);
            statut = normaliserStatutFiltre(statut);
            domaine = normaliserDomaineFiltre(domaine);
            page = Math.max(1, page);
            taille = Math.max(1, Math.min(200, taille));
        }

        long decalage() {
            return (long) (page - 1) * taille;
        }
    }

    public record PageComptes(List<Compte> comptes, long total, int page, int taille,
            long enAttente, long acceptes, long refuses) {
    }

    public record Compte(long id, String nom, String email, Session.Role role, boolean actif,
            String statutInscription, Instant creeLe) {
    }

    public record Invitation(String email, Session.Role role, String pin, java.time.Instant expireLe) {
    }
}
