package br.uece.extensao.redacao.history;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import java.util.Optional;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class HistoricoServiceTest {
 @Test void impedeAcessoARegistroDeOutroUsuario(){
   var repo=mock(RedacaoRepository.class);
   when(repo.findByIdAndUsuarioId(99L,2L)).thenReturn(Optional.empty());
   var service=new HistoricoService(repo,JsonMapper.builder().build());
   var erro=assertThrows(ResponseStatusException.class,()->service.detalhe(2L,99L));
   assertEquals(404,erro.getStatusCode().value());
   verify(repo).findByIdAndUsuarioId(99L,2L);
 }
 @Test void rejeitaPaginaNegativa(){
   var repo=mock(RedacaoRepository.class);
   var service=new HistoricoService(repo,JsonMapper.builder().build());
   assertThrows(ResponseStatusException.class,()->service.listar(1L,-1));
   verifyNoInteractions(repo);
 }
}
