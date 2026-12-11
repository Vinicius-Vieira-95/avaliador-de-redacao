package br.uece.extensao.redacao.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "consumo_ia")
public class ConsumoIA {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String modelo;

    @Column(name = "tokens_entrada")
    private Long tokensEntrada;
    @Column(name = "tokens_cache")
    private Long tokensCache;
    @Column(name = "tokens_saida")
    private Long tokensSaida;
    @Column(name = "custo_usd", precision = 24, scale = 12)
    private BigDecimal custoUsd;
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected ConsumoIA() {}

    public ConsumoIA(String modelo, Long tokensEntrada, Long tokensCache, Long tokensSaida, BigDecimal custoUsd) {
        this.modelo = modelo;
        this.tokensEntrada = tokensEntrada;
        this.tokensCache = tokensCache;
        this.tokensSaida = tokensSaida;
        this.custoUsd = custoUsd;
        this.criadoEm = Instant.now();
    }

    public Long getId() { return id; }
    public String getModelo() { return modelo; }
    public Long getTokensEntrada() { return tokensEntrada; }
    public Long getTokensCache() { return tokensCache; }
    public Long getTokensSaida() { return tokensSaida; }
    public BigDecimal getCustoUsd() { return custoUsd; }
    public Instant getCriadoEm() { return criadoEm; }
}
