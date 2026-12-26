# 35장: A 지역의 사진 검사가 몰리는 중에 배포까지 해요. AI 노드를 나눠도 B 지역이 느려지나 (F06)
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/moduta-lab.sh"; use_cluster lab; ns=region-$$; new_ns $ns; "$LAB/cluster" load python:3.12-alpine
mod_db 1 100
mod_deploy ai ai 1 '            - { name: AI_COST, value: 100ms }' '{ limits: { cpu: "1" } }'; k expose deploy ai --port=8080 > /dev/null
k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k rollout status deploy/ai --timeout=90s > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; k cp scripts/inside/region.py client:/region.py > /dev/null
try() { local name=$1 slots=$2 wait=$3
  mod_deploy api api 3 "            - { name: AI_URL, value: 'http://ai:8080' }
            - { name: AI_SLOTS, value: '$slots' }
            - { name: AI_TIMEOUT, value: '$wait' }
            - { name: DB_POOL, value: '6' }" '{}' '' '          lifecycle: { preStop: { sleep: { seconds: 5 } } }'
  k expose deploy api --port=80 --target-port=8080 > /dev/null 2>&1; k rollout status deploy/api --timeout=120s > /dev/null; sleep 12
  k exec client -- python /region.py http://api 40 & local c=$!; ( sleep 12; k rollout restart deploy/api > /dev/null ) &
  : > "$TMP/conn"; while kill -0 $c 2>/dev/null; do sql "select count(*) from pg_stat_activity where usename='moduta' and backend_type='client backend' and pid <> pg_backend_pid()" >> "$TMP/conn" 2>/dev/null; sleep 0.4; done
  k exec client -- cat /tmp/rows.json > "$TMP/rows"; $PY - "$TMP" "$name" <<'P'
import json, sys
R = json.load(open(sys.argv[1] + '/rows')); most = max(int(x) for x in open(sys.argv[1] + '/conn') if x.strip().isdigit())
b = [r for r in R if r[0].startswith('B') and r[1] >= 5]; ms = sorted(r[3] for r in b); bad = sum(r[2] != 200 for r in b)
a = [r for r in R if r[0].startswith('A')]; ok = sum(r[2] == 200 for r in a); late = sum(r[4] for r in a)
print(sys.argv[2], f'{ms[len(ms) // 2] * 1000:.0f}ms', f'{ms[int(len(ms) * .95)] * 1000:.0f}ms', f'{bad}/{len(b)}', f'{ok} / {late} / {len(a) - ok - late}', most, sep='\t')
P
  k rollout status deploy/api --timeout=120s > /dev/null; }
{ printf 'AI를 부르는 방법\tB 절반\tB 95%%\tB 실패\tA: 됨 / 나중에 / 실패\tDB 연결 최대\n'
  try "자리 제한 없음, 10초 기다림" 1000 10s
  try "Pod마다 자리 넷, 1초" 4 1s; } | table
