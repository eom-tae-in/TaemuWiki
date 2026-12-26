# 39장: 액션의 버전 꼬리표는 움직여요. 커밋 번호는 안 움직여요. 진짜 저장소에 물어봐요
. "$(dirname "$0")/../common.sh"; export GIT_CONFIG_GLOBAL=/dev/null GIT_TERMINAL_PROMPT=0
ask() { command git ls-remote https://github.com/actions/checkout "refs/tags/$1" | cut -c1-12; }
{ printf 'uses에 적은 것\t지금 가리키는 커밋\n'; for t in v7.0.0 v7.0.1 v7; do printf 'actions/checkout@%s\t%s\n' $t "$(ask $t)"; done; } | table
say; say "우리 워크플로에 적은 것: $(grep -oE 'actions/checkout@[0-9a-f]{12}' "$LAB08/.github/workflows/ci.yml")…"
say "커밋 번호가 아닌 uses: $(grep -hE '^ *-? *uses:' "$LAB08"/.github/workflows/*.yml | grep -vcE '@[0-9a-f]{40}( |$)')개"
