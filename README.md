# Bendito Fogão, API

Back-end do sistema de controle de caixa da marmitaria delivery Bendito Fogão. Expõe a API que o front-end consome e guarda os dados no PostgreSQL.

A API já tem o cardápio de itens e o dia de caixa em andamento. Os demais módulos entram conforme as histórias de usuário são implementadas.

## Tecnologia

| Item | Escolha |
|---|---|
| Linguagem | Java 25 |
| Framework | Spring Boot 4.1 |
| Banco de dados | PostgreSQL |
| Build | Maven |

## Arquitetura

Segue o Artigo XII da constituição: pacotes `core` com as abstrações genéricas e `business` com um módulo por entidade, cada módulo com Controller, DTO, Model, Mapper, Repository, Service e Validation. O acesso a dados usa `JdbcTemplate` com SQL explícito, a exclusão é lógica e as migrations do banco são versionadas. O código segue os princípios SOLID.

## Módulos

Os módulos saem das histórias de usuário do repositório de documentação. Já feitos:

* Cardápio de itens, em `/api/itens-cardapio`
* Dia de caixa em andamento, sem abertura de caixa, em `/api/v1/dias`

Previstos:

* Encerramento do dia e início do novo dia
* Pedidos e comanda da cozinha
* Vendas e saídas do caixa
* Painel do dia e fechamento com conferência cega
* Histórico, totais por período e exportação
* Login do administrador

## Rodando

Requer Java 25, Maven e, para os testes de integração, Docker em execução.

```bash
mvn verify      # testes unitários e de integração, com PostgreSQL em container
mvn spring-boot:run
```

Para subir a API é preciso definir as variáveis `DB_URL`, `DB_USER`, `DB_PASSWORD` e `CORS_ORIGENS`. As contas do administrador ficam no banco (tabela `conta_admin`) e são mantidas pela tela `Configuração`. As variáveis `ADMIN_USUARIO`, `ADMIN_SENHA_HASH` e `ADMIN_CONTAS_EXTRAS` só criam as contas iniciais, na primeira subida com o banco sem nenhuma conta: nesse caso `ADMIN_USUARIO` e `ADMIN_SENHA_HASH` são obrigatórias, e sem elas, ou com um resumo fora do formato, a API não inicia. Com o banco já com contas, as três são ignoradas e podem ser retiradas. A `ADMIN_SENHA_HASH` e a `ADMIN_CONTAS_EXTRAS` são secretas e guardam o resumo BCrypt da senha, nunca a senha. No desenvolvimento local em `http`, `SESSAO_COOKIE_SEGURO=false` tira o `Secure` do cookie da sessão. O fuso do restaurante vem de `APP_FUSO` e, se não for definido, vale `America/Sao_Paulo`. A lista completa, com `SERVER_PORT` e `TZ`, está em `variaveis.md` no repositório de infra. O banco precisa existir, e as tabelas são criadas pelas migrations ao subir.

## Endpoints do cardápio

| Método | Caminho | O que faz |
|---|---|---|
| GET | `/api/itens-cardapio` | Lista os itens ativos. Com `?inativos=true`, lista todos. |
| GET | `/api/itens-cardapio/{id}` | Busca um item. |
| POST | `/api/itens-cardapio` | Cria um item com `nome` e `preco`. |
| PUT | `/api/itens-cardapio/{id}` | Altera nome e preço. |
| PATCH | `/api/itens-cardapio/{id}/toggle-status` | Inativa ou reativa. Item não é excluído. |

## Endpoints do dia

| Método | Caminho | O que faz |
|---|---|---|
| GET | `/api/v1/dias/atual` | Devolve o dia em andamento e o cria no primeiro acesso, sem etapa de abertura. Traz data e hora de início, estado, aviso de dia iniciado em data anterior e quantidade de lançamentos. |

## Testes

Toda implementação ou correção entra com testes, como define o Artigo XI:

* unitários, com JUnit 5 e Mockito
* de regressão, a cada defeito corrigido
* ponta a ponta da API, com PostgreSQL real
* de tela, com Playwright, no repositório do front-end

A esteira do GitHub Actions, em `.github/workflows/testes-api.yml`, roda `mvn verify` com Java 25 e PostgreSQL em container a cada pedido de merge e a cada envio para `main`.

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
