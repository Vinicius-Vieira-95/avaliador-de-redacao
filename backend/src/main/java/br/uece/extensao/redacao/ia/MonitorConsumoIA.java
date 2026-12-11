package br.uece.extensao.redacao.ia;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import br.uece.extensao.redacao.persistence.ConsumoIARepository;
import br.uece.extensao.redacao.persistence.ConsumoIA;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@Component
public class MonitorConsumoIA {
    private static final Logger log = LoggerFactory.getLogger(MonitorConsumoIA.class);
    private final String modeloTarifado;
    private final BigDecimal entrada, cache, saida;
    private ConsumoIARepository repository;

    @Autowired
    void configurarPersistencia(ConsumoIARepository repository) {
        this.repository = repository;
    }

    public MonitorConsumoIA(
            @Value("${openai.pricing.model:}") String modeloTarifado,
            @Value("${openai.pricing.input-usd-per-million:}") String entrada,
            @Value("${openai.pricing.cached-input-usd-per-million:}") String cache,
            @Value("${openai.pricing.output-usd-per-million:}") String saida) {
        this.modeloTarifado = modeloTarifado;
        this.entrada = tarifa(entrada);
        this.cache = tarifa(cache);
        this.saida = tarifa(saida);
    }

    private static BigDecimal tarifa(String valor) {
        if (valor == null || valor.isBlank()) return null;
        BigDecimal tarifa = new BigDecimal(valor);
        if (tarifa.signum() < 0) throw new IllegalArgumentException("Tarifa negativa");
        return tarifa;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Uso(@JsonProperty("prompt_tokens") Long entrada,
                      @JsonProperty("completion_tokens") Long saida,
                      @JsonProperty("prompt_tokens_details") Detalhes detalhes) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Detalhes(@JsonProperty("cached_tokens") Long cache) {}

    private static long cache(Uso uso) {
        return uso.detalhes() == null || uso.detalhes().cache() == null ? 0 : uso.detalhes().cache();
    }

    private static boolean valido(Uso uso) {
        return uso != null && uso.entrada() != null && uso.saida() != null
                && uso.entrada() >= 0 && uso.saida() >= 0
                && cache(uso) >= 0 && cache(uso) <= uso.entrada();
    }

    Optional<BigDecimal> estimarUsd(String modelo, Uso uso) {
        if (!valido(uso) || !modeloTarifado.equals(modelo) || entrada == null || saida == null
                || (cache(uso) > 0 && cache == null)) return Optional.empty();
        long cached = cache(uso);
        BigDecimal total = entrada.multiply(BigDecimal.valueOf(uso.entrada() - cached))
                .add(saida.multiply(BigDecimal.valueOf(uso.saida())));
        if (cached > 0) total = total.add(cache.multiply(BigDecimal.valueOf(cached)));
        return Optional.of(total.movePointLeft(6));
    }

    private void persistir(ConsumoIA consumo) {
        // Instâncias construídas diretamente nos testes unitários não usam banco.
        if (repository == null) return;
        try {
            repository.saveAndFlush(consumo);
        } catch (org.springframework.dao.DataAccessException e) {
            // A chamada à IA já ocorreu; não induzir uma nova cobrança por falha de telemetria.
            log.error("ai_usage persistence_failed type={}", e.getClass().getSimpleName());
        }
    }

    void registrar(String modelo, Uso uso) {
        if (!valido(uso)) {
            persistir(new ConsumoIA(modelo, null, null, null, null));
            log.warn("ai_usage model={} status=unknown", modelo);
            return;
        }
        persistir(new ConsumoIA(modelo, uso.entrada(), cache(uso), uso.saida(), estimarUsd(modelo, uso).orElse(null)));
        log.info("ai_usage model={} input_tokens={} cached_tokens={} output_tokens={} estimated_usd={}",
                modelo, uso.entrada(), cache(uso), uso.saida(),
                estimarUsd(modelo, uso).map(BigDecimal::toPlainString).orElse("unknown"));
    }
}
