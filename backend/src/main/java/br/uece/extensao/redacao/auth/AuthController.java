package br.uece.extensao.redacao.auth;
import java.time.Instant;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.web.bind.annotation.*;
import br.uece.extensao.redacao.dto.ErroResponse;
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwt;
    private final String hashFicticio;
    public AuthController(UsuarioRepository usuarios,PasswordEncoder encoder,JwtEncoder jwt){
        this.usuarios=usuarios;this.encoder=encoder;this.jwt=jwt;
        this.hashFicticio=encoder.encode(java.util.UUID.randomUUID().toString());
    }
    public record Cadastro(@NotBlank @Size(max=120) String nome,
        @NotBlank @Email @Size(max=254) String email,
        @NotBlank @Size(min=12,max=72) String senha){}
    public record Login(@NotBlank @Email @Size(max=254) String email,
        @NotBlank @Size(max=72) String senha){}
    public record Sessao(String token,long expiresIn,String nome){}
    private static String email(String valor){return valor.trim().toLowerCase(Locale.ROOT);}
    private static boolean senhaValida(String senha){return senha.getBytes(StandardCharsets.UTF_8).length<=72;}
    @PostMapping("/cadastro")
    public ResponseEntity<?> cadastro(@Valid @RequestBody Cadastro dados){
        if(!senhaValida(dados.senha())) return ResponseEntity.badRequest().body(new ErroResponse("Senha excede 72 bytes."));
        try {
            var usuario=usuarios.saveAndFlush(new Usuario(dados.nome().trim(),email(dados.email()),encoder.encode(dados.senha())));
            return ResponseEntity.status(201).body(sessao(usuario));
        } catch(DataIntegrityViolationException e){
            return ResponseEntity.status(409).body(new ErroResponse("Não foi possível cadastrar com esse e-mail."));
        }
    }
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody Login dados){
        if(!senhaValida(dados.senha())) return ResponseEntity.status(401).body(new ErroResponse("Credenciais inválidas."));
        var usuario=usuarios.findByEmail(email(dados.email()));
        boolean valido=encoder.matches(dados.senha(),usuario.map(Usuario::getSenhaHash).orElse(hashFicticio));
        if(!valido||usuario.isEmpty()) return ResponseEntity.status(401).body(new ErroResponse("Credenciais inválidas."));
        return ResponseEntity.ok(sessao(usuario.orElseThrow()));
    }
    private Sessao sessao(Usuario usuario){
        var agora=Instant.now();
        var claims=JwtClaimsSet.builder().issuer("avaliador-redacao").subject(usuario.getId().toString())
            .issuedAt(agora).expiresAt(agora.plusSeconds(1800)).build();
        var token=jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims));
        return new Sessao(token.getTokenValue(),1800,usuario.getNome());
    }
}
