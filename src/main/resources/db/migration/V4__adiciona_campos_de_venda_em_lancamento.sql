-- Campos próprios da venda no lançamento. A saída, da HU-005, usa a mesma
-- tabela e deixa canal e forma de pagamento nulos.
ALTER TABLE lancamento
    ADD COLUMN canal           VARCHAR(30),
    ADD COLUMN forma_pagamento VARCHAR(30),
    ADD COLUMN descricao       VARCHAR(80),
    ADD COLUMN origem          VARCHAR(20) NOT NULL DEFAULT 'MANUAL';

-- O horário do lançamento passa a ser gravado com fuso, no fuso do restaurante.
ALTER TABLE lancamento
    ALTER COLUMN registrado_em TYPE TIMESTAMPTZ
        USING registrado_em AT TIME ZONE 'America/Sao_Paulo';

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_valor
        CHECK (valor > 0 AND valor <= 99999.99);

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_canal
        CHECK (canal IS NULL OR canal IN
            ('WHATSAPP_BALCAO', 'TELEFONE', 'IFOOD', 'APP_PROPRIO', 'RAPPI_OUTROS'));

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_forma_pagamento
        CHECK (forma_pagamento IS NULL OR forma_pagamento IN
            ('DINHEIRO', 'PIX', 'CARTAO_CREDITO', 'CARTAO_DEBITO', 'VOUCHER_VR', 'PAGO_ONLINE_APP'));

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_venda_campos
        CHECK (tipo <> 'VENDA' OR (canal IS NOT NULL AND forma_pagamento IS NOT NULL));

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_origem
        CHECK (origem IN ('MANUAL', 'PEDIDO'));

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_descricao
        CHECK (descricao IS NULL OR char_length(descricao) <= 80);

CREATE INDEX idx_lancamento_dia_registrado_em ON lancamento (dia_id, registrado_em);
