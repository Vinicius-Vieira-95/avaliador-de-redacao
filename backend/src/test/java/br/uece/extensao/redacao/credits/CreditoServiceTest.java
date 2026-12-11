package br.uece.extensao.redacao.credits;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers(disabledWithoutDocker=true)
@SpringBootTest(properties="app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class CreditoServiceTest {
 @Container static final PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:17");
 @DynamicPropertySource static void banco(DynamicPropertyRegistry r){
  r.add("spring.datasource.url",postgres::getJdbcUrl);
  r.add("spring.datasource.username",postgres::getUsername);
  r.add("spring.datasource.password",postgres::getPassword);
 }
 @Autowired CreditoService service;
 @Autowired JdbcTemplate jdbc;
 @Test void reservaConcorrenteEEstornoIdempotente() throws Exception {
  Long id=jdbc.queryForObject("INSERT INTO usuario(nome,email,senha_hash,criado_em) VALUES('Teste',?, 'hash',CURRENT_TIMESTAMP) RETURNING id",Long.class,java.util.UUID.randomUUID()+"@teste.com");
  assertEquals(1,service.saldo(id).disponiveis());
  try(var pool=Executors.newFixedThreadPool(2)){
   Callable<CreditoService.Reserva> tarefa=()->{try{return service.reservar(id);}catch(ResponseStatusException e){assertEquals(402,e.getStatusCode().value());return null;}};
   var a=pool.submit(tarefa);var b=pool.submit(tarefa);
   var x=a.get(15,TimeUnit.SECONDS);var y=b.get(15,TimeUnit.SECONDS);
   assertTrue((x==null) != (y==null));
   var reserva=x==null?y:x;
   assertEquals(0,service.saldo(id).disponiveis());
   service.estornar(reserva);service.estornar(reserva);
   assertEquals(1,service.saldo(id).disponiveis());
   var nova=service.reservar(id);service.confirmar(nova);service.estornar(nova);
   assertEquals(0,service.saldo(id).disponiveis());
  }
 }
}
