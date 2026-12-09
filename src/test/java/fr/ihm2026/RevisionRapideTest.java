package fr.ihm2026;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RevisionRapideTest {
    @Test void catalogueLivreAvecSixExercicesParTypeEtLangue() throws Exception {
        try(var in=getClass().getResourceAsStream("/fr/ihm2026/revision/exercices.json")){
            assertNotNull(in,"Catalogue absent du paquet applicatif");
            var items=new ObjectMapper().readTree(in);assertEquals(54,items.size());
            Map<String,Integer> comptes=new HashMap<>();Set<String> ids=new HashSet<>();
            for(var item:items){
                assertTrue(ids.add(item.path("id").asText()));
                comptes.merge(item.path("langage").asText()+":"+item.path("type").asText(),1,Integer::sum);
                for(String champ:List.of("theme","titre","enonce","corrige"))assertFalse(item.path(champ).asText().isBlank());
                if("QCM".equals(item.path("type").asText())){
                    assertEquals(4,item.path("propositions").size());
                    assertTrue(item.path("correctes").isArray());
                    assertTrue(item.path("correctes").size()>=2);
                    Set<Integer> correctes=new HashSet<>();
                    for(var correcte:item.path("correctes")){
                        assertTrue(correcte.isIntegralNumber());assertTrue(correcte.asInt()>=0&&correcte.asInt()<4);assertTrue(correctes.add(correcte.asInt()));
                    }
                    Set<String> options=new HashSet<>();for(var option:item.path("propositions"))assertTrue(options.add(option.asText()));
                }
            }
            for(String langue:List.of("python","java","cpp"))for(String type:List.of("QCM","PRATIQUE","THEORIQUE"))assertEquals(6,comptes.get(langue+":"+type).intValue());
        }
    }
    @Test void corrigesPratiquesJavaCompilentEtDonnentLesResultatsAttendus(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dossier) throws Exception {
        StringBuilder code=new StringBuilder("public class CorrigesRevision {\n");
        try(var in=getClass().getResourceAsStream("/fr/ihm2026/revision/exercices.json")){
            assertNotNull(in);
            for(var item:new ObjectMapper().readTree(in))if("java".equals(item.path("langage").asText())&&"PRATIQUE".equals(item.path("type").asText()))code.append(item.path("corrige").asText()).append('\n');
        }
        code.append("}");
        var fichier=dossier.resolve("CorrigesRevision.java");java.nio.file.Files.writeString(fichier,code);
        var compilateur=javax.tools.ToolProvider.getSystemJavaCompiler();assertNotNull(compilateur);
        assertEquals(0,compilateur.run(null,null,null,"-encoding","UTF-8","-d",dossier.toString(),fichier.toString()));
        try(var chargeur=new java.net.URLClassLoader(new java.net.URL[]{dossier.toUri().toURL()})){
            Class<?> classe=chargeur.loadClass("CorrigesRevision");
            assertEquals(true,invoquer(classe,"estPair",new Class<?>[]{int.class},4));
            assertEquals(false,invoquer(classe,"estPair",new Class<?>[]{int.class},7));
            assertEquals(10,invoquer(classe,"somme",new Class<?>[]{int.class},4));
            assertEquals(0,invoquer(classe,"somme",new Class<?>[]{int.class},0));
            assertEquals(2,invoquer(classe,"compterPositifs",new Class<?>[]{int[].class},new int[]{-2,0,3,1}));
            assertEquals(3,invoquer(classe,"compter",new Class<?>[]{String.class,char.class},"banana",'a'));
            assertEquals(List.of(3,1),invoquer(classe,"positifs",new Class<?>[]{List.class},List.of(-2,0,3,1)));
            assertEquals(-2,invoquer(classe,"maximum",new Class<?>[]{int[].class},new int[]{-8,-2,-5}));
        }
    }
    private static Object invoquer(Class<?> classe,String nom,Class<?>[] types,Object... arguments) throws Exception {
        var methode=classe.getDeclaredMethod(nom,types);methode.setAccessible(true);return methode.invoke(null,arguments);
    }

}
