package br.uece.extensao.redacao.history;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController
@RequestMapping("/api/historico")
public class HistoricoController {
    private final HistoricoService service;
    public HistoricoController(HistoricoService service){this.service=service;}
    @GetMapping
    public HistoricoService.Pagina listar(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int pagina){
        return service.listar(Long.valueOf(jwt.getSubject()),pagina);
    }
    @GetMapping("/{id}")
    public HistoricoService.Detalhe detalhe(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id){
        return service.detalhe(Long.valueOf(jwt.getSubject()),id);
    }
}
