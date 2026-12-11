package br.uece.extensao.redacao.payment;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
public final class WebhookSignature {
 public static boolean valid(String secret,String id,String request,String header){
  if(secret==null||secret.isBlank()||id==null||request==null||header==null)return false;
  try {
   String ts=null,v1=null;
   for(String part:header.split(",")){var kv=part.trim().split("=",2);if(kv.length==2){if(kv[0].equals("ts"))ts=kv[1];if(kv[0].equals("v1"))v1=kv[1];}}
   if(ts==null||v1==null||!ts.matches("[0-9]{1,16}"))return false;
   var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
   var manifest="id:"+id.toLowerCase(Locale.ROOT)+";request-id:"+request+";ts:"+ts+";";
   return MessageDigest.isEqual(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)),HexFormat.of().parseHex(v1));
  }catch(Exception e){return false;}
 }
}
