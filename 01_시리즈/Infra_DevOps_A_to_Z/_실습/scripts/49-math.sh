# 49장: 만들어 둔 숫자를 진짜 Prometheus에 넣고, 같은 자료에 다르게 물으면 답이 어떻게 달라지나
. "$(dirname "$0")/../common.sh"
$PY - > "$TMP/data.txt" <<'EOF'
# 15초마다 한 번, 30분 동안. 요청은 두 Pod가 받아요
T0, STEP, N = 1767225600, 15, 121; out = {}
def add(name, labels, t, v): out.setdefault(name, []).append((labels, t, v))
for i in range(N):
    t = T0 + i * STEP; s = i * STEP
    for pod, ok, bad in (('a', 9, 1), ('b', 9, 1)):                    # 1초에 10번, 그중 1번 실패 = 10%
        up = s if not (pod == 'b' and s >= 900) else s - 900           # b는 15분에 다시 켜져 0부터 세요
        add('map_requests_total', f'pod="{pod}",outcome="ok"', t, ok * up); add('map_requests_total', f'pod="{pod}",outcome="failed"', t, bad * up)
    add('quiet_requests_total', 'outcome="ok"', t, 5 * s)               # 실패가 한 번도 없어 failed 줄이 아예 없어요
    # A는 바쁘고 늘 성공, B는 한가하고 절반이 실패
    for r, ok, bad in (('A', 99, 0), ('B', 0.5, 0.5)): add('region_requests_total', f'region="{r}",outcome="ok"', t, ok * s); add('region_requests_total', f'region="{r}",outcome="failed"', t, bad * s)
    # 응답 시간: 100번 가운데 90번은 40ms, 9번은 300ms, 1번은 3초. 칸은 넷뿐이에요
    for le, c in (('0.1', 90), ('0.5', 99), ('1', 99), ('+Inf', 100)): add('fine_seconds_bucket', f'le="{le}"', t, c * s)
    for pod, cs in (('a', (99, 100, 100, 100)), ('b', (1, 2, 2, 10))):  # a는 빠른 100번, b는 느린 10번
        for le, c in zip(('0.1', '0.5', '1', '+Inf'), cs): add('pods_seconds_bucket', f'pod="{pod}",le="{le}"', t, c * s)
for n, rows in out.items():
    print(f'# TYPE {n.removesuffix("_total")} ' + ('counter' if n.endswith('_total') else 'unknown'))
    for l, t, v in sorted(rows, key=lambda r: r[0]): print(f'{n}{{{l}}} {v:g} {t}')
print('# EOF')
EOF
promtool tsdb create-blocks-from openmetrics "$TMP/data.txt" "$TMP/tsdb" > /dev/null 2> "$TMP/err" || { tail -3 "$TMP/err"; exit 1; }
printf 'global: {}\n' > "$TMP/p.yml"; P=$(free_port); prometheus --config.file="$TMP/p.yml" --storage.tsdb.path="$TMP/tsdb" --storage.tsdb.retention.time=100y --web.listen-address=127.0.0.1:$P > /dev/null 2>&1 & undo "kill $!"; until_ok 60 "curl -sf http://127.0.0.1:$P/-/ready"
ask() { curl -sG --noproxy '*' "http://127.0.0.1:$P/api/v1/query" --data-urlencode "query=$1" --data-urlencode "time=$((1767225600 + ${2:-1140}))" | $PY -c '
import json, sys; R = json.load(sys.stdin)["data"]["result"]
print(", ".join((" ".join(v for k, v in sorted(r["metric"].items()) if k != "__name__") + " " if r["metric"] else "") + format(float(r["value"][1]), ".4g") for r in R) or "(빈 답)")'; }
row() { printf '%s\t%s\n' "$1" "$(ask "$2" $3)"; }
head_ "두 Pod가 1초에 10번씩 받아요. 하나가 15분에 다시 켜졌어요. 19분에 물어요"
{ printf '물음\t답\n'
  row 'sum(map_requests_total)' 'sum(map_requests_total)'
  row 'rate(sum(map_requests_total)[5m:15s])' 'rate(sum(map_requests_total)[5m:15s])'
  row 'sum(rate(map_requests_total[5m]))' 'sum(rate(map_requests_total[5m]))'; } | table
head_ "실패율"
F='sum(rate(map_requests_total{outcome="failed"}[5m]))'; A='sum(rate(map_requests_total[5m]))'
{ printf '물음\t답\n'
  row '실패 ÷ 전체' "$F / $A"; row '실패 ÷ 성공 (분모가 틀림)' "$F / sum(rate(map_requests_total{outcome=\"ok\"}[5m]))"
  row '실패가 한 번도 없던 서비스' 'sum(rate(quiet_requests_total{outcome="failed"}[5m])) / sum(rate(quiet_requests_total[5m]))'
  row '없으면 0으로 (or vector(0))' '(sum(rate(quiet_requests_total{outcome="failed"}[5m])) or vector(0)) / sum(rate(quiet_requests_total[5m]))'; } | table
head_ "지역 A는 1초에 99번 모두 성공, B는 1번 가운데 절반 실패"
G='sum by (region) (rate(region_requests_total{outcome="failed"}[5m])) / sum by (region) (rate(region_requests_total[5m]))'
{ printf '물음\t답\n'; row '모두 합쳐서' 'sum(rate(region_requests_total{outcome="failed"}[5m])) / sum(rate(region_requests_total[5m]))'; row '지역마다' "$G"; row '지역마다 낸 것의 평균' "avg($G)"; } | table
head_ "응답 시간. 90%는 40ms, 9%는 300ms, 1%는 3초. 칸의 경계는 0.1, 0.5, 1초"
{ printf '물음\t답\n'; for q in 0.5 0.9 0.95 0.99 0.999; do row "$($PY -c "print(f'{$q*100:g}%')") 자리" "histogram_quantile($q, sum by (le) (rate(fine_seconds_bucket[5m])))"; done; } | table
head_ "빠른 Pod a와 느린 Pod b의 95% 자리"
{ printf '물음\t답\n'; row '저마다' 'histogram_quantile(0.95, sum by (pod, le) (rate(pods_seconds_bucket[5m])))'; row '둘의 평균 (틀림)' 'avg(histogram_quantile(0.95, sum by (pod, le) (rate(pods_seconds_bucket[5m]))))'; row '칸을 먼저 합침' 'histogram_quantile(0.95, sum by (le) (rate(pods_seconds_bucket[5m])))'; } | table
head_ "묻는 창이 수집 간격보다 좁으면 (15초마다 가져와요)"
{ printf '물음\t답\n'; for w in 15s 30s 1m 5m; do row "rate(…[$w])" "sum(rate(map_requests_total{pod=\"a\"}[$w]))" 1142; done; } | table
