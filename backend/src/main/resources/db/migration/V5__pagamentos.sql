CREATE TABLE assinatura_externa (
 referencia UUID PRIMARY KEY,
 usuario_id BIGINT NOT NULL UNIQUE REFERENCES usuario(id) ON DELETE CASCADE,
 gateway_id VARCHAR(100) UNIQUE,
 checkout_url TEXT,
 estado VARCHAR(40) NOT NULL DEFAULT 'creating'
);
CREATE TABLE pagamento_externo (
 gateway_id VARCHAR(100) PRIMARY KEY,
 referencia UUID NOT NULL REFERENCES assinatura_externa(referencia) ON DELETE CASCADE,
 estado VARCHAR(40) NOT NULL,
 aprovado_em TIMESTAMP WITH TIME ZONE,
 valido_ate TIMESTAMP WITH TIME ZONE
);
ALTER TABLE assinatura ADD COLUMN pro_ate TIMESTAMP WITH TIME ZONE;
