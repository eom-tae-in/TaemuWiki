# 58장: 요청 하나가 로그를 몇 바이트 남기나. 앞문의 한 줄, 앱의 평소 로그, 급할 때 켠 DEBUG
. "$(dirname "$0")/../common.sh"; image ride > /dev/null; N=if-logs-$$; docker network create $N > /dev/null; undo "docker network rm $N"; R=100
size() { docker logs "$1" 2>&1 | wc -c; }
one() { local name=$1; shift; docker run -d --rm --name $N-app --network $N --network-alias api-r1 "$@" lab/ride-api:build-001 > /dev/null; docker run -d --rm --name $N-edge --network $N -v "$LAB/capstone/edge/nginx.conf:/etc/nginx/nginx.conf:ro" -v "$LAB/capstone/edge/release:/etc/nginx/release:ro" nginx:1.26.3 > /dev/null
  until_ok 100 "docker exec $N-edge curl -sf http://127.0.0.1:8080/api/bikes/B17"; sleep 1; local a b; a=$(size $N-app); b=$(size $N-edge); docker exec $N-edge sh -c "for i in \$(seq $R); do curl -s -o /dev/null http://127.0.0.1:8080/api/bikes/B17; done"; sleep 1
  printf '%s\t%s\t%s\n' "$name" $((($(size $N-edge) - b) / R)) $((($(size $N-app) - a) / R)); docker rm -fv $N-app $N-edge > /dev/null; }
undo "docker rm -fv $N-app $N-edge"
one 평소 > "$TMP/r"; one "앱만 DEBUG" -e LOGGING_LEVEL_ROOT=DEBUG >> "$TMP/r"
{ printf '앱의 설정\t앞문이 적은 것\t앱이 적은 것\t한 달에 1억 번이면\t로그 값 (받기만)\n'
  $PY - "$TMP/r" "$LAB/infra/prices.json" <<'EOF'
import json, sys
P = json.load(open(sys.argv[2]))
for l in open(sys.argv[1]):
    n, e, a = l.rstrip('\n').split('\t'); gb = (int(e) + int(a)) * 1e8 / 1e9; print(n, f'{e}바이트', f'{int(a):,}바이트', f'{gb:,.0f}GB', f"${gb * P['log_in_gb']:,.0f}", sep='\t')
EOF
} | table
