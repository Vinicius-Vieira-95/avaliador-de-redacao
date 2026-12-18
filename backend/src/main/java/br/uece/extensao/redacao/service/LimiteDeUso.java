package br.uece.extensao.redacao.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import br.uece.extensao.redacao.exception.LimiteExcedidoException;

/**
 * Limita quantas avaliações podem ser feitas, para que o site público não esgote os créditos da OpenAI.
 * <ul>
 * <li>por IP: no máximo N avaliações numa janela móvel de uma hora;</li>
 * <li>total: no máximo M avaliações por dia, somando todos os usuários (zera à meia-noite de Brasília).</li>
 * </ul>
 * Os contadores ficam em memória: zeram quando a aplicação reinicia. A proteção definitiva é o limite
 * de gasto configurado no painel da OpenAI. Um limite configurado como 0 ou negativo é desligado.
 */
@Component
public class LimiteDeUso {

    private static final Duration JANELA_POR_IP = Duration.ofHours(1);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    /** Acima deste número de IPs guardados, os que já não têm uso na última hora são descartados. */
    private static final int LIMPEZA_ACIMA_DE = 5_000;

    private final int porIpPorHora;
    private final int totalPorDia;
    private final Clock relogio;

    private final Map<String, Deque<Instant>> usosPorIp = new HashMap<>();
    private LocalDate diaAtual;
    private int usadasHoje;

    @Autowired
    public LimiteDeUso(
            @Value("${avaliacao.limite.por-ip-por-hora:1}") int porIpPorHora,
            @Value("${avaliacao.limite.total-por-dia:5}") int totalPorDia) {
        this(porIpPorHora, totalPorDia, Clock.systemUTC());
    }

    LimiteDeUso(int porIpPorHora, int totalPorDia, Clock relogio) {
        this.porIpPorHora = porIpPorHora;
        this.totalPorDia = totalPorDia;
        this.relogio = relogio;
    }

    /** Conta uma avaliação para o IP ou lança {@link LimiteExcedidoException} se algum limite foi atingido. */
    public synchronized void registrar(String ip) {
        Instant agora = relogio.instant();
        virarODiaSePreciso(agora);

        Deque<Instant> usos = usosPorIp.computeIfAbsent(ip, chave -> new ArrayDeque<>());
        descartarAntigos(usos, agora);

        if (porIpPorHora > 0 && usos.size() >= porIpPorHora) {
            Duration espera = Duration.between(agora, usos.peekFirst().plus(JANELA_POR_IP));
            String avaliacoes = porIpPorHora == 1 ? "1 avaliação" : porIpPorHora + " avaliações";
            throw new LimiteExcedidoException("Você atingiu o limite de " + avaliacoes
                    + " por hora. Tente de novo em " + minutos(espera) + ".");
        }
        if (totalPorDia > 0 && usadasHoje >= totalPorDia) {
            throw new LimiteExcedidoException(
                    "O corretor atingiu o limite de avaliações de hoje. Tente de novo amanhã.");
        }

        usos.addLast(agora);
        usadasHoje++;
        if (usosPorIp.size() > LIMPEZA_ACIMA_DE) {
            limparIpsInativos(agora);
        }
    }

    /** Desfaz o último registro do IP, para quando a requisição foi recusada antes de chegar à IA. */
    public synchronized void devolver(String ip) {
        Deque<Instant> usos = usosPorIp.get(ip);
        if (usos != null && !usos.isEmpty()) {
            usos.pollLast();
            usadasHoje = Math.max(0, usadasHoje - 1);
        }
    }

    private void virarODiaSePreciso(Instant agora) {
        LocalDate hoje = LocalDate.ofInstant(agora, FUSO);
        if (!hoje.equals(diaAtual)) {
            diaAtual = hoje;
            usadasHoje = 0;
        }
    }

    private static void descartarAntigos(Deque<Instant> usos, Instant agora) {
        Instant limite = agora.minus(JANELA_POR_IP);
        while (!usos.isEmpty() && !usos.peekFirst().isAfter(limite)) {
            usos.pollFirst();
        }
    }

    private void limparIpsInativos(Instant agora) {
        usosPorIp.values().forEach(usos -> descartarAntigos(usos, agora));
        usosPorIp.values().removeIf(Deque::isEmpty);
    }

    private static String minutos(Duration espera) {
        long minutos = Math.max(1, (espera.toSeconds() + 59) / 60);
        return minutos == 1 ? "1 minuto" : minutos + " minutos";
    }
}
