-- HU-013, vários administradores: a sessão guarda o usuário que entrou, para a confirmação
-- devolver o nome certo. Sessões abertas antes desta coluna ficam sem usuário e são
-- atribuídas à conta principal (ADMIN_USUARIO).
ALTER TABLE sessao_admin ADD COLUMN usuario VARCHAR(60);
