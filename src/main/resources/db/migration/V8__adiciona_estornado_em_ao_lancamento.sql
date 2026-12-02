-- HU-007: momento do estorno de um lançamento, no fuso do restaurante.
-- Nulo enquanto o lançamento não foi estornado. A migration não altera dados:
-- todos os lançamentos existentes ficam como não estornados.
ALTER TABLE lancamento ADD COLUMN estornado_em TIMESTAMP WITH TIME ZONE NULL;
