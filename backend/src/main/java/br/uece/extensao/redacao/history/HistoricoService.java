package br.uece.extensao.redacao.history;
import br.uece.extensao.redacao.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.List;

@Service
public class HistoricoService {
    private final RedacaoRepository repository;
    private final JsonMapper json;
    public HistoricoService(RedacaoRepository repository,JsonMapper json){this.repository=repository;this.json=json;}
    public record Resumo(Long id,String tema,int notaTotal,Instant avaliadoEm){}
    public record Pagina(List<Resumo> itens,int pagina,boolean temProxima){}
    public record Detalhe(Long id,String tema,String texto,AvaliacaoResponse avaliacao){}
    public void salvar(Long usuario,AvaliacaoRequest request,AvaliacaoResponse resultado){
        repository.saveAndFlush(new RedacaoAvaliada(usuario,request.tema().strip(),request.texto().strip(),
            json.writeValueAsString(resultado),resultado.notaTotal(),resultado.avaliadoEm()));
    }
    public Pagina listar(Long usuario,int pagina){
        if(pagina<0 || pagina>10000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var dados=repository.findByUsuarioId(usuario,PageRequest.of(pagina,10,Sort.by(Sort.Direction.DESC,"avaliadoEm","id")));
        return new Pagina(dados.map(r->new Resumo(r.getId(),r.getTema(),r.getNotaTotal(),r.getAvaliadoEm())).getContent(),pagina,dados.hasNext());
    }
    public Detalhe detalhe(Long usuario,Long id){
        var r=repository.findByIdAndUsuarioId(id,usuario).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new Detalhe(r.getId(),r.getTema(),r.getTexto(),json.readValue(r.getResultadoJson(),AvaliacaoResponse.class));
    }
}
