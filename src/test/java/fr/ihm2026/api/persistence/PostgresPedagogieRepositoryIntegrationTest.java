package fr.ihm2026.api.persistence;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import fr.ihm2026.core.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
import java.util.UUID;

/** Nécessite migrations 01,07,08,09,10,11,12,16,18,19. Fixtures isolées et supprimées, pas de données utilisateur modifiées. */
@EnabledIfEnvironmentVariable(named="IHM_DB_URL",matches="jdbc:postgresql://.+")
class PostgresPedagogieRepositoryIntegrationTest {
    private static final ObjectMapper JSON=new ObjectMapper();
    private static ObjectNode d(String action){return JSON.createObjectNode().put("action",action);}
    /** La carte d'un enseignant dans le catalogue : la base de test peut contenir d'autres offres. */
    private static JsonNode carteDe(JsonNode offres,long enseignant){
        for(JsonNode offre:offres) if(offre.path("enseignant_id").asLong()==enseignant) return offre;
        return null;
    }
    private static long inserer(Connection c,String sql,Object... valeurs)throws SQLException {
        try(var p=c.prepareStatement(sql)){for(int i=0;i<valeurs.length;i++)p.setObject(i+1,valeurs[i]);try(var r=p.executeQuery()){r.next();return r.getLong(1);}}
    }
    @Test void qcmStructureBrouillonReprisePublicationEtCopieApprenant() throws Exception {
        var cfg=PostgresConfiguration.depuisEnvironnement();var repo=new PostgresPedagogieRepository(cfg);
        long prof=0,eleve=0,parcours=0;String suffixe=UUID.randomUUID().toString();
        try(var c=DriverManager.getConnection(cfg.url(),cfg.utilisateur(),cfg.motDePasse())) {
            try {
                String sql="INSERT INTO utilisateurs(nom,email,mot_de_passe,role,actif,statut_inscription) VALUES(?,?,'fixture',?::role_utilisateur,true,'ACCEPTE') RETURNING id";
                prof=inserer(c,sql,"Prof QCM","prof-qcm-"+suffixe+"@example.org","ENSEIGNANT");
                eleve=inserer(c,sql,"Élève QCM","eleve-qcm-"+suffixe+"@example.org","APPRENANT");
                parcours=inserer(c,"INSERT INTO parcours(langage_id,libelle) SELECT id,? FROM langages WHERE code='python' RETURNING id","QCM "+suffixe);
                long niveau=inserer(c,"INSERT INTO niveaux(parcours_id,rang,titre,seuil,statut,cree_par) VALUES(?,1,'QCM',12,'PUBLIE',?) RETURNING id",parcours,prof);
                try(var q=c.prepareStatement("INSERT INTO parcours_enseignants(enseignant_id,langage_id,parcours_id) SELECT ?,langage_id,id FROM parcours WHERE id=?")){q.setLong(1,prof);q.setLong(2,parcours);q.executeUpdate();}

                try(var q=c.prepareStatement("INSERT INTO affectations_pedagogiques(apprenant_id,enseignant_id,affecte_par) VALUES(?,?,?)")){q.setLong(1,eleve);q.setLong(2,prof);q.setLong(3,prof);q.executeUpdate();}
                var publication=d("preparer-test").put("niveau",niveau).put("revisionEdition",0).put("dureeMinutes",30);
                var questions=publication.putArray("questions");
                var qcm=questions.addObject().put("type","QCM").put("enonce","Quelle valeur ?\nDeuxième ligne.").put("bareme",2);
                qcm.putArray("propositions").addObject().put("texte","Une valeur").put("correcte",true);
                qcm.withArray("propositions").addObject().put("texte","Une autre").put("correcte",false);
                questions.addObject().put("type","REPONSE_COURTE").put("enonce","Expliquez.").put("bareme",1);
                var brouillon=d("enregistrer-brouillon-contenu").put("niveau",niveau).put("typeEditeur","test").put("version",0);
                var contenu=brouillon.putObject("contenu").put("cours","").put("exercice","").put("code","").put("questions","").put("dureeMinutes",30);
                var structure=contenu.putObject("structure");structure.putArray("blocs");structure.putArray("exercices");structure.set("questions",questions.deepCopy());
                assertEquals(1,repo.traiter(prof,Session.Role.ENSEIGNANT,brouillon).path("version").asInt());
                var edition=repo.traiter(prof,Session.Role.ENSEIGNANT,d("edition-niveau").put("niveau",niveau));
                var restaure=JSON.readTree(edition.path("brouillons").path(0).path("contenu").asText());
                assertEquals(questions,restaure.path("structure").path("questions"));
                assertTrue(edition.path("questions").isEmpty(),"Le brouillon n'est pas publié");
                var invalide=publication.deepCopy();((ObjectNode)invalide.path("questions").path(0).path("propositions").path(1)).put("correcte",true);
                final long p=prof;
                assertThrows(IllegalArgumentException.class,()->repo.traiter(p,Session.Role.ENSEIGNANT,invalide));
                assertEquals(1,repo.traiter(prof,Session.Role.ENSEIGNANT,publication).path("revisionEdition").asInt());
                var publie=repo.traiter(prof,Session.Role.ENSEIGNANT,d("edition-niveau").put("niveau",niveau));
                assertEquals(2,publie.path("questions").size());
                assertTrue(publie.path("questions").path(0).path("propositions").path(0).path("correcte").asBoolean());
                repo.traiter(prof,Session.Role.ENSEIGNANT,d("publier-contenus").put("niveau",niveau).put("revisionEdition",1)
                        .put("cours","Cours QCM").put("exercice","Exercice QCM").put("code","x=1"));
                var regles=d("modifier-niveau").put("niveau",niveau).put("revisionEdition",2).put("titre","QCM planifié").put("seuil",12).put("tentatives",3).put("debut","").put("fin","");
                assertThrows(IllegalArgumentException.class,()->repo.traiter(p,Session.Role.ENSEIGNANT,regles.deepCopy().put("debut","2027-02-02").put("fin","2027-01-01")));
                assertEquals(3,repo.traiter(prof,Session.Role.ENSEIGNANT,regles).path("revisionEdition").asInt());
                assertThrows(IllegalStateException.class,()->repo.traiter(p,Session.Role.ENSEIGNANT,regles));
                assertEquals(4,repo.traiter(prof,Session.Role.ENSEIGNANT,d("archiver-niveau").put("niveau",niveau).put("revisionEdition",3).put("motif","Archivage de test")).path("revisionEdition").asInt());
                final long eArchive=eleve;
                assertThrows(IllegalArgumentException.class,()->repo.traiter(eArchive,Session.Role.APPRENANT,d("contenus").put("niveau",niveau).put("langage","python")));
                assertEquals(5,repo.traiter(prof,Session.Role.ENSEIGNANT,d("restaurer-niveau").put("niveau",niveau).put("revisionEdition",4).put("motif","Restauration de test")).path("revisionEdition").asInt());
                var commencer=d("commencer").put("niveau",niveau).put("langage","python").put("rang",1);
                var lecture=d("marquer-lecture").put("niveau",niveau).put("langage","python").put("etape","EXERCICES").put("positionCours",0.6).put("positionExercices",0.3);
                repo.traiter(eleve,Session.Role.APPRENANT,lecture);
                var bilan=repo.traiter(eleve,Session.Role.APPRENANT,d("bilan-parcours").put("langage","python"));
                assertFalse(bilan.path("termine").asBoolean());assertEquals(niveau,bilan.path("reprise").path("niveau_id").asLong());
                assertEquals("EXERCICES",bilan.path("reprise").path("etape").asText());
                var contenuLecture=repo.traiter(eleve,Session.Role.APPRENANT,d("contenus").put("niveau",niveau).put("langage","python"));
                assertEquals(0.6,contenuLecture.path("lecture").path("position_cours").asDouble(),0.001);
                var preparation=repo.traiter(eleve,Session.Role.APPRENANT,d("preparation-test").put("niveau",niveau).put("langage","python"));
                assertTrue(preparation.path("historique").isEmpty());assertFalse(repo.evaluationEnCours(eleve));
                long exercice=preparation.path("exercices").path(0).path("id").asLong();
                var exerciceSauve=d("sauver-exercice").put("niveau",niveau).put("langage","python").put("exercice",exercice).put("version",0).put("reponse","ma réponse privée");
                assertEquals(1,repo.traiter(eleve,Session.Role.APPRENANT,exerciceSauve).path("version").asInt());
                final long elevePrive=eleve;
                assertThrows(IllegalStateException.class,()->repo.traiter(elevePrive,Session.Role.APPRENANT,exerciceSauve));
                var relu=repo.traiter(eleve,Session.Role.APPRENANT,d("contenus").put("niveau",niveau).put("langage","python"));
                assertEquals("ma réponse privée",relu.path("exercices").path(0).path("reponse").asText());
                var filtreExercices=d("catalogue-exercices").put("langage","python");
                var banque=repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices);
                assertEquals(2,banque.path("total").asInt());
                assertEquals(1,repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices.deepCopy().put("type","QCM")).path("total").asInt());
                assertFalse(banque.toString().contains("correcte"));assertFalse(banque.toString().contains("propositions"));
                assertEquals(0,repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices.deepCopy().put("langage","java")).path("total").asInt());
                assertEquals(0,repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices.deepCopy().put("theme","theme-inexistant-"+suffixe)).path("total").asInt());
                final long professeurBanque=prof;
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,()->repo.traiter(professeurBanque,Session.Role.ENSEIGNANT,filtreExercices));
                assertThrows(IllegalArgumentException.class,()->repo.traiter(elevePrive,Session.Role.APPRENANT,filtreExercices.deepCopy().put("type","INTERDIT")));
                try(var q=c.prepareStatement("UPDATE entrainements_niveaux SET categorie='PRATIQUE',theme='Boucles' WHERE id=?")){q.setLong(1,exercice);q.executeUpdate();}
                assertEquals(1,repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices.deepCopy().put("type","PRATIQUE").put("theme","boucl")).path("total").asInt());
                assertEquals(0,repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices.deepCopy().put("type","THEORIQUE")).path("total").asInt());
                try(var q=c.prepareStatement("DELETE FROM affectations_pedagogiques WHERE apprenant_id=?")){q.setLong(1,eleve);q.executeUpdate();}
                assertEquals(0,repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices).path("total").asInt(),"Aucun exercice d’une formation non inscrite");
                try(var q=c.prepareStatement("INSERT INTO affectations_pedagogiques(apprenant_id,enseignant_id,affecte_par) VALUES(?,?,?)")){q.setLong(1,eleve);q.setLong(2,prof);q.setLong(3,prof);q.executeUpdate();}
                long verrouille=inserer(c,"INSERT INTO niveaux(parcours_id,rang,titre,seuil,statut,cree_par) VALUES(?,2,'Cours verrouillé',12,'PUBLIE',?) RETURNING id",parcours,prof);
                try {
                    try(var q=c.prepareStatement("INSERT INTO entrainements_niveaux(niveau_id,enonce,publie,cree_par) SELECT ?,'secret-verrouille-unique',TRUE,? FROM generate_series(1,26)")){q.setLong(1,verrouille);q.setLong(2,prof);q.executeUpdate();}
                    var pageBanque=repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices);
                    assertEquals(28,pageBanque.path("total").asInt());assertEquals(25,pageBanque.path("exercices").size());
                    assertFalse(pageBanque.toString().contains("secret-verrouille-unique"),"Le catalogue ne révèle pas un énoncé verrouillé");
                    assertEquals(0,repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices.deepCopy().put("recherche","secret-verrouille-unique")).path("total").asInt(),"La recherche ne révèle pas l’énoncé verrouillé");
                    assertEquals(3,repo.traiter(eleve,Session.Role.APPRENANT,filtreExercices.deepCopy().put("page",2)).path("exercices").size());
                } finally {try(var q=c.prepareStatement("DELETE FROM niveaux WHERE id=?")){q.setLong(1,verrouille);q.executeUpdate();}}

                var copie=repo.traiter(eleve,Session.Role.APPRENANT,commencer);
                assertEquals(2,copie.path("questions").size());
                assertEquals("QCM",copie.path("questions").path(0).path("type").asText());
                assertFalse(copie.toString().contains("correcte"),"Pas de corrigé transmis à l'apprenant");
                String idQcm=copie.path("questions").path(0).path("id").asText();
                long choix=copie.path("questions").path(0).path("propositions").path(1).path("id").asLong();
                var sauvegarde=d("sauvegarder-tentative").put("id",copie.path("id").asLong());sauvegarde.putObject("reponses").put(idQcm,choix);
                repo.traiter(eleve,Session.Role.APPRENANT,sauvegarde);
                var reprise=repo.traiter(eleve,Session.Role.APPRENANT,commencer);
                assertEquals(copie.path("id"),reprise.path("id"));assertEquals(choix,reprise.path("reponses").path(idQcm).asLong());
                final long e=eleve;
                assertThrows(IllegalArgumentException.class,()->repo.traiter(e,Session.Role.APPRENANT,sauvegarde.deepCopy().put("action","soumettre")));
                sauvegarde.withObject("reponses").put(copie.path("questions").path(1).path("id").asText(),"Mon explication.");
                repo.traiter(eleve,Session.Role.APPRENANT,sauvegarde.put("action","soumettre"));
                assertFalse(repo.evaluationEnCours(eleve));
                try(var q=c.prepareStatement("INSERT INTO tentatives(apprenant_id,test_id,numero,enseignant_id,statut,sujet_snapshot) SELECT ?,x.id,g,?,'ANNULEE','[]'::jsonb FROM tests x CROSS JOIN generate_series(2,251) g WHERE x.niveau_id=?")) {
                    q.setLong(1,eleve);q.setLong(2,prof);q.setLong(3,niveau);q.executeUpdate();
                }
                var page=d("copies-page").put("page",1).put("taille",25);
                var premiere=repo.traiter(eleve,Session.Role.APPRENANT,page);
                assertEquals(251,premiere.path("total").asInt());assertEquals(25,premiere.path("copies").size());assertEquals(11,premiere.path("pages").asInt());
                var derniere=repo.traiter(eleve,Session.Role.APPRENANT,page.deepCopy().put("page",999));
                assertEquals(11,derniere.path("page").asInt());assertEquals(1,derniere.path("copies").size());
                var soumises=repo.traiter(prof,Session.Role.ENSEIGNANT,page.deepCopy().put("statut","SOUMISE").put("langage","python"));
                assertEquals(1,soumises.path("total").asInt());assertFalse(soumises.path("copies").path(0).path("note").isNumber());
                assertEquals(0,repo.traiter(eleve,Session.Role.APPRENANT,page.deepCopy().put("recherche","introuvable-"+suffixe)).path("total").asInt());
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,()->repo.traiter(e,Session.Role.APPRENANT,d("journal-comptes")));
                assertThrows(IllegalArgumentException.class,()->repo.traiter(e,Session.Role.APPRENANT,page.deepCopy().put("taille",201)));
                repo.traiter(prof,Session.Role.ENSEIGNANT,d("publier").put("id",copie.path("id").asLong()).put("note",20).put("commentaire","Validation du parcours de test").put("valide",true));
                assertTrue(repo.traiter(eleve,Session.Role.APPRENANT,d("bilan-parcours").put("langage","python")).path("termine").asBoolean());
            } finally {
                for(String table:new String[]{"tentatives","affectations_pedagogiques"})try(var q=c.prepareStatement("DELETE FROM "+table+" WHERE apprenant_id=?")){q.setLong(1,eleve);q.executeUpdate();}
                try(var q=c.prepareStatement("DELETE FROM parcours WHERE id=?")){q.setLong(1,parcours);q.executeUpdate();}
                try(var q=c.prepareStatement("DELETE FROM journal_audit WHERE acteur_id IN (?,?)")){q.setLong(1,prof);q.setLong(2,eleve);q.executeUpdate();}
                try(var q=c.prepareStatement("DELETE FROM utilisateurs WHERE id IN (?,?)")){q.setLong(1,prof);q.setLong(2,eleve);q.executeUpdate();}
            }
        }
    }

    @Test void inscriptionOffreSoumissionCorrectionPublicationEtIsolation()throws Exception {
        var config=PostgresConfiguration.depuisEnvironnement();
        var repo=new PostgresPedagogieRepository(config);
        String suffixe=UUID.randomUUID().toString();
        long admin=0,prof=0,autre=0,eleve=0,parcours=0;
        try(var c=DriverManager.getConnection(config.url(),config.utilisateur(),config.motDePasse())) {
            try {
                String utilisateur="INSERT INTO utilisateurs(nom,email,mot_de_passe,role,actif,statut_inscription) VALUES(?,?,'fixture-non-connectable',?::role_utilisateur,TRUE,'ACCEPTE') RETURNING id";
                admin=inserer(c,utilisateur,"Admin test","admin-"+suffixe+"@example.org","ADMINISTRATEUR");
                prof=inserer(c,utilisateur,"Prof test","prof-"+suffixe+"@example.org","ENSEIGNANT");
                autre=inserer(c,utilisateur,"Autre prof","autre-"+suffixe+"@example.org","ENSEIGNANT");
                eleve=inserer(c,utilisateur,"Élève test","eleve-"+suffixe+"@example.org","APPRENANT");
                long langage=inserer(c,"SELECT id FROM langages WHERE code='python'");
                parcours=inserer(c,"INSERT INTO parcours(langage_id,libelle) VALUES(?,?) RETURNING id",langage,"fixture-"+suffixe);
                long niveau=inserer(c,"INSERT INTO niveaux(parcours_id,rang,titre,seuil,statut,cree_par) VALUES(?,1,'Test isolé',12,'PUBLIE',?) RETURNING id",parcours,prof);
                long niveauSuivant=inserer(c,"INSERT INTO niveaux(parcours_id,rang,titre,seuil,statut) VALUES(?,2,'Niveau suivant isolé',12,'PUBLIE') RETURNING id",parcours);
                final long responsable=prof,intrus=autre,administrateur=admin;
                var contenu=d("publier-contenus").put("niveau",niveau).put("cours","Une variable associe un nom à une valeur.")
                        .put("exercice","Déclare une variable entière.").put("code","nombre = 1");
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(intrus,Session.Role.ENSEIGNANT,contenu));
                repo.traiter(responsable,Session.Role.ENSEIGNANT,contenu);
                var lu=repo.traiter(eleve,Session.Role.APPRENANT,d("contenus").put("niveau",niveau).put("langage","python"));
                assertEquals(1,lu.path("blocs").size());assertEquals(1,lu.path("exercices").size());
                assertTrue(lu.path("niveau").path("cours_pret").asBoolean());
                assertFalse(lu.path("niveau").path("test_pret").asBoolean());
                final long apprenantTest=eleve;
                assertThrows(IllegalStateException.class,() -> repo.traiter(apprenantTest,Session.Role.APPRENANT,
                        d("contenus").put("niveau",niveauSuivant).put("langage","python")));
                var sujet=d("preparer-test").put("niveau",niveau).put("revisionEdition", 1);sujet.putArray("questions").add("Explique une variable.");
                // Préparer un sujet de test est un acte d'enseignant : l'administrateur est refusé
                // sur le niveau d'un enseignant (il ne garde la main que sur un niveau sans auteur).
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(administrateur,Session.Role.ADMINISTRATEUR,sujet));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(administrateur,Session.Role.ADMINISTRATEUR,contenu));
                repo.traiter(responsable,Session.Role.ENSEIGNANT,sujet);
                assertThrows(IllegalStateException.class, () -> repo.traiter(responsable, Session.Role.ENSEIGNANT, sujet));

                final long e=eleve,p=prof,a=autre;
                var journal=repo.traiter(administrateur,Session.Role.ADMINISTRATEUR,d("journal-comptes").put("page",1));
                assertTrue(journal.path("total").asLong()>0);assertTrue(journal.path("evenements").isArray());
                var journalVide=repo.traiter(administrateur,Session.Role.ADMINISTRATEUR,d("journal-comptes").put("recherche","inexistant-"+suffixe));
                assertEquals(0,journalVide.path("total").asLong());
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,()->repo.traiter(p,Session.Role.ENSEIGNANT,d("journal-comptes")));

                assertThrows(IllegalStateException.class,() -> repo.traiter(e,Session.Role.APPRENANT,d("commencer").put("niveau",niveau).put("langage","python").put("rang",1)));
                // L'affectation n'est plus un acte d'administration : l'apprenant s'inscrit à
                // l'offre de l'enseignant, qui accepte (ou dont le bot accepte la demande).
                var affectation=d("affecter").put("apprenant",eleve).put("enseignant",prof);
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,affectation));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(administrateur,Session.Role.ADMINISTRATEUR,affectation));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(administrateur,Session.Role.ADMINISTRATEUR,d("affectations")));
                assertEquals(0,repo.traiter(prof,Session.Role.ENSEIGNANT,d("mes-apprenants")).size());
                var brouillonOffre=d("brouillon-offre").put("langage","python").put("titre","Titre privé unique "+suffixe).put("presentation","Texte privé à ne pas publier")
                        .put("auto_acceptation",false).put("ouverte",true).put("version",0);
                assertEquals(1,repo.traiter(prof,Session.Role.ENSEIGNANT,brouillonOffre).path("version").asInt());
                assertThrows(IllegalStateException.class,()->repo.traiter(p,Session.Role.ENSEIGNANT,brouillonOffre));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,()->repo.traiter(e,Session.Role.APPRENANT,brouillonOffre));
                assertTrue(repo.traiter(prof,Session.Role.ENSEIGNANT,d("mon-offre")).toString().contains("Titre privé unique"));
                assertFalse(repo.traiter(autre,Session.Role.ENSEIGNANT,d("mon-offre")).toString().contains("Titre privé unique"));
                assertFalse(repo.traiter(eleve,Session.Role.APPRENANT,d("offres").put("langage","python")).toString().contains("Titre privé unique"));
                repo.traiter(prof,Session.Role.ENSEIGNANT,d("publier-offre").put("langage","python")
                        .put("titre","Python pas à pas").put("presentation","Niveaux publiés, correction personnelle de chaque copie.")
                        .put("auto_acceptation",false).put("ouverte",true));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(e,Session.Role.APPRENANT,d("publier-offre").put("langage","python")
                        .put("titre","Offre d'un apprenant").put("presentation","Interdite").put("auto_acceptation",true).put("ouverte",true)));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,d("offres").put("langage","python")));
                var catalogue=repo.traiter(eleve,Session.Role.APPRENANT,d("offres").put("langage","python"));
                var offre=carteDe(catalogue,prof);
                assertNotNull(offre,"Un enseignant qui publie une offre doit apparaître dans le catalogue de l'apprenant.");
                assertEquals("Python pas à pas",offre.path("titre").asText());
                assertFalse(offre.path("acceptation_bot").asBoolean());
                assertFalse(offre.path("inscrit").asBoolean());
                // L'apprenant saisit son nom : la demande part à l'enseignant, pas à l'administrateur.
                var demande=repo.traiter(eleve,Session.Role.APPRENANT,d("inscrire-offre").put("enseignant",prof)
                        .put("langage","python").put("nom","Élève test").put("message","Je débute en Python."));
                assertEquals("EN_ATTENTE",demande.path("statut").asText());
                assertTrue(demande.path("decide_par").isNull());
                // Une deuxième demande identique ne duplique pas la file de l'enseignant.
                assertTrue(repo.traiter(eleve,Session.Role.APPRENANT,d("inscrire-offre").put("enseignant",prof)
                        .put("langage","python").put("nom","Élève test")).path("dejaEnvoyee").asBoolean());
                var recues=repo.traiter(prof,Session.Role.ENSEIGNANT,d("demandes-recues"));
                assertEquals(1,recues.size());
                assertEquals("Élève test",recues.path(0).path("nom_demandeur").asText());
                assertEquals(0,repo.traiter(autre,Session.Role.ENSEIGNANT,d("demandes-recues")).size());
                final long demandeId=demande.path("id").asLong();
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(a,Session.Role.ENSEIGNANT,
                        d("decider-demande").put("demande",demandeId).put("accepter",true)));
                assertEquals("ACCEPTEE",repo.traiter(prof,Session.Role.ENSEIGNANT,
                        d("decider-demande").put("demande",demandeId).put("accepter",true)).path("statut").asText());
                // p est l'alias final de prof (ligne « final long e=eleve,p=prof,a=autre ») : une
                // lambda ne peut pas capturer prof, qui est réaffecté lors de l'insertion.
                assertThrows(IllegalStateException.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,
                        d("decider-demande").put("demande",demandeId).put("accepter",false)));
                assertEquals(1,repo.traiter(prof,Session.Role.ENSEIGNANT,d("mes-apprenants")).size());
                assertTrue(carteDe(repo.traiter(eleve,Session.Role.APPRENANT,d("offres").put("langage","python")),prof).path("inscrit").asBoolean());
                // Création autonome : brouillons privés, sans intervention de l'administrateur.
                var creation=d("creer-niveau").put("langage","python").put("titre","Mon niveau").put("seuil",12).put("tentatives",3);
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(e,Session.Role.APPRENANT,creation));
                long premier=repo.traiter(prof,Session.Role.ENSEIGNANT,creation).path("id").asLong();
                var second=repo.traiter(prof,Session.Role.ENSEIGNANT,creation.deepCopy().put("titre","Mon deuxième niveau"));
                assertEquals(2,second.path("rang").asInt());long deuxieme=second.path("id").asLong();
                long etranger=repo.traiter(autre,Session.Role.ENSEIGNANT,creation).path("id").asLong();
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,sujet.deepCopy().put("niveau",etranger)));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,contenu.deepCopy().put("niveau",etranger)));
                assertFalse(repo.traiter(prof,Session.Role.ENSEIGNANT,d("catalogue-tests")).findValues("id").stream().anyMatch(n -> n.asLong()==etranger));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(a,Session.Role.ENSEIGNANT,d("publier-niveau").put("niveau",premier)));
                assertThrows(IllegalStateException.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,d("publier-niveau").put("niveau",premier)));
                for(long n:new long[]{premier,deuxieme,etranger}){
                    long auteur=n==etranger?autre:prof;
                    repo.traiter(auteur,Session.Role.ENSEIGNANT,contenu.deepCopy().put("niveau",n));
                    repo.traiter(auteur,Session.Role.ENSEIGNANT,sujet.deepCopy().put("niveau",n));
                }
                assertThrows(IllegalStateException.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,d("publier-niveau").put("niveau",deuxieme)));
                repo.traiter(autre,Session.Role.ENSEIGNANT,d("publier-niveau").put("niveau",etranger));
                JsonNode edition = repo.traiter(p, Session.Role.ENSEIGNANT, d("edition-niveau").put("niveau", premier));
                assertTrue(edition.path("blocs").isArray());
                assertTrue(edition.path("questions").size() > 0);
                var brouillonContenu = d("enregistrer-brouillon-contenu").put("niveau", premier)
                        .put("typeEditeur", "contenus").put("version", 0);
                brouillonContenu.putObject("contenu").put("cours", "Cours privé non publié")
                        .put("exercice", "").put("code", "").put("questions", "").put("dureeMinutes", 45);
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,
                        () -> repo.traiter(a, Session.Role.ENSEIGNANT, brouillonContenu));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,
                        () -> repo.traiter(e, Session.Role.APPRENANT, brouillonContenu));
                assertEquals(1, repo.traiter(p, Session.Role.ENSEIGNANT, brouillonContenu).path("version").asInt());
                assertThrows(IllegalStateException.class,
                        () -> repo.traiter(p, Session.Role.ENSEIGNANT, brouillonContenu));
                JsonNode editionReprise = repo.traiter(p, Session.Role.ENSEIGNANT, d("edition-niveau").put("niveau", premier));
                assertEquals(edition.path("blocs"), editionReprise.path("blocs"));
                assertTrue(editionReprise.path("brouillons").path(0).path("contenu").asText().contains("Cours privé non publié"));
                brouillonContenu.put("version", 1);
                assertEquals(2, repo.traiter(p, Session.Role.ENSEIGNANT, brouillonContenu).path("version").asInt());

                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,
                        () -> repo.traiter(a, Session.Role.ENSEIGNANT, d("edition-niveau").put("niveau", premier)));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,
                        () -> repo.traiter(e, Session.Role.APPRENANT, d("edition-niveau").put("niveau", premier)));
                var avant=repo.traiter(eleve,Session.Role.APPRENANT,d("niveaux").put("langage","python"));
                assertTrue(avant.findValues("id").stream().anyMatch(n -> n.asLong()==niveau));
                assertFalse(avant.findValues("id").stream().anyMatch(n -> n.asLong()==premier || n.asLong()==etranger));
                JsonNode copie=repo.traiter(eleve,Session.Role.APPRENANT,d("commencer").put("niveau",niveau).put("langage","python").put("rang",1));
                long id=copie.path("id").asLong();assertTrue(repo.evaluationEnCours(eleve));
                assertTrue(copie.path("dureeMinutes").asInt() > 0);
                assertTrue(copie.has("secondesRestantes"));
                assertTrue(copie.path("secondesRestantes").asLong() >= 0);
                assertTrue(copie.path("secondesRestantes").asLong() <= copie.path("dureeMinutes").asLong() * 60);

                assertThrows(IllegalStateException.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,d("publier-niveau").put("niveau",premier)));
                assertFalse(copie.toString().contains("correcte"));
                assertEquals(id,repo.traiter(eleve,Session.Role.APPRENANT,d("commencer").put("niveau",niveau).put("langage","python").put("rang",1)).path("id").asLong());
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(administrateur,Session.Role.ADMINISTRATEUR,d("affecter").put("apprenant",e).put("enseignant",a)));
                var soumission=d("soumettre").put("id",id).put("code","x = 1");
                soumission.putObject("reponses");
                var sauvegarde = soumission.deepCopy().put("action", "sauvegarder-tentative");
                sauvegarde.withObject("reponses").put(copie.path("questions").path(0).path("id").asText(), "Brouillon à reprendre");
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,
                        () -> repo.traiter(a, Session.Role.APPRENANT, sauvegarde));
                repo.traiter(e, Session.Role.APPRENANT, sauvegarde);
                assertTrue(repo.evaluationEnCours(e));
                JsonNode reprise = repo.traiter(e, Session.Role.APPRENANT, d("commencer")
                        .put("niveau", niveau).put("langage", "python").put("rang", 1));
                assertEquals("Brouillon à reprendre", reprise.path("reponses").path(copie.path("questions").path(0).path("id").asText()).asText());
                assertEquals("x = 1", reprise.path("code").asText());
                assertTrue(reprise.path("revision").asText().matches("[0-9a-f]{32}"));
                var mobile=sauvegarde.deepCopy().put("revision",reprise.path("revision").asText());
                mobile.withObject("reponses").put(copie.path("questions").path(0).path("id").asText(),"Réponse mobile récente");
                var revisionMobile=repo.traiter(e,Session.Role.APPRENANT,mobile);
                assertNotEquals(reprise.path("revision").asText(),revisionMobile.path("revision").asText());
                var desktopObsolete=sauvegarde.deepCopy().put("revision",reprise.path("revision").asText());
                assertThrows(IllegalStateException.class,()->repo.traiter(e,Session.Role.APPRENANT,desktopObsolete));
                // Ni une sauvegarde ni une soumission obsolète ne doivent écraser le mobile.
                assertThrows(IllegalStateException.class,()->repo.traiter(e,Session.Role.APPRENANT,desktopObsolete.deepCopy().put("action","soumettre")));
                JsonNode relu=repo.traiter(e,Session.Role.APPRENANT,d("commencer").put("niveau",niveau).put("langage","python").put("rang",1));
                assertEquals("Réponse mobile récente",relu.path("reponses").path(copie.path("questions").path(0).path("id").asText()).asText());

                var invalide = sauvegarde.deepCopy();
                invalide.withObject("reponses").put("question-inconnue", "Réponse");
                assertThrows(IllegalArgumentException.class, () -> repo.traiter(e, Session.Role.APPRENANT, invalide));
                assertThrows(IllegalArgumentException.class, () -> repo.traiter(e,Session.Role.APPRENANT,soumission));
                assertTrue(repo.evaluationEnCours(eleve));
                soumission.withObject("reponses").put(copie.path("questions").path(0).path("id").asText(), "   ");
                assertThrows(IllegalArgumentException.class, () -> repo.traiter(e,Session.Role.APPRENANT,soumission));
                soumission.putObject("reponses").put(copie.path("questions").path(0).path("id").asText(),"Une variable associe un nom à une valeur.");
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,soumission));
                repo.traiter(eleve,Session.Role.APPRENANT,soumission);assertFalse(repo.evaluationEnCours(eleve));
                assertThrows(IllegalStateException.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,d("publier-niveau").put("niveau",premier)));
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(e,Session.Role.APPRENANT,soumission));
                var brouillon=d("corriger").put("id",id).put("note",15).put("commentaire","Bonne explication.").put("valide",true);
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(a,Session.Role.ENSEIGNANT,brouillon));
                assertThrows(IllegalArgumentException.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,
                        brouillon.deepCopy().put("action", "publier").put("note",11)));
                var partiel = d("corriger").put("id", id).putNull("note")
                        .put("commentaire", "Commentaire en cours").put("valide", false);
                repo.traiter(p, Session.Role.ENSEIGNANT, partiel);
                JsonNode sauvegardeProf = repo.traiter(p, Session.Role.ENSEIGNANT, d("copies")).path(0);
                assertTrue(sauvegardeProf.path("note_brouillon").isNull());
                assertEquals("Commentaire en cours", sauvegardeProf.path("commentaire_brouillon").asText());
                JsonNode avantPublication = repo.traiter(e, Session.Role.APPRENANT, d("copies")).path(0);
                assertTrue(avantPublication.path("commentaire").isNull());
                assertFalse(avantPublication.has("commentaire_brouillon"));
                assertThrows(IllegalArgumentException.class, () -> repo.traiter(p, Session.Role.ENSEIGNANT,
                        partiel.deepCopy().put("action", "publier")));
                repo.traiter(prof,Session.Role.ENSEIGNANT,brouillon);
                JsonNode attente=repo.traiter(eleve,Session.Role.APPRENANT,d("copies")).path(0);
                assertTrue(attente.path("note").isNull());assertFalse(attente.has("note_brouillon"));assertTrue(attente.path("commentaire").isNull());
                assertEquals(0,repo.traiter(autre,Session.Role.ENSEIGNANT,d("copies")).size());
                var publication=brouillon.deepCopy().put("action","publier");
                repo.traiter(prof,Session.Role.ENSEIGNANT,publication);
                JsonNode decision=repo.traiter(eleve,Session.Role.APPRENANT,d("copies")).path(0);
                assertEquals(15,decision.path("note").asInt());assertTrue(decision.path("valide").asBoolean());
                assertEquals("CORRIGEE",decision.path("statut").asText());
                JsonNode progression=repo.traiter(eleve,Session.Role.APPRENANT,d("niveaux").put("langage","python"));
                boolean suivantOuvert=false;
                for(JsonNode n:progression)if(n.path("id").asLong()==niveauSuivant)suivantOuvert="EN_COURS".equals(n.path("etat").asText());
                assertTrue(suivantOuvert);
                assertThrows(PostgresPedagogieRepository.AccesRefuse.class,() -> repo.traiter(p,Session.Role.ENSEIGNANT,publication));
                assertEquals("VALIDE",repo.traiter(eleve,Session.Role.APPRENANT,d("niveaux").put("langage","python"))
                        .findParents("etat").stream().filter(n -> n.path("id").asLong()==niveau).findFirst().orElseThrow().path("etat").asText());
                // Après correction de l'ancienne copie, bascule vers les seuls niveaux publiés du professeur.
                repo.traiter(prof,Session.Role.ENSEIGNANT,d("publier-niveau").put("niveau",premier));
                repo.traiter(prof,Session.Role.ENSEIGNANT,d("publier-niveau").put("niveau",deuxieme));
                var visibles=repo.traiter(eleve,Session.Role.APPRENANT,d("niveaux").put("langage","python"));
                assertEquals(2,visibles.size());assertEquals(premier,visibles.path(0).path("id").asLong());
                assertEquals("VERROUILLE",visibles.path(1).path("etat").asText());
                assertEquals(15,repo.traiter(eleve,Session.Role.APPRENANT,d("copies")).path(0).path("note").asInt());
                assertThrows(IllegalArgumentException.class,() -> repo.traiter(e,Session.Role.APPRENANT,d("contenus").put("niveau",etranger).put("langage","python")));
                assertThrows(IllegalArgumentException.class,() -> repo.traiter(e,Session.Role.APPRENANT,d("commencer").put("niveau",niveau).put("langage","python").put("rang",1)));
                var nouvelle=repo.traiter(eleve,Session.Role.APPRENANT,d("commencer").put("niveau",premier).put("langage","python").put("rang",1));
                var reponse=d("soumettre").put("id",nouvelle.path("id").asLong()).put("code","x=1");
                reponse.putObject("reponses").put(nouvelle.path("questions").path(0).path("id").asText(),"Une valeur nommée.");
                repo.traiter(eleve,Session.Role.APPRENANT,reponse);
                repo.traiter(prof,Session.Role.ENSEIGNANT,d("publier").put("id",nouvelle.path("id").asLong()).put("note",16).put("commentaire","Validé").put("valide",true));
                assertEquals("EN_COURS",repo.traiter(eleve,Session.Role.APPRENANT,d("niveaux").put("langage","python")).path(1).path("etat").asText());
            } finally {
                // Ordre FK explicite : les fixtures ne touchent aucun compte existant.
                try(var p=c.prepareStatement("DELETE FROM tentatives WHERE apprenant_id=?")){p.setLong(1,eleve);p.executeUpdate();}
                try(var p=c.prepareStatement("DELETE FROM demandes_inscription WHERE apprenant_id=?")){p.setLong(1,eleve);p.executeUpdate();}
                try(var p=c.prepareStatement("DELETE FROM offres_enseignants WHERE enseignant_id IN (?,?)")){p.setLong(1,prof);p.setLong(2,autre);p.executeUpdate();}
                try(var p=c.prepareStatement("DELETE FROM affectations_pedagogiques WHERE apprenant_id=?")){p.setLong(1,eleve);p.executeUpdate();}
                try(var p=c.prepareStatement("DELETE FROM parcours WHERE id=?")){p.setLong(1,parcours);p.executeUpdate();}
                try(var p=c.prepareStatement("DELETE FROM parcours WHERE id IN (SELECT parcours_id FROM parcours_enseignants WHERE enseignant_id IN (?,?))")){p.setLong(1,prof);p.setLong(2,autre);p.executeUpdate();}
                for(long id:new long[]{admin,prof,autre,eleve}){
                    try(var p=c.prepareStatement("DELETE FROM journal_audit WHERE acteur_id=?")){p.setLong(1,id);p.executeUpdate();}
                    try(var p=c.prepareStatement("DELETE FROM utilisateurs WHERE id=?")){p.setLong(1,id);p.executeUpdate();}
                }
            }
        }
    }
}
