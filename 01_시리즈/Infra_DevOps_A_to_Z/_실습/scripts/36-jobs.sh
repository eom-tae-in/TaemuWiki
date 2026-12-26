# 36장: job 다섯의 앞뒤. 같은 워크플로가 PR, 깨진 PR, main에 올릴 때 저마다 다르게 흘러요 (G01, G05)
. "$(dirname "$0")/../common.sh"; mkdir -p "$TMP/r/.github/workflows"; cp ci/jobs.yml "$TMP/r/.github/workflows/"; (cd "$TMP/r"; lgit init -q; lgit add .; lgit commit -qm jobs); image runner > /dev/null
one() { act_ "$TMP/r" "${@:2}" -W .github/workflows/jobs.yml > "$TMP/$1" 2>&1; }
one pr pull_request; one bad pull_request --env BREAK=lint; one main push      # 이름이 겹치니 하나씩
{ printf 'job\t정상 PR\tlint가 깨진 PR\tmain에 올림\n'; $PY scripts/inside/jobs.py "$TMP/pr" "$TMP/bad" "$TMP/main" -- test lint image promote gate; } | table
say; grep -ohE '설정 저장소에 sha256:[0-9a-f]+ 를 적어요' "$TMP/main" | head -1 | sed 's/^/promote가 받은 값: /'
