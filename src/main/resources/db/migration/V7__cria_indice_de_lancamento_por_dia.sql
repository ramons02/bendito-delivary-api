-- Índice de lançamento por dia, usado pela soma dos totais do resumo do dia.
-- A V2 já criou um índice com este nome e esta coluna; o IF NOT EXISTS mantém a
-- migration sem efeito nesse caso e garante o índice em qualquer banco.
CREATE INDEX IF NOT EXISTS idx_lancamento_dia ON lancamento (dia_id);
