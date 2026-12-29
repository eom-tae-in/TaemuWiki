#!/usr/bin/env bash
# ./lab.sh heal|net|conn|surge|scale|roll|stuck|limit|hpa   cluster.sh up으로 띄운 실습 클러스터에서만 실행해요
set -euo pipefail
cd "$(dirname "$0")"
k() { docker exec k15 kubectl "$@"; }
pods() { k get pods -l app=rental --no-headers -o custom-columns=N:.metadata.name,S:.status.phase,R:.status.containerStatuses[0].ready 2>/dev/null; }
db() { docker exec k15-pg psql -U postgres -d lab -Atc "$1"; }
conns() { db "select count(*) from pg_stat_activity where usename = 'app'"; }
busy() { db "select count(*) from pg_stat_activity where usename = 'app' and state = 'active'"; }
scale() { k scale deployment/rental --replicas="$1" >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null
          until [ "$(pods | wc -l)" = "$1" ]; do sleep 0.5; done; }
reset() { docker exec -i k15 kubectl replace --force -f - < app.yaml >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; }
noprobe() { k patch deployment rental --type=json -p '[{"op":"remove","path":"/spec/template/spec/containers/0/readinessProbe"}]' >/dev/null; }
load() { java Load.java "http://127.0.0.1:30080$1" "$2" "$3"; }

case "$1" in
heal)
  echo "[Pod 하나를 지우면]"; victim=$(pods | head -1 | cut -d' ' -f1)
  echo "  지우기 전: $(pods | wc -l)개"; k delete pod "$victim" --wait=false >/dev/null; t=$(date +%s%N)
  until [ "$(pods | grep -v "$victim" | grep -c true)" = 3 ]; do sleep 0.2; done
  echo "  $(( ($(date +%s%N) - t) / 1000000 ))ms 뒤 준비된 Pod가 다시 3개. 새 이름: $(k get pods -l app=rental --sort-by=.metadata.creationTimestamp -o name | tail -1)";;
net)
  echo "[Service 주소와 그 뒤의 Pod 주소]"; echo "  Service: $(k get svc rental -o jsonpath='{.spec.clusterIP}:{.spec.ports[0].port}')"
  echo "  준비된 Pod: $(k get endpointslice -l kubernetes.io/service-name=rental -o jsonpath='{range .items[0].endpoints[*]}{.addresses[0]} {end}')"
  echo "[노드의 네트워크 규칙]  Service 주소로 가는 연결을 Pod 하나로 바꿔 보내요"
  docker exec k15 iptables-save -t nat | grep -E 'KUBE-SVC.*rental' | grep -oE '(--probability [0-9.]+ )?-j KUBE-SEP.*' | sed -E 's/-j KUBE-SEP.*/→ Pod/; s/^/  /'
  echo "[클러스터 안의 이름 풀이]"; docker exec k15 nslookup rental.default.svc.cluster.local "$(k get svc -n kube-system kube-dns -o jsonpath='{.spec.clusterIP}')" | grep -A1 'Name:' | sed 's/^/  /';;
conn)
  scale 3; sleep 2; echo "[Pod 3개, 풀 상한 20]  설정상 최대 60.  실제 열린 연결 $(conns)개, 그중 일하는 연결 $(busy)개"
  k scale deployment/rental --replicas=8 >/dev/null; sleep 14
  echo "[Pod 8개, 풀 상한 20]  설정상 최대 160. 실제 열린 연결 $(conns)개, 그중 일하는 연결 $(busy)개"
  echo "  DB의 한도 $(db 'show max_connections')개, 그중 관리자용 $(db 'show superuser_reserved_connections')개"
  echo "  DB가 거절한 기록 $(docker logs --since 16s k15-pg 2>&1 | grep -c FATAL)번: $(docker logs --since 16s k15-pg 2>&1 | grep -m1 -o 'FATAL:.*')"
  echo "  준비된 Pod는 $(pods | grep -c true)개. 앱의 준비 확인이 DB를 보지 않아서 모두 준비됨으로 보여요"
  scale 3;;
surge)
  k set env deployment/rental POOL_MAX=5 >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; scale 8; sleep 3
  echo "[Pod 8개, 풀 상한 5]  배포 전 연결 $(conns)개"
  k set env deployment/rental VERSION=v2 >/dev/null; most=0; when=
  for i in $(seq 40); do n=$(conns); if [ "$n" -gt "$most" ]; then most=$n; when=$(k get pods -l app=rental --no-headers | awk '{print $3}' | sort | uniq -c | awk '{printf "%s %s개  ", $2, $1}'); fi; sleep 0.4; done
  k rollout status deployment/rental --timeout=60s >/dev/null
  echo "  배포 중 가장 많았던 연결 ${most}개 (그때의 Pod: $when)"; sleep 7; echo "  배포가 끝난 뒤 연결 $(conns)개"
  k set env deployment/rental POOL_MAX=20 >/dev/null; scale 3;;
scale)
  k scale deployment/rental --replicas=1 >/dev/null; k set env deployment/rental POOL_MAX=5 >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null
  echo "[Pod마다 풀 5개, 손님 200명]"
  for n in 1 2 4 8; do scale $n; sleep 2
    echo "  Pod $n개  부딪히지 않는 일: $(load /approve 200 4 | sed 's/, p99.*//')"; echo "           같은 행을 고치는 일: $(load '/approve?hot' 200 4 | sed 's/, p99.*//')"; done
  k set env deployment/rental POOL_MAX=20 >/dev/null; scale 3;;
roll)
  scale 3
  echo "[준비 확인과 우아한 종료가 있을 때]"; load /approve 20 22 > /tmp/k15a & sleep 2
  k set env deployment/rental VERSION=v2 >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; wait $!; echo "  $(cat /tmp/k15a)"
  noprobe
  k set env deployment/rental GRACEFUL=false >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; sleep 5
  echo "[둘 다 없을 때]"; load /approve 20 22 > /tmp/k15b & sleep 2
  k set env deployment/rental VERSION=v3 >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; wait $!; echo "  $(cat /tmp/k15b)"
  rm -f /tmp/k15a /tmp/k15b; reset;;
stuck)
  reset; echo "[켜지지 않는 버전을 배포: 준비 확인이 있을 때]"; k set env deployment/rental WARMUP_MS=9999999 >/dev/null
  k rollout status deployment/rental --timeout=8s 2>&1 | grep -v Warn | tail -1 | sed 's/^/  /' || true
  k get pods -l app=rental --no-headers | awk '{print "  "$1"  준비 "$2"  "$3}'
  echo "  손님의 결과: $(load /version 5 2)"; k rollout undo deployment/rental 2>/dev/null | sed 's/^/  /'
  k rollout status deployment/rental --timeout=60s >/dev/null; noprobe; k rollout status deployment/rental --timeout=60s >/dev/null
  echo "[켜지지 않는 버전을 배포: 준비 확인이 없을 때]"; k set env deployment/rental WARMUP_MS=9999999 >/dev/null
  k rollout status deployment/rental --timeout=20s | tail -1 | sed 's/^/  /'; sleep 7
  k get pods -l app=rental --no-headers | awk '{print "  "$1"  준비 "$2"  "$3}'
  echo "  손님의 결과: $(load /version 5 2)"; reset;;
limit)
  echo "[CPU 100개를 요청]"; k run big --image=cs-rental:1 --image-pull-policy=Never --overrides='{"spec":{"containers":[{"name":"big","image":"cs-rental:1","imagePullPolicy":"Never","resources":{"requests":{"cpu":"100"}}}]}}' >/dev/null; sleep 3
  echo "  상태: $(k get pod big -o jsonpath='{.status.phase}')"; echo "  이유: $(k get events --field-selector involvedObject.name=big -o jsonpath='{.items[0].message}' | sed 's| preemption.*||')"; k delete pod big --wait=false >/dev/null
  echo "[메모리 한도 40Mi로 JVM 켜기]"; k run small --image=cs-rental:1 --restart=Never --overrides='{"spec":{"containers":[{"name":"small","image":"cs-rental:1","imagePullPolicy":"Never","command":["java","-Xms200m","-XX:+AlwaysPreTouch","-version"],"resources":{"limits":{"memory":"40Mi"}}}]}}' >/dev/null; sleep 5
  echo "  $(k get pod small -o jsonpath='{.status.containerStatuses[0].state.terminated.reason}, 종료 코드 {.status.containerStatuses[0].state.terminated.exitCode}')"; k delete pod small --wait=false >/dev/null;;
hpa)
  reset; scale 1; k autoscale deployment/rental --cpu=50% --min=1 --max=6 >/dev/null
  echo "[CPU 사용률 목표 50%, Pod 1~6개]"; load /version 100 62 > /tmp/k15h & t=$(date +%s)
  for i in 1 2 3 4 5 6 7 8 9 10 11 12; do sleep 5; echo "  $(( $(date +%s) - t ))초: $(k get hpa rental --no-headers | awk '{print $3" "$4"  Pod "$7"개"}')"; done
  wait; rm -f /tmp/k15h; k delete hpa rental >/dev/null; scale 3;;
esac
