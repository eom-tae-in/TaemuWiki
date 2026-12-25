#!/usr/bin/env bash
# 계약 문서, 예시, 진짜 답을 맞춰 봐요. 처음 한 번은 검사 도구를 .runtime에 내려받아요.
cd "$(dirname "$0")/.." || exit 2
v=.runtime/contracts-venv; mkdir -p .runtime/contracts
[ -x $v/bin/python ] || { "${PY:-python3}" -m venv $v && $v/bin/pip -q install -r contracts/requirements.txt; } || exit 2
g=.runtime/asyncapi-3.0.0.json
[ -s $g ] || curl -sfL -o $g https://raw.githubusercontent.com/asyncapi/spec-json-schemas/v6.8.1/schemas/3.0.0.json || rm -f $g
./run java/ReturnApi > /dev/null || exit 2
$v/bin/python contracts/check.py $g
