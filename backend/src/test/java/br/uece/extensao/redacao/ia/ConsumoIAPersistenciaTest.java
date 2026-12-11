package br.uece.extensao.redacao.ia;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import br.uece.extensao.redacao.persistence.ConsumoIARepository;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
    "openai.pricing.model=teste",
    "openai.pricing.input-usd-per-million=2",
    "openai.pricing.cached-input-usd-per-million=0.5",
    "openai.pricing.output-usd-per-million=8"
})
class ConsumoIAPersistenciaTest {
    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired MonitorConsumoIA monitor;
    @Autowired ConsumoIARepository repository;

    @Test
    void persisteConsumoEValorDesconhecido() {
        repository.deleteAll();
        monitor.registrar("teste", new MonitorConsumoIA.Uso(1000L, 500L, new MonitorConsumoIA.Detalhes(200L)));
        monitor.registrar("teste", null);
        var registros = repository.findAll();
        assertEquals(2, registros.size());
        var conhecido = registros.stream().filter(r -> r.getTokensEntrada() != null).findFirst().orElseThrow();
        assertNotNull(conhecido.getId());
        assertNotNull(conhecido.getCriadoEm());
        assertEquals(1000L, conhecido.getTokensEntrada());
        assertEquals(200L, conhecido.getTokensCache());
        assertEquals(500L, conhecido.getTokensSaida());
        assertEquals(0, new BigDecimal("0.0057").compareTo(conhecido.getCustoUsd()));
        var desconhecido = registros.stream().filter(r -> r.getTokensEntrada() == null).findFirst().orElseThrow();
        assertNull(desconhecido.getCustoUsd());
    }
}
