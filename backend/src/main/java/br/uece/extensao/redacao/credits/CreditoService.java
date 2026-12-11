package br.uece.extensao.redacao.credits;
import java.time.*;
import java.util.UUID;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class CreditoService {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    public CreditoService(JdbcTemplate jdbc){this(jdbc,Clock.system(ZoneId.of("America/Sao_Paulo")));}
    CreditoService(JdbcTemplate jdbc,Clock clock){this.jdbc=jdbc;this.clock=clock;}
    public record Plano(String codigo,int creditos,int precoCentavos){}
    public record Saldo(String plano,int limite,int disponiveis,LocalDate renovaEm){}
    public record Reserva(UUID id,Long usuario,LocalDate periodo){}
    private LocalDate periodo(){return LocalDate.now(clock).withDayOfMonth(1);}
    public List<Plano> planos(){
        return jdbc.query("SELECT codigo,creditos,preco_centavos FROM plano ORDER BY preco_centavos",
            (r,n)->new Plano(r.getString(1),r.getInt(2),r.getInt(3)));
    }
    private void preparar(Long usuario,LocalDate mes){
        jdbc.update("UPDATE assinatura SET plano_codigo=\'FREE\' WHERE usuario_id=? AND plano_codigo=\'PRO\' AND (pro_ate IS NULL OR pro_ate<=CURRENT_TIMESTAMP)",usuario);
        jdbc.update("UPDATE saldo_credito SET limite=GREATEST(consumidos,1) WHERE usuario_id=? AND periodo=? AND EXISTS(SELECT 1 FROM assinatura WHERE usuario_id=? AND plano_codigo=\'FREE\')",usuario,mes,usuario);
        jdbc.update("""
            INSERT INTO saldo_credito(usuario_id,periodo,limite)
            SELECT a.usuario_id,?,p.creditos FROM assinatura a JOIN plano p ON p.codigo=a.plano_codigo
            WHERE a.usuario_id=? ON CONFLICT(usuario_id,periodo) DO NOTHING
            """,mes,usuario);
    }
    @Transactional
    public Saldo saldo(Long usuario){
        var mes=periodo();preparar(usuario,mes);
        return jdbc.query("""
            SELECT a.plano_codigo,s.limite,s.limite-s.consumidos FROM saldo_credito s
            JOIN assinatura a ON a.usuario_id=s.usuario_id WHERE s.usuario_id=? AND s.periodo=?
            """,(r,n)->new Saldo(r.getString(1),r.getInt(2),r.getInt(3),mes.plusMonths(1)),usuario,mes)
            .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
    @Transactional
    public Reserva reservar(Long usuario){
        var mes=periodo();preparar(usuario,mes);
        int alterados=jdbc.update("""
            UPDATE saldo_credito SET consumidos=consumidos+1
            WHERE usuario_id=? AND periodo=? AND consumidos<limite
            """,usuario,mes);
        if(alterados!=1)throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"Sem créditos disponíveis");
        var id=UUID.randomUUID();
        jdbc.update("INSERT INTO movimentacao_credito(id,usuario_id,periodo,estado) VALUES(?,?,?,'RESERVADO')",id,usuario,mes);
        return new Reserva(id,usuario,mes);
    }
    @Transactional
    public void confirmar(Reserva r){
        jdbc.update("UPDATE movimentacao_credito SET estado='CONSUMIDO' WHERE id=? AND usuario_id=? AND periodo=? AND estado='RESERVADO'",r.id(),r.usuario(),r.periodo());
    }
    @Transactional
    public void estornar(Reserva r){
        int alterados=jdbc.update("UPDATE movimentacao_credito SET estado='ESTORNADO' WHERE id=? AND usuario_id=? AND periodo=? AND estado='RESERVADO'",r.id(),r.usuario(),r.periodo());
        if(alterados==1)jdbc.update("UPDATE saldo_credito SET consumidos=consumidos-1 WHERE usuario_id=? AND periodo=?",r.usuario(),r.periodo());
    }
}
