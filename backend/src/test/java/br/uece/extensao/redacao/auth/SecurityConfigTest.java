package br.uece.extensao.redacao.auth;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
class SecurityConfigTest {
 @Test void rejeitaSegredoCurto(){assertThrows(IllegalStateException.class,()->new SecurityConfig().jwtKey("YQ=="));}
 @Test void validaTokenERejeitaExpirado(){
  var config=new SecurityConfig();
  var key=config.jwtKey("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
  var encoder=config.jwtEncoder(key);var decoder=config.jwtDecoder(key);
  var now=Instant.now();
  var header=JwsHeader.with(MacAlgorithm.HS256).build();
  var claims=JwtClaimsSet.builder().issuer("avaliador-redacao").subject("42").issuedAt(now).expiresAt(now.plusSeconds(1800)).build();
  assertEquals("42",decoder.decode(encoder.encode(JwtEncoderParameters.from(header,claims)).getTokenValue()).getSubject());
  var expired=JwtClaimsSet.builder().issuer("avaliador-redacao").subject("42").issuedAt(now.minusSeconds(3600)).expiresAt(now.minusSeconds(120)).build();
  assertThrows(JwtException.class,()->decoder.decode(encoder.encode(JwtEncoderParameters.from(header,expired)).getTokenValue()));
 }
 @Test void bcryptNaoArmazenaSenhaEmClaro(){
  var encoder=new BCryptPasswordEncoder(12);var hash=encoder.encode("senha-de-teste");
  assertNotEquals("senha-de-teste",hash);assertTrue(encoder.matches("senha-de-teste",hash));assertFalse(encoder.matches("errada",hash));
 }
}
