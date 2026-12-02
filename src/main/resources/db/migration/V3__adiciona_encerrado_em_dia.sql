-- Momento em que o dia foi encerrado. Nulo enquanto o dia está em andamento.
ALTER TABLE dia ADD COLUMN encerrado_em TIMESTAMPTZ;

-- Um dia encerrado precisa ter o momento do encerramento; um dia em andamento
-- precisa tê-lo nulo.
ALTER TABLE dia ADD CONSTRAINT ck_dia_encerrado_em CHECK (
    (estado = 'ENCERRADO' AND encerrado_em IS NOT NULL)
    OR (estado = 'EM_ANDAMENTO' AND encerrado_em IS NULL)
);
