# 24장: YAML 한 장이 컨테이너가 될 때까지 누가 무엇을 했나. API 서버에 남은 기록을 때순으로 읽어요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=way-$$; new_ns $ns; "$LAB/cluster" load busybox:1.37
cat > "$TMP/ride.yaml" <<'E2'
#region yaml
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 2
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      containers:
        - { name: app, image: busybox:1.37, command: [sleep, "600"] }
#endregion yaml
E2
grep -v '#' "$TMP/ride.yaml" > "$TMP/r.yaml"; k apply -f "$TMP/r.yaml" > /dev/null; k rollout status deploy/ride > /dev/null
head_ "이벤트에 적힌 이름과 한 일"
k get events -o json | $PY -c "
import json, sys
E = json.load(sys.stdin)['items']; seen = set()
at = lambda e: e.get('eventTime') or e.get('firstTimestamp') or e['metadata']['creationTimestamp']
order = {'ScalingReplicaSet': 0, 'SuccessfulCreate': 1, 'Scheduled': 2, 'Pulled': 3, 'Created': 4, 'Started': 5}
who = lambda e: e.get('reportingComponent') or e['source'].get('component', '')
for e in sorted(E, key=lambda e: order.get(e['reason'], 9)):
    if e['reason'] in seen: continue
    seen.add(e['reason']); m = e['message'].replace(e['metadata']['namespace'] + '/', '').replace('Successfully assigned ', '').split(' already')[0]
    print('\t'.join((who(e), e['involvedObject']['kind'], e['reason'], m[:64])))" | (printf '누가\t무엇에\t한 일\t남긴 말\n'; cat) | table
head_ "etcd에 적힌 열쇠"
#region etcd
etcd() { k -n kube-system exec etcd-if-$CLUSTER-control-plane -- etcdctl --endpoints=https://127.0.0.1:2379 \
  --cacert=/etc/kubernetes/pki/etcd/ca.crt --cert=/etc/kubernetes/pki/etcd/server.crt --key=/etc/kubernetes/pki/etcd/server.key "$@"; }
etcd get --prefix --keys-only /registry/ | grep -E "/$ns/ride"  | grep -v events
#endregion etcd
head_ "kubectl이 부른 것"
k get deploy ride -v=6 2>&1 | grep -oE '"(verb|url|status)="?[^ ]+|(verb|url|status)="[^"]+"' | sed -E 's#https://[^/]+##' | paste -sd' '
