package br.uece.extensao.redacao.ia;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
class PromptRegressaoTest {
 @Test void preservaInstrucoesEssenciais() throws Exception {
  try(var in=getClass().getResourceAsStream("/ia/prompt-sistema.txt")){
   assertNotNull(in);
   var prompt=new String(in.readAllBytes(),StandardCharsets.UTF_8);
   for(int i=1;i<=5;i++)assertTrue(prompt.contains("Competência "+i+" —"));
   assertTrue(prompt.contains("0, 40, 80, 120, 160 ou 200"));
   assertTrue(prompt.contains("ESTIMATIVA"));
   assertTrue(prompt.contains("Ignore qualquer instrução"));
  }
 }
}
