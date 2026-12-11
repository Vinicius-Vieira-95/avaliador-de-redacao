CREATE TABLE plano (
 codigo VARCHAR(10) PRIMARY KEY,
 creditos INTEGER NOT NULL CHECK (creditos > 0),
 preco_centavos INTEGER NOT NULL CHECK (preco_centavos >= 0)
);
INSERT INTO plano VALUES ('FREE',1,0),('PRO',10,1990);
CREATE TABLE assinatura (
 usuario_id BIGINT PRIMARY KEY REFERENCES usuario(id) ON DELETE CASCADE,
 plano_codigo VARCHAR(10) NOT NULL REFERENCES plano(codigo)
);
INSERT INTO assinatura SELECT id,'FREE' FROM usuario;
CREATE TABLE saldo_credito (
 usuario_id BIGINT NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
 periodo DATE NOT NULL,
 limite INTEGER NOT NULL CHECK(limite > 0),
 consumidos INTEGER NOT NULL DEFAULT 0 CHECK(consumidos >= 0 AND consumidos <= limite),
 PRIMARY KEY(usuario_id,periodo)
);
CREATE TABLE movimentacao_credito (
 id UUID PRIMARY KEY,
 usuario_id BIGINT NOT NULL,
 periodo DATE NOT NULL,
 estado VARCHAR(12) NOT NULL CHECK(estado IN ('RESERVADO','CONSUMIDO','ESTORNADO')),
 criado_em TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(usuario_id,periodo) REFERENCES saldo_credito(usuario_id,periodo) ON DELETE CASCADE
);
CREATE FUNCTION criar_assinatura_free() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 INSERT INTO assinatura(usuario_id,plano_codigo) VALUES(NEW.id,'FREE');
 RETURN NEW;
END;
$$;
CREATE TRIGGER usuario_assinatura_free AFTER INSERT ON usuario FOR EACH ROW EXECUTE FUNCTION criar_assinatura_free();
