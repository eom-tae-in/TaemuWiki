# 26-02에서 더 쓰는 짧은 이름들.  cd _examples/26-02 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
# empty    1번 노드에 빈 네트워크 공간을 하나 만들고, 그 자리를 room에 적어요.  room ip addr    그 자리에서 돌려요
empty() { docker exec -d net26-tool1-1 unshare -n sleep 600; sleep 0.5; ROOM=$(node 1 pgrep -n -x sleep); }
room()  { node 1 nsenter -n -t "$ROOM" "$@"; }
# plug ADD    그 자리에 CNI 플러그인을 불러요.  plug DEL    뽑아요
plug()  { docker exec net26-node1-1 sh /ex/26-02/plug.sh "$1" "$ROOM"; }
# crash pay    그 Pod의 앱을 강제로 꺼요(컨테이너만 다시 켜져요)
crash() { local n c p; n=$(k get pod "$1" -o jsonpath='{.spec.nodeName}'); n=${n#node}; c=$(docker exec "net26-node$n-1" crictl ps -q --label "io.kubernetes.pod.name=$1" | head -1)
  p=$(docker exec "net26-node$n-1" crictl inspect -o go-template --template '{{.info.pid}}' "$c"); node "$n" kill -9 "$p"; }
# fill    1번 노드의 주소 장부를 억지로 가득 채워요.  unfill    채운 것만 지워요
fill()   { docker exec net26-node1-1 sh -c 'cd /var/lib/cni/networks/cbr0; for i in $(seq 2 254); do [ -f 10.42.0.$i ] || echo leak > 10.42.0.$i; done; echo "적힌 주소 $(ls 10.* | wc -l)개"'; }
unfill() { docker exec net26-node1-1 sh -c 'cd /var/lib/cni/networks/cbr0; grep -lx leak 10.* | xargs rm; echo "적힌 주소 $(ls 10.* | wc -l)개"'; }
on_node() { echo '{"spec":{"nodeName":"node'"$1"'","containers":[{"name":"app","image":"shop:1","imagePullPolicy":"IfNotPresent"}]}}'; }     # k run … --overrides="$(on_node 1)"   그 노드에 놓아요
why() { k get events --field-selector "involvedObject.name=$1,type=Warning" -o custom-columns=R:.reason,M:.message --no-headers | sed 's/sandbox "[0-9a-f]*"/sandbox …/' | sort -u | tail -1; }     # why full    켜지지 못한 까닭
