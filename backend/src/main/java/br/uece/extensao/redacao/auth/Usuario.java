package br.uece.extensao.redacao.auth;
import jakarta.persistence.*;
import java.time.Instant;
@Entity
@Table(name="usuario")
public class Usuario {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false,length=120) private String nome;
    @Column(nullable=false,length=254,unique=true) private String email;
    @Column(name="senha_hash",nullable=false,length=60) private String senhaHash;
    @Column(name="criado_em",nullable=false) private Instant criadoEm;
    protected Usuario() {}
    public Usuario(String nome,String email,String senhaHash) {
        this.nome=nome; this.email=email; this.senhaHash=senhaHash; this.criadoEm=Instant.now();
    }
    public Long getId(){return id;}
    public String getNome(){return nome;}
    public String getEmail(){return email;}
    public String getSenhaHash(){return senhaHash;}
}
