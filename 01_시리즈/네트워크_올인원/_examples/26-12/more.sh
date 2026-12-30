# 26-12에서 더 쓰는 짧은 이름들.  cd _examples/26-12 && . ./more.sh && fare_up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
export OFF=traefik,servicelb,local-storage,gateway-api-crd      # CPU를 재는 metrics-server는 켜 둬요
W=/ex/26-12
# fare_up    클러스터, 한도가 40개인 DB, 요금 앱 둘을 켜고 CPU가 재지기 시작할 때까지 기다려요
fare_up() { local n; up; docker build -q -t fare:1 "$Q/../26-12/app" > /dev/null; docker save fare:1 -o /tmp/fare.tar
  for n in 1 2; do docker exec -i "net26-node$n-1" ctr -n k8s.io images import - < /tmp/fare.tar > /dev/null & done; wait
  k apply -f $W/db.yaml > /dev/null; k wait --for=condition=Ready pod/db --timeout=200s > /dev/null
  k apply -f $W/fare.yaml > /dev/null; k rollout status deploy/fare > /dev/null; until k top pods -l app=fare > /dev/null 2>&1; do sleep 2; done; }
load() { k exec -i pay -- python3 - "$@" < "$Q/../26-12/load.py"; }           # load '/fares/7?cpu=15' 초 초당_건수 [keep]
# used    DB가 지금 받은 연결 수. 자리가 없으면 이 물음도 거절돼요
used() { k exec db -- mariadb -ushop -pshop-local-only -N -e "SELECT CONCAT('DB 연결 ', VARIABLE_VALUE, '개') FROM information_schema.GLOBAL_STATUS WHERE VARIABLE_NAME='THREADS_CONNECTED'" 2>&1 | grep -o 'DB 연결.*\|Too many connections' | head -1; }
# fresh POOL=10    HPA를 떼고, 앱을 그 풀로 두 개만 새로 켜요
fresh() { k delete hpa fare --ignore-not-found > /dev/null; k delete deploy fare > /dev/null; k apply -f $W/fare.yaml > /dev/null; k set env deploy/fare "$1" > /dev/null; k rollout status deploy/fare > /dev/null; until k top pods -l app=fare 2> /dev/null | grep -c fare- | grep -q 2; do sleep 2; done; }
# watch_hpa 초    15초마다 CPU, 바라는 수, 준비된 수, DB 연결 수를 한 줄로
watch_hpa() { local s=$SECONDS; while [ $((SECONDS - s)) -lt "$1" ]; do printf '%3d초  %s  준비 %s  %s\n' $((SECONDS - s)) "$(k get hpa fare --no-headers | awk '{print $3, $4, "바라는 수", $7}')" "$(k get deploy fare -o jsonpath='{.status.readyReplicas}')" "$(used)"; sleep 14; done; }
