# 오류 예산 경보를 만들어 낸 숫자로 시험해요. 사흘 치 기록을 몇 초 만에 넣어 봐요. Docker만 있으면 돼요
tool() { docker run --rm -v "$1:/p:ro" -w /p --entrypoint promtool prom/prometheus:v3.5.5 "${@:2}" 2>&1; }
bad=$PWD/.runtime/rules-bad; mkdir -p "$bad"
sed 's/ or vector(0)//' prometheus/rules.yml > "$bad/rules.yml"
awk '/^- name: "켜진 뒤로/ {on=1} /^- name:/ && !on {skip=1} on {skip=0} !skip' prometheus/burn_test.yml > "$bad/burn_test.yml"
tool "$PWD/prometheus" test rules burn_test.yml > "$bad/good.txt" & tool "$bad" test rules burn_test.yml > "$bad/bad.txt" & wait
echo "[지금의 규칙. 시험 네 가지]"; grep -E 'SUCCESS|FAILED|got' "$bad/good.txt"
echo "['or vector(0)'을 뺀 규칙. 켜진 뒤로 모두 5xx일 때]"; grep -E 'SUCCESS|FAILED|time:|got' "$bad/bad.txt"
