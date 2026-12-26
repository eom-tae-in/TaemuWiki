# 34장: 노드가 꽉 찼을 때, 빈자리 지킴이를 미리 둔 것과 안 둔 것 (F04)
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=spare-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev; node=if-$CLUSTER-worker2
undo "kubectl delete priorityclass spare-$ns"
free=$(k describe node $node | awk '/^Allocatable:/{a=1} a&&/cpu:/{t=$2*1000; a=0} /^  cpu /{gsub("m","",$2); print t-$2}'); hold=$((free - 100))
k apply -f - > /dev/null <<EOF
{ apiVersion: scheduling.k8s.io/v1, kind: PriorityClass, metadata: { name: spare-$ns }, value: -10, description: 빈자리 지킴이 }
EOF
body() { cat <<EOF
apiVersion: v1
kind: Pod
metadata: { name: $1 }
spec:
  nodeSelector: { kubernetes.io/hostname: $node }
  terminationGracePeriodSeconds: 0
$2
  containers: [ { name: app, image: $3, $4 resources: { requests: { cpu: $5m } }, $6 } ]
EOF
}
ready='readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }'
try() { body keeper "$2" busybox:1.37 'command: [ sleep, "3600" ],' $hold "" | k apply -f - > /dev/null; k wait pod/keeper --for=condition=Ready > /dev/null
  t0=$(date +%s%N); body ride "" lab/labapp:dev "" 500 "$ready" | k apply -f - > /dev/null; k wait pod/ride --for=condition=Ready --timeout=20s > /dev/null 2>&1 && r="$(( ($(date +%s%N) - t0) / 1000000000 ))초 만에 준비됨" || r="20초 뒤에도 $(k get pod ride -o jsonpath='{.status.phase}')"
  printf '%s\t%s\t%s\n' "$1" "$r" "$(k get pod keeper --ignore-not-found --no-headers | awk '{print $3}' | grep . || echo '밀려남')"; k delete pod ride keeper --ignore-not-found > /dev/null; }
{ printf '자리를 차지한 것\t새 앱 Pod\t차지하던 것\n'
  try "보통의 Pod" "  tolerations: []"
#region spare
  try "우선순위가 낮은 지킴이" "  priorityClassName: spare-$ns"
#endregion spare
} | table
