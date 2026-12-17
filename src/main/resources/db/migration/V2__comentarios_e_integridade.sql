-- V2: comentarios + integridade de curtidas e autoria.
-- Escrita para ser segura tanto em banco novo (apos V1) quanto em banco que o ddl-auto=update ja
-- tenha alterado parcialmente (por isso os IF NOT EXISTS e os blocos condicionais).

-- 1) Comentarios
CREATE TABLE IF NOT EXISTS tb_comentarios (
    id           uuid         NOT NULL,
    texto        varchar(500) NOT NULL,
    data_criacao timestamp(6) NOT NULL,
    obra_id      uuid         NOT NULL,
    autor_id     uuid         NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_comentario_obra  FOREIGN KEY (obra_id)  REFERENCES tb_obras (id),
    CONSTRAINT fk_comentario_autor FOREIGN KEY (autor_id) REFERENCES tb_usuarios (id)
);

CREATE INDEX IF NOT EXISTS idx_comentario_obra ON tb_comentarios (obra_id, data_criacao);

-- 2) Curtidas: um usuario so pode curtir uma obra uma vez, garantido pelo proprio banco.
--    Antes de criar a chave primaria, limpa linhas nulas e duplicadas que a tabela antiga permitia.
DELETE FROM obra_curtidas WHERE usuario_id IS NULL;

DELETE FROM obra_curtidas a
    USING obra_curtidas b
WHERE a.ctid > b.ctid
  AND a.obra_id = b.obra_id
  AND a.usuario_id = b.usuario_id;

ALTER TABLE obra_curtidas ALTER COLUMN usuario_id SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'obra_curtidas'::regclass AND contype = 'p') THEN
        ALTER TABLE obra_curtidas ADD PRIMARY KEY (obra_id, usuario_id);
    END IF;
END $$;

-- 3) Toda obra precisa de autor. Falha com mensagem clara se existir obra orfa, em vez de adivinhar um dono.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM tb_obras WHERE autor_id IS NULL) THEN
        RAISE EXCEPTION 'Existem obras sem autor (tb_obras.autor_id nulo). Atribua um autor a elas antes de migrar: SELECT id, titulo FROM tb_obras WHERE autor_id IS NULL;';
    END IF;
END $$;

ALTER TABLE tb_obras ALTER COLUMN autor_id SET NOT NULL;
