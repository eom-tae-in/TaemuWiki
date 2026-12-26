# 29장: 문과 길을 한 곳씩 틀리게 적으면. 상태의 말과 코드, 답한 사람
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_gateway; ns=fault-$$; other=fault-$$-pay; new_ns $other; new_ns $ns; . "$LAB/scripts/inside/door.sh"
ride_up 1; k -n $other create service clusterip pay --tcp=80:8080 > /dev/null; door_up
who() { case $1 in *MAP_*|*AVAILABLE*) echo 앱;; 404*|5*) echo 문;; *) echo -;; esac; }
row() { local a; a=$(at 80 "${3:-}" "${4:-}"); printf '%s\t%s\t%s\t%s\n' "$1" "${a/ AVAILABLE v7/ …}" "$(who "$a")" "$(why)"; }
why() { for c in Accepted ResolvedRefs; do cond httproute ride $c; done | sed -n 's/^False //p' | paste -sd' ' | grep . || echo -; }   # 두 상태 가운데 False인 것의 까닭
patch() { k patch httproute ride --type=json -p "$1" > /dev/null; sleep 5; }
reset() { k delete httproute ride > /dev/null 2>&1; part route | k apply -f - > /dev/null; until_ok 100 'at 80 | grep -q 200'; }
{ printf '틀린 곳\t받은 답\t답한 이\t길(Route)에 적힌 까닭\n'
  row "없음"
  row "다른 Host로 부름" "" www.other.example
  row "Route에 없는 경로" "" api.moduta.example /admin
#region broken
  patch '[{"op":"replace","path":"/spec/hostnames/0","value":"api.other.example"}]'
  row "Gateway에 없는 Host"; reset
  patch '[{"op":"replace","path":"/spec/rules/0/backendRefs/0/name","value":"ride-apis"}]'
  row "Service 이름의 오타"; reset
  patch "[{\"op\":\"replace\",\"path\":\"/spec/rules/0/backendRefs/0\",\"value\":{\"name\":\"pay\",\"namespace\":\"$other\",\"port\":80}}]"
  row "허락 없이 옆 공간으로"; reset
#endregion broken
  k scale deploy ride-api --replicas=0 > /dev/null; sleep 6; row "준비된 Pod가 0개"
  k create configmap off --from-literal=RELEASE_ID=r2 --from-literal=MAP_ENABLED=false > /dev/null; k patch deploy ride-api --type=json -p '[{"op":"replace","path":"/spec/template/spec/containers/0/envFrom/0/configMapRef/name","value":"off"},{"op":"replace","path":"/spec/replicas","value":1}]' > /dev/null
  k rollout status deploy/ride-api --timeout=90s > /dev/null; sleep 3; row "지도 기능을 끈 r2를 올림"
} | table
