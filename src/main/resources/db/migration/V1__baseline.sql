-- V1: baseline. Reproduz o schema que o Hibernate (ddl-auto=update) ja tinha criado nos bancos existentes
-- antes da adocao do Flyway. Em bancos que ja existem ele NAO e executado (baseline-on-migrate marca como aplicado);
-- em bancos novos, e ele que cria as tabelas.

CREATE TABLE tb_usuarios (
    id          uuid         NOT NULL,
    login       varchar(255) NOT NULL UNIQUE,
    senha       varchar(255) NOT NULL,
    descricao   TEXT,
    foto_perfil varchar(255),
    role        varchar(255) CHECK (role IN ('ADMIN', 'USER')),
    PRIMARY KEY (id)
);

CREATE TABLE tb_obras (
    id               uuid         NOT NULL,
    titulo           varchar(50)  NOT NULL,
    descricao        TEXT,
    tipo             varchar(255) NOT NULL CHECK (tipo IN ('IMAGEM', 'VIDEO_YOUTUBE', 'AUDIO_SPOTIFY')),
    url_midia        varchar(255),
    data_postagem    date,
    data_atualizacao date,
    ativo            boolean      NOT NULL,
    autor_id         uuid,
    PRIMARY KEY (id)
);

CREATE TABLE obra_midias (
    obra_id uuid NOT NULL,
    url     varchar(255)
);

CREATE TABLE obra_tags (
    obra_id uuid NOT NULL,
    tag     varchar(255)
);

CREATE TABLE obra_curtidas (
    obra_id    uuid NOT NULL,
    usuario_id uuid
);

ALTER TABLE tb_obras
    ADD CONSTRAINT FK7s497h8r94tkvrykye0pac4t4 FOREIGN KEY (autor_id) REFERENCES tb_usuarios;
ALTER TABLE obra_midias
    ADD CONSTRAINT FKsah9oro27u0358owmguupyis2 FOREIGN KEY (obra_id) REFERENCES tb_obras;
ALTER TABLE obra_tags
    ADD CONSTRAINT FKd76he1ii4gibcc8dedhm7iaf FOREIGN KEY (obra_id) REFERENCES tb_obras;
ALTER TABLE obra_curtidas
    ADD CONSTRAINT FK3espus8l5awhveyk3wr7eaxwk FOREIGN KEY (obra_id) REFERENCES tb_obras;
