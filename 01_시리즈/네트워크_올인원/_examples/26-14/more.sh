# 26-14에서 더 쓰는 짧은 이름들.  cd _examples/26-14 && . ./more.sh && shop_up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
W=/ex/26-14; export OFF=traefik,metrics-server,servicelb,local-storage       # Gateway API의 종류를 켜요
one() { k get pods -l app=bikes --field-selector status.phase=Running -o jsonpath='{.items[0].metadata.'"${1:-name}"'}' 2> /dev/null; }
# shop_up    클러스터를 켜고 앱과 프록시를 올려요
shop_up() { up $W/shop.yaml; until k get crd httproutes.gateway.networking.k8s.io > /dev/null 2>&1; do sleep 1; done
  k apply -f /ex/26-08/controller.yaml > /dev/null; k -n front rollout status deploy/traefik > /dev/null; until rungs | grep -q '밖에서=됨'; do sleep 1; done; }
from() { k exec -i "$1" -- python3 - "${@:2}" < "$Q/../26-14/see.py" 2> /dev/null; }
# rungs    안쪽에서 바깥쪽으로 자리를 넓혀 가며 부르고, 자리마다의 결과를 적어요
rungs() { local p ip svc; p=$(k get pods -l app=bikes -o jsonpath='{.items[-1:].metadata.name}'); ip=$(k get pod "$p" -o jsonpath='{.status.podIP}'); svc=$(k get svc bikes -o jsonpath='{.spec.clusterIP}')
  { from "$p" "앱 안에서=http://127.0.0.1:8080/"; from near "같은 노드의 Pod에서=http://$ip:8080/"
    from pay "다른 노드의 Pod에서=http://$ip:8080/" "서비스의 주소로=http://$svc/" "서비스의 이름으로=http://bikes/"
    guest python3 - "밖에서=http://172.28.89.11:30080/bikes" < <(sed 's/urlopen(url,/urlopen(urllib.request.Request(url, headers={"Host": "api.example.com"}),/' "$Q/../26-14/see.py"); } | tr '\n' '|' | sed 's/|$/\n/; s/|/ | /g'; }
# break_it 이름    하나를 고장 내요.   fix_it    되돌려요
break_it() { case $1 in
  안에서만) k set env deploy/bikes HOST=127.0.0.1 ;;
  이름표) k patch svc bikes -p '{"spec":{"selector":{"app":"bike"}}}' ;;
  포트) k patch svc bikes -p '{"spec":{"ports":[{"port":80,"targetPort":80}]}}' ;;
  정책) k apply -f $W/deny.yaml ;;
  봉투) for n in 1 2; do node $n iptables -I INPUT -p udp --dport 8472 -j DROP; done ;;
  DNS) k -n kube-system scale deploy coredns --replicas 0 ;;
  규칙) k patch ingress bikes --type json -p '[{"op":"replace","path":"/spec/rules/0/http/paths/0/backend/service/name","value":"bike"}]' ;;
  esac > /dev/null 2>&1; sleep 6; }
fix_it() { { for n in 1 2; do node $n iptables -D INPUT -p udp --dport 8472 -j DROP; done; k delete networkpolicy deny; k -n kube-system scale deploy coredns --replicas 1
    k replace --force -f $W/shop.yaml; k wait --for=condition=Ready pod --all --timeout=60s; k -n kube-system rollout status deploy coredns; } > /dev/null 2>&1; sleep 3; }
# freeze Pod이름    그 앱을 멈춰 세워요. 프로그램은 살아 있는데 아무 일도 안 해요.   thaw Pod이름    다시 움직이게 해요
pid_of() { local n c; n=$(k get pod "$1" -o jsonpath='{.spec.nodeName}'); c=$(docker exec "net26-$n-1" crictl ps -q --label "io.kubernetes.pod.name=$1" | head -1); echo "${n#node} $(docker exec "net26-$n-1" crictl inspect -o go-template --template '{{.info.pid}}' "$c")"; }
freeze() { set -- $(pid_of "$1"); node "$1" kill -STOP "$2"; }
thaw() { set -- $(pid_of "$1"); node "$1" kill -CONT "$2"; }
# tally 30    정산이 서비스를 여러 번 한꺼번에 불러 결과마다 몇 번인지 세요
tally() { from pay $(for i in $(seq "$1"); do echo "$i=http://bikes/"; done) | cut -d= -f2 | sort | uniq -c; }
# each    서비스의 목록에 있는 Pod을 주소로 하나씩 불러요
each() { from pay $(k get endpointslices -l kubernetes.io/service-name=bikes -o jsonpath='{range .items[*].endpoints[?(@.conditions.ready==true)]}{.targetRef.name}{"=http://"}{.addresses[0]}{":8080/\n"}{end}'); }
# no_cni 2    노드의 CNI 준비 파일을 치워요.   cni_back 2    되돌려요
no_cni() { docker exec "net26-node$1-1" mv /run/flannel/subnet.env /run/flannel/kept; }
cni_back() { docker exec "net26-node$1-1" mv /run/flannel/kept /run/flannel/subnet.env; }
