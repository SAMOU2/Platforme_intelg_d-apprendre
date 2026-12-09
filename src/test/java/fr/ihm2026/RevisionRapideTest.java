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
                    assertTrue(item.path("correcte").isIntegralNumber());
                    assertTrue(item.path("correcte").asInt()>=0 && item.path("correcte").asInt()<4);
                    Set<String> options=new HashSet<>();for(var option:item.path("propositions"))assertTrue(options.add(option.asText()));
                }
            }
            for(String langue:List.of("python","java","cpp"))for(String type:List.of("QCM","PRATIQUE","THEORIQUE"))assertEquals(6,comptes.get(langue+":"+type).intValue());
        }
    }
}
