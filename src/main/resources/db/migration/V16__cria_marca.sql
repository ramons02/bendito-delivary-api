-- HU-024, História 4: a identidade da marca (logo, nome, lema, contatos e cor) deixa de ser
-- fixa no código da tela. Linha única (id = 1), inserida aqui com o padrão do FR-026. Restaurar o
-- padrão regrava esta mesma linha; nenhuma linha é apagada (Artigo XII).
CREATE TABLE marca (
    id                SMALLINT    PRIMARY KEY,
    nome              VARCHAR(40) NOT NULL,
    lema              VARCHAR(80) NOT NULL,
    whatsapp1         VARCHAR(11),
    whatsapp2         VARCHAR(11),
    instagram         VARCHAR(30),
    cor               VARCHAR(10) NOT NULL,
    logo              BYTEA,
    logo_tipo         VARCHAR(10),
    logo_versao       INTEGER     NOT NULL DEFAULT 0,
    data_hora_criacao TIMESTAMP   NOT NULL DEFAULT now(),
    ativo             BOOLEAN     NOT NULL DEFAULT true,
    CONSTRAINT ck_marca_linha_unica CHECK (id = 1),
    CONSTRAINT ck_marca_nome CHECK (nome = btrim(nome) AND char_length(nome) BETWEEN 1 AND 40),
    CONSTRAINT ck_marca_lema CHECK (lema = btrim(lema) AND char_length(lema) BETWEEN 1 AND 80),
    CONSTRAINT ck_marca_whatsapp1 CHECK (whatsapp1 ~ '^[0-9]{10,11}$'),
    CONSTRAINT ck_marca_whatsapp2 CHECK (whatsapp2 ~ '^[0-9]{10,11}$'),
    CONSTRAINT ck_marca_instagram CHECK (instagram ~ '^[a-z0-9._]{1,30}$'),
    CONSTRAINT ck_marca_cor CHECK (cor IN ('LARANJA', 'TOMATE', 'MOSTARDA', 'ERVA', 'CEU', 'GOIABA')),
    CONSTRAINT ck_marca_logo_tamanho CHECK (logo IS NULL OR octet_length(logo) BETWEEN 1 AND 1048576),
    CONSTRAINT ck_marca_logo_tipo CHECK (logo_tipo IN ('image/png', 'image/jpeg', 'image/webp')),
    CONSTRAINT ck_marca_logo_e_tipo CHECK ((logo IS NULL) = (logo_tipo IS NULL)),
    CONSTRAINT ck_marca_logo_versao CHECK (logo_versao >= 0)
);

INSERT INTO marca (id, nome, lema, whatsapp1, whatsapp2, instagram, cor, logo, logo_tipo, logo_versao)
VALUES (1, 'Bendito Fogão', 'Feito no dia, feito com amor!', '62994007655', '62993239352',
        'benditofogaocaseiro2026', 'LARANJA', NULL, NULL, 0);
