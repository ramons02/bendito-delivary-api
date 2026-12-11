#!/usr/bin/env bash
# Confere a forma do fluxo .github/workflows/publicar-producao.yml lendo o texto
# do arquivo, sem rodar nada no GitHub, na VPS ou no registro de imagens.
# Também confere que o testes-api.yml não dispara no envio para a main e pode
# ser chamado pelo fluxo de publicação. Por fim, prova que cada conferência
# reprova uma cópia do fluxo com o defeito que ela procura.
#
# Uso: bash .github/testes/testar-publicar-producao.sh
set -euo pipefail

raiz="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
fluxo="$raiz/.github/workflows/publicar-producao.yml"
testes="$raiz/.github/workflows/testes-api.yml"

falhas=0
SILENCIO=0

falhar() {
  falhas=$((falhas + 1))
  if [[ "$SILENCIO" -eq 0 ]]; then
    echo "FALHOU: $1"
  fi
}

# Bloco de uma chave do primeiro nível (por exemplo "on" ou "concurrency").
bloco_topo() {
  awk -v chave="$2" '
    $0 ~ "^" chave ":" { dentro = 1; print; next }
    dentro && /^[^ #]/ { dentro = 0 }
    dentro { print }
  ' "$1"
}

# Bloco de um job dentro de "jobs:".
bloco_job() {
  awk -v job="$2" '
    /^jobs:/ { dentro = 1; next }
    dentro && /^[^ #]/ { dentro = 0 }
    dentro && /^  [A-Za-z0-9_-]+:/ { atual = $1; sub(/:$/, "", atual) }
    dentro && atual == job { print }
  ' "$1"
}

# Passos de um job, um por registro, separados por uma linha "----".
passos_job() {
  bloco_job "$1" "$2" | awk '
    /^      - / { if (n++) print "----" }
    n { print }
  '
}

conferir_fluxo() {
  local arquivo="$1"
  local on concorrencia permissoes testes imagem publicacao

  on="$(bloco_topo "$arquivo" on)"
  concorrencia="$(bloco_topo "$arquivo" concurrency)"
  permissoes="$(bloco_topo "$arquivo" permissions)"
  testes="$(bloco_job "$arquivo" testes)"
  imagem="$(bloco_job "$arquivo" imagem)"
  publicacao="$(bloco_job "$arquivo" publicacao)"

  # Disparo: só o envio para a main.
  grep -Eq '^  push:$' <<<"$on" || falhar "disparo sem envio (push)"
  grep -Eq '^    branches: \[main\]$' <<<"$on" || falhar "envio não restrito à main"
  if grep -E '^  [a-z_]+:' <<<"$on" | grep -vqE '^  push:$'; then
    falhar "disparo além do envio para a main"
  fi
  if grep -Eq '^    branches: \[(main, *[a-z]+|[a-z]+, *main)\]' <<<"$on"; then
    falhar "envio dispara em outro ramo além da main"
  fi

  # Concorrência sem cancelamento.
  grep -Eq '^  group: publicar-producao$' <<<"$concorrencia" || falhar "concorrência fora do grupo publicar-producao"
  grep -Eq '^  cancel-in-progress: false$' <<<"$concorrencia" || falhar "concorrência cancela a execução em andamento"

  # Permissões mínimas.
  grep -Eq '^  contents: read$' <<<"$permissoes" || falhar "permissão contents diferente de read"
  grep -Eq '^  packages: write$' <<<"$permissoes" || falhar "permissão packages diferente de write"
  if grep -E '^  [a-z-]+:' <<<"$permissoes" | grep -vqE '^  (contents|packages):'; then
    falhar "permissão além de contents e packages"
  fi

  # Ordem dos jobs: testes, imagem, publicacao.
  grep -Eq '^    uses: \./\.github/workflows/testes-api\.yml$' <<<"$testes" || falhar "job testes não chama o testes-api.yml"
  grep -Eq '^    needs: testes$' <<<"$imagem" || falhar "job imagem não depende de testes"
  grep -Eq '^    needs: imagem$' <<<"$publicacao" || falhar "job publicacao não depende de imagem"

  # Environment producao só no job que entra na VPS.
  grep -Eq '^    environment: producao$' <<<"$publicacao" || falhar "job publicacao sem environment producao"
  [[ "$(grep -c 'environment:' "$arquivo")" -eq 1 ]] || falhar "environment fora do job publicacao"

  # Segredos só pelos nomes do contrato, cada um num env: do passo.
  local nome
  while read -r nome; do
    case "$nome" in
      VPS_CHAVE_PUBLICACAO | VPS_HOST | VPS_KNOWN_HOSTS | GITHUB_TOKEN) ;;
      *) falhar "segredo fora do contrato: $nome" ;;
    esac
  done < <(grep -oE 'secrets\.[A-Za-z0-9_]+' "$arquivo" | sed 's/^secrets\.//' | sort -u)
  for nome in VPS_CHAVE_PUBLICACAO VPS_HOST VPS_KNOWN_HOSTS; do
    grep -Eq "^          ${nome}: \\$\\{\\{ secrets\\.${nome} \\}\\}$" <<<"$publicacao" \
      || falhar "segredo ${nome} não vem por variável de ambiente do job publicacao"
    if grep -n "secrets\\.${nome}" "$arquivo" | grep -vqE ":          ${nome}: \\$\\{\\{ secrets\\.${nome} \\}\\}$"; then
      falhar "segredo ${nome} usado fora de uma variável de ambiente"
    fi
  done
  if grep -E 'secrets\.GITHUB_TOKEN' "$arquivo" | grep -vqE '^          password: \$\{\{ secrets\.GITHUB_TOKEN \}\}$'; then
    falhar "GITHUB_TOKEN usado fora do login no registro"
  fi

  # Nenhum segredo mostrado.
  if grep -E '\becho\b' "$arquivo" | grep -qE 'secrets\.|VPS_CHAVE_PUBLICACAO|VPS_KNOWN_HOSTS|VPS_HOST'; then
    falhar "echo de segredo"
  fi
  if grep -Eq 'set -x|set -o xtrace|ACTIONS_STEP_DEBUG' "$arquivo"; then
    falhar "rastreio de comandos ligado"
  fi

  # SSH conferindo o servidor e só com a chave da publicação.
  grep -q 'StrictHostKeyChecking=yes' <<<"$publicacao" || falhar "ssh sem StrictHostKeyChecking=yes"
  grep -q 'IdentitiesOnly=yes' <<<"$publicacao" || falhar "ssh sem IdentitiesOnly=yes"
  grep -q 'UserKnownHostsFile=' <<<"$publicacao" || falhar "ssh sem known_hosts próprio"
  if grep -Eq 'StrictHostKeyChecking=(no|accept-new|off)' "$arquivo"; then
    falhar "ssh aceita chave de servidor desconhecida"
  fi
  grep -Eq '"deploy@\$VPS_HOST" "publicar \$IMAGEM"' <<<"$publicacao" || falhar "ssh não pede publicar <imagem> à conta deploy"
  grep -q 'chmod 600' <<<"$publicacao" || falhar "chave e known_hosts sem permissão 600"
  grep -q 'RUNNER_TEMP' <<<"$publicacao" || falhar "chave fora da pasta temporária do executor"

  # Imagem pelo resumo sha256.
  grep -Eq '^      imagem: ghcr\.io/ramons02/bendito-delivary-api@\$\{\{ steps\.[a-z]+\.outputs\.digest \}\}$' <<<"$imagem" \
    || falhar "saída imagem não é pelo resumo"
  grep -q '@sha256:\[0-9a-f\]{64}' <<<"$publicacao" || falhar "publicacao não confere a imagem pelo resumo @sha256:"
  grep -Eq '^          IMAGEM: \$\{\{ needs\.imagem\.outputs\.imagem \}\}$' <<<"$publicacao" || falhar "publicacao não usa a saída imagem"
  if grep -Eq 'bendito-delivary-api:latest|publicar [^$]*:latest' "$arquivo"; then
    falhar "imagem pela marca latest"
  fi
  grep -q 'docker/metadata-action' <<<"$imagem" || falhar "imagem sem docker/metadata-action"
  grep -q 'type=sha,format=long,prefix=sha-' <<<"$imagem" || falhar "imagem sem a marca sha-<commit>"
  grep -q 'org.opencontainers.image.revision' <<<"$imagem" || falhar "imagem sem o rótulo org.opencontainers.image.revision"
  grep -q 'docker/build-push-action' <<<"$imagem" || falhar "imagem sem docker/build-push-action"
  grep -Eq '^          file: Dockerfile$' <<<"$imagem" || falhar "imagem fora do Dockerfile atual"
  grep -q 'GITHUB_STEP_SUMMARY' <<<"$imagem" || falhar "imagem não escrita no resumo da execução"

  # Limpeza que roda sempre e apaga a chave.
  local limpeza
  limpeza="$(passos_job "$arquivo" publicacao | awk 'BEGIN { RS = "----\n" } /if: always\(\)/ { print }')"
  grep -q 'if: always()' <<<"$limpeza" || falhar "publicacao sem passo de limpeza com if: always()"
  grep -q 'rm -rf "\$RUNNER_TEMP/vps"' <<<"$limpeza" || falhar "limpeza não apaga a chave e o known_hosts"
  local ultimo
  ultimo="$(passos_job "$arquivo" publicacao | awk 'BEGIN { RS = "----\n" } { ultimo = $0 } END { print ultimo }')"
  grep -q 'if: always()' <<<"$ultimo" || falhar "limpeza não é o último passo"
}

conferir_testes() {
  local on
  on="$(bloco_topo "$testes" on)"
  grep -Eq '^  workflow_call:' <<<"$on" || falhar "testes-api.yml sem workflow_call"
  grep -Eq '^  pull_request:' <<<"$on" || falhar "testes-api.yml deixou de rodar nos pedidos de merge"
  grep -Eq '^    branches: \[main, dev\]$' <<<"$on" || falhar "testes-api.yml mudou os ramos dos pedidos de merge"
  if grep -Eq '^  push:' <<<"$on"; then
    falhar "testes-api.yml ainda dispara no envio, os testes rodariam duas vezes"
  fi
  grep -q 'bash .github/testes/testar-publicar-producao.sh' "$testes" || falhar "testes-api.yml não roda este teste"
}

# Uma cópia do fluxo com um defeito precisa ser reprovada.
conferir_defeito() {
  local descricao="$1" expressao="$2" copia antes
  copia="$(mktemp)"
  sed -E "$expressao" "$fluxo" >"$copia"
  if cmp -s "$copia" "$fluxo"; then
    rm -f "$copia"
    falhar "defeito simulado não alterou o fluxo: $descricao"
    return
  fi
  antes="$falhas"
  SILENCIO=1
  conferir_fluxo "$copia"
  SILENCIO=0
  rm -f "$copia"
  if [[ "$falhas" -eq "$antes" ]]; then
    falhar "defeito não reprovado: $descricao"
  else
    falhas="$antes"
  fi
}

[[ -f "$fluxo" ]] || { echo "FALHOU: $fluxo não existe"; exit 1; }

conferir_fluxo "$fluxo"
conferir_testes

conferir_defeito "disparo em pedido de merge" 's/^  push:$/  pull_request:/'
conferir_defeito "disparo manual a mais" 's/^on:$/on:\n  workflow_dispatch:/'
conferir_defeito "envio para a dev" 's/^    branches: \[main\]$/    branches: [main, dev]/'
conferir_defeito "concorrência que cancela" 's/cancel-in-progress: false/cancel-in-progress: true/'
conferir_defeito "publicacao sem depender de imagem" 's/^    needs: imagem$/    needs: testes/'
conferir_defeito "imagem sem depender de testes" '/^    needs: testes$/d'
conferir_defeito "environment no job imagem" 's/^(    needs: testes)$/\1\n    environment: producao/'
conferir_defeito "publicacao sem environment" '/^    environment: producao$/d'
conferir_defeito "segredo fora do contrato" 's/secrets\.VPS_HOST/secrets.OUTRO_SEGREDO/'
conferir_defeito "segredo na linha de comando" 's/"deploy@\$VPS_HOST"/"deploy@${{ secrets.VPS_HOST }}"/'
conferir_defeito "echo de segredo" 's/^(          umask 077)$/\1\n          echo "$VPS_CHAVE_PUBLICACAO"/'
conferir_defeito "servidor sem conferência" 's/StrictHostKeyChecking=yes/StrictHostKeyChecking=no/'
conferir_defeito "imagem pela marca latest" 's/"publicar \$IMAGEM"/"publicar ghcr.io\/ramons02\/bendito-delivary-api:latest"/'
conferir_defeito "saída imagem sem resumo" 's/@\$\{\{ steps\.construcao\.outputs\.digest \}\}/:latest/'
conferir_defeito "limpeza só em sucesso" '/^        if: always\(\)$/d'
conferir_defeito "rastreio ligado" 's/^(          umask 077)$/          set -x\n\1/'

if [[ "$falhas" -ne 0 ]]; then
  echo "Fluxo de publicação da produção: $falhas conferência(s) falharam."
  exit 1
fi
echo "Fluxo de publicação da produção conferido."
