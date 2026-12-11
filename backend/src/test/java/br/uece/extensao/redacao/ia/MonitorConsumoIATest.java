package br.uece.extensao.redacao.ia;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MonitorConsumoIATest {
    private final MonitorConsumoIA monitor = new MonitorConsumoIA("teste", "2", "0.5", "8");

    @Test
    void calculaSemDuplicarCache() {
        var uso = new MonitorConsumoIA.Uso(1000L, 500L, new MonitorConsumoIA.Detalhes(200L));
        assertEquals(0, new BigDecimal("0.0057").compareTo(monitor.estimarUsd("teste", uso).orElseThrow()));
    }

    @Test
    void aceitaAusenciaDeDetalhesDeCache() {
        var uso = new MonitorConsumoIA.Uso(1000L, 500L, null);
        assertEquals(0, new BigDecimal("0.006").compareTo(monitor.estimarUsd("teste", uso).orElseThrow()));
    }

    @Test
    void naoInventaCusto() {
        assertTrue(monitor.estimarUsd("teste", null).isEmpty());
        assertTrue(monitor.estimarUsd("teste", new MonitorConsumoIA.Uso(10L, 1L, new MonitorConsumoIA.Detalhes(11L))).isEmpty());
        assertTrue(monitor.estimarUsd("outro", new MonitorConsumoIA.Uso(10L, 1L, null)).isEmpty());
        assertTrue(new MonitorConsumoIA("teste", "", "", "").estimarUsd("teste", new MonitorConsumoIA.Uso(10L, 1L, null)).isEmpty());
    }

    @Test
    void rejeitaTarifaNegativa() {
        assertThrows(IllegalArgumentException.class, () -> new MonitorConsumoIA("teste", "-1", "", ""));
    }
}
