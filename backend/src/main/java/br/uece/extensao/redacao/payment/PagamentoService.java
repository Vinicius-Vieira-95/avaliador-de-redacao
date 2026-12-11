package br.uece.extensao.redacao.payment;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;
import java.util.UUID;
import java.time.*;
import java.math.BigDecimal;
@Service
public class PagamentoService {
 private final JdbcTemplate jdbc;private final MercadoPagoClient mp;private final TransactionTemplate tx;
 public PagamentoService(JdbcTemplate jdbc,MercadoPagoClient mp,TransactionTemplate tx){this.jdbc=jdbc;this.mp=mp;this.tx=tx;}
 public record Checkout(String url){}
 public Checkout checkout(long usuario){
  var ref=UUID.randomUUID();
  int n=jdbc.update("INSERT INTO assinatura_externa(referencia,usuario_id) VALUES(?,?) ON CONFLICT(usuario_id) DO NOTHING",ref,usuario);
  if(n==0){
   String url=jdbc.queryForObject("SELECT checkout_url FROM assinatura_externa WHERE usuario_id=?",String.class,usuario);
   if(url==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Checkout pendente de reconciliação");
   return new Checkout(url);
  }
  var email=jdbc.queryForObject("SELECT email FROM usuario WHERE id=?",String.class,usuario);
  var result=mp.checkout(ref.toString(),email);
  String url=result.path("init_point").asText(),id=result.path("id").asText();
  var uri=java.net.URI.create(url);
  if(!"https".equals(uri.getScheme())||!"www.mercadopago.com.br".equals(uri.getHost())||id.isBlank())throw new IllegalStateException("Checkout inválido");
  jdbc.update("UPDATE assinatura_externa SET gateway_id=?,checkout_url=?,estado='pending' WHERE referencia=?",id,url,ref);
  return new Checkout(url);
 }
 static boolean aprovado(JsonNode p){
  return "approved".equals(p.path("status").asText())&&"BRL".equals(p.path("currency_id").asText())&&new BigDecimal("19.90").compareTo(p.path("transaction_amount").decimalValue())==0;
 }
 public void notificar(String id){
  var fatura=mp.get("/authorized_payments/{id}",id);
  String assinatura=fatura.path("preapproval_id").asText(), pagamento=fatura.path("payment").path("id").asText();
  if(assinatura.isBlank()||pagamento.isBlank())return;
  var p=mp.get("/v1/payments/{id}",pagamento);
  var a=mp.get("/preapproval/{id}",assinatura);
  UUID ref=UUID.fromString(a.path("external_reference").asText());
  boolean ok=aprovado(p);
  OffsetDateTime data=ok?OffsetDateTime.parse(p.path("date_approved").asText()):null;
  tx.executeWithoutResult(s->{
   var users=jdbc.query("SELECT usuario_id FROM assinatura_externa WHERE referencia=? AND gateway_id=? FOR UPDATE",(r,i)->r.getLong(1),ref,assinatura);
   if(users.isEmpty())return;
   long usuario=users.getFirst();
   jdbc.update("INSERT INTO pagamento_externo(gateway_id,referencia,estado,aprovado_em,valido_ate) VALUES(?,?,?,?,?) ON CONFLICT(gateway_id) DO UPDATE SET estado=EXCLUDED.estado,aprovado_em=EXCLUDED.aprovado_em,valido_ate=EXCLUDED.valido_ate WHERE pagamento_externo.referencia=EXCLUDED.referencia",pagamento,ref,ok?"approved":"invalid_or_unapproved",data,data==null?null:data.plusMonths(1));
   jdbc.update("UPDATE assinatura SET pro_ate=(SELECT MAX(valido_ate) FROM pagamento_externo WHERE referencia=? AND estado='approved') WHERE usuario_id=?",ref,usuario);
   jdbc.update("UPDATE assinatura SET plano_codigo=CASE WHEN pro_ate>CURRENT_TIMESTAMP THEN 'PRO' ELSE 'FREE' END WHERE usuario_id=?",usuario);
   jdbc.update("UPDATE saldo_credito SET limite=GREATEST(consumidos,CASE WHEN (SELECT plano_codigo FROM assinatura WHERE usuario_id=?)='PRO' THEN 10 ELSE 1 END) WHERE usuario_id=? AND periodo=?",usuario,usuario,LocalDate.now(ZoneId.of("America/Sao_Paulo")).withDayOfMonth(1));
  });
 }
}
