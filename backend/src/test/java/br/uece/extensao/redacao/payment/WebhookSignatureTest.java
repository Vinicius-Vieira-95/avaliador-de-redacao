package br.uece.extensao.redacao.payment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
class WebhookSignatureTest {
 @Test void validaERejeitaAlteracao() throws Exception {
  var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec("teste".getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
  var sig="ts=123,v1="+HexFormat.of().formatHex(mac.doFinal("id:42;request-id:req;ts:123;".getBytes(StandardCharsets.UTF_8)));
  assertTrue(WebhookSignature.valid("teste","42","req",sig));
  assertFalse(WebhookSignature.valid("teste","43","req",sig));
  assertFalse(WebhookSignature.valid("","42","req",sig));
 }
}
