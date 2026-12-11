package br.uece.extensao.redacao.history;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="redacao_avaliada")
public class RedacaoAvaliada {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(name="usuario_id",nullable=false) private Long usuarioId;
    @Column(nullable=false,length=300) private String tema;
    @Column(nullable=false,columnDefinition="text") private String texto;
    @Column(name="resultado_json",nullable=false,columnDefinition="text") private String resultadoJson;
    @Column(name="nota_total",nullable=false) private int notaTotal;
    @Column(name="avaliado_em",nullable=false) private Instant avaliadoEm;
    protected RedacaoAvaliada(){}
    public RedacaoAvaliada(Long usuarioId,String tema,String texto,String resultadoJson,int notaTotal,Instant avaliadoEm){
        this.usuarioId=usuarioId;this.tema=tema;this.texto=texto;this.resultadoJson=resultadoJson;
        this.notaTotal=notaTotal;this.avaliadoEm=avaliadoEm;
    }
    public Long getId(){return id;}
    public String getTema(){return tema;}
    public String getTexto(){return texto;}
    public String getResultadoJson(){return resultadoJson;}
    public int getNotaTotal(){return notaTotal;}
    public Instant getAvaliadoEm(){return avaliadoEm;}
}
