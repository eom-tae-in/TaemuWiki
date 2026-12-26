# 49장: 지도가 꺼진 r2에 물어요. 지도는 503인데 지표는 200이고 up은 1이에요 (I01)
. "$(dirname "$0")/../common.sh"; img=$(image ride)
docker run -d --read-only --tmpfs /tmp -p 127.0.0.1::8080 -e RELEASE_ID=r2 -e MAP_ENABLED=false $img > "$TMP/id"; id=$(cat "$TMP/id"); undo "docker rm -fv $id"; A=127.0.0.1:$(docker port "$id" 8080 | cut -d: -f2); until_ok 100 "curl -sf http://$A/readyz"
cat > "$TMP/p.yml" <<EOF
#region scrape
global: { scrape_interval: 5s }
scrape_configs:
  - job_name: ride
    metrics_path: /actuator/prometheus
    static_configs: [ { targets: [ "$A" ] } ]
#endregion scrape
EOF
P=$(free_port); prometheus --config.file="$TMP/p.yml" --storage.tsdb.path="$TMP/tsdb" --web.listen-address=127.0.0.1:$P > /dev/null 2>&1 & undo "kill $!"; until_ok 60 "curl -sf http://127.0.0.1:$P/-/ready"
ask() { curl -sG "http://127.0.0.1:$P/api/v1/query" --data-urlencode "query=$1" | $PY -c 'import json, sys; print(", ".join(r["value"][1] for r in json.load(sys.stdin)["data"]["result"]) or "(빈 답)")'; }
code() { curl -s -o /dev/null -w '%{http_code}' "http://$A$1"; }
say "[지도가 꺼진 r2에게 세 번 물어요]"; for i in 1 2 3; do curl -s -w ' → %{http_code}\n' "http://$A/api/bikes/B17"; done | sed 's/^/  /'
head_ "앱이 내놓은 지표에서 지도만"; curl -s "http://$A/actuator/prometheus" | grep '^lab_map' | sed 's/^/  /'
sleep 11; head_ "같은 때에 물어보면"
{ printf '물음\t답\n'; printf '지도 API\t%s\n' "$(code /api/bikes/B17)"; printf '준비 검사 /readyz\t%s\n' "$(code /readyz)"; printf '지표 /actuator/prometheus\t%s\n' "$(code /actuator/prometheus)"
  printf 'up{job="ride"}\t%s\n' "$(ask 'up{job="ride"}')"; printf 'lab_map_requests_total{outcome="failed"}\t%s\n' "$(ask 'lab_map_requests_total{outcome="failed"}')"; printf 'lab_map_requests_total{outcome="ok"}\t%s\n' "$(ask 'lab_map_requests_total{outcome="ok"}')"; } | table
docker rm -fv "$id" > /dev/null; sleep 11
head_ "앱을 아예 죽이면"; { printf '물음\t답\n'; printf 'up{job="ride"}\t%s\n' "$(ask 'up{job="ride"}')"; printf 'lab_map_requests_total{outcome="failed"}\t%s\n' "$(ask 'lab_map_requests_total{outcome="failed"}')"; } | table
