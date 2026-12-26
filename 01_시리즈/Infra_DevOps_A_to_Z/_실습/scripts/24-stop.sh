# 24장: 컨트롤 플레인의 부품을 하나씩 멈춰요. 이미 도는 앱은 어떻게 될까요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=stop-$$; new_ns $ns; "$LAB/cluster" load "$(image labapp)"
CP=if-$CLUSTER-control-plane; M=/etc/kubernetes/manifests
#region parts
off() { docker exec $CP mv $M/$1.yaml /etc/kubernetes/$1.off; until_ok 100 "! docker exec $CP crictl ps -q --name '^$1\$' | grep -q ."; }
on()  { docker exec $CP sh -c "[ ! -f /etc/kubernetes/$1.off ] || mv /etc/kubernetes/$1.off $M/$1.yaml"; until_ok 500 "docker exec $CP crictl ps -q --name '^$1\$' | grep -q . && k get --raw /readyz"; }
#endregion parts
for p in kube-scheduler kube-controller-manager kube-apiserver etcd; do undo "on $p"; done
k create deploy ride --image=lab/labapp:dev --replicas=2 --port=8080 > /dev/null; k expose deploy ride --type=NodePort --port=80 --target-port=8080 > /dev/null
k rollout status deploy/ride --timeout=90s > /dev/null || exit 1
node=$(docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' if-$CLUSTER-worker); url="http://$node:$(k get svc ride -o jsonpath='{.spec.ports[0].nodePort}')/who"
until_ok 60 "curl --noproxy '*' -sf -m 1 $url"
#region ask
serving() { local ok=0; for _ in $(seq 20); do curl --noproxy '*' -sf -m 1 "$url" > /dev/null && ok=$((ok+1)); done; echo "$ok/20"; }
try() {                                       # 이 부품이 없을 때 할 수 있는 일을 하나씩 해 봐요
  local a b c d e
  a=$(serving)
  k get pods --request-timeout=3s > /dev/null 2>&1 && b=돼요 || b="안 돼요"
  n=t-$2; k run $n --image=busybox:1.37 --restart=Never --request-timeout=3s -- sleep 300 > /dev/null 2>&1; sleep 5
  c=$(k get pod $n --request-timeout=3s -o jsonpath='{.status.phase}' 2> /dev/null); e=$(k get events --field-selector involvedObject.name=$n --request-timeout=3s -o name 2> /dev/null | wc -l)
  [ -n "$c" ] && c="$c (이벤트 $e개)" || c="못 만들어요"
  k scale deploy ride --replicas=$2 --request-timeout=3s > /dev/null 2>&1; sleep 6
  d=$(k get rs -l app=ride --request-timeout=3s -o jsonpath='{.items[0].status.replicas}' 2> /dev/null); [ "$d" = "$2" ] && d="늘어요" || d="안 늘어요"
  printf '%s\t%s\t%s\t%s\t%s\n' "$1" "$a" "$b" "$c" "$d"
}
#endregion ask
{ printf '멈춘 부품\t앱에 보낸 요청\t조회\t새 Pod\t개수 늘리기\n'; r=3; try 없음 $r
  for p in kube-scheduler kube-controller-manager kube-apiserver etcd; do r=$((r+1)); off $p; try $p $r; on $p; sleep 8; done; } | table
