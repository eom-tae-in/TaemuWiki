# 30-41에서 더 쓰는 짧은 이름들.  cd _examples/30-41 && . ./more.sh && up && outside
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
again()   { k -n kube-system rollout restart deploy coredns > /dev/null; k -n kube-system rollout status deploy coredns > /dev/null; sleep 3; }
outside() { k apply -f /ex/30-41/outside.yaml > /dev/null; again; }                                                        # 바깥 이름 pay.example.com을 만들어요
# small 30    CoreDNS 하나가 쓸 수 있는 CPU를 30m(CPU 하나의 0.03)으로 줄여요
small()   { k -n kube-system set resources deploy coredns --requests=cpu=10m "--limits=cpu=${1}m" > /dev/null; k -n kube-system rollout status deploy coredns > /dev/null; sleep 3; tight "$1"; }
grow()    { k -n kube-system scale deploy coredns "--replicas=$1" > /dev/null; k -n kube-system rollout status deploy coredns > /dev/null; sleep 3; tight "$2"; }      # grow 6 30   CoreDNS를 여섯 개로
# 컨테이너 안의 k3s가 CPU 한도를 못 거는 컴퓨터가 있어서, 안 걸렸으면 직접 적어요
tight()   { local n; for n in 1 2; do docker exec -e "M=$1" "net26-node$n-1" sh -c 'for c in $(crictl ps -q --name coredns); do p=$(crictl inspect -o go-template --template "{{.info.pid}}" "$c")
    f=/sys/fs/cgroup/cpu$(awk -F: "\$2 ~ /cpu/ {print \$3; exit}" "/proc/$p/cgroup" | sed "s|^/docker/[0-9a-f]*||")/cpu.cfs_quota_us; [ "$(cat "$f" 2>/dev/null)" != -1 ] || echo "$((M * 100))" > "$f"; done'; done; }
dns_ip()  { k -n kube-system get pods -l k8s-app=kube-dns --field-selector status.phase=Running -o jsonpath='{.items[0].status.podIP}'; }
asked()   { node 1 curl -s "http://$(dns_ip):9153/metrics" | awk '/^coredns_dns_requests_total/ {n += $2} END {print n + 0}'; }             # CoreDNS가 지금까지 받은 질문의 수
load()    { k exec -i "${4:-pay}" -- python3 - "$1" "$2" "$3" < "$Q/../30-41/load.py"; }                                                       # load pay.example.com 200 10
# per pay.example.com    이름을 20번 찾는 동안 CoreDNS가 받은 질문의 수
per()     { local a; a=$(asked); load "$1" 10 2 > /dev/null; echo "$1  이름 20번에 질문 $(( $(asked) - a ))번"; }
# both pay.example.com    그 이름을 1초에 200번 찾는 동안, 상관없는 bikes도 1초에 5번 찾아 봐요
both()    { ( load bikes 5 "${2:-8}" > /tmp/bikes41.txt & load "$1" 200 "${2:-8}"; wait ); echo "같은 때의 bikes"; cat /tmp/bikes41.txt; }
# who    3초 동안 CoreDNS에 온 질문을 세어, 많이 온 것부터 보여요: 수, 보낸 Pod의 주소, 물은 이름
who()     { local n ip; k -n kube-system get pods -l k8s-app=kube-dns -o jsonpath='{range .items[*]}{.spec.nodeName} {.status.podIP}{"\n"}{end}' | while read -r n ip; do
    node "${n#node}" timeout 3 tcpdump -lnn -i cni0 "udp dst port 53 and dst host $ip" 2> /dev/null < /dev/null; done | awk '{ sub(/\.[0-9]+$/, "", $3); for (i = 6; i < NF; i++) if ($i ~ /^A+\?$/) n[$3 " " $(i + 1)]++ } END { for (k in n) print n[k], k }' | sort -rn | head -"${1:-5}"; }
