package br.uece.extensao.redacao.history;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
public interface RedacaoRepository extends JpaRepository<RedacaoAvaliada,Long> {
    interface Resumo {
        Long getId();
        String getTema();
        int getNotaTotal();
        java.time.Instant getAvaliadoEm();
    }
    Page<Resumo> findByUsuarioId(Long usuarioId, Pageable pageable);
    Optional<RedacaoAvaliada> findByIdAndUsuarioId(Long id,Long usuarioId);
}
