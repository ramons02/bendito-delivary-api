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

A esteira do GitHub Actions, em `.github/workflows/testes-api.yml`, roda `mvn verify` com Java 25 e PostgreSQL em container a cada pedido de merge. No envio para `main` ela é chamada pelo fluxo de publicação da produção, descrito abaixo. Ela também roda `.github/testes/testar-publicar-producao.sh`, que lê o fluxo de publicação como texto e confere a sua forma.

## Imagem e publicação da produção

A homologação não muda: a `dev` segue publicada no Render. A produção sai da `main` e roda numa VPS, atrás de `https://91-90-80-167.sslip.io`.

Cada envio para `main` dispara o fluxo `Publicar a produção`, em `.github/workflows/publicar-producao.yml`, no grupo de concorrência `publicar-producao`: um segundo envio espera o primeiro terminar, sem cancelá-lo. São três jobs, nesta ordem:

1. `testes`: chama o `testes-api.yml` e roda a suíte inteira.
2. `imagem`: constrói o `Dockerfile` deste repositório e publica `ghcr.io/ramons02/bendito-delivary-api` com a marca `sha-<commit>` e o rótulo `org.opencontainers.image.revision`. A imagem segue adiante pelo resumo (`ghcr.io/ramons02/bendito-delivary-api@sha256:<resumo>`), que aparece no resumo da execução.
3. `publicacao`: no environment `producao`, entra por SSH na conta `deploy` da VPS e pede `publicar <imagem>` ao `publicar.sh`. O código de saída dele volta pelo `ssh`: qualquer valor diferente de `0` deixa o fluxo vermelho. A chave e o `known_hosts` ficam em arquivos `600` na pasta temporária do executor e são apagados ao fim, em sucesso ou falha.

O pacote no `ghcr.io` é público, como o repositório, para a VPS baixar a imagem sem senha. Na primeira publicação ele nasce privado: o responsável troca a visibilidade e repete o job `publicacao`.

O environment `producao` aceita só a `main` e não tem revisores: promover para `main` é a aprovação. Os segredos dele, cadastrados só pelo responsável, são `VPS_CHAVE_PUBLICACAO`, `VPS_HOST` e `VPS_KNOWN_HOSTS`. O fluxo os lê por variável de ambiente e nunca os mostra.

O que cada código do `publicar.sh` deixa na VPS:

| Código | Mensagem | Produção |
|---|---|---|
| `0` | `Publicado: <resumo> (commit <commit>).` | Versão nova no ar |
| `1` | erro de execução, por exemplo a imagem não baixou | Versão anterior, nada trocado |
| `2` | `Informe a imagem pelo resumo sha256.` | Nada feito |
| `3` | `O outro sistema não respondeu. Nada foi feito.` | Nada feito |
| `4` | `A versão nova não respondeu. A anterior voltou.` | Versão anterior no ar; migrations novas continuam aplicadas |
| `4` | `A versão nova não respondeu. Não há versão anterior: a API ficou parada.` | Sem versão anterior para voltar (primeira publicação, ou a mesma imagem repetida sem anterior): API parada até a próxima publicação verde |
| `5` | `O outro sistema parou de responder. A anterior voltou.` | Versão anterior no ar |
| `6` | `A cópia antes da publicação falhou. Nada foi trocado.` | Versão anterior, nada trocado |

Antes de trocar a imagem, o `publicar.sh` faz uma cópia local do banco na VPS, guardando as três mais recentes. Na subida, o Flyway da imagem nova aplica as migrations que ainda não estão no banco, sobre os dados existentes: o banco não é recriado nem esvaziado. A volta à imagem anterior troca só a imagem; desfazer dados é pela restauração da cópia de antes da publicação, por decisão do responsável.

Ordem da promoção: primeiro a `dev` para `main` neste repositório, depois de o fluxo `Publicar a produção` terminar verde, a `dev` para `main` no `bendito-delivary-app`. Os roteiros da VPS ficam no `bendito-delivary-infra`.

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
