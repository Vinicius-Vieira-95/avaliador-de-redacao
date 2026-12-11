package br.uece.extensao.redacao.credits;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.List;
@RestController
@RequestMapping("/api")
public class CreditoController {
    private final CreditoService service;
    public CreditoController(CreditoService service){this.service=service;}
    @GetMapping("/planos")
    public List<CreditoService.Plano> planos(){return service.planos();}
    @GetMapping("/creditos")
    public CreditoService.Saldo saldo(@AuthenticationPrincipal Jwt jwt){return service.saldo(Long.valueOf(jwt.getSubject()));}
}
