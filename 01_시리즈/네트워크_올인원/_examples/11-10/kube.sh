# . ../11-10/kube.sh 로 읽어요 (_examples/11-02에서)
# MORE_COMPOSE="-f 파일": 내 컴퓨터에만 필요한 compose 설정이 있을 때
DC="docker compose -f compose.yaml -f slow.yaml -f ../11-10/kube.yaml ${MORE_COMPOSE:-}"
k() { $DC exec -T node kubectl "$@"; }
# in_pod app getent ahosts web: Pod 안에서 실행
in_pod() { pod=$1; shift; k -n shop exec "$pod" -- "$@"; }
# asked app api.example.com: 그 이름을 한 번 찾게 하고, CoreDNS가 받은 질문을 보여 줘요
asked() {
  sleep 1; since=$(date -u +%Y-%m-%dT%H:%M:%SZ); sleep 1
  in_pod "$1" getent ahosts "$2" > /dev/null; sleep 1
  k -n kube-system logs deploy/coredns --since-time="$since" |
    awk '/ IN /{ gsub(/"/, ""); for (i = 1; i <= NF; i++) if ($i == "IN") { type = $(i-1); name = $(i+1) }
      for (i = 1; i <= NF; i++) if ($i ~ /^(NOERROR|NXDOMAIN|SERVFAIL)$/) code = $i
      printf "%-4s %-45s %s\n", type, name, code }'
}
# requests: CoreDNS가 지금까지 받은 질문의 수
requests() {
  k get --raw "/api/v1/namespaces/kube-system/services/kube-dns:metrics/proxy/metrics" |
    awk '/^coredns_dns_requests_total/ { n += $NF } END { printf "%d\n", n }'
}
# ready: 클러스터의 CoreDNS가 뜰 때까지 기다려요. 처음에는 이미지를 받느라 몇 분 걸려요
ready() {
  until k -n kube-system get pods -l k8s-app=kube-dns 2> /dev/null | grep -q "1/1"; do sleep 3; done
}
# coredns log.yaml: CoreDNS의 추가 설정을 바꾸고 다시 켜요
coredns() {
  k apply -f "/lab/$1" > /dev/null
  k -n kube-system rollout restart deploy/coredns > /dev/null
  k -n kube-system rollout status deploy/coredns --timeout=120s | tail -1; sleep 4
}
# many app api.example.com: 저장하지 않고 1,000번 찾아, 걸린 시간과 CoreDNS가 받은 질문 수를 봐요
many() {
  k -n shop exec -i "$1" -- sh -c 'cat > /tmp/Many.java' < ../11-10/Many.java
  before=$(requests); in_pod "$1" java /tmp/Many.java "$2" 1000
  echo "$1 $2: 질문 $(($(requests) - before))개"
}
