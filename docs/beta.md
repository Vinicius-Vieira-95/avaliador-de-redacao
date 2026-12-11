# Checklist beta fechado — não autoriza produção

- CI verde e testes PostgreSQL com Docker; revisar falhas e cobertura.
- Configurar JWT_SECRET aleatório, HTTPS, banco privado, backups e restauração.
- Limite de autenticação local por IP de conexão: atrás de proxy pode agrupar usuários; configurar proteção no ingress antes de abrir beta.
- Não ativar MP_ENABLED até homologar assinatura, cancelamento, reembolso, eventos fora de ordem e reconciliação.
- Não liberar cadastro público antes de definir responsável pelo tratamento, contato de privacidade, base legal, retenção, atendimento de direitos e procedimento de exclusão; atenção a menores de idade.
- Dados tratados: nome, email, hash de senha, redações, avaliações e metadados de cobrança. Redações são enviadas ao provedor de IA; informar isso e orientar a não incluir dados pessoais.
- Recuperação de senha, exclusão automatizada, cancelamento e reconciliação de reservas ainda não implementados.
- Testar isolamento de contas, falhas de banco, expiração JWT, concorrência e limites de custo.
- Não usar credenciais de produção em CI. Health não expõe detalhes.
