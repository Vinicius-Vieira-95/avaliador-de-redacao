package br.uece.extensao.redacao.auth;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.HashMap;
import java.time.Clock;
public final class AuthThrottle extends OncePerRequestFilter {
 private record Bucket(long minuto,int count){}
 private final HashMap<String,Bucket> buckets=new HashMap<>();
 private final Clock clock;
 public AuthThrottle(){this(Clock.systemUTC());}
 AuthThrottle(Clock clock){this.clock=clock;}
 synchronized boolean permitir(String ip){
  long minuto=clock.millis()/60000;
  buckets.entrySet().removeIf(e->e.getValue().minuto()!=minuto);
  var b=buckets.get(ip);
  if(b==null && buckets.size()>=10000)return false;
  if(b!=null && b.count()>=10)return false;
  buckets.put(ip,new Bucket(minuto,b==null?1:b.count()+1));return true;
 }
 @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws ServletException,IOException{
  String path=req.getServletPath();
  if("POST".equals(req.getMethod()) && ("/api/auth/login".equals(path)||"/api/auth/cadastro".equals(path)) && !permitir(req.getRemoteAddr())){
   res.setStatus(429);res.setHeader("Retry-After","60");return;
  }
  chain.doFilter(req,res);
 }
}
