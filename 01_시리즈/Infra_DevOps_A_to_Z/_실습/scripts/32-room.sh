# 32장: 노드의 자리는 실제 사용량이 아니라 요청으로 차요. 셈하고, 채우고, 넘쳐 봐요
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_metrics; ns=room-$$; new_ns $ns
node=if-$CLUSTER-worker2
#region count
k get node $node -o json > "$TMP/node"; k get pod -A -o json --field-selector spec.nodeName=$node > "$TMP/pods"
$PY - "$TMP/node" "$TMP/pods" <<'P' | tee "$TMP/said"
import json, sys
def cpu(v): return int(v[:-1]) if v.endswith('m') else int(float(v) * 1000)
def mem(v): return int(v[:-2]) * {'Ki': 1 / 1024, 'Mi': 1, 'Gi': 1024}[v[-2:]] if v[-1] == 'i' else int(v) / 1048576
node = json.load(open(sys.argv[1]))['status']; pods = json.load(open(sys.argv[2]))['items']
room = node['allocatable']; used = [0, 0]
for p in pods:
    for c in p['spec']['containers']:
        r = c.get('resources', {}).get('requests', {}); used[0] += cpu(r.get('cpu', '0')); used[1] += mem(r.get('memory', '0'))
left = cpu(room['cpu']) - used[0], mem(room['memory']) - used[1]; fit = int(left[0] // 250), int(left[1] // 320)
print(f"줄 수 있는 것   CPU {cpu(room['cpu'])}m, 메모리 {mem(room['memory']):.0f}Mi, Pod {room['pods']}개")
print(f"이미 요청한 것  CPU {used[0]}m, 메모리 {used[1]:.0f}Mi")
print(f"250m과 320Mi가 몇 번 들어가나  CPU로 {fit[0]}개, 메모리로 {fit[1]}개 → {min(fit)}개")
P
#endregion count
n=$(grep -oE '[0-9]+개$' "$TMP/said" | tail -1 | tr -d 개)
k apply -f - > /dev/null <<EOF
apiVersion: apps/v1
kind: Deployment
metadata: { name: idle }
spec:
  replicas: $((n + 2))
  selector: { matchLabels: { app: idle } }
  template:
    metadata: { labels: { app: idle } }
    spec:
      nodeSelector: { kubernetes.io/hostname: $node }
      terminationGracePeriodSeconds: 1
      containers: [ { name: app, image: busybox:1.37, command: [ sleep, "3600" ], resources: { requests: { cpu: 250m, memory: 320Mi } } } ]
EOF
until_ok 200 "[ \$(kubectl get pod -l app=idle --field-selector status.phase=Running --no-headers | wc -l) = $n ]"; sleep 20
head_ "아무 일도 안 하는 Pod $((n + 2))개를 올리면"
say "Running $(k get pod -l app=idle --no-headers | grep -c Running)개, Pending $(k get pod -l app=idle --no-headers | grep -c Pending)개"
say "까닭: $(k get events --field-selector reason=FailedScheduling -o jsonpath='{.items[0].message}' | grep -oE '[0-9]+ Insufficient cpu')"
say "노드가 진짜로 쓰는 CPU: $(k top node $node --no-headers | awk '{print $2" ("$3")"}')"
