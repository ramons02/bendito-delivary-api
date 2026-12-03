-- HU-008: valores da conferência gravados no encerramento do dia.
-- Os quatro ficam nulos enquanto o dia está em andamento. Um dia encerrado antes
-- desta migration fica com eles nulos, por isso a restrição não os exige no estado
-- ENCERRADO. A migration não altera dados.
ALTER TABLE dia ADD COLUMN troco_inicial NUMERIC(14, 2) NULL;
ALTER TABLE dia ADD COLUMN valor_esperado NUMERIC(14, 2) NULL;
ALTER TABLE dia ADD COLUMN valor_contado NUMERIC(14, 2) NULL;
ALTER TABLE dia ADD COLUMN diferenca NUMERIC(14, 2) NULL;

-- O dia em andamento nunca tem valores de conferência.
ALTER TABLE dia ADD CONSTRAINT ck_dia_conferencia_em_andamento CHECK (
    estado <> 'EM_ANDAMENTO'
    OR (troco_inicial IS NULL AND valor_esperado IS NULL
        AND valor_contado IS NULL AND diferenca IS NULL)
);

-- O troco e o contado, quando informados, ficam entre zero e o teto.
ALTER TABLE dia ADD CONSTRAINT ck_dia_troco_inicial_faixa CHECK (
    troco_inicial IS NULL OR (troco_inicial >= 0 AND troco_inicial <= 999999.99)
);
ALTER TABLE dia ADD CONSTRAINT ck_dia_valor_contado_faixa CHECK (
    valor_contado IS NULL OR (valor_contado >= 0 AND valor_contado <= 999999.99)
);

-- A quebra é sempre o contado menos o esperado.
ALTER TABLE dia ADD CONSTRAINT ck_dia_diferenca CHECK (
    valor_contado IS NULL OR valor_esperado IS NULL OR diferenca IS NULL
    OR diferenca = valor_contado - valor_esperado
);
