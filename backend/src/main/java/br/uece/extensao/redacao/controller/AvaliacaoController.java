package br.uece.extensao.redacao.controller;

import java.util.Map;
import br.uece.extensao.redacao.credits.CreditoService;
import br.uece.extensao.redacao.history.HistoricoService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.uece.extensao.redacao.config.OpenAiProperties;
import br.uece.extensao.redacao.dto.AvaliacaoRequest;
import br.uece.extensao.redacao.dto.AvaliacaoResponse;
import br.uece.extensao.redacao.exception.RedacaoInvalidaException;
import br.uece.extensao.redacao.service.AvaliacaoService;
import br.uece.extensao.redacao.service.LimiteDeUso;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class AvaliacaoController {

    private final AvaliacaoService avaliacaoService;
    private final OpenAiProperties openAiProperties;
    private final LimiteDeUso limiteDeUso;

    public AvaliacaoController(AvaliacaoService avaliacaoService, OpenAiProperties openAiProperties,
            LimiteDeUso limiteDeUso) {
        this.avaliacaoService = avaliacaoService;
        this.openAiProperties = openAiProperties;
        this.limiteDeUso = limiteDeUso;
    }

    private HistoricoService historico;
    private CreditoService creditos;
    @Autowired
    void configurarCreditos(CreditoService creditos){this.creditos=creditos;}

    @Autowired
    void configurarHistorico(HistoricoService historico) { this.historico = historico; }

    @PostMapping("/avaliacoes")
    public AvaliacaoResponse avaliar(@Valid @RequestBody AvaliacaoRequest request, HttpServletRequest http, @AuthenticationPrincipal Jwt jwt) {
        String ip = jwt == null ? ipDoCliente(http) : "usuario:" + jwt.getSubject();
        limiteDeUso.registrar(ip);
        CreditoService.Reserva reserva = null;
        br.uece.extensao.redacao.dto.AvaliacaoResponse resultado;
        try {
            if(creditos!=null) reserva=creditos.reservar(Long.valueOf(jwt.getSubject()));
            resultado = avaliacaoService.avaliar(request);
        } catch (RuntimeException e) {
            if(reserva!=null) creditos.estornar(reserva);
            if(reserva==null || e instanceof RedacaoInvalidaException) limiteDeUso.devolver(ip);
            throw e;
        }
        if(reserva!=null) creditos.confirmar(reserva);
        {
            if (historico != null) {
                try { historico.salvar(Long.valueOf(jwt.getSubject()), request, resultado); }
                catch (org.springframework.dao.DataAccessException e) {
                    org.slf4j.LoggerFactory.getLogger(AvaliacaoController.class).error("essay_history persistence_failed type={}", e.getClass().getSimpleName());
                }
            }
            return resultado;
        }
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "iaConfigurada", openAiProperties.chaveConfigurada(),
                "modelo", openAiProperties.model());
    }

    /**
     * IP de quem fez a requisição. Atrás do proxy da hospedagem (Render e similares), o IP original
     * chega no cabeçalho X-Forwarded-For; o primeiro endereço da lista é o do navegador.
     */
    static String ipDoCliente(HttpServletRequest http) {
        String encaminhado = http.getHeader("X-Forwarded-For");
        if (encaminhado != null && !encaminhado.isBlank()) {
            String primeiro = encaminhado.split(",")[0].strip();
            if (!primeiro.isEmpty()) {
                return primeiro;
            }
        }
        return http.getRemoteAddr();
    }
}
