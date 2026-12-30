# 33-03 실습. 26-01의 쿠버네티스에 이스티오를 넣고, 똑같은 방 셋에서 메시만 다르게 켜 봐요.  cd _examples/33-03 && . ./lib.sh && town
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
M="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; . "$M/../26-01/lib.sh"
ISTIO=1.32.2
# town    클러스터와 이스티오를 켜고 방 셋(plain, side, ambi)에 같은 앱을 넣어요. 아직 아무 방도 메시가 아니에요
town() { local r n; up /ex/33-03/rooms.yaml 2>&1 | grep -v "no matching"; docker pull -q "istio/istioctl:$ISTIO" > /dev/null
  for n in 1 2; do docker exec "net26-node$n-1" mount --make-rshared /; done            # 노드에서 만든 연결을 프록시의 상자도 보게 해요
  curl -sSL https://github.com/kubernetes-sigs/gateway-api/releases/download/v1.4.0/standard-install.yaml | k apply --server-side -f - > /dev/null
  docker run --rm "istio/istioctl:$ISTIO" manifest generate --set profile=ambient --set values.global.platform=k3s \
    --set values.cni.ambient.ipv6=false > /tmp/istio.yaml          # 실습망에는 IPv6가 없어서 꺼요
  k create ns istio-system > /dev/null; k apply --server-side -f - < /tmp/istio.yaml > /dev/null 2>&1; sleep 3; k apply --server-side -f - < /tmp/istio.yaml > /dev/null
  k -n istio-system set env ds/ztunnel IPV6_ENABLED=false > /dev/null
  for n in deploy/istiod ds/istio-cni-node ds/ztunnel; do k -n istio-system rollout status "$n" --timeout=200s > /dev/null || k -n istio-system get pods; done
  for r in plain side ambi; do sed "s/ROOM/$r/" "$M/room.yaml" | k apply -f - > /dev/null; done
  for r in plain side ambi; do ready "$r"; done; echo "이스티오와 방 셋이 켜졌어요"; }
ready() { k -n "$1" rollout status deploy/bikes deploy/pay --timeout=120s > /dev/null; k -n "$1" wait --for=condition=Ready pod --all --timeout=60s > /dev/null 2>&1; }
# join side   방을 메시에 넣어요. side는 Pod를 다시 켜야 프록시가 붙고, ambi는 이름표만 붙이면 돼요
join() { if [ "$1" = side ]; then k label ns side istio-injection=enabled > /dev/null; k -n side rollout restart deploy > /dev/null; ready side
  else k label ns "$1" istio.io/dataplane-mode=ambient > /dev/null; sleep 5; fi; }
rooms() { k get pods -A -o custom-columns='방:.metadata.namespace,POD:.metadata.name,켜진 때:.status.startTime,앱:.spec.containers[*].name,프록시:.spec.initContainers[*].name' | grep -E '방|plain|side|ambi'; }
pid_of() { local p c; p=$(k -n "$2" get pod -l "app=$3" --field-selector "spec.nodeName=node$1" -o jsonpath='{.items[0].metadata.name}' < /dev/null)
  c=$(docker exec "net26-node$1-1" crictl ps -q --name '^app$' --label "io.kubernetes.pod.name=$p" 2> /dev/null | head -1); docker exec "net26-node$1-1" crictl inspect -o go-template --template '{{.info.pid}}' "$c"; }
from() { node 1 nsenter -n -t "$(pid_of 1 "$1" pay)" "${@:2}"; }      # from ambi curl ...   그 방의 pay가 있는 네트워크에서 돌려요
at() { k -n "$1" get svc bikes -o jsonpath='{.spec.clusterIP}'; }
# ask ambi 500   그 방의 pay가 bikes를 한 연결로 500번 불러요. 걸린 시간의 가운데 값과 99번째 백분위예요
ask() { from "$1" sh -c 'i=0; while [ $i -lt $2 ]; do echo "url=\"http://$1/\""; echo "output=/dev/null"; i=$((i+1)); done > /tmp/u; curl -s -m 60 -H "Host: bikes" -w "%{http_code} %{time_total}\n" -K /tmp/u' - "$(at "$1")" "$2" \
  | sort -k2 -n | awk -v r="$1" '{c[$1]++; a[NR]=$2*1000} END {printf "%-6s 가운데 %.2fms  99번째 %.2fms  ", r, a[int(NR/2)+1], a[int(NR*0.99)]; for (x in c) printf " %s: %d번", x, c[x]; print ""}'; }
# weigh   노드마다 프록시가 몇 개고 메모리를 얼마나 쓰는지 봐요
weigh() { local n; for n in 1 2; do node $n sh -c 'for p in /proc/[0-9]*; do c=$(cat $p/comm 2>/dev/null); case "$c" in envoy|pilot-agent|ztunnel) echo "$c $(awk "/VmRSS/ {print \$2}" $p/status)";; esac; done' | awk -v n=$n '{c[$1]++; m[$1]+=$2} END {for (x in c) printf "node%s  %-12s %d개  %.0fMB\n", n, x, c[x], m[x]/1024}'; done; }
# waypoint   ambi 방에 요청을 읽는 프록시를 하나 켜고, bikes로 가는 것이 그것을 지나게 해요
waypoint() { k apply -f - < "$M/waypoint.yaml" > /dev/null; k label ns ambi istio.io/use-waypoint=waypoint --overwrite > /dev/null; k -n ambi wait --for=condition=Programmed gateway/waypoint --timeout=60s > /dev/null; sleep 3; }
# rule pod / rule service   "GET만" 규칙을 노드의 프록시(pod)에게, 또는 웨이포인트(service)에게 맡겨요.  rule off는 걷어요
rule() { local t; case "$1" in off) k -n ambi delete authorizationpolicy get-only > /dev/null; sleep 2; return;; pod) t='selector: { matchLabels: { app: bikes } }';; *) t='targetRefs: [{ kind: Service, group: "", name: bikes }]';; esac
  sed "s/TARGET/$t/" "$M/get-only.yaml" | k apply -f - > /dev/null; sleep 3; }
# try   ambi의 pay가 GET과 POST를 한 번씩 해 봐요
try() { local m; for m in GET POST; do echo "$m $(from ambi curl -s -m 3 -o /dev/null -w '%{http_code} %{errormsg}' -X $m -H 'Host: bikes' "http://$(at ambi)/")"; done; }
hold() { from "$1" python3 - "$(at "$1")" "$2" < "$M/hold.py"; }                 # hold ambi 10   10초 동안 두 손님이 물어요
later() { (sleep "$1"; "${@:2}" > /dev/null 2>&1) & }                               # later 3 crash ambi   3초 뒤에 해요
# crash side / crash ambi   bikes 쪽의 프록시를 죽여요. side는 bikes 하나의 것, ambi는 2번 노드의 것이에요
crash() { local a; a=$(pid_of 2 "$1" bikes); if [ "$1" = side ]; then node 2 sh -c 'n=$(readlink /proc/$1/ns/net); for p in /proc/[0-9]*; do [ "$(cat $p/comm)" = envoy ] && [ "$(readlink $p/ns/net)" = "$n" ] && kill -9 "${p#/proc/}"; done' - "$a"
  else node 2 sh -c 'for p in /proc/[0-9]*; do [ "$(cat $p/comm)" = ztunnel ] && kill -9 "${p#/proc/}"; done'; fi; }
swap() { k -n istio-system rollout restart ds/ztunnel; }                             # 노드의 프록시를 새 판으로 차례차례 바꾸는 흉내
# doors ambi   그 방의 bikes Pod 안에 열려 있는 문(포트)과 연 프로그램
doors() { node 2 nsenter -n -t "$(pid_of 2 "$1" bikes)" ss -ltnpH | awk '{n=split($4,a,":"); split($6,b,"\""); print a[n], b[2]}' | sort -n | uniq | paste -sd, | sed 's/,/, /g'; }
# who   노드의 프록시가 적은 마지막 연결. 누가 누구에게 갔는지 이름(신분증)으로 남아요
who() { k -n istio-system logs ds/ztunnel --tail 200 2> /dev/null | grep "direction=\"outbound\"" | tail -1 | grep -oE '(src.addr|src.identity|dst.addr|dst.hbone_addr|dst.identity)="?[^ "]*"?'; }
crowd() { local r; for r in side ambi; do k -n $r scale deploy/bikes --replicas="$1" > /dev/null; done; for r in side ambi; do ready $r; done; sleep 4; }     # crowd 20   두 방의 bikes를 20개로
why() { k -n ambi get authorizationpolicy get-only -o jsonpath='{.status.conditions[0].message}'; echo; }                # 규칙의 상태에 적힌 까닭
