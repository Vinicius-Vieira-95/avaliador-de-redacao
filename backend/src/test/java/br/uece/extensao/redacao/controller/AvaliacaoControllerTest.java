package br.uece.extensao.redacao.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.core.MethodParameter;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.bind.support.WebDataBinderFactory;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import tools.jackson.databind.json.JsonMapper;

import br.uece.extensao.redacao.config.OpenAiProperties;
import br.uece.extensao.redacao.dto.AvaliacaoRequest;
import br.uece.extensao.redacao.exception.IAIndisponivelException;
import br.uece.extensao.redacao.exception.TratadorDeErros;
import br.uece.extensao.redacao.ia.AvaliacaoIA;
import br.uece.extensao.redacao.ia.AvaliacaoIA.CompetenciaIA;
import br.uece.extensao.redacao.ia.AvaliadorIA;
import br.uece.extensao.redacao.service.AvaliacaoService;
import br.uece.extensao.redacao.service.LimiteDeUso;

class AvaliacaoControllerTest {

    private static final String TEXTO = "Um parágrafo argumentativo sobre o tema proposto. ".repeat(10);

    private final JsonMapper json = new JsonMapper();
    private AvaliadorIA avaliadorIA;
    private LimiteDeUso limiteDeUso;
    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        limiteDeUso = new LimiteDeUso(100, 1000);
        avaliadorIA = (tema, texto) -> new AvaliacaoIA(false, "", List.of(
                new CompetenciaIA(1, 160, "j", List.of(), List.of()),
                new CompetenciaIA(2, 120, "j", List.of(), List.of()),
                new CompetenciaIA(3, 120, "j", List.of(), List.of()),
                new CompetenciaIA(4, 160, "j", List.of(), List.of()),
                new CompetenciaIA(5, 80, "j", List.of(), List.of())),
                "geral", List.of("reescreva a conclusão"));
        montar();
    }

    private void montar() {
        AvaliacaoService service = new AvaliacaoService((tema, texto) -> avaliadorIA.avaliar(tema, texto),
                "modelo-teste", 300, 6000);
        OpenAiProperties props = new OpenAiProperties("sk-teste", "modelo-teste", "http://localhost", Duration.ofSeconds(5));
        mockMvc = MockMvcBuilders.standaloneSetup(new AvaliacaoController(service, props, limiteDeUso))
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    public boolean supportsParameter(MethodParameter p) { return p.getParameterType() == Jwt.class; }
                    public Object resolveArgument(MethodParameter p, ModelAndViewContainer m,
                            NativeWebRequest r, WebDataBinderFactory f) {
                        String usuario = r.getHeader("X-Test-User");
                        return Jwt.withTokenValue("test-token").header("alg", "HS256")
                                .subject(usuario == null ? "1" : usuario).build();
                    }
                })
                .setControllerAdvice(new TratadorDeErros())
                .build();
    }

    @Test
    void avaliaRedacaoValida() throws Exception {
        mockMvc.perform(post("/api/avaliacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new AvaliacaoRequest("Tema", TEXTO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notaTotal").value(640))
                .andExpect(jsonPath("$.competencias.length()").value(5))
                .andExpect(jsonPath("$.proximosPassos[0]").value("reescreva a conclusão"));
    }

    @Test
    void recusaTemaEmBranco() throws Exception {
        mockMvc.perform(post("/api/avaliacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new AvaliacaoRequest("", TEXTO))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Informe o tema da redação."));
    }

    @Test
    void devolve502QuandoAIAFalha() throws Exception {
        avaliadorIA = (tema, texto) -> {
            throw new IAIndisponivelException("serviço fora do ar");
        };

        mockMvc.perform(post("/api/avaliacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new AvaliacaoRequest("Tema", TEXTO))))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.mensagem").value("serviço fora do ar"));
    }

    @Test
    void devolveMensagemAmigavelEmErroInesperado() throws Exception {
        avaliadorIA = (tema, texto) -> {
            throw new IllegalStateException("bug interno");
        };

        mockMvc.perform(post("/api/avaliacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new AvaliacaoRequest("Tema", TEXTO))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.mensagem").value("Ocorreu um erro inesperado no servidor. Tente novamente."));
    }

    @Test
    void mantemOStatusDeErrosDoSpring() throws Exception {
        mockMvc.perform(get("/api/avaliacoes"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.mensagem").exists());
    }

    @Test
    void devolve429QuandoOLimitePorUsuarioEhAtingido() throws Exception {
        limiteDeUso = new LimiteDeUso(1, 1000);
        montar();
        String corpo = json.writeValueAsString(new AvaliacaoRequest("Tema", TEXTO));

        mockMvc.perform(post("/api/avaliacoes").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header("X-Forwarded-For", "200.1.1.1, 10.0.0.1"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/avaliacoes").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header("X-Forwarded-For", "200.1.1.1, 10.0.0.2"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.mensagem").value(
                        "Você atingiu o limite de 1 avaliação por hora. Tente de novo em 60 minutos."));
        mockMvc.perform(post("/api/avaliacoes").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header("X-Forwarded-For", "200.2.2.2").header("X-Test-User", "2"))
                .andExpect(status().isOk());
    }

    @Test
    void textoCurtoNaoConsomeOLimite() throws Exception {
        limiteDeUso = new LimiteDeUso(1, 1000);
        montar();

        mockMvc.perform(post("/api/avaliacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new AvaliacaoRequest("Tema", "curto demais"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/avaliacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new AvaliacaoRequest("Tema", TEXTO))))
                .andExpect(status().isOk());
    }

    @Test
    void informaStatusDaIA() throws Exception {
        mockMvc.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iaConfigurada").value(true))
                .andExpect(jsonPath("$.modelo").value("modelo-teste"));
    }
}
