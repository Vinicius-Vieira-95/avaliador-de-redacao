package br.uece.extensao.redacao.auth;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AuthThrottleTest {
 @Test void limitaTentativasPorEndereco(){
  var filtro=new AuthThrottle(java.time.Clock.fixed(java.time.Instant.EPOCH,java.time.ZoneOffset.UTC));
  for(int i=0;i<10;i++)assertTrue(filtro.permitir("a"));
  assertFalse(filtro.permitir("a"));assertTrue(filtro.permitir("b"));
 }
}
