package br.uece.extensao.redacao.ia;

import java.io.IOException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import br.uece.extensao.redacao.config.OpenAiProperties;
import br.uece.extensao.redacao.exception.IAIndisponivelException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Agente avaliador que usa a API de Chat Completions da OpenAI com
 * saída estruturada (JSON Schema estrito).
 */
@Component
public class OpenAiAvaliador implements AvaliadorIA {

    private static final Logger log = LoggerFactory.getLogger(OpenAiAvaliador.class);
    private static final int MAX_TENTATIVAS = 2;
    private static final Duration ESPERA_ENTRE_TENTATIVAS = Duration.ofSeconds(2);

    private final OpenAiProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;
    private final String promptSistema;
    private final Map<String, Object> schemaAvaliacao;
    private final MonitorConsumoIA monitor;
    private final int maxCompletionTokens;

    public OpenAiAvaliador(OpenAiProperties properties, JsonMapper jsonMapper) {
        this(properties, jsonMapper, new MonitorConsumoIA("", "", "", ""), 8192);
    }

    @Autowired
    public OpenAiAvaliador(OpenAiProperties properties, JsonMapper jsonMapper, MonitorConsumoIA monitor,
            @Value("${openai.max-completion-tokens:8192}") int maxCompletionTokens) {
        if (maxCompletionTokens <= 0) throw new IllegalArgumentException("max-completion-tokens deve ser positivo");
        this.monitor = monitor;
        this.maxCompletionTokens = maxCompletionTokens;
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.promptSistema = lerRecurso("ia/prompt-sistema.txt");
        this.schemaAvaliacao = lerSchema("ia/schema-avaliacao.json");

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        requestFactory.setReadTimeout(properties.timeout());

        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey())
                .build();
    }

    @Override
    public AvaliacaoIA avaliar(String tema, String texto) {
        if (!properties.chaveConfigurada()) {
            throw new IAIndisponivelException(
                    "A chave da OpenAI não foi configurada. Defina a variável de ambiente OPENAI_API_KEY e reinicie o backend.");
        }

        Map<String, Object> corpo = Map.of(
                "model", properties.model(),
                "max_completion_tokens", maxCompletionTokens,
                "messages", List.of(
                        Map.of("role", "system", "content", promptSistema),
                        Map.of("role", "user", "content", montarMensagemUsuario(tema, texto))),
                "response_format", Map.of(
                        "type", "json_schema",
                        "json_schema", Map.of(
                                "name", "avaliacao_redacao_enem",
                                "strict", true,
                                "schema", schemaAvaliacao)));

        long inicio = System.nanoTime();
        boolean sucesso = false;
        try {
            RespostaChat resposta = chamar(corpo);
            monitor.registrar(properties.model(), resposta == null ? null : resposta.usage());
            var avaliacao = extrairAvaliacao(resposta);
            sucesso = true;
            return avaliacao;
        } finally {
            log.info("ai_quality model={} success={} latency_ms={}", properties.model(), sucesso,
                    java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-inicio));
        }
    }

    /** Envia a requisição, repetindo uma vez se a OpenAI estiver momentaneamente instável (HTTP 5xx). */
    private RespostaChat chamar(Map<String, Object> corpo) {
        for (int tentativa = 1; ; tentativa++) {
            try {
                return restClient.post()
                        .uri("/chat/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(corpo)
                        .retrieve()
                        .body(RespostaChat.class);
            } catch (RestClientResponseException e) {
                log.error("OpenAI respondeu {} (tentativa {}); consumo desconhecido", e.getStatusCode(), tentativa);
                if (e.getStatusCode().is5xxServerError() && tentativa < MAX_TENTATIVAS) {
                    aguardar(ESPERA_ENTRE_TENTATIVAS);
                    continue;
                }
                throw new IAIndisponivelException(mensagemDeErro(e.getStatusCode().value(), e.getResponseBodyAsString()), e);
            } catch (RestClientException e) {
                // Inclui timeouts: repetir faria o estudante esperar o dobro, então falha logo.
                log.error("Falha ao chamar a OpenAI; consumo desconhecido ({})", e.getClass().getSimpleName());
                throw new IAIndisponivelException("Não foi possível contatar o serviço de IA. Tente novamente.", e);
            }
        }
    }

    private static void aguardar(Duration espera) {
        try {
            Thread.sleep(espera);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IAIndisponivelException("A avaliação foi interrompida. Tente novamente.", e);
        }
    }

    private AvaliacaoIA extrairAvaliacao(RespostaChat resposta) {
        if (resposta == null || resposta.choices() == null || resposta.choices().isEmpty()
                || resposta.choices().getFirst().message() == null) {
            throw new IAIndisponivelException("O serviço de IA devolveu uma resposta vazia.");
        }
        Escolha escolha = resposta.choices().getFirst();
        Mensagem mensagem = escolha.message();
        if (mensagem.refusal() != null && !mensagem.refusal().isBlank()) {
            throw new IAIndisponivelException("O modelo se recusou a avaliar o texto: " + mensagem.refusal());
        }
        if ("length".equals(escolha.finishReason())) {
            throw new IAIndisponivelException(
                    "A resposta da IA foi interrompida antes de terminar. Tente novamente em instantes.");
        }
        if (mensagem.content() == null || mensagem.content().isBlank()) {
            throw new IAIndisponivelException("O serviço de IA devolveu uma resposta vazia.");
        }
        try {
            return jsonMapper.readValue(mensagem.content(), AvaliacaoIA.class);
        } catch (JacksonException e) {
            log.error("Resposta da IA fora do formato esperado");
            throw new IAIndisponivelException("O serviço de IA devolveu uma resposta em formato inesperado.", e);
        }
    }

    private static String montarMensagemUsuario(String tema, String texto) {
        return """
                TEMA DA PROPOSTA:
                %s

                REDAÇÃO DO ESTUDANTE (entre as marcações):
                <<<INICIO_REDACAO
                %s
                FIM_REDACAO>>>
                """.formatted(tema.strip(), texto.strip());
    }

    static String mensagemDeErro(int status, String corpoResposta) {
        boolean semCreditos = corpoResposta != null && corpoResposta.contains("insufficient_quota");
        return switch (status) {
            case 401 -> "A chave da OpenAI é inválida. Verifique a variável OPENAI_API_KEY.";
            case 404 -> "O modelo configurado não foi encontrado. Verifique a variável OPENAI_MODEL.";
            case 429 -> semCreditos
                    ? "A conta da OpenAI está sem créditos. Adicione créditos em platform.openai.com e tente de novo."
                    : "Muitas avaliações ao mesmo tempo: o limite de uso da OpenAI foi atingido. Aguarde um minuto e tente de novo.";
            default -> "O serviço de IA retornou um erro (HTTP " + status + "). Tente novamente.";
        };
    }

    private static String lerRecurso(String caminho) {
        try (InputStream in = new ClassPathResource(caminho).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler " + caminho, e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> lerSchema(String caminho) {
        return jsonMapper.readValue(lerRecurso(caminho), Map.class);
    }

    // Apenas os campos usados da resposta de /chat/completions.
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespostaChat(List<Escolha> choices, MonitorConsumoIA.Uso usage) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Escolha(Mensagem message, @JsonProperty("finish_reason") String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Mensagem(String content, String refusal) {
    }
}
