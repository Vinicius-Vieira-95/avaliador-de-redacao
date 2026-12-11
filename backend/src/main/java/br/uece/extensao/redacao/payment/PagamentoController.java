package br.uece.extensao.redacao.payment;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@RestController
@RequestMapping("/api/pagamentos")
public class PagamentoController {
 private final PagamentoService service;private final boolean enabled;private final String secret;
 public PagamentoController(PagamentoService service,@Value("${mercadopago.enabled}") boolean enabled,@Value("${mercadopago.webhook-secret}") String secret){this.service=service;this.enabled=enabled;this.secret=secret;}
 private void verificar(){if(!enabled||secret.isBlank())throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);}
 @PostMapping("/checkout") public PagamentoService.Checkout checkout(@AuthenticationPrincipal Jwt jwt){verificar();return service.checkout(Long.parseLong(jwt.getSubject()));}
 @PostMapping("/webhook") public void webhook(@RequestParam("data.id") String id,@RequestHeader("x-request-id") String request,@RequestHeader("x-signature") String signature){
  verificar();if(!WebhookSignature.valid(secret,id,request,signature))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
  if(!id.matches("[0-9]{1,30}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  service.notificar(id);
 }
}
