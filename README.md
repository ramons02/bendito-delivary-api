# Bendito Fogão, API

Back-end do sistema de controle de caixa da marmitaria delivery Bendito Fogão. Expõe a API que o front-end consome e guarda os dados no PostgreSQL.

Este repositório ainda não tem código. Ele foi criado para receber o back-end quando as histórias de usuário forem liberadas para implementação.

## Tecnologia

| Item | Escolha |
|---|---|
| Linguagem | Java 25 |
| Framework | Spring Boot 4.1 |
| Banco de dados | PostgreSQL |
| Build | Maven |

## Arquitetura

Segue o Artigo XII da constituição: pacotes `core` com as abstrações genéricas e `business` com um módulo por entidade, cada módulo com Controller, DTO, Model, Mapper, Repository, Service e Validation. O acesso a dados usa `JdbcTemplate` com SQL explícito, a exclusão é lógica e as migrations do banco são versionadas. O código segue os princípios SOLID.

## Módulos previstos

Os módulos saem das histórias de usuário do repositório de documentação:

* Cardápio de itens
* Pedidos e comanda da cozinha
* Vendas e saídas do caixa
* Painel do dia e fechamento com conferência cega
* Histórico, totais por período e exportação
* Login do administrador

## Testes

Toda implementação ou correção entra com testes, como define o Artigo XI:

* unitários, com JUnit 5 e Mockito
* de regressão, a cada defeito corrigido
* ponta a ponta da API, com PostgreSQL real
* de tela, com Playwright, no repositório do front-end

## Configuração

A aplicação é configurada por variáveis de ambiente. Os nomes e os modelos por ambiente ficam no repositório `bendito-delivary-infra`. Senhas e chaves não são gravadas em nenhum repositório.

## Fluxo de trabalho

* `main` é a produção e `dev` é a homologação.
* Todo trabalho nasce em um ramo próprio a partir de `dev` e chega por pull request. O merge é feito somente pelo responsável do projeto.
* Versões no padrão semântico `vMAJOR.MINOR.PATCH`, com tag sobre `main` e entrada no `CHANGELOG.md`.

## Repositórios do projeto

* [bendito-delivary-documentacao](https://github.com/ramons02/bendito-delivary-documentacao): constituição, histórias de usuário e protótipo
* [bendito-delivary-api](https://github.com/ramons02/bendito-delivary-api): este repositório
* [bendito-delivary-app](https://github.com/ramons02/bendito-delivary-app): front-end em React
* [bendito-delivary-infra](https://github.com/ramons02/bendito-delivary-infra): variáveis de ambiente e configuração dos ambientes
