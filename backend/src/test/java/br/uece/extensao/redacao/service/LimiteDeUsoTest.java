package br.uece.extensao.redacao.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import br.uece.extensao.redacao.exception.LimiteExcedidoException;

class LimiteDeUsoTest {

    /** Relógio que o teste adianta à mão. */
    static final class RelogioManual extends Clock {
        private Instant agora;

        RelogioManual(Instant inicio) {
            this.agora = inicio;
        }

        void avancar(Duration duracao) {
            agora = agora.plus(duracao);
        }

        @Override
        public Instant instant() {
            return agora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    // 15h00 em Brasília (18h00 UTC)
    private final RelogioManual relogio = new RelogioManual(Instant.parse("2026-11-22T18:00:00Z"));

    @Test
    void bloqueiaOIpQuePassaDoLimiteEInformaQuantoFaltaEsperar() {
        LimiteDeUso limite = new LimiteDeUso(2, 100, relogio);
        limite.registrar("1.1.1.1");
        relogio.avancar(Duration.ofMinutes(20));
        limite.registrar("1.1.1.1");

        LimiteExcedidoException erro = assertThrows(LimiteExcedidoException.class, () -> limite.registrar("1.1.1.1"));
        assertEquals("Você atingiu o limite de 2 avaliações por hora. Tente de novo em 40 minutos.", erro.getMessage());
        assertDoesNotThrow(() -> limite.registrar("2.2.2.2"));
    }

    @Test
    void liberaOIpQuandoOUsoMaisAntigoSaiDaJanelaDeUmaHora() {
        LimiteDeUso limite = new LimiteDeUso(1, 100, relogio);
        limite.registrar("1.1.1.1");
        relogio.avancar(Duration.ofMinutes(59));
        assertThrows(LimiteExcedidoException.class, () -> limite.registrar("1.1.1.1"));

        relogio.avancar(Duration.ofMinutes(1));
        assertDoesNotThrow(() -> limite.registrar("1.1.1.1"));
    }

    @Test
    void limiteDiarioSomaTodosOsIpsEZeraAMeiaNoiteDeBrasilia() {
        LimiteDeUso limite = new LimiteDeUso(10, 2, relogio);
        limite.registrar("1.1.1.1");
        limite.registrar("2.2.2.2");

        LimiteExcedidoException erro = assertThrows(LimiteExcedidoException.class, () -> limite.registrar("3.3.3.3"));
        assertEquals("O corretor atingiu o limite de avaliações de hoje. Tente de novo amanhã.", erro.getMessage());

        // 23h59 em Brasília: ainda é o mesmo dia
        relogio.avancar(Duration.ofHours(8).plusMinutes(59));
        assertThrows(LimiteExcedidoException.class, () -> limite.registrar("3.3.3.3"));

        // 00h00 em Brasília
        relogio.avancar(Duration.ofMinutes(1));
        assertDoesNotThrow(() -> limite.registrar("3.3.3.3"));
    }

    @Test
    void devolverDesfazORegistro() {
        LimiteDeUso limite = new LimiteDeUso(1, 1, relogio);
        limite.registrar("1.1.1.1");
        limite.devolver("1.1.1.1");

        assertDoesNotThrow(() -> limite.registrar("1.1.1.1"));
    }

    @Test
    void limiteZeroDesligaAVerificacao() {
        LimiteDeUso limite = new LimiteDeUso(0, 0, relogio);
        for (int i = 0; i < 50; i++) {
            limite.registrar("1.1.1.1");
        }
    }
}
