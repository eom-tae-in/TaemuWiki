# 26-07에서 더 쓰는 짧은 이름들.  cd _examples/26-07 && . ./more.sh && up && two
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-05/more.sh"
two()  { k -n kube-system scale deploy coredns --replicas=2 > /dev/null; sleep 2; k -n kube-system rollout status deploy coredns > /dev/null; dns; }     # CoreDNS를 노드마다 하나씩, 둘로
dns()  { k -n kube-system get pods -l k8s-app=kube-dns -o jsonpath='{range .items[*]}{.status.podIP} {.spec.nodeName}{"\n"}{end}' | sort; }              # CoreDNS Pod의 주소와 노드
rtt()  { local s; for s in "$@"; do k exec -i pay -- python3 - "$s" bikes.default.svc.cluster.local < "$Q/../26-07/rtt.py"; done; }        # rtt 10.43.0.10    질문 하나에 걸리는 시간
find_name() { k exec -i "${3:-pay}" -- python3 - "$1" "$2" < "$Q/../26-07/find.py"; }                                                      # find_name bikes 20    앱처럼 이름을 20번 찾아요 (Alpine의 musl)
# find_glibc bikes 3    같은 Pod의 네트워크에서, 이번에는 Ubuntu의 glibc로 찾아요
find_glibc() { k exec pay -- cat /etc/resolv.conf | node 1 sh -c 'cat > /tmp/resolv'; node 1 sh -c 'cat > /tmp/find.py' < "$Q/../26-07/find.py"
  in_net pay unshare -m sh -c 'mount --bind /tmp/resolv /etc/resolv.conf; python3 /tmp/find.py "$@"' sh "$@"; }
hush() { node 2 iptables -I FORWARD -d "$(dns | awk '/node2/{print $1}')" -p udp --dport 53 -j DROP; }        # 노드 2의 CoreDNS로 가는 질문을 말없이 버려요 (노드가 갑자기 꺼진 것처럼)
unhush() { node 2 iptables -D FORWARD 1; }
# cached    노드마다 DNS 저장소를 둬요. 앱이 쓰던 주소(10.43.0.10)를 노드가 직접 받고, 그 패킷은 연결 추적을 건너뛰어요
cached() { local n; for n in 1 2; do node $n sh -c 'for ip in 169.254.20.10 10.43.0.10; do ip addr replace $ip/32 dev lo
    for p in udp tcp; do iptables -t raw -I PREROUTING -d $ip -p $p --dport 53 -j NOTRACK; iptables -t raw -I OUTPUT -s $ip -p $p --sport 53 -j NOTRACK; done; done'; done
  k apply -f - < "$Q/../26-07/cache.yaml" > /dev/null; k -n kube-system rollout status ds/dns-cache --timeout=60s > /dev/null
  until rtt 10.43.0.10 > /dev/null 2>&1; do sleep 1; done; }
# early soon    서비스를 만들기 전에 이름부터 물어요. 3초 뒤에 만들고, 언제 찾는지 봐요
early() { k exec -i pay -- python3 - "$1" < "$Q/../26-07/early.py" & sleep 3; k create service clusterip "$1" --tcp=80:80 > /dev/null; date '+%M:%S.%1N 서비스를 만들었어요'; wait; }
# allgone 10    CoreDNS를 모두 끄고, 그 초만큼 같은 이름을 계속 찾아요
allgone() { find_name bikes 1 > /dev/null; k -n kube-system scale deploy coredns --replicas=0 > /dev/null; k exec -i pay -- python3 - bikes "$1" < "$Q/../26-07/early.py"; }
