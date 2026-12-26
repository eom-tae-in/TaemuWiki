# 51장: 지도가 꺼진 r2가 나갔어요. 경보에서 시작해 지표, 로그, 추적을 차례로 물어 원인과 바뀐 것을 찾아요 (I05)
. "$(dirname "$0")/../common.sh"; . "$LAB/scripts/inside/observe.sh"; T="$PY $LAB/scripts/inside/tel.py"
cat > "$TMP/load.py" <<'EOF'
import http.client, sys, time      # 1초에 10번. 실패한 첫 때와 마지막 때를 남겨요
end, first, last = time.time() + float(sys.argv[1]), 0, 0
while time.time() < end:
    c = http.client.HTTPConnection('127.0.0.1', 18090, timeout=3); c.request('GET', '/api/bikes/B17'); r = c.getresponse(); r.read()
    if r.status != 200: last = time.time(); first = first or last
    time.sleep(0.1)
print(first, last)
EOF
prom() { curl -sG --noproxy '*' "$PROM/api/v1/query" --data-urlencode "query=$1" | $PY -c "import json, sys; print(', '.join(f\"{' '.join(v for k, v in sorted(r['metric'].items()) if k in ('release', 'outcome'))} {float(r['value'][1]):.2f}\" for r in json.load(sys.stdin)['data']['result']))"; }
since() { $PY -c "print(f'{$1 - $T0:.0f}')"; }
inbox() { curl -s --noproxy '*' "$INBOX/" | $PY -c "import json, sys; print(next((m['at'] for m in json.load(sys.stdin) if m['status'] == '$1' and any(a['name'] == 'MapFailing' for a in m['alerts'])), ''))"; }
to r1; curl -s --noproxy '*' -X POST "$INBOX/clear"; $PY "$TMP/load.py" 150 > "$TMP/seen" & l=$!; sleep 45
T0=$(date +%s.%N); to r2; until_ok 300 "[ -n \"\$(curl -s --noproxy '*' $INBOX/ | grep MapFailing)\" ]"; fire=$(since "$(inbox firing)")
{ printf '때\t어디에 물었나\t알게 된 것\n'; printf '0초\t(사고)\t앞문이 지도가 꺼진 r2로 바뀜\n'; printf '%s초\t경보\tMapFailing, release=r2\n' "$fire"
  printf '\t지표\t버전과 결과마다 1초에: %s\n' "$(prom 'sum by (release, outcome) (rate(moduta_requests_total{what="map"}[30s])) > 0')"
  printf '\t지표\tr2가 살아 있나(up): %s\n' "$(prom 'up{job="api",release="r2"}' | cut -d' ' -f2 | cut -d. -f1)"
  api /api/bikes/B17 > /dev/null; printf '\t로그\t%s\n' "$($T logs '{service_name="api",service_version="r2"} | severity_text="WARN"' | tail -1 | sed 's/.*release=/release=/')"
  until_ok 60 "$T spans $RID | grep -q GET"; printf '\t추적\t%s (SQL %s개)\n' "$($T spans $RID | awk 'NR == 2' | tr -s ' ' | cut -d' ' -f3-)" "$($T spans $RID | grep -c SELECT)"
  t1=$(since "$(date +%s.%N)"); to r1; printf '%s초\t(조치)\t앞문을 r1으로 되돌림\n' "$t1"
  until_ok 300 "[ -n \"\$(curl -s --noproxy '*' $INBOX/ | grep '\"status\": \"resolved\"')\" ]"; ok=$(since "$(inbox resolved)"); until_ok 300 "[ -s $TMP/seen ]"; read -r a b < "$TMP/seen"; printf '%s초\t이용자\t마지막 503\n' "$(since $b)"; printf '%s초\t경보\t풀림\n' "$ok"; } | table
