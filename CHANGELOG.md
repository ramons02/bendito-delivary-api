# Changelog

Segue o versionamento semântico `vMAJOR.MINOR.PATCH`, como define o Artigo X da constituição. A tag é criada sobre `main` depois da publicação e a pedido do responsável.

## Não lançado

### Adicionado
* Esteira de testes no GitHub Actions: roda os testes unitários e de integração a cada pedido de merge e a cada envio para `main`.
* Dia de caixa em andamento criado no primeiro acesso, sem etapa de abertura: a leitura do dia atual cria o dia quando necessário, é idempotente e devolve data e horário reais de início, estado, indicador de dia iniciado em data anterior e quantidade de lançamentos.
* Migration das tabelas `dia` e `lancamento`, com restrição de unicidade do dia em andamento no banco.
* Relógio da aplicação com fuso do restaurante configurável por `APP_FUSO`.
* Encerramento do dia em andamento em uma transação única: o dia vira `ENCERRADO` com o momento do encerramento e o novo dia nasce vazio, com a data e a hora locais do restaurante, na rota `POST /api/v1/dias/atual/encerrar`.
* Histórico mínimo em `GET /api/v1/dias/encerrados`, do encerramento mais recente para o mais antigo, com quantidade de lançamentos, entradas, despesas, sangrias e resultado.
* Migration V3 com a coluna `encerrado_em` e a restrição de coerência com o estado do dia.
* Guarda `DiaLancamentoGuard`, que recusa escrita em dia encerrado ou que não é mais o dia em andamento, pronta para as rotas de lançamento das próximas histórias.
* Mensagens fixas de recusa do contrato de transição do dia, conferidas por teste.
* Totais de entradas, despesas, sangrias e resultado também na leitura do dia atual.
* Registro de venda no dia em andamento em `POST /api/v1/dias/{diaId}/lancamentos`, com valor, canal, forma de pagamento e descrição opcional, origem `MANUAL` e horário do servidor, gravado em transação única depois da guarda do dia.
* Recusas do registro com mensagens fixas por campo, na ordem `tipo`, `valor`, `canal`, `formaPagamento` e `descricao`, e recusa de venda em dia encerrado ou que não é mais o dia em andamento.
* Migration V4 com canal, forma de pagamento, descrição e origem no lançamento, horário com fuso e restrições de valor e de códigos no banco.
* Calculadora de troco na venda em dinheiro: o corpo passa a trazer `valorRecebido`, obrigatório em `DINHEIRO` e recusado nas demais formas, e a resposta traz `valorRecebido` e `troco`, calculado pelo servidor em decimal exato. O troco enviado pela tela é ignorado.
* Seis mensagens fixas de recusa do valor recebido, conferidas na ordem presença, formato, casas decimais, teto e menor que a venda, entre a forma de pagamento e a descrição.
* Migration V5 com `valor_recebido` e `troco` no lançamento e restrições de coerência no banco. As vendas em dinheiro já gravadas recebem o valor recebido igual ao valor e troco zero.
* Registro de saída de caixa na mesma rota `POST /api/v1/dias/{diaId}/lancamentos`, com o tipo `SAIDA`, valor, categoria (pagamento de motoboy, compra de insumos, compra emergencial, outras despesas ou sangria), origem do recurso (gaveta ou conta/PIX) e descrição opcional. A sangria sem origem é gravada com a gaveta, e a sangria por conta/PIX é recusada. A saída da gaveta é aceita mesmo que o dinheiro em gaveta fique negativo.
* Onze mensagens fixas novas para a saída e para os campos cruzados: os campos da venda são recusados na saída, e a categoria e a origem do recurso são recusadas na venda.
* Migration V6 com `categoria` e `origem_recurso` no lançamento e restrições de coerência entre venda e saída no banco.
* Totais do dia e do histórico com a sangria separada: despesas são as saídas que não são sangria, a sangria tem total próprio e não entra no resultado.
* Resumo do dia em `GET /api/v1/dias/{diaId}/resumo`, somente leitura, para o dia em andamento e para um dia encerrado: vendas em dinheiro, saídas da gaveta com as sangrias, dinheiro em gaveta, recebimentos digitais com o total de cada uma das cinco formas na ordem fixa, entradas, despesas, sangrias, resultado e os indicadores de dinheiro em gaveta negativo e de resultado negativo, todos como texto decimal com duas casas.
* As somas do resumo vêm de uma única consulta agregada, lida junto com o dia em transação somente de leitura com isolamento `REPEATABLE_READ`, para que todos os valores sejam do mesmo instante. O valor recebido e o troco não entram em nenhum total.
* O `diaId` do resumo só aceita dígitos ASCII: sinal, espaço, dígitos de outros alfabetos, `atual` e números fora do alcance de `Long` respondem `404` com `Dia não encontrado.`.
* Listagem das movimentações de um dia em `GET /api/v1/dias/{diaId}/lancamentos`, somente leitura, para o dia em andamento e para um dia encerrado: o estado do dia e todos os lançamentos, inclusive os estornados, do mais recente para o mais antigo, com o `id` decrescente desempatando o mesmo instante. O dia e os lançamentos são lidos na mesma transação com isolamento `REPEATABLE_READ`.
* Migration V8 com a coluna `estornado_em` no lançamento, nula em todos os lançamentos existentes.
* O lançamento passa a trazer `estornado` e `estornadoEm` na resposta, inclusive no registro de venda e de saída, como `false` e `null`.
* A regra de formato do `diaId` do caminho foi extraída para `IdRotaFormato` e é usada pelo resumo e pela listagem.
* Estorno de uma movimentação em `POST /api/v1/dias/{diaId}/lancamentos/{lancamentoId}/estorno`, sem corpo: grava só `estornado_em`, com o relógio do restaurante, uma única vez e só no dia em andamento, conferido pela guarda que trava o dia. Nenhum lançamento é excluído e o estorno não pode ser desfeito.
* Recusas do estorno na ordem do contrato: dia não encontrado (`404`), dia encerrado (`422`), `Movimentação não encontrada.` (`404`) para identificador inválido, inexistente ou de outro dia, e `Esta movimentação já foi estornada.` (`422`).
* O resumo do dia, a leitura do dia atual e o histórico deixam de somar as movimentações estornadas. A quantidade de lançamentos continua contando todas, e o dia só com movimentações estornadas pode ser encerrado.
* Migration V7 com o índice de `lancamento` por `dia_id`, criado só se ainda não existir.
* Fechamento do caixa com conferência cega na rota de leitura `POST /api/v1/dias/atual/conferir`: recebe o dia, o valor contado e o troco que estava na gaveta (opcional, zero quando em branco) e devolve o valor esperado (dinheiro em gaveta mais o troco), a diferença e a situação `SOBRA`, `FALTA` ou `EXATO`, sem gravar nada. O esperado só sai junto com o valor contado.
* O corpo de `POST /api/v1/dias/atual/encerrar` passa a exigir `valorContado` e `valorEsperado`, com `trocoInicial` opcional. O servidor recalcula o esperado depois de travar o dia e recusa com `Os lançamentos do dia mudaram depois da conferência. Confira o caixa de novo.` se ele mudou; se não mudou, grava no dia encerrado o troco, o esperado, o contado e a diferença, e devolve os quatro e a situação em `diaEncerrado`.
* Oito mensagens fixas novas do fechamento, conferidas por teste, com os campos validados na ordem `diaId`, `valorContado`, `trocoInicial` e `valorEsperado`, antes da existência do dia. Teto de `999999.99` para o contado e o troco.
* Migration V9 com `troco_inicial`, `valor_esperado`, `valor_contado` e `diferenca` no dia, nulos no dia em andamento, e restrições de faixa e de coerência da diferença no banco.
* Filtro por período no histórico: `GET /api/v1/dias/encerrados` aceita `dataInicial` e `dataFinal` opcionais (`AAAA-MM-DD`, pela data de início do dia), com as duas pontas incluídas, e recusa data inválida com `400` e mensagem fixa por campo, `dataInicial` conferida antes de `dataFinal`.
* A resposta do histórico traz `hoje` (data do restaurante), `historicoVazio`, os totais do período (dias, entradas, despesas, sangrias e resultado, em decimal exato) e, em cada dia, a `diferenca` do fechamento e a `situacao` `SOBRA`, `FALTA` ou `EXATO`, nulas sem valor contado.
* Lista, totais e indicador de histórico vazio lidos na mesma transação somente de leitura com isolamento `REPEATABLE_READ`, para que todos sejam do mesmo instante.
* Consulta detalhada de um dia encerrado em `GET /api/v1/dias/{diaId}/detalhe`, somente leitura: o dia com `encerradoEm`, o resumo igual ao de `GET /api/v1/dias/{diaId}/resumo`, os valores do fechamento gravados no encerramento (troco que estava na gaveta, esperado, contado e diferença) com a situação `SOBRA`, `FALTA` ou `EXATO` derivada do sinal da diferença, e as movimentações iguais às da listagem do dia, inclusive as estornadas. O dia encerrado sem conferência traz o fechamento todo nulo.
* `itensVendidos`, `itensVendidosTotal` e `pedidos` já fazem parte da resposta do detalhe e vêm vazios e zerados até existirem os pedidos.
* Todas as partes do detalhe são lidas na mesma transação somente de leitura com isolamento `REPEATABLE_READ`. O `diaId` segue a regra do `IdRotaFormato` (`404` com `Dia não encontrado.`), e o dia em andamento é recusado com `422` e a mensagem fixa `Este dia ainda não foi encerrado.`.
* Exportação em CSV da lista de dias encerrados em `GET /api/v1/dias/encerrados/exportacao`, com o mesmo filtro de período do histórico, e do detalhe de um dia encerrado em `GET /api/v1/dias/{diaId}/exportacao`, com o resumo, os valores do fechamento e as movimentações. O arquivo vem com `Content-Disposition` e nome pela data.
* O CORS expõe o cabeçalho `Content-Disposition`, para o front-end em outra origem ler o nome do arquivo baixado.
* Login do administrador, primeira parte (HU-013): entrada em `POST /api/v1/sessao`, confirmação em `GET /api/v1/sessao` e saída em `DELETE /api/v1/sessao`. A entrada confere o usuário (aparado e sem diferenciar maiúsculas) e a senha pelo BCrypt, sempre uma única vez por tentativa, e abre uma sessão de 8 horas, sem renovar com o uso, devolvendo `usuario` e `segundosRestantes`. A recusa é `401` com `Usuário ou senha incorretos.`, igual para usuário e senha errados; campo em branco é `400` com `[usuario]` ou `[senha]` e `Informe o usuário e a senha.`.
* A sessão viaja só no cookie `bf_sessao` (`HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api`), com um código aleatório de 32 bytes. O banco guarda só o resumo SHA-256 do código. A saída grava `encerrada_em` e apaga o cookie, e uma nova entrada no mesmo navegador encerra a sessão anterior dele. Nenhuma sessão é apagada.
* Migration V11 com as tabelas `sessao_admin` e `controle_login`, esta com a linha única que o bloqueio de tentativas da segunda parte vai usar.
* Credencial do administrador em `ADMIN_USUARIO` e `ADMIN_SENHA_HASH` (o resumo BCrypt, nunca a senha), e os parâmetros `SESSAO_HORAS`, `LOGIN_MAX_TENTATIVAS`, `LOGIN_BLOQUEIO_SEGUNDOS` e `SESSAO_COOKIE_SEGURO`, com os padrões 8, 5, 30 e `true`. Sem a credencial, com o resumo fora do formato ou com um parâmetro fora da faixa, a API não inicia, e a mensagem diz a variável sem mostrar o valor.
* O log registra a entrada, a saída e a tentativa recusada, sem o usuário digitado, a senha nem o código da sessão.
* Login do administrador, segunda parte (HU-013): bloqueio depois de 5 tentativas erradas seguidas. A contagem é global, na linha única de `controle_login`, lida sob trava na mesma transação da entrada, para que tentativas simultâneas contem uma vez cada uma. A quinta tentativa errada zera a contagem e bloqueia o login por 30 segundos, com `429`, `Muitas tentativas erradas. Tente de novo em instantes.` e o cabeçalho `Retry-After` com os segundos do bloqueio. Durante o bloqueio, toda entrada, inclusive com a senha correta, recebe `429` com os segundos que faltam, arredondados para cima, sem conferir a senha, sem contar tentativa e sem estender o bloqueio. O acerto zera a contagem. O número de tentativas e a duração do bloqueio vêm de `LOGIN_MAX_TENTATIVAS` e `LOGIN_BLOQUEIO_SEGUNDOS`, e o log registra o início do bloqueio.
* Cardápio de itens (HU-014) em `/api/v1/itens-cardapio`: relação dos itens ativos (sem parâmetro ou com `inativos=false`) e de todos (`inativos=true`), em ordem de `id`; consulta de um item, ativo ou inativo; cadastro (`201`), com o nome aparado e o item nascendo ativo; alteração de nome e preço em `PUT /{id}`, sem mudar a situação; e `PATCH /{id}/inativar` e `PATCH /{id}/reativar`, que deixam o item na situação pedida mesmo que ele já esteja assim. Nenhuma rota exclui item.
* Recusas do cardápio em `400` com `[campo]` e as mensagens fixas de `MensagensCardapio`, na ordem nome (vazio, até 60 caracteres) e preço (formato, até duas casas, maior que zero, até `99999.99`). O nome é único sem diferenciar maiúsculas de minúsculas, com `[nome] Já existe um item com esse nome.` também na corrida entre duas gravações, e o parâmetro `inativos` com outro valor recebe `[inativos] Informe true ou false.`. Item inexistente ou com `id` fora do formato do `IdRotaFormato` responde `404` com `Item do cardápio não encontrado.`.
* Migration V12 com o teto do preço do item (`99999.99`) e o nome sem espaços nas pontas garantidos no banco.
* Registro de pedido (HU-015) em `POST /api/v1/dias/{diaId}/pedidos`, com cliente, telefone opcional (só dígitos, 10 ou 11), itens do cardápio com quantidade de 1 a 999, total mostrado pela tela, canal, forma de pagamento, valor recebido em dinheiro e observação opcional. Numa única transação, o servidor confere os campos, trava o dia pela guarda, lê os itens do cardápio com `FOR SHARE`, recalcula o total, numera o pedido com o maior número do dia mais 1, lança a venda ligada com origem `PEDIDO` e descrição `Pedido N, <cliente>` e grava o pedido e os itens com o nome e o preço do momento. A resposta é `201` com o pedido, os itens com subtotal e os valores da venda ligada.
* Recusas do pedido: `400` com `[campo]` e as mensagens fixas de `MensagensPedido` (doze novas) e de `MensagensLancamento` (canal, forma e valor recebido), na ordem `cliente`, `telefone`, `itens`, `total`, `canal`, `formaPagamento`, `valorRecebido` e `observacao`; `400` com `[itens] Um item escolhido não está mais disponível no cardápio.` para item inexistente ou inativo; `422` com `O preço de algum item mudou. Confira o total e registre de novo.` quando o total recalculado diverge do enviado; e as recusas de dia da guarda (`404` e `422`). Identificador e quantidade dos itens são lidos como texto e nunca respondem `500`.
* Migration V13 com as tabelas `pedido` e `item_pedido`, número único no dia, venda ligada única, cliente, telefone, observação, preço e quantidade garantidos no banco, e a restrição `lancamento_origem_valida`, que aceita exatamente `MANUAL` e `PEDIDO` no lugar da restrição de origem anterior.

### Mudou
* Todas as rotas de `/api/`, salvo as três da sessão e a pré-verificação `OPTIONS`, passam a exigir a sessão do administrador: sem sessão válida, o `SessaoFiltro` responde `401` com `Faça o login para continuar.` antes de qualquer outra verificação, sem ler nem gravar nada. Toda resposta de `/api/` leva `Cache-Control: no-store`.
* O CORS passa a ser um filtro que roda antes do filtro de sessão, com as mesmas origens e métodos, liberando credenciais (`Access-Control-Allow-Credentials: true`) e expondo também o `Retry-After`. Assim o `401` sem sessão sai com os cabeçalhos de liberação e a tela consegue lê-lo.
* A base dos testes de integração cria uma sessão direto no banco antes de cada teste e envia o cookie em todo pedido, com a credencial de teste só no código de teste.
* As condições de soma de entradas, despesas e sangrias ficam em um único lugar, usado pela leitura do dia atual, pelo histórico e pelo resumo do dia.
* A rota de lançamentos passa a aceitar o tipo `SAIDA`, e a venda que traga `categoria` ou `origemRecurso` passa a ser recusada.
* A venda em dinheiro sem `valorRecebido` deixa de ser aceita, e o `valorRecebido` informado em outra forma de pagamento passa a ser recusado.
* O corpo de `GET /api/v1/dias/encerrados` passa a ser o `HistoricoDTO`; os campos de cada dia da HU-002 continuam presentes. A listagem sai do serviço do dia e passa a ter um só caminho, o serviço do histórico.
* O cardápio passa de `/api/itens-cardapio` para `/api/v1/itens-cardapio`, e o controlador deixa de herdar do `GenericController`: o `id` do caminho e o parâmetro `inativos` são lidos como texto, sem erro interno de conversão. O caminho antigo deixa de existir.
* A troca de situação `PATCH /api/itens-cardapio/{id}/toggle-status`, que invertia o estado, dá lugar a inativar e reativar explícitos.
* O preço do item viaja como texto decimal, no corpo e na resposta (`"28.00"`), e as recusas do cardápio passam de `422` para `400` com o campo indicado.
* `ILancamentoService.registrarVenda` ganha a sobrecarga com a origem do lançamento, usada pelo pedido; a versão de dois argumentos continua gravando `MANUAL`. A regra do texto decimal dos valores sai da `LancamentoValidation` para `ValorDecimalFormato`, sem mudar mensagem nem ordem das recusas da venda.

### Corrigido
* Método não permitido numa rota (por exemplo `POST` em `/api/v1/dias/encerrados` ou `DELETE` no resumo) responde `405` com o cabeçalho `Allow` e a mensagem "Método não permitido neste endereço.", e endereço inexistente responde `404` com "Endereço não encontrado.". Antes os dois respondiam `500` e eram registrados no log como erro interno.

## v0.1.0 (2026-11-30)

### Corrigido
* A resposta de erro interno não expõe mais a mensagem da exceção ao cliente: devolve texto fixo e registra o detalhe no log do servidor.

### Adicionado
* Esqueleto da API em Java 25 com Spring Boot 4.1, na arquitetura `core` e `business`.
* Módulo de cardápio de itens: listar, buscar, criar, alterar e inativar ou reativar, com nome único sem diferenciar maiúsculas de minúsculas.
* Migration inicial da tabela de itens do cardápio, aplicada pelo Flyway.
* Configuração por variáveis de ambiente, inclusive as origens permitidas do front-end.
* Testes unitários, de integração com PostgreSQL real em container e de CORS.
