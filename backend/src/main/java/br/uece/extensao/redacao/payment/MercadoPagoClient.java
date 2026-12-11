package br.uece.extensao.redacao.payment;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import tools.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
@Component
public class MercadoPagoClient {
 private final RestClient http;
 private final String back;
 public MercadoPagoClient(@Value("${mercadopago.access-token}") String token,@Value("${mercadopago.back-url}") String back){
  this.back=back;
  var factory=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
  factory.setReadTimeout(Duration.ofSeconds(20));
  http=RestClient.builder().baseUrl("https://api.mercadopago.com").requestFactory(factory).defaultHeader("Authorization","Bearer "+token).build();
 }
 public JsonNode checkout(String reference,String email){
  if(!back.startsWith("https://"))throw new IllegalStateException("MP_BACK_URL deve usar HTTPS");
  return http.post().uri("/preapproval").body(Map.of("reason","Avaliador de Redação Pro","external_reference",reference,"payer_email",email,"back_url",back,"status","pending","auto_recurring",Map.of("frequency",1,"frequency_type","months","transaction_amount",new java.math.BigDecimal("19.90"),"currency_id","BRL"))).retrieve().body(JsonNode.class);
 }
 public JsonNode get(String path,String id){return http.get().uri(path,id).retrieve().body(JsonNode.class);}
}
