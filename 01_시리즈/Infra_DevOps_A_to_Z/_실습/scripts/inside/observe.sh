# 통합 프로젝트에 관측을 얹어 켜고, 세 저장소에 물어보는 짧은 함수들. KEEP=1이면 끝나도 안 꺼요
CAP=$LAB/capstone/cap; export OBSERVE=1; image moduta > /dev/null
[ -n "${KEEP:-}" ] || undo "OBSERVE=1 $CAP down"
[ -s "$LAB/.tools/otel-agent.jar" ] || { echo ".tools/otel-agent.jar가 있어야 해요. 실습 안내를 보세요"; exit 1; }
map_() { curl -s --noproxy '*' "http://127.0.0.1:18090/api/bikes/B17"; }
map_ | grep -q 'A:B17' && $CAP dc ps --status running --format '{{.Service}}' | grep -qx otel || $CAP up > /dev/null || { echo "통합 프로젝트가 안 켜졌어요. OBSERVE=1 capstone/cap up으로 까닭을 봐요. 컴퓨터가 바쁘면 조금 뒤에 다시 해요"; exit 1; }
at_() { $CAP dc port "$1" "$2"; }; LOKI=http://$(at_ loki 3100) TEMPO=http://$(at_ tempo 3200) PROM=http://$(at_ prometheus 9090) GRAFANA=http://$(at_ grafana 3000) INBOX=http://$(at_ inbox 8080); export LOKI TEMPO PROM GRAFANA INBOX
until_ok 200 "curl -sf --noproxy '*' $LOKI/ready"; until_ok 200 "curl -sf --noproxy '*' $TEMPO/ready"; until_ok 200 "curl -sf --noproxy '*' $GRAFANA/api/health"
to() { printf 'upstream ride_api { server api-%s:8080 max_fails=0; }\n' "$1" > "$LAB/.runtime/capstone/release/now.conf"; $CAP dc exec -T edge nginx -s reload 2> /dev/null; }      # 검사 없이 앞문을 돌려요. 사고를 만들 때만
api() { curl -s --noproxy '*' -D "$TMP/head" -H 'Content-Type: application/json' "${@:2}" "http://127.0.0.1:18090$1"; RID=$(tr -d '\r' < "$TMP/head" | awk 'tolower($1) == "x-request-id:" {print $2}'); CODE=$(awk 'NR == 1 {print $2}' "$TMP/head"); }
