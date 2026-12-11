# Corretor de Redação ENEM — Agente de IA

Protótipo do projeto de **Extensão IV (UECE, 2026.2)** —  Vinicius Vieira Carneiro.

O estudante informa o tema e o texto da redação; o agente devolve uma **estimativa de nota pelas cinco competências do ENEM**, a justificativa de cada nota, os pontos fortes e os **trechos exatos** do texto que precisam de melhoria, com sugestão de reescrita. Os trechos apontados aparecem destacados no próprio texto; clicar num ponto de melhoria leva até ele.

| Parte      | Tecnologia                                              |
|------------|---------------------------------------------------------|
| `backend/`  | Java 25 · Spring Boot 4.1.1 · Gradle 9.8.0 (Kotlin DSL) |
| `frontend/` | Angular 22 (componentes standalone, signals, zoneless)  |
| IA         | OpenAI Chat Completions com JSON Schema estrito          |

## Requisitos

- **JDK 25** — se não estiver instalado, o Gradle baixa automaticamente (plugin foojay). Para rodar o próprio Gradle basta qualquer JDK 17+.
- **Node.js 22.22.3+ ou 24.15+** (exigência do Angular CLI 22)
- Uma chave da API da OpenAI (https://platform.openai.com/api-keys) com créditos

## Como executar (desenvolvimento)

Abra dois terminais.

**1. Backend** (porta 8080)

A chave da OpenAI pode ficar num arquivo local, para não precisar defini-la a cada terminal:

```bash
cd backend
cp application-local.properties.example application-local.properties   # Windows: copy
# edite application-local.properties e preencha OPENAI_API_KEY
./gradlew bootRun
```

O `application-local.properties` está no `.gitignore` e fica fora de `src/main/resources`, então nunca vai para o Git nem para o `.jar`. **Nunca coloque a chave em `application.properties`.**

Ou, se preferir, defina a variável de ambiente (ela tem prioridade sobre o arquivo):

Linux / macOS:
```bash
cd backend
export OPENAI_API_KEY="sk-..."
./gradlew bootRun
```

Windows (PowerShell):
```powershell
cd backend
$env:OPENAI_API_KEY="sk-..."
.\gradlew.bat bootRun
```

**2. Frontend** (porta 4200)

```bash
cd frontend
npm install
npm start
```

Abra http://localhost:4200. O `ng serve` repassa as chamadas `/api` para o backend (`frontend/proxy.conf.json`). O link **"usar redação de exemplo"** preenche um tema e um texto para demonstração.

### Configuração do backend

| Variável          | Padrão                       | Descrição                                   |
|-------------------|------------------------------|---------------------------------------------|
| `OPENAI_API_KEY`  | —                            | Chave da OpenAI (obrigatória)               |
| `OPENAI_MODEL`    | `gpt-5-mini`                 | Modelo usado na correção                    |
| `OPENAI_BASE_URL` | `https://api.openai.com/v1`  | URL base da API                             |
| `CORS_ORIGENS`    | `http://localhost:4200`      | Origens do front autorizadas (vírgula)      |
| `PORT`            | `8080`                       | Porta HTTP (o Render define sozinho)        |
| `LIMITE_POR_IP_HORA` | `1`                       | Avaliações por hora para cada IP (0 desliga) |
| `LIMITE_TOTAL_DIA`   | `5`                       | Avaliações por dia somando todos (0 desliga) |

Limites de tamanho do texto e timeout ficam em `backend/src/main/resources/application.properties`.

## Testes

```bash
cd backend && ./gradlew test        # JUnit 5 — usa um avaliador falso, não gasta créditos
cd frontend && npm test -- --watch=false   # Vitest
```

## Build de produção

O `Dockerfile` na raiz gera uma imagem única: compila o Angular, coloca o resultado dentro do `.jar` do Spring Boot (em `static/`) e roda tudo numa porta só. Front e API ficam na mesma URL, sem CORS.

```bash
docker build -t corretor-enem .
docker run -p 8080:10000 -e PORT=10000 -e OPENAI_API_KEY=sk-... corretor-enem
# abra http://localhost:8080
```

Sem Docker, separadamente:

```bash
cd backend && ./gradlew bootJar     # gera build/libs/app.jar
cd frontend && npm run build        # gera dist/frontend/browser
```

## Publicar na web (Render)

1. **Limite de gasto na OpenAI.** Em platform.openai.com, defina um limite mensal de gasto para a chave do projeto. É a proteção definitiva dos créditos; os limites da aplicação (`LIMITE_POR_IP_HORA`, `LIMITE_TOTAL_DIA`) zeram quando ela reinicia.
2. **Conta no Render.** Crie em render.com, entrando com a conta do GitHub.
3. **Novo serviço.** *New → Web Service*, escolha este repositório. Confirme *Language: Docker* (o Render acha o `Dockerfile` da raiz), *Branch: main* e *Instance Type: Free*.
4. **Variáveis de ambiente.** Em *Environment Variables*, adicione `OPENAI_API_KEY` com a chave. Não defina `PORT`: o Render já faz isso.
5. **Health check.** Em *Advanced → Health Check Path*, coloque `/api/status`.
6. **Deploy.** Clique em *Deploy Web Service*. O primeiro build leva alguns minutos; nos logs, espere a linha `Started AvaliadorRedacaoApplication`.
7. **Teste.** Abra a URL `https://<nome-do-serviço>.onrender.com` e avalie a redação de exemplo.

A cada `git push` na `main`, o Render refaz o deploy sozinho. No plano gratuito o serviço dorme depois de 15 minutos sem acesso e leva cerca de um minuto para acordar: antes de uma apresentação, abra o site alguns minutos antes.

## Arquitetura

```
Angular (localhost:4200)
  FormularioRedacao ─(enviar)─► App ─► AvaliacaoService (HttpClient)
  ResultadoAvaliacao ◄──────────┘            │  POST /api/avaliacoes
    ├─ CartaoCompetencia (×5)                 ▼
    └─ TextoMarcado                 Spring Boot (localhost:8080)
                                      AvaliacaoController
                                        └─ AvaliacaoService ─► AvaliadorIA (interface)
                                             valida tamanho        └─ OpenAiAvaliador
                                             normaliza notas            Chat Completions +
                                             soma nota final            JSON Schema estrito
```

### Backend (`backend/src/main`)

- **`resources/ia/prompt-sistema.txt`** — instruções do agente: rubrica das cinco competências, níveis 0–200, os cinco elementos da proposta de intervenção (agente, ação, modo/meio, efeito, detalhamento), casos de nota zero e formato do retorno pedagógico. É o principal ponto para calibrar a correção após a validação com o público-alvo.
- **`resources/ia/schema-avaliacao.json`** — schema da resposta; com `strict: true`, a OpenAI só pode devolver notas 0, 40, 80, 120, 160 ou 200.
- **`AvaliacaoService`** — não confia cegamente no modelo: exige as cinco competências, ajusta notas fora da escala, zera tudo se a redação for anulada, soma a nota final e confere se cada trecho citado existe no texto.
- **`LocalizadorDeTrechos`** — quando o modelo cita um trecho com pequenas diferenças (aspas tipográficas, espaços, maiúsculas, acento perdido, aspas ou ponto final em volta), encontra o fragmento correspondente e devolve-o como está no texto original, para que o destaque funcione.
- **`OpenAiAvaliador`** — repete a chamada uma vez quando a OpenAI responde 5xx, diferencia "sem créditos" de "limite de requisições" no erro 429 e avisa quando a resposta vem truncada.
- **`TratadorDeErros`** — toda falha, inclusive inesperada, chega ao front no formato `{ "mensagem": ... }`.
- **`LimiteDeUso`** — limita as avaliações por IP (janela móvel de uma hora) e o total do dia (zera à meia-noite de Brasília); acima do limite a API responde `429` com a mensagem para o estudante. Texto recusado por tamanho não conta.
- **`AvaliadorIA`** — interface; trocar de provedor exige só uma nova implementação.

### Frontend (`frontend/src/app`)

- `components/formulario-redacao` — formulário reativo, contadores de palavras e de linhas estimadas (alerta abaixo de 8 ou acima de 30 linhas), validação do tamanho mínimo/máximo antes de enviar e rascunho salvo automaticamente no navegador.
- `components/resultado-avaliacao` — nota total, barras por competência, comentário geral, próximos passos e botão para imprimir/salvar em PDF (a impressão mostra só o resultado).
- `components/cartao-competencia` — justificativa, pontos fortes e pontos de melhoria de uma competência.
- `components/texto-marcado` — a redação com os trechos destacados e numerados.
- `components/variacao-nota` — selo "+40 / −40 / =" que compara a reescrita com a avaliação anterior do mesmo tema.
- `services/avaliacao.service.ts` — chamadas HTTP e tradução das mensagens de erro.
- `utils/redacao.ts` — contagens, limites, numeração dos pontos, segmentação do texto e variação de notas (testadas em `redacao.spec.ts`).
- `utils/armazenamento.ts` — guarda no `localStorage` o rascunho e a última avaliação; ao recarregar a página o resultado continua na tela. Se o navegador bloquear o armazenamento, tudo funciona, só que sem lembrar.

## API

`POST /api/avaliacoes`

```json
{ "tema": "Desafios para o combate à desinformação no Brasil", "texto": "..." }
```

Resposta (resumida):

```json
{
  "notaTotal": 680,
  "anulada": false,
  "competencias": [
    {
      "numero": 5, "nome": "Proposta de intervenção", "nota": 80,
      "justificativa": "...",
      "pontosFortes": ["..."],
      "pontosDeMelhoria": [
        { "trecho": "O governo deve criar campanhas", "trechoEncontrado": true,
          "problema": "Falta o modo/meio e o detalhamento.",
          "sugestao": "Indique como: 'por meio de vídeos curtos veiculados nas redes sociais...'" }
      ]
    }
  ],
  "comentarioGeral": "...",
  "proximosPassos": ["..."],
  "aviso": "Nota estimada por inteligência artificial..."
}
```

`GET /api/status` — informa se a chave está configurada e qual modelo está em uso.

Erros: `400` para entrada inválida (tema vazio, texto curto ou longo demais) e `502` quando a OpenAI falha (chave inválida, sem créditos, timeout). A mensagem vem no campo `mensagem`.

## Limitações conhecidas (para a validação com o público-alvo)

- A nota é uma estimativa; o sistema avisa que não substitui o professor.
- A contagem de linhas é aproximada (cerca de 65 caracteres por linha manuscrita).
- Pequenas diferenças na citação dos trechos são toleradas, mas se o modelo parafrasear o trecho, o ponto de melhoria aparece sem destaque no texto.
- Os limites de tamanho (300 a 6000 caracteres) estão duplicados no front (`utils/redacao.ts`) e no backend (`application.properties`); ao alterar um, altere o outro.
- Não há login nem histórico completo: o navegador guarda só a última avaliação (e a anterior, para comparação).

## Monitoramento de consumo da IA (Sprint 01)

Configure `OPENAI_MAX_COMPLETION_TOKENS` (padrão 8192), `OPENAI_PRICING_MODEL` (mesmo valor de `OPENAI_MODEL`), `OPENAI_INPUT_USD_PER_MILLION`, `OPENAI_CACHED_INPUT_USD_PER_MILLION` e `OPENAI_OUTPUT_USD_PER_MILLION` conforme a tabela vigente do provedor. Tarifas vazias não são tratadas como zero: o custo fica `unknown`.

Cada resposta HTTP bem-sucedida registra `ai_usage` com modelo, tokens de entrada, cache, saída e custo estimado em USD, inclusive quando a avaliação é truncada ou inválida. A fórmula é ((entrada - cache) × tarifa entrada + cache × tarifa cache + saída × tarifa saída) / 1.000.000. Tokens de raciocínio já integram a saída. Ausência de detalhes de cache é estimada como zero cache. Falhas HTTP e timeouts têm consumo desconhecido. Os logs não incluem texto da redação nem corpo de erro do provedor.

O limite de saída não é um teto financeiro mensal. Os valores são estimativas, não faturas; não incluem câmbio, impostos ou chamadas cujo consumo não foi retornado. A Sprint 02 adiciona persistência; a agregação mensal pode ser consultada por SQL. Alertas de orçamento do provedor não garantem bloqueio de gastos. Mantenha os limites de uso da aplicação e acompanhe a fatura.

Os padrões atuais de `LIMITE_POR_IP_HORA` e `LIMITE_TOTAL_DIA` são 1 e 5, respectivamente.

## PostgreSQL e Flyway (Sprint 02)

O backend agora exige PostgreSQL disponível ao iniciar. Antes de fazer deploy da main, provisione o banco e configure DB_URL (URL JDBC, não URL postgres://), DB_USER e DB_PASSWORD. Em produção use TLS conforme o provedor (por exemplo sslmode=require na URL JDBC). Não exponha o banco à internet.

Desenvolvimento local, na raiz do repositório:

```bash
export DB_PASSWORD='escolha-uma-senha-local'
docker compose up -d --wait postgres
cd backend
./gradlew bootRun
```

No PowerShell use `$env:DB_PASSWORD = 'escolha-uma-senha-local'` e `.\\gradlew.bat bootRun`. DB_URL padrão: jdbc:postgresql://localhost:5432/avaliador; DB_USER padrão: avaliador. Se alterar DB_NAME ou DB_PORT no Compose, ajuste DB_URL também. O volume postgres_data preserva os dados. Não execute docker compose down -v se quiser preservá-los.

Flyway executa V1__criar_consumo_ia.sql na inicialização; Hibernate apenas valida o schema. Cada resposta HTTP bem-sucedida da IA gera um registro de consumo, inclusive respostas com uso desconhecido (campos nulos). Falhas HTTP sem usage continuam apenas nos logs. O custo é estimado em USD, com até 12 casas decimais. Falhas de persistência são registradas e não invalidam uma correção já paga; portanto o banco não é um livro financeiro completo. Não são armazenados textos, IPs ou dados de usuários. Ainda não há teto mensal.

```sql
SELECT date_trunc('month', criado_em AT TIME ZONE 'America/Sao_Paulo') AS mes,
       COUNT(*) AS registros, COUNT(custo_usd) AS custos_conhecidos,
       SUM(custo_usd) AS custo_estimado_usd
FROM consumo_ia GROUP BY 1 ORDER BY 1;
```

Execute `cd backend && ./gradlew test`. O teste de integração usa PostgreSQL 17 via Testcontainers e é ignorado sem Docker; os testes unitários não precisam de banco ou créditos da IA. O Dockerfile da aplicação continua válido, mas o container precisa de acesso ao PostgreSQL e das variáveis DB_*; localhost dentro do container não é o host. No Render configure o banco antes de habilitar o deploy desta versão.

## Autenticação (Sprint 03)

Configure JWT_SECRET antes de iniciar o backend: gere 32 bytes aleatórios em Base64 (Ubuntu: `openssl rand -base64 32`; PowerShell: `[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))`). Não versione o segredo; configure-o no ambiente de produção e use HTTPS. A migration V2 cria usuario. POST /api/auth/cadastro recebe nome, email e senha (12 caracteres no mínimo, até 72 bytes UTF-8); POST /api/auth/login recebe email e senha. Ambos retornam token, expiresIn e nome. Envie Authorization: Bearer TOKEN nas rotas protegidas. GET /api/status permanece público. JWT HS256 expira em 30 minutos; logout remove o token da memória do navegador, não revoga tokens já emitidos. Recarregar exige novo login. Rascunho e avaliação locais foram desabilitados para evitar compartilhamento entre contas; histórico será implementado depois. Antes de lançamento público implemente limitação de tentativas de login/cadastro no gateway, verificação de e-mail, recuperação de senha e política de privacidade. Execute testes backend e frontend antes do merge.

## Histórico de redações (Sprint 04)

Flyway V3 cria redacao_avaliada com FK usuario_id e índice de paginação. Correções bem-sucedidas são gravadas com tema, texto, nota, data e resultado JSON. GET /api/historico?pagina=0 retorna até 10 resumos; GET /api/historico/{id} retorna detalhes. Ambos exigem Bearer JWT e usam o subject para filtrar o proprietário, retornando 404 para registros de terceiros. Angular lista e abre avaliações sem chamar a IA novamente. Se o banco falhar após a correção, a resposta continua disponível, mas pode faltar no histórico; a falha é registrada sem texto. Não há gráfico agregado nem exclusão individual nesta etapa. Antes do lançamento, definir retenção, exclusão e política de privacidade (LGPD), backups e proteção de dados. Testar backend e frontend antes do merge.

## Planos e créditos (Sprint 05)

Flyway V4 cria plano, assinatura, saldo_credito e movimentacao_credito. Free (1/mês, R$0) é atribuído a usuários existentes e novos por trigger; Pro (10/mês, R$19,90) ainda não pode ser contratado. GET /api/planos e GET /api/creditos exigem JWT. O saldo é criado sob demanda no primeiro acesso de cada mês civil em America/Sao_Paulo, sem acumular créditos. A reserva usa UPDATE condicional atômico e transação curta, antes da IA; falhas de correção estornam a reserva uma única vez, sucesso confirma. Estorno de mês anterior não aumenta saldo atual. Limites globais e por IP anteriores continuam ativos. Alteração de plano não modifica saldo já criado no mês; integração de pagamento deverá definir política de upgrade e vigência. Não há recuperação automática de reservas abandonadas por queda do processo nem idempotência de requisição HTTP; reconciliar movimentações RESERVADO antes do lançamento. Teste de concorrência usa PostgreSQL via Testcontainers. Execute testes antes do merge.

## Sprint 06 — Mercado Pago (experimental)
Configure MP_ENABLED=true somente em homologação após definir MP_ACCESS_TOKEN, MP_WEBHOOK_SECRET e MP_BACK_URL HTTPS. Configure webhook POST /api/pagamentos/webhook para subscription_authorized_payment exclusivamente. Checkout POST /api/pagamentos/checkout exige JWT. O webhook valida HMAC e consulta fatura, pagamento e assinatura diretamente; apenas pagamento aprovado BRL 19,90 libera Pro. Vigência de um mês a partir da aprovação; saldo civil mantém créditos consumidos. Repetição do evento atualiza o mesmo pagamento. Não habilitar produção antes de validar sandbox, cancelamentos, estornos, eventos fora de ordem, reconciliação de checkout interrompido, expiração e concorrência. Não há cancelamento pelo aplicativo nem recuperação automática de checkout. Testes não executados.

## Sprint 08 — Beta fechado
CI valida backend Java 25 e frontend Node 24. Health: /actuator/health/liveness e /actuator/health/readiness. Autenticação limitada a 10 tentativas por minuto por endereço de conexão, por instância; não confia em X-Forwarded-For. Correções limitadas por usuário autenticado. Pagamentos permanecem desabilitados: homologação, cancelamento, reconciliação, recuperação de senha, exclusão de conta e reservas abandonadas são bloqueadores de lançamento. Consulte docs/beta.md.
