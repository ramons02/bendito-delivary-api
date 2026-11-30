# Changelog

Segue o versionamento semântico `vMAJOR.MINOR.PATCH`, como define o Artigo X da constituição. A tag é criada sobre `main` depois da publicação e a pedido do responsável.

## Não lançado

### Adicionado
* Esteira de testes no GitHub Actions: roda os testes unitários e de integração a cada pedido de merge e a cada envio para `main` ou `dev`.

## v0.1.0 (2026-11-30)

### Corrigido
* A resposta de erro interno não expõe mais a mensagem da exceção ao cliente: devolve texto fixo e registra o detalhe no log do servidor.

### Adicionado
* Esqueleto da API em Java 25 com Spring Boot 4.1, na arquitetura `core` e `business`.
* Módulo de cardápio de itens: listar, buscar, criar, alterar e inativar ou reativar, com nome único sem diferenciar maiúsculas de minúsculas.
* Migration inicial da tabela de itens do cardápio, aplicada pelo Flyway.
* Configuração por variáveis de ambiente, inclusive as origens permitidas do front-end.
* Testes unitários, de integração com PostgreSQL real em container e de CORS.
